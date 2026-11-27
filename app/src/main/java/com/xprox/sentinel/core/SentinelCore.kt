package com.xprox.sentinel.core

import android.content.Context
import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.core.models.AndroidAuditRequest
import com.xprox.sentinel.core.models.AndroidAuditVerdict
import com.xprox.sentinel.core.models.AndroidLogEntry
import com.xprox.sentinel.core.models.AndroidLogStats
import com.xprox.sentinel.core.models.BatchPingResult
import com.xprox.sentinel.core.models.BlockedAppsResult
import com.xprox.sentinel.core.models.BuildResult
import com.xprox.sentinel.core.models.ConfigSpec
import com.xprox.sentinel.core.models.ConfigurationSchema
import com.xprox.sentinel.core.models.CoreServerProfile
import com.xprox.sentinel.core.models.DissectedPacketInfo
import com.xprox.sentinel.core.models.ParsedConnectionLog
import com.xprox.sentinel.core.models.PingTarget
import com.xprox.sentinel.core.models.ProxyPingResult
import com.xprox.sentinel.core.models.PublicIPInfo
import com.xprox.sentinel.core.models.RoutingPreset
import com.xprox.sentinel.core.models.SentinelJson
import java.util.Locale

typealias SentinelCoreLibAlias = SentinelCoreLib

object SentinelCore {
    private const val TAG = "SentinelCore"

    fun init(context: Context) = SentinelNativeRuntime.init(context)

    fun reload(context: Context? = null) = SentinelNativeRuntime.reload(context)

    fun isAvailable(): Boolean = SentinelNativeRuntime.isAvailable()

    /** Parses any supported proxy link into a normalized [XrayConfigManager.ServerProfile] via Sentinel-Core Go parser. */
    fun parseUri(rawUri: String): XrayConfigManager.ServerProfile? {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) return null

        val jsonStr = SentinelNativeRuntime.callNative { it.SentinelParseURI(trimmed) }
        if (jsonStr.isNullOrEmpty()) return null

        return try {
            if (jsonStr.contains("\"error\"") && !jsonStr.contains("\"protocol\"")) {
                Log.d(TAG, "Sentinel-Core URI parse skip: $jsonStr")
                return null
            }
            val coreProfile = SentinelJson.decodeFromString<CoreServerProfile>(jsonStr)
            if (coreProfile.address.isEmpty()) {
                Log.e(TAG, "Sentinel-Core returned empty server address: $jsonStr")
                return null
            }
            coreProfile.toAppProfile()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deserialize parsed URI JSON from Sentinel-Core: $jsonStr", e)
            null
        }
    }

    /** Exports a [XrayConfigManager.ServerProfile] back to a shareable URI link via Sentinel-Core Go generator. */
    fun generateUri(profile: XrayConfigManager.ServerProfile): String {
        val profileJson = SentinelJson.encodeToString(CoreServerProfile.serializer(), profile.toCoreProfile())
        val respJson = SentinelNativeRuntime.callNative { it.SentinelGenerateURI(profileJson) } ?: return ""

        return try {
            val map = SentinelJson.decodeFromString<Map<String, String>>(respJson)
            map["uri"] ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deserialize generated URI JSON: $respJson", e)
            ""
        }
    }

    /** Compiles a complete client configuration for the specified target core (Xray / Sing-box / Hysteria 2). */
    fun buildConfig(spec: ConfigSpec): BuildResult {
        val specJson = SentinelJson.encodeToString(ConfigSpec.serializer(), spec)
        val respJson = SentinelNativeRuntime.callNative { it.SentinelBuildConfig(specJson) }
            ?: return BuildResult(error = "Sentinel-Core native library unavailable")

        return try {
            SentinelJson.decodeFromString(BuildResult.serializer(), respJson)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode BuildResult from Sentinel-Core: $respJson", e)
            BuildResult(error = e.message ?: "Failed to parse build result")
        }
    }

    /** Lists all available atomic routing presets built into the Sentinel-Core engine. */
    fun listPresets(): List<RoutingPreset> {
        val respJson = SentinelNativeRuntime.callNative { it.SentinelListPresets() }
        if (!respJson.isNullOrEmpty()) {
            try {
                val list = SentinelJson.decodeFromString<List<RoutingPreset>>(respJson)
                if (list.isNotEmpty()) {
                    return list.map { p -> if (p.id == "ip_checkers") p.copy(ips = null) else p }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode presets from Sentinel-Core: $respJson", e)
            }
        }
        return emptyList()
    }

    /** Retrieves detailed information about a specific routing preset from the Sentinel-Core engine. */
    fun getPreset(presetId: String): RoutingPreset? {
        val respJson = SentinelNativeRuntime.callNative { it.SentinelGetPreset(presetId) }
        if (!respJson.isNullOrEmpty()) {
            try {
                val preset = SentinelJson.decodeFromString<RoutingPreset>(respJson)
                return if (preset.id == "ip_checkers") preset.copy(ips = null) else preset
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode preset $presetId from Sentinel-Core: $respJson", e)
            }
        }
        return null
    }

    /** Retrieves the localized configuration schema (protocols, fields, dropdown options) from Sentinel-Core. */
    fun getConfigurationSchema(lang: String): ConfigurationSchema? {
        val normLang = if (lang.equals("en", ignoreCase = true)) "en" else "ru"
        SentinelNativeRuntime.schemaCache[normLang]?.let { return it }

        val respJson = SentinelNativeRuntime.callNative { it.SentinelGetConfigurationSchema(normLang) }
        if (!respJson.isNullOrEmpty()) {
            try {
                val decoded = SentinelJson.decodeFromString<ConfigurationSchema>(respJson)
                SentinelNativeRuntime.schemaCache[normLang] = decoded
                return decoded
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode ConfigurationSchema for $normLang", e)
            }
        }
        return null
    }

    fun getEngineVersion(): String =
        SentinelNativeRuntime.callNative { it.SentinelGetEngineVersion() } ?: "dev"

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
}
