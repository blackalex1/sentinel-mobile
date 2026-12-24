package com.xprox.sentinel.core

import android.content.Context
import android.util.Log
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.xprox.sentinel.core.models.ConfigurationSchema
import java.io.File
import java.util.concurrent.ConcurrentHashMap

interface SentinelCoreLib : Library {
    fun SentinelGetEngineVersion(): Pointer?
    fun SentinelBuildConfig(specJson: String): Pointer?
    fun SentinelParseURI(rawUri: String): Pointer?
    fun SentinelGenerateURI(profileJson: String): Pointer?
    fun SentinelParseSubscription(subscriptionContent: String): Pointer?
    fun SentinelDetectBestEngine(protocol: String, explicitCore: String): Pointer?
    fun SentinelSummarizeCoreConfig(core: String, configJson: String, clientsJson: String): Pointer?
    fun SentinelPickFreePort(reqJson: String): Pointer?
    fun SentinelListPresets(): Pointer?
    fun SentinelGetPreset(presetId: String): Pointer?
    fun SentinelGetConfigurationSchema(lang: String): Pointer?
    fun SentinelGetSecuritySchema(lang: String): Pointer?
    fun SentinelGetDefaultSecurityConfig(): Pointer?
    fun SentinelValidateSecurityConfig(configJson: String): Pointer?
    fun SentinelValidateRuleOrConfig(ruleOrConfig: String): Pointer?
    fun SentinelAuditConnection(reqJson: String): Pointer?
    fun SentinelGetPortShieldCatalog(lang: String): Pointer?
    fun SentinelConfigureSecurityPolicy(policyJson: String): Pointer?
    fun SentinelGetSecurityPolicy(): Pointer?
    fun SentinelAndroidWritePcap(filePath: String, rawHex: String, timestampMs: Long): Pointer?
    fun SentinelAndroidSynthesizeAndWritePcap(
        filePath: String, proto: String, srcIP: String, srcPort: Int,
        dstIP: String, dstPort: Int, tcpFlags: Int, seq: Int, ack: Int,
        window: Int, payloadHex: String, timestampMs: Long
    ): Pointer?
    fun SentinelAndroidDissectPacket(rawHex: String): Pointer?
    fun SentinelAndroidBlockApp(pkgName: String): Pointer?
    fun SentinelAndroidUnblockApp(pkgName: String): Pointer?
    fun SentinelAndroidIsAppBlocked(pkgName: String): Pointer?
    fun SentinelAndroidGetBlockedApps(): Pointer?
    fun SentinelAndroidClearThreats(): Pointer?
    fun SentinelPing(host: String, port: Int, timeoutMs: Int): Pointer?
    fun SentinelBatchPing(targetsJson: String, timeoutMs: Int): Pointer?
    fun SentinelProxyPing(socksPort: Int, authUser: String, authPass: String, targetUrl: String, timeoutMs: Int): Pointer?
    fun SentinelGetPublicIP(socksPort: Int, authUser: String, authPass: String, timeoutMs: Int): Pointer?
    fun SentinelFetchCertPinSHA256(address: String, port: Int, sni: String, timeoutMs: Int): Pointer?
    fun SentinelCertPinFromPEM(certPEM: String): Pointer?
    fun SentinelInspectGeoFiles(geositePath: String, geoipPath: String): Pointer?
    fun SentinelOptimizeRules(rulesJson: String): Pointer?
    fun SentinelValidateRoutingRule(reqJson: String): Pointer?
    fun SentinelCheckReleaseUpdate(reqJson: String): Pointer?
    fun SentinelDownloadCoreArtifact(reqJson: String): Pointer?
    fun SentinelGetDownloadProgress(taskKey: String): Pointer?
    fun SentinelInvalidateReleaseCache(): Pointer?
    fun SentinelDownloadGeoFiles(reqJson: String): Pointer?
    fun SentinelGetGeoFilesStatus(reqJson: String): Pointer?
    fun SentinelCompareVersions(versionA: String, versionB: String): Pointer?
    fun SentinelIsPrereleaseTag(tag: String, explicitFlag: Int): Pointer?
    fun SentinelAndroidPushLog(logJson: String): Pointer?
    fun SentinelAndroidGetLogs(limit: Int, offset: Int, portFilter: Int, query: String): Pointer?
    fun SentinelAndroidGetLogStats(): Pointer?
    fun SentinelAndroidClearLogs(): Pointer?
    fun SentinelAndroidParseConnectionLog(logLine: String): Pointer?
    fun SentinelFreeString(str: Pointer?)
}

internal object SentinelNativeRuntime {
    private const val TAG = "SentinelCore"
    private const val LIB_NAME = "sentinel_core"

    @Volatile private var activeLib: SentinelCoreLib? = null
    @Volatile private var isInitialized = false
    @Volatile private var appContext: Context? = null
    val schemaCache = ConcurrentHashMap<String, ConfigurationSchema>()

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun ensureInitialized(context: Context?) {
        if (context != null && !isInitialized) {
            getOrLoadLib(context)
        }
    }

    fun getOrLoadLib(context: Context? = null): SentinelCoreLib? {
        if (isInitialized && activeLib != null) return activeLib
        synchronized(this) {
            if (isInitialized && activeLib != null) return activeLib

            val candidates = mutableListOf<String>()
            val effectiveCtx = context ?: appContext
            // Clean up any legacy runtime-downloaded core in writable filesDir (blocked on targetSdk >= 29).
            effectiveCtx?.let { ctx ->
                File(ctx.filesDir, "core/libsentinel_core.so").takeIf { it.exists() }?.delete()
            }

            candidates.add(LIB_NAME)

            System.getProperty("jna.library.path")?.split(File.pathSeparator)?.forEach { dir ->
                val d = File(dir)
                if (d.exists()) {
                    candidates.add(File(d, "$LIB_NAME.dll").absolutePath)
                    candidates.add(File(d, "sentinel-core.dll").absolutePath)
                    candidates.add(File(d, "lib$LIB_NAME.so").absolutePath)
                    candidates.add(File(d, "$LIB_NAME.so").absolutePath)
                }
            }
            System.getenv("SENTINEL_CORE_LIB_DIR")?.let { dir ->
                candidates.add(File(dir, "libsentinel_core.so").absolutePath)
                candidates.add(File(dir, "sentinel-core.dll").absolutePath)
                candidates.add(File(dir, "sentinel_core.dll").absolutePath)
            }

            var loaded: SentinelCoreLib? = null
            for (name in candidates) {
                try {
                    loaded = Native.load(name, SentinelCoreLib::class.java)
                    if (loaded != null) {
                        try { Log.i(TAG, "Successfully loaded native Sentinel-Core via: $name") } catch (_: Throwable) {}
                        break
                    }
                } catch (_: Throwable) {
                    // Candidate skipped
                }
            }
            activeLib = loaded
            isInitialized = true
            return loaded
        }
    }

    fun reload(context: Context? = null) {
        synchronized(this) {
            schemaCache.clear()
            isInitialized = false
            activeLib = null
            getOrLoadLib(context)
        }
    }

    fun isAvailable(): Boolean = getOrLoadLib() != null

    fun callNative(block: (SentinelCoreLib) -> Pointer?): String? {
        val lib = getOrLoadLib() ?: return null
        val ptr = try {
            block(lib)
        } catch (_: Throwable) {
            return null
        } ?: return null
        return try {
            ptr.getString(0, "UTF-8")
        } catch (_: Throwable) {
            null
        } finally {
            try {
                lib.SentinelFreeString(ptr)
            } catch (_: Throwable) {
                // Ignore free error
            }
        }
    }
}
