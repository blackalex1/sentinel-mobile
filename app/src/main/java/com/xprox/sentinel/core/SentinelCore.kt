package com.xprox.sentinel.core

import android.content.Context
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.core.models.AndroidAuditRequest
import com.xprox.sentinel.core.models.AndroidAuditVerdict
import com.xprox.sentinel.core.models.AndroidLogEntry
import com.xprox.sentinel.core.models.AndroidLogStats
import com.xprox.sentinel.core.models.BatchPingResult
import com.xprox.sentinel.core.models.BlockedAppsResult
import com.xprox.sentinel.core.models.BuildResult
import com.xprox.sentinel.core.models.CertPinResult
import com.xprox.sentinel.core.models.ConfigSpec
import com.xprox.sentinel.core.models.ConfigurationSchema
import com.xprox.sentinel.core.models.CoreConfigSummary
import com.xprox.sentinel.core.models.CoreGeoDownloadResult
import com.xprox.sentinel.core.models.CoreGeoFilesStatus
import com.xprox.sentinel.core.models.CorePingResult
import com.xprox.sentinel.core.models.CoreReleaseCheckResult
import com.xprox.sentinel.core.models.CoreReleaseEntry
import com.xprox.sentinel.core.models.CoreRoutingRuleRow
import com.xprox.sentinel.core.models.CoreVersionCompareResult
import com.xprox.sentinel.core.models.DissectedPacketInfo
import com.xprox.sentinel.core.models.DownloadArtifactRequest
import com.xprox.sentinel.core.models.DownloadArtifactResult
import com.xprox.sentinel.core.models.DownloadProgressSnapshot
import com.xprox.sentinel.core.models.GeoInspectReport
import com.xprox.sentinel.core.models.ParsedConnectionLog
import com.xprox.sentinel.core.models.PingTarget
import com.xprox.sentinel.core.models.PortShieldCatalogItem
import com.xprox.sentinel.core.models.ProxyPingResult
import com.xprox.sentinel.core.models.PublicIPInfo
import com.xprox.sentinel.core.models.RoutingPreset
import com.xprox.sentinel.core.models.RoutingRuleValidationRequest
import com.xprox.sentinel.core.models.RoutingRuleValidationResult
import com.xprox.sentinel.core.models.SentinelJson
import java.util.Locale

typealias SentinelCoreLibAlias = SentinelCoreLib

/**
 * Unified facade for all Sentinel-Core native FFI capabilities.
 */
object SentinelCore {
    fun init(context: Context) = SentinelNativeRuntime.init(context)

    fun reload(context: Context? = null) = SentinelNativeRuntime.reload(context)

    fun isAvailable(): Boolean = SentinelNativeRuntime.isAvailable()

    fun getEngineVersion(): String =
        SentinelNativeRuntime.callNative { it.SentinelGetEngineVersion() } ?: "dev"

    /** Parses any supported proxy link into a normalized [ServerProfile] via Sentinel-Core Go parser. */
    fun parseUri(rawUri: String): ServerProfile? =
        SentinelCoreConfigAndSchema.parseUri(rawUri)

    /** Exports a [ServerProfile] back to a shareable URI link via Sentinel-Core Go generator. */
    fun generateUri(profile: ServerProfile): String =
        SentinelCoreConfigAndSchema.generateUri(profile)

    /** Compiles a complete client configuration for the specified target core (Xray / Sing-box / Hysteria 2). */
    fun buildConfig(spec: ConfigSpec): BuildResult =
        SentinelCoreConfigAndSchema.buildConfig(spec)

    /** Lists all available atomic routing presets built into the Sentinel-Core engine. */
    fun listPresets(): List<RoutingPreset> =
        SentinelCoreConfigAndSchema.listPresets()

    /** Retrieves detailed information about a specific routing preset from the Sentinel-Core engine. */
    fun getPreset(presetId: String): RoutingPreset? =
        SentinelCoreConfigAndSchema.getPreset(presetId)

    /** Retrieves the localized configuration schema (protocols, fields, dropdown options) from Sentinel-Core. */
    fun getConfigurationSchema(lang: String): ConfigurationSchema? =
        SentinelCoreConfigAndSchema.getConfigurationSchema(lang)

    fun detectBestEngine(protocol: String, explicitCore: String = ""): String =
        SentinelCoreConfigAndSchema.detectBestEngine(protocol, explicitCore)

    fun parseSubscription(rawContent: String): List<ServerProfile> =
        SentinelCoreConfigAndSchema.parseSubscription(rawContent)

    fun summarizeCoreConfig(
        core: String,
        configJson: String,
        clientsJson: String = ""
    ): CoreConfigSummary? =
        SentinelCoreConfigAndSchema.summarizeCoreConfig(core, configJson, clientsJson)

    fun inspectGeoFiles(geositePath: String, geoipPath: String): GeoInspectReport? =
        SentinelCoreConfigAndSchema.inspectGeoFiles(geositePath, geoipPath)

    fun getPortShieldCatalog(lang: String = "ru"): List<PortShieldCatalogItem> =
        SentinelCoreConfigAndSchema.getPortShieldCatalog(lang)

    fun optimizeRules(rules: List<CoreRoutingRuleRow>): List<CoreRoutingRuleRow> =
        SentinelCoreConfigAndSchema.optimizeRules(rules)

    fun pickFreePort(excludePorts: Set<Int> = emptySet()): Int =
        SentinelCoreConfigAndSchema.pickFreePort(excludePorts)

    fun getSecuritySchema(lang: String = "ru"): String? =
        SentinelNativeRuntime.callNative { it.SentinelGetSecuritySchema(lang) }

    fun getDefaultSecurityConfig(): String? =
        SentinelNativeRuntime.callNative { it.SentinelGetDefaultSecurityConfig() }

    /** Formats network traffic speed metrics (rx/tx bytes per second) in monospaced style. */
    fun formatTrafficSpeed(rxBytesPerSec: Long, txBytesPerSec: Long): String {
        fun formatBytes(bytesPerSec: Long): String = when {
            bytesPerSec < 1024 -> "$bytesPerSec B/s"
            bytesPerSec < 1024 * 1024 -> String.format(Locale.US, "%.1f KB/s", bytesPerSec / 1024.0)
            else -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        }
        return "↓ ${formatBytes(rxBytesPerSec)} | ↑ ${formatBytes(txBytesPerSec)}"
    }

    fun validateSecurityConfig(configJson: String): Boolean {
        val resp = SentinelNativeRuntime.callNative { it.SentinelValidateSecurityConfig(configJson) } ?: return false
        return resp.contains("\"valid\":true") || resp.contains("\"valid\": true")
    }

    fun validateRuleOrConfig(ruleOrConfigJson: String): Pair<Boolean, String> =
        SentinelCoreSecurityAndLogs.validateRuleOrConfig(ruleOrConfigJson)

    fun parseConnectionLog(line: String): ParsedConnectionLog? =
        SentinelCoreSecurityAndLogs.parseConnectionLog(line)

    fun auditConnection(context: Context? = null, request: AndroidAuditRequest): AndroidAuditVerdict =
        SentinelCoreSecurityAndLogs.auditConnection(context, request)

    fun configureSecurityPolicy(context: Context? = null, policyJson: String): Boolean =
        SentinelCoreSecurityAndLogs.configureSecurityPolicy(context, policyJson)

    fun getSecurityPolicy(context: Context? = null): String? =
        SentinelCoreSecurityAndLogs.getSecurityPolicy(context)

    fun writePcapPacket(
        context: Context? = null,
        filePath: String,
        rawBytes: ByteArray,
        timestampMs: Long = System.currentTimeMillis()
    ): Boolean = SentinelCoreSecurityAndLogs.writePcapPacket(context, filePath, rawBytes, timestampMs)

    fun synthesizeAndWritePcap(
        context: Context? = null,
        filePath: String,
        proto: String,
        srcIP: String,
        srcPort: Int,
        dstIP: String,
        dstPort: Int,
        tcpFlags: Int,
        seq: Long,
        ack: Long,
        window: Int,
        payload: ByteArray? = null,
        timestampMs: Long = System.currentTimeMillis()
    ): Boolean = SentinelCoreSecurityAndLogs.synthesizeAndWritePcap(
        context, filePath, proto, srcIP, srcPort, dstIP, dstPort, tcpFlags, seq, ack, window, payload, timestampMs
    )

    fun dissectPacket(context: Context? = null, rawBytes: ByteArray): DissectedPacketInfo? =
        SentinelCoreSecurityAndLogs.dissectPacket(context, rawBytes)

    fun blockApp(context: Context? = null, packageName: String) {
        SentinelNativeRuntime.ensureInitialized(context)
        SentinelNativeRuntime.callNative { it.SentinelAndroidBlockApp(packageName) }
    }

    fun unblockApp(context: Context? = null, packageName: String) {
        SentinelNativeRuntime.ensureInitialized(context)
        SentinelNativeRuntime.callNative { it.SentinelAndroidUnblockApp(packageName) }
    }

    fun isAppBlocked(context: Context? = null, packageName: String): Boolean =
        SentinelCoreSecurityAndLogs.isAppBlocked(context, packageName)

    fun getBlockedApps(context: Context? = null): BlockedAppsResult =
        SentinelCoreSecurityAndLogs.getBlockedApps(context)

    fun clearThreats(context: Context? = null) {
        SentinelNativeRuntime.ensureInitialized(context)
        SentinelNativeRuntime.callNative { it.SentinelAndroidClearThreats() }
    }

    fun pingHost(host: String, port: Int, timeoutMs: Int = 2000): CorePingResult {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelPing(host, port, timeoutMs)
        } ?: return CorePingResult(success = false, error = "SentinelCore native runtime unavailable")
        return try {
            SentinelJson.decodeFromString(CorePingResult.serializer(), respJson)
        } catch (e: Exception) {
            CorePingResult(success = false, error = e.message)
        }
    }

    fun fetchCertPinSha256(
        address: String,
        port: Int = 443,
        sni: String = "",
        timeoutMs: Int = 4000
    ): CertPinResult {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelFetchCertPinSHA256(address.trim(), port, sni.trim(), timeoutMs)
        } ?: return CertPinResult(success = false, error = "SentinelCore native runtime unavailable")
        return try {
            SentinelJson.decodeFromString(CertPinResult.serializer(), respJson)
        } catch (e: Exception) {
            CertPinResult(success = false, error = e.message)
        }
    }

    fun certPinFromPem(certPem: String): CertPinResult {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelCertPinFromPEM(certPem)
        } ?: return CertPinResult(success = false, error = "SentinelCore native runtime unavailable")
        return try {
            SentinelJson.decodeFromString(CertPinResult.serializer(), respJson)
        } catch (e: Exception) {
            CertPinResult(success = false, error = e.message)
        }
    }

    fun batchPing(targets: List<PingTarget>, timeoutMs: Int = 2500): List<BatchPingResult> =
        SentinelCoreSecurityAndLogs.batchPing(targets, timeoutMs)

    fun proxyPing(
        socksPort: Int,
        authUsername: String = "",
        authPassword: String = "",
        targetUrl: String = "http://cp.cloudflare.com/generate_204",
        timeoutMs: Int = 3000
    ): ProxyPingResult = SentinelCoreSecurityAndLogs.proxyPing(socksPort, authUsername, authPassword, targetUrl, timeoutMs)

    fun getPublicIP(
        socksPort: Int = 0,
        authUsername: String = "",
        authPassword: String = "",
        timeoutMs: Int = 3500
    ): PublicIPInfo? = SentinelCoreSecurityAndLogs.getPublicIP(socksPort, authUsername, authPassword, timeoutMs)

    fun pushLog(entry: AndroidLogEntry): Boolean = SentinelCoreSecurityAndLogs.pushLog(entry)

    fun getLogs(limit: Int = 100, offset: Int = 0, portFilter: Int = 0, query: String = ""): List<AndroidLogEntry> =
        SentinelCoreSecurityAndLogs.getLogs(limit, offset, portFilter, query)

    fun getLogStats(): AndroidLogStats = SentinelCoreSecurityAndLogs.getLogStats()

    fun clearLogs(): Boolean = SentinelCoreSecurityAndLogs.clearLogs()

    fun checkReleaseUpdate(
        target: String,
        channel: String = "stable",
        currentVersion: String = "",
        loadedVersion: String = "",
        isInstalled: Boolean = true,
        force: Boolean = false,
        proxyUrl: String = ""
    ): CoreReleaseCheckResult = SentinelCoreArtifacts.checkReleaseUpdate(
        target = target,
        channel = channel,
        currentVersion = currentVersion,
        loadedVersion = loadedVersion,
        isInstalled = isInstalled,
        force = force,
        proxyUrl = proxyUrl
    )

    fun downloadCoreArtifact(request: DownloadArtifactRequest): DownloadArtifactResult =
        SentinelCoreArtifacts.downloadCoreArtifact(request)

    fun getDownloadProgress(taskKey: String): DownloadProgressSnapshot =
        SentinelCoreArtifacts.getDownloadProgress(taskKey)

    fun invalidateReleaseCache(): Boolean = SentinelCoreArtifacts.invalidateReleaseCache()

    fun downloadGeoFiles(
        binDir: String,
        geoipUrl: String = "",
        geositeUrl: String = "",
        proxyUrl: String = ""
    ): CoreGeoDownloadResult = SentinelCoreArtifacts.downloadGeoFiles(
        binDir = binDir,
        geoipUrl = geoipUrl,
        geositeUrl = geositeUrl,
        proxyUrl = proxyUrl
    )

    fun getGeoFilesStatus(
        binDir: String,
        geoipUrl: String = "",
        geositeUrl: String = ""
    ): CoreGeoFilesStatus? = SentinelCoreArtifacts.getGeoFilesStatus(
        binDir = binDir,
        geoipUrl = geoipUrl,
        geositeUrl = geositeUrl
    )

    fun compareVersions(versionA: String, versionB: String): CoreVersionCompareResult =
        SentinelCoreArtifacts.compareVersions(versionA, versionB)

    fun isPrereleaseTag(tag: String, explicitFlag: Boolean = false): Boolean =
        SentinelCoreArtifacts.isPrereleaseTag(tag, explicitFlag)

    fun validateRoutingRule(request: RoutingRuleValidationRequest): RoutingRuleValidationResult =
        SentinelCoreArtifacts.validateRoutingRule(request)

    fun formatByteSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIdx = 0
        while (value >= 1024.0 && unitIdx < units.lastIndex) {
            value /= 1024.0
            unitIdx++
        }
        return if (unitIdx == 0) {
            String.format(Locale.US, "%d B", bytes)
        } else {
            String.format(Locale.US, "%.1f %s", value, units[unitIdx])
        }
    }
}
