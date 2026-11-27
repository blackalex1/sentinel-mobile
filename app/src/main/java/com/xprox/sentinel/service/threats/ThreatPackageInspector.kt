package com.xprox.sentinel.service.threats

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.security.MessageDigest
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Snapshot of inspected package metadata, permissions, manifest components, and X.509 certificates.
 */
internal data class PackageForensicSnapshot(
    val version: String = "Unknown",
    val installTime: String = "Unknown",
    val lastUpdateTime: String = "Unknown",
    val apkPath: String = "Unknown",
    val installer: String = "Unknown",
    val systemUid: String = "Unknown",
    val targetSdk: String = "Unknown",
    val minSdk: String = "Unknown",
    val isSystemApp: String = "No",
    val isDebuggableApp: String = "No",
    val isAppEnabled: String = "Yes",
    val dataDir: String = "Unknown",
    val nativeLibDir: String = "Unknown",
    val appClassName: String = "None",
    val sharedUserId: String = "None",
    val appCategoryName: String = "Unknown",
    val appFlagsSummary: List<String> = emptyList(),
    val permissionsList: List<JSONObject> = emptyList(),
    val permissionsTextList: List<String> = emptyList(),
    val grantedCount: Int = 0,
    val deniedCount: Int = 0,
    val activitiesCount: Int = 0,
    val servicesCount: Int = 0,
    val receiversCount: Int = 0,
    val providersCount: Int = 0,
    val componentsJson: JSONObject = JSONObject(),
    val certDetailsJson: JSONObject = JSONObject(),
    val certDetailsText: String = "Сведения о сертификате отсутствуют"
)

/**
 * Extracts runtime process telemetry and PackageManager forensic snapshots for target packages.
 */
internal object ThreatPackageInspector {
    private const val TAG = "ThreatPackageInspector"

    private val dangerousPermissions = setOf(
        "android.permission.SEND_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_WAP_PUSH",
        "android.permission.RECEIVE_MMS",
        "android.permission.READ_CONTACTS",
        "android.permission.WRITE_CONTACTS",
        "android.permission.GET_ACCOUNTS",
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.RECORD_AUDIO",
        "android.permission.CAMERA",
        "android.permission.READ_PHONE_STATE",
        "android.permission.READ_PHONE_NUMBERS",
        "android.permission.CALL_PHONE",
        "android.permission.ANSWER_PHONE_CALLS",
        "android.permission.READ_CALL_LOG",
        "android.permission.WRITE_CALL_LOG",
        "android.permission.READ_EXTERNAL_STORAGE",
        "android.permission.WRITE_EXTERNAL_STORAGE",
        "android.permission.MANAGE_EXTERNAL_STORAGE",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.WRITE_SETTINGS",
        "android.permission.BIND_ACCESSIBILITY_SERVICE",
        "android.permission.REQUEST_INSTALL_PACKAGES",
        "android.permission.QUERY_ALL_PACKAGES"
    )

    fun isPermissionDangerous(permission: String): Boolean = dangerousPermissions.contains(permission)

    /**
     * Gathers active process runtime specifications (PID, importance, memory usage) for threat forensics.
     */
    fun getTriggeringProcessMetadata(context: Context, packageName: String): JSONObject {
        val json = JSONObject()
        try {
            val actManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val runningProcesses = actManager?.runningAppProcesses
            if (!runningProcesses.isNullOrEmpty()) {
                for (info in runningProcesses) {
                    if (info.pkgList != null && info.pkgList.contains(packageName)) {
                        json.put("pid", info.pid)
                        json.put("processName", info.processName)
                        json.put("importance", info.importance)

                        val importanceStr = when (info.importance) {
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "FOREGROUND (АКТИВНОЕ НА ЭКРАНЕ)"
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND_SERVICE -> "FOREGROUND_SERVICE (АКТИВНАЯ СЛУЖБА)"
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_PERCEPTIBLE -> "PERCEPTIBLE (ФОНОВОЕ ЗАМЕТНОЕ)"
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "VISIBLE (АКТИВНОЕ ВИДИМОЕ)"
                            ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "BACKGROUND_SERVICE (ФОНОВАЯ СЛУЖБА)"
                            400 -> "BACKGROUND (ФОНОВОЕ)"
                            else -> "OTHER (${info.importance})"
                        }
                        json.put("importanceString", importanceStr)

                        val memoryInfoArray = actManager.getProcessMemoryInfo(intArrayOf(info.pid))
                        if (!memoryInfoArray.isNullOrEmpty()) {
                            val mem = memoryInfoArray[0]
                            json.put("processTotalPssKb", mem.totalPss)
                            json.put("processTotalPrivateDirtyKb", mem.totalPrivateDirty)
                        }
                        break
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compile process metadata", e)
        }
        return json
    }

    /**
     * Collects comprehensive package info, permissions, components, certificates, and installer details.
     */
    fun inspectPackage(
        context: Context,
        packageName: String,
        dateFormat: SimpleDateFormat
    ): PackageForensicSnapshot {
        val pm = context.packageManager
        return try {
            val flags = resolvePackageQueryFlags()
            val packageInfo = pm.getPackageInfo(packageName, flags)
            val versionCodeLong = PackageInfoCompat.getLongVersionCode(packageInfo)
            val appInfo = packageInfo.applicationInfo ?: pm.getApplicationInfo(packageName, 0)

            val (permissionsList, permissionsTextList, grantedCount, deniedCount) =
                extractPermissions(pm, packageName, packageInfo)
            val componentsJson = extractComponentsJson(packageInfo)
            val (certDetailsJson, certDetailsText) = extractCertificateDetails(packageInfo, dateFormat)
            val installerPackage = resolveInstallerPackage(pm, packageName)

            PackageForensicSnapshot(
                version = "${packageInfo.versionName} ($versionCodeLong)",
                installTime = dateFormat.format(Date(packageInfo.firstInstallTime)),
                lastUpdateTime = dateFormat.format(Date(packageInfo.lastUpdateTime)),
                apkPath = appInfo.sourceDir ?: "Unknown APK Path",
                installer = installerPackage ?: "Sideloaded / Unknown Installer",
                systemUid = appInfo.uid.toString(),
                targetSdk = appInfo.targetSdkVersion.toString(),
                minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo.minSdkVersion.toString() else "Unknown",
                isSystemApp = if ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) "Yes" else "No",
                isDebuggableApp = if ((appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) "Yes" else "No",
                isAppEnabled = if (appInfo.enabled) "Yes" else "No",
                dataDir = appInfo.dataDir ?: "Unknown",
                nativeLibDir = appInfo.nativeLibraryDir ?: "Unknown",
                appClassName = appInfo.className ?: "None",
                sharedUserId = @Suppress("DEPRECATION") (packageInfo.sharedUserId ?: "None"),
                appCategoryName = resolveAppCategory(appInfo),
                appFlagsSummary = extractAppFlags(appInfo),
                permissionsList = permissionsList,
                permissionsTextList = permissionsTextList,
                grantedCount = grantedCount,
                deniedCount = deniedCount,
                activitiesCount = packageInfo.activities?.size ?: 0,
                servicesCount = packageInfo.services?.size ?: 0,
                receiversCount = packageInfo.receivers?.size ?: 0,
                providersCount = packageInfo.providers?.size ?: 0,
                componentsJson = componentsJson,
                certDetailsJson = certDetailsJson,
                certDetailsText = certDetailsText
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract detailed package info", e)
            PackageForensicSnapshot()
        }
    }

    private fun resolvePackageQueryFlags(): Int {
        val baseFlags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            baseFlags or PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            baseFlags or PackageManager.GET_SIGNATURES
        }
    }

    private fun resolveAppCategory(appInfo: ApplicationInfo): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return "Unknown"
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> "GAME"
            ApplicationInfo.CATEGORY_AUDIO -> "AUDIO"
            ApplicationInfo.CATEGORY_VIDEO -> "VIDEO"
            ApplicationInfo.CATEGORY_IMAGE -> "IMAGE"
            ApplicationInfo.CATEGORY_SOCIAL -> "SOCIAL"
            ApplicationInfo.CATEGORY_NEWS -> "NEWS"
            ApplicationInfo.CATEGORY_MAPS -> "MAPS"
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> "PRODUCTIVITY"
            else -> "UNDEFINED"
        }
    }

    private fun extractAppFlags(appInfo: ApplicationInfo): List<String> {
        val summary = mutableListOf<String>()
        if ((appInfo.flags and ApplicationInfo.FLAG_EXTERNAL_STORAGE) != 0) summary.add("EXTERNAL_STORAGE")
        if ((appInfo.flags and ApplicationInfo.FLAG_STOPPED) != 0) summary.add("STOPPED")
        if ((appInfo.flags and ApplicationInfo.FLAG_LARGE_HEAP) != 0) summary.add("LARGE_HEAP")
        if ((appInfo.flags and ApplicationInfo.FLAG_HAS_CODE) != 0) summary.add("HAS_CODE")
        return summary
    }

    private data class PermissionsAudit(
        val jsonList: List<JSONObject>,
        val textList: List<String>,
        val grantedCount: Int,
        val deniedCount: Int
    )

    private fun extractPermissions(
        pm: PackageManager,
        packageName: String,
        packageInfo: PackageInfo
    ): PermissionsAudit {
        val permissionsList = mutableListOf<JSONObject>()
        val permissionsTextList = mutableListOf<String>()
        var grantedCount = 0
        var deniedCount = 0

        val reqPerms = packageInfo.requestedPermissions ?: return PermissionsAudit(
            permissionsList, permissionsTextList, 0, 0
        )
        reqPerms.forEach { perm ->
            val isGranted = pm.checkPermission(perm, packageName) == PackageManager.PERMISSION_GRANTED
            if (isGranted) grantedCount++ else deniedCount++

            val isDangerous = isPermissionDangerous(perm)
            val shortName = perm.substringAfterLast(".")

            permissionsList.add(
                JSONObject().apply {
                    put("permission", perm)
                    put("shortName", shortName)
                    put("granted", isGranted)
                    put("isDangerous", isDangerous)
                }
            )

            val statusSymbol = if (isGranted) {
                if (isDangerous) "🚨 [GRANTED]" else "✅ [GRANTED]"
            } else {
                if (isDangerous) "⚠️ [DENIED ]" else "❌ [DENIED ]"
            }
            permissionsTextList.add("  $statusSymbol $perm")
        }
        return PermissionsAudit(permissionsList, permissionsTextList, grantedCount, deniedCount)
    }

    private fun extractComponentsJson(packageInfo: PackageInfo): JSONObject {
        val activitiesList = packageInfo.activities?.map { it.name } ?: emptyList()
        val servicesList = packageInfo.services?.map { it.name } ?: emptyList()
        val receiversList = packageInfo.receivers?.map { it.name } ?: emptyList()
        val providersList = packageInfo.providers?.map { it.name } ?: emptyList()

        return JSONObject().apply {
            put("activitiesCount", activitiesList.size)
            put("servicesCount", servicesList.size)
            put("receiversCount", receiversList.size)
            put("providersCount", providersList.size)
            put("activities", JSONArray(activitiesList))
            put("services", JSONArray(servicesList))
            put("receivers", JSONArray(receiversList))
            put("providers", JSONArray(providersList))
        }
    }

    private fun extractCertificateDetails(
        packageInfo: PackageInfo,
        dateFormat: SimpleDateFormat
    ): Pair<JSONObject, String> {
        val certDetailsJson = JSONObject()
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.signingInfo?.let { signingInfo ->
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            }
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures
        }

        if (signatures.isNullOrEmpty()) {
            return certDetailsJson to "Сведения о сертификате отсутствуют"
        }

        val certFactory = CertificateFactory.getInstance("X.509")
        val sha256List = mutableListOf<String>()
        val certInfosJson = JSONArray()
        val certTextBuilder = StringBuilder()

        signatures.forEachIndexed { idx, sig ->
            val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
            val sha256Hex = digest.joinToString(":") { String.format("%02X", it) }
            sha256List.add(sha256Hex)

            try {
                val cert = certFactory.generateCertificate(ByteArrayInputStream(sig.toByteArray())) as? X509Certificate
                if (cert != null) {
                    val subject = cert.subjectDN.toString()
                    val issuer = cert.issuerDN.toString()
                    val serial = cert.serialNumber.toString()
                    val validFromStr = dateFormat.format(cert.notBefore)
                    val validToStr = dateFormat.format(cert.notAfter)
                    val sigAlgo = cert.sigAlgName
                    val certVersion = cert.version

                    certInfosJson.put(
                        JSONObject().apply {
                            put("index", idx)
                            put("subject", subject)
                            put("issuer", issuer)
                            put("serialNumber", serial)
                            put("validFrom", validFromStr)
                            put("validTo", validToStr)
                            put("signatureAlgorithm", sigAlgo)
                            put("version", certVersion)
                            put("sha256", sha256Hex)
                        }
                    )

                    certTextBuilder.append("  Сертификат #${idx + 1}:\n")
                    certTextBuilder.append("    Версия         : v$certVersion\n")
                    certTextBuilder.append("    Субъект (DN)   : $subject\n")
                    certTextBuilder.append("    Издатель (DN)  : $issuer\n")
                    certTextBuilder.append("    Серийный Номер : $serial\n")
                    certTextBuilder.append("    Алгоритм       : $sigAlgo\n")
                    certTextBuilder.append("    Срок Действия  : С $validFromStr по $validToStr\n")
                    certTextBuilder.append("    SHA-256 Finger : $sha256Hex\n")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse individual certificate bytes", e)
                certTextBuilder.append("  Сертификат #${idx + 1}: Ошибка декодирования байт подписи (SHA-256: $sha256Hex)\n")
            }
        }

        certDetailsJson.put("certificates", certInfosJson)
        certDetailsJson.put("sha256List", JSONArray(sha256List))
        return certDetailsJson to certTextBuilder.toString().trimEnd()
    }

    private fun resolveInstallerPackage(pm: PackageManager, packageName: String): String? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(packageName)
        }
    }
}
