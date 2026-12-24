import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.xprox.sentinel"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.xprox.sentinel"
        manifestPlaceholders["appName"] = "Sentinel"
        minSdk = 29
        targetSdk = 36
        versionCode = 6
        versionName = "0.0.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters.addAll(listOf("arm64-v8a", "x86_64"))
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    flavorDimensions.add("version")
    productFlavors {
        create("foss") {
            dimension = "version"
        }
        create("store") {
            dimension = "version"
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.systemProperty("jna.library.path", "${project.projectDir}/src/test/resources/win32-x86-64;${project.projectDir}/src/test/resources")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = true
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
      jniLibs {
        useLegacyPackaging = true
      }
    }
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation("androidx.compose.material:material-icons-core")
  implementation("androidx.compose.material:material-icons-extended")
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation("org.mockito:mockito-core:5.23.0")
  testImplementation("org.mockito.kotlin:mockito-kotlin:6.3.0")

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Jetpack DataStore (values encrypted via AndroidKeyStore AES-256-GCM AEAD)
  implementation(libs.androidx.datastore.preferences)

  // JNA for Native Go Sentinel-Core C-FFI (16 KB page-aligned in 5.16.0+)
  implementation("net.java.dev.jna:jna:5.16.0@aar")
  testImplementation("net.java.dev.jna:jna:5.16.0")

  // AndroidX Graphics Path (16 KB page-aligned in 1.1.0)
  implementation("androidx.graphics:graphics-path:1.1.0")

  // Kotlinx Serialization JSON
  implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
}

abstract class SyncBundledXrayTask : DefaultTask() {
  @get:Input abstract val offlineMode: Property<Boolean>
  @get:Input @get:Optional abstract val requestedVersion: Property<String>
  @get:Input @get:Optional abstract val githubToken: Property<String>
  @get:OutputDirectory abstract val jniLibsOutDir: DirectoryProperty
  @get:OutputDirectory abstract val assetsOutDir: DirectoryProperty
  @get:OutputDirectory abstract val javaSrcOutDir: DirectoryProperty
  @get:OutputDirectory abstract val scratchTmpDir: DirectoryProperty
  @get:OutputFile abstract val metadataFile: RegularFileProperty

  private data class AbiTarget(val androidAbi: String, val zipAssetName: String)

  @TaskAction
  fun sync() {
    val abiTargets = listOf(
      AbiTarget("arm64-v8a", "Xray-android-arm64-v8a.zip"),
      AbiTarget("x86_64", "Xray-android-amd64.zip")
    )
    val meta = metadataFile.get().asFile
    val jniRoot = jniLibsOutDir.get().asFile
    val assetsBinDir = assetsOutDir.get().asFile.resolve("bin")
    val javaPkgDir = javaSrcOutDir.get().asFile.resolve("com/xprox/sentinel/core")
    val tmpRoot = scratchTmpDir.get().asFile
    val token = githubToken.orNull?.trim().orEmpty()

    if (offlineMode.get()) {
      val cached = readCachedMetadata(meta)
        ?: throw GradleException("Offline Gradle build requires cached bundled Xray metadata at ${meta.absolutePath}")
      verifyCachedOutputsPresent(jniRoot, assetsBinDir, abiTargets)
      writeJavaInfo(javaPkgDir, cached["version"] as String, cached["arm64Sha256"] as String, cached["x86_64Sha256"] as String)
      return
    }

    val wantedTag = requestedVersion.orNull?.trim().orEmpty()
    val apiUrl = if (wantedTag.isNotEmpty()) {
      val normalizedTag = if (wantedTag.startsWith("v")) wantedTag else "v$wantedTag"
      "https://api.github.com/repos/XTLS/Xray-core/releases/tags/$normalizedTag"
    } else {
      "https://api.github.com/repos/XTLS/Xray-core/releases/latest"
    }

    @Suppress("UNCHECKED_CAST")
    val release = JsonSlurper().parseText(httpGetText(apiUrl, token)) as? Map<String, Any?>
      ?: throw GradleException("Invalid JSON response from $apiUrl")
    val tagName = (release["tag_name"] as? String)?.trim().orEmpty()
    if (tagName.isEmpty()) {
      throw GradleException("XTLS/Xray-core release metadata missing tag_name from $apiUrl")
    }

    @Suppress("UNCHECKED_CAST")
    val assetsList = release["assets"] as? List<Map<String, Any?>>
      ?: throw GradleException("XTLS/Xray-core release $tagName missing assets list")
    val assetsByName = assetsList.mapNotNull { a ->
      val name = (a["name"] as? String)?.trim().orEmpty()
      if (name.isEmpty()) null else name to a
    }.toMap()

    val cached = readCachedMetadata(meta)
    if (cached != null && cached["version"] == tagName && hasAllOutputs(jniRoot, assetsBinDir, abiTargets)) {
      writeJavaInfo(javaPkgDir, tagName, cached["arm64Sha256"] as String, cached["x86_64Sha256"] as String)
      logger.lifecycle("[xprox] Bundled Xray $tagName is up-to-date.")
      return
    }

    tmpRoot.deleteRecursively()
    tmpRoot.mkdirs()

    val extractedDigests = mutableMapOf<String, String>()
    var extractedGeo = false

    for (target in abiTargets) {
      val zipAsset = assetsByName[target.zipAssetName]
        ?: throw GradleException("Missing Xray release asset '${target.zipAssetName}' in $tagName")
      val dgstAsset = assetsByName["${target.zipAssetName}.dgst"]
        ?: throw GradleException("Missing checksum file '${target.zipAssetName}.dgst' in $tagName")

      val zipUrl = (zipAsset["browser_download_url"] as? String)?.trim().orEmpty()
      val dgstUrl = (dgstAsset["browser_download_url"] as? String)?.trim().orEmpty()
      if (zipUrl.isEmpty() || dgstUrl.isEmpty()) {
        throw GradleException("Missing download URL for ${target.zipAssetName} in $tagName")
      }

      val apiDigestRaw = (zipAsset["digest"] as? String)?.trim().orEmpty()
      val apiSha = parseGitHubApiDigest(apiDigestRaw)

      val dgstText = httpGetText(dgstUrl, token)
      val dgstSha = parseDgstSha256(dgstText)
        ?: throw GradleException("Could not parse SHA2-256 from ${target.zipAssetName}.dgst")
      if (apiSha != null && apiSha != dgstSha) {
        throw GradleException("Checksum mismatch between .dgst ($dgstSha) and GitHub API digest ($apiSha) for ${target.zipAssetName}")
      }

      val zipFile = tmpRoot.resolve(target.zipAssetName)
      httpDownloadFile(zipUrl, zipFile, token)
      val actualZipSha = sha256Hex(zipFile)
      if (actualZipSha != dgstSha) {
        throw GradleException("SHA-256 verification failed for ${target.zipAssetName}: got=$actualZipSha want=$dgstSha")
      }

      val abiDir = jniRoot.resolve(target.androidAbi).apply { mkdirs() }
      val soOut = abiDir.resolve("libxray.so")
      var foundBinary = false

      ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
        while (true) {
          val entry = zis.nextEntry ?: break
          if (entry.isDirectory) {
            zis.closeEntry()
            continue
          }
          val entryName = entry.name.replace('\\', '/')
          if (entryName.contains("..") || entryName.startsWith("/")) {
            throw GradleException("Unsafe zip entry path '$entryName' in ${target.zipAssetName}")
          }
          when (entryName.substringAfterLast('/')) {
            "xray" -> {
              soOut.outputStream().use { out -> zis.copyTo(out) }
              soOut.setExecutable(true, false)
              extractedDigests[target.androidAbi] = sha256Hex(soOut)
              foundBinary = true
            }
            "geoip.dat", "geosite.dat" -> if (!extractedGeo) {
              assetsBinDir.mkdirs()
              val datFile = assetsBinDir.resolve(entryName.substringAfterLast('/'))
              datFile.outputStream().use { out -> zis.copyTo(out) }
            }
          }
          zis.closeEntry()
        }
      }
      if (!foundBinary || !soOut.isFile || soOut.length() <= 0L) {
        throw GradleException("Missing 'xray' executable inside ${target.zipAssetName}")
      }
      extractedGeo = true
      zipFile.delete()
    }

    if (!assetsBinDir.resolve("geoip.dat").isFile || !assetsBinDir.resolve("geosite.dat").isFile) {
      throw GradleException("Bundled geoip.dat / geosite.dat missing after extracting Xray $tagName")
    }

    val arm64Sha = extractedDigests.getValue("arm64-v8a")
    val x64Sha = extractedDigests.getValue("x86_64")
    meta.parentFile.mkdirs()
    meta.writeText(
      JsonOutput.prettyPrint(
        JsonOutput.toJson(
          mapOf("version" to tagName, "arm64Sha256" to arm64Sha, "x86_64Sha256" to x64Sha)
        )
      ),
      Charsets.UTF_8
    )
    writeJavaInfo(javaPkgDir, tagName, arm64Sha, x64Sha)
    tmpRoot.deleteRecursively()
    logger.lifecycle("[xprox] Embedded verified Xray $tagName (arm64 sha256=$arm64Sha, x86_64 sha256=$x64Sha)")
  }

  private fun readCachedMetadata(file: File): Map<*, *>? =
    if (!file.isFile) null else runCatching { JsonSlurper().parseText(file.readText(Charsets.UTF_8)) as? Map<*, *> }.getOrNull()

  private fun hasAllOutputs(jniRoot: File, assetsBinDir: File, targets: List<AbiTarget>): Boolean =
    targets.all { jniRoot.resolve("${it.androidAbi}/libxray.so").isFile } &&
      assetsBinDir.resolve("geoip.dat").isFile &&
      assetsBinDir.resolve("geosite.dat").isFile

  private fun verifyCachedOutputsPresent(jniRoot: File, assetsBinDir: File, targets: List<AbiTarget>) {
    if (!hasAllOutputs(jniRoot, assetsBinDir, targets)) {
      throw GradleException("Offline Gradle build missing cached libxray.so or geoip.dat/geosite.dat under ${jniRoot.absolutePath}")
    }
  }

  private fun writeJavaInfo(pkgDir: File, version: String, arm64Sha: String, x64Sha: String) {
    pkgDir.mkdirs()
    val escapedVersion = version.replace("\\", "\\\\").replace("\"", "\\\"")
    pkgDir.resolve("BundledXrayInfo.java").writeText(
      """
      package com.xprox.sentinel.core;

      /** Compile-time verified XTLS/Xray-core metadata bundled inside APK jniLibs. */
      public final class BundledXrayInfo {
          public static final String VERSION = "$escapedVersion";
          public static final String ARM64_SHA256 = "$arm64Sha";
          public static final String X86_64_SHA256 = "$x64Sha";

          private BundledXrayInfo() {}
      }
      """.trimIndent() + "\n",
      Charsets.UTF_8
    )
  }

  private fun parseGitHubApiDigest(raw: String): String? {
    if (raw.isEmpty()) return null
    val cleaned = raw.removePrefix("sha256:").lowercase()
    return if (cleaned.matches(Regex("^[a-f0-9]{64}$"))) cleaned else null
  }

  private fun parseDgstSha256(content: String): String? {
    val match = Regex("(?im)^SHA2-256\\s*=\\s*([a-fA-F0-9]{64})\\s*$").find(content) ?: return null
    return match.groupValues[1].lowercase()
  }

  private fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    val buf = ByteArray(65536)
    file.inputStream().use { input ->
      while (true) {
        val read = input.read(buf)
        if (read <= 0) break
        digest.update(buf, 0, read)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  private fun openConn(urlStr: String, token: String): HttpURLConnection {
    val conn = URI.create(urlStr).toURL().openConnection() as HttpURLConnection
    conn.instanceFollowRedirects = true
    conn.connectTimeout = 20_000
    conn.readTimeout = 60_000
    conn.setRequestProperty("User-Agent", "Sentinel-Android-Build")
    conn.setRequestProperty("Accept", "application/vnd.github+json")
    if (token.isNotEmpty() && URI.create(urlStr).host.equals("api.github.com", ignoreCase = true)) {
      conn.setRequestProperty("Authorization", "Bearer $token")
    }
    return conn
  }

  private fun httpGetText(urlStr: String, token: String): String {
    val conn = openConn(urlStr, token)
    try {
      val code = conn.responseCode
      if (code !in 200..299) {
        throw GradleException("HTTP $code while fetching $urlStr")
      }
      return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    } finally {
      conn.disconnect()
    }
  }

  private fun httpDownloadFile(urlStr: String, dest: File, token: String) {
    val conn = openConn(urlStr, token)
    try {
      val code = conn.responseCode
      if (code !in 200..299) {
        throw GradleException("HTTP $code while downloading $urlStr")
      }
      dest.outputStream().use { out -> conn.inputStream.copyTo(out) }
    } finally {
      conn.disconnect()
    }
  }
}

val syncBundledXray = tasks.register<SyncBundledXrayTask>("syncBundledXray") {
  outputs.upToDateWhen { false }
  offlineMode.set(gradle.startParameter.isOffline)
  requestedVersion.set(providers.gradleProperty("XRAY_VERSION"))
  githubToken.set(providers.environmentVariable("GITHUB_TOKEN"))
  val baseOut = layout.buildDirectory.dir("generated/bundledXray")
  jniLibsOutDir.set(baseOut.map { it.dir("jniLibs") })
  assetsOutDir.set(baseOut.map { it.dir("assets") })
  javaSrcOutDir.set(baseOut.map { it.dir("java") })
  scratchTmpDir.set(layout.buildDirectory.dir("tmp/xray-sync"))
  metadataFile.set(baseOut.map { it.file("metadata.json") })
}

androidComponents.onVariants { variant ->
  variant.sources.jniLibs?.addGeneratedSourceDirectory(syncBundledXray, SyncBundledXrayTask::jniLibsOutDir)
  variant.sources.assets?.addGeneratedSourceDirectory(syncBundledXray, SyncBundledXrayTask::assetsOutDir)
  variant.sources.java?.addGeneratedSourceDirectory(syncBundledXray, SyncBundledXrayTask::javaSrcOutDir)
}
