package com.xprox.sentinel.core

import android.content.Context
import android.util.Log
import com.xprox.sentinel.core.models.AndroidAuditRequest
import com.xprox.sentinel.core.models.AndroidAuditVerdict
import com.xprox.sentinel.core.models.AndroidLogEntry
import com.xprox.sentinel.core.models.AndroidLogStats
import com.xprox.sentinel.core.models.BatchPingResult
import com.xprox.sentinel.core.models.BlockedAppsResult
import com.xprox.sentinel.core.models.DissectedPacketInfo
import com.xprox.sentinel.core.models.ParsedConnectionLog
import com.xprox.sentinel.core.models.PingTarget
import com.xprox.sentinel.core.models.ProxyPingResult
import com.xprox.sentinel.core.models.PublicIPInfo
import com.xprox.sentinel.core.models.SentinelJson
import kotlinx.serialization.builtins.ListSerializer

internal object SentinelCoreSecurityAndLogs {
    private const val TAG = "SentinelCore"

    private val tunConnectionRegex = Regex(
        """(?i)(?:from\s+)?(tcp|udp):(\[[a-fA-F0-9:]+\]|[^\s:]+):(\d+)\s+accepted\s+(?:tcp|udp):(\[[a-fA-F0-9:]+\]|[^\s:]+):(\d+)"""
    )
    private val legacyAcceptedRegex = Regex(
        """(?i)connection\s+accepted\s+from\s+([\w.-]+):(\d+)\s+(tcp|udp):([\w.-]+):(\d+)"""
    )

    private fun isSuccessJson(resp: String?): Boolean =
        resp != null && (resp.contains("\"success\": true") || resp.contains("\"success\":true"))

    private fun isHotspotIp(ip: String): Boolean {
        val clean = ip.trim('[', ']').lowercase()
        return !clean.startsWith("127.") &&
            !clean.startsWith("10.0.0.") &&
            !clean.startsWith("fd00:") &&
            clean != "::1" &&
            clean != "localhost"
    }

    fun validateRuleOrConfig(ruleOrConfigJson: String): Pair<Boolean, String> {
        val trimmed = ruleOrConfigJson.trim()
        if (trimmed.isEmpty()) return Pair(false, "Rule cannot be empty")

        if (trimmed.startsWith("{")) {
            val resp = SentinelNativeRuntime.callNative { it.SentinelValidateSecurityConfig(trimmed) }
                ?: return Pair(false, "Sentinel-Core native library unavailable")
            val isValid = resp.contains("\"valid\":true") || resp.contains("\"valid\": true")
            return Pair(isValid, if (isValid) "Valid configuration" else "Invalid security configuration syntax")
        }

        val isDomainOrIp = trimmed.matches(
            Regex("""^([a-zA-Z0-9_.-]+|([0-9]{1,3}\.){3}[0-9]{1,3}(/[0-9]{1,2})?|([0-9a-fA-F:]+)(/[0-9]{1,3})?|geoip:[a-zA-Z0-9_-]+|geosite:[a-zA-Z0-9_-]+)$""")
        )
        if (!isDomainOrIp) {
            return Pair(false, "Invalid domain, IP or geosite format")
        }

        val testConfig = """
            {
                "rules": [
                    { "action": "direct", "domains": ["$trimmed"] }
                ]
            }
        """.trimIndent()
        val isValid = SentinelCore.validateSecurityConfig(testConfig)
        return Pair(isValid, if (isValid) "Rule syntax valid" else "Invalid rule syntax")
    }

    fun parseConnectionLog(line: String): ParsedConnectionLog? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || !trimmed.contains("accepted", ignoreCase = true)) return null
        val respJson = SentinelNativeRuntime.callNative { it.SentinelAndroidParseConnectionLog(trimmed) }
        if (!respJson.isNullOrEmpty()) {
            try {
                return SentinelJson.decodeFromString(ParsedConnectionLog.serializer(), respJson)
            } catch (_: Exception) {
                // fall through to JVM regex
            }
        }

        tunConnectionRegex.find(trimmed)?.let { match ->
            val srcIp = match.groupValues[2].trim('[', ']')
            val isHotspot = isHotspotIp(srcIp)
            return ParsedConnectionLog(
                protocol = match.groupValues[1].uppercase(),
                srcIp = srcIp,
                srcPort = match.groupValues[3].toIntOrNull() ?: 0,
                destIp = match.groupValues[4].trim('[', ']'),
                destPort = match.groupValues[5].toIntOrNull() ?: 0,
                isHotspot = isHotspot,
                sourceType = if (isHotspot) "hotspot" else "local_tun"
            )
        }

        legacyAcceptedRegex.find(trimmed)?.let { legacyMatch ->
            val srcIp = legacyMatch.groupValues[1].trim('[', ']')
            val isHotspot = isHotspotIp(srcIp)
            return ParsedConnectionLog(
                protocol = legacyMatch.groupValues[3].uppercase(),
                srcIp = srcIp,
                srcPort = legacyMatch.groupValues[2].toIntOrNull() ?: 0,
                destIp = legacyMatch.groupValues[4].trim('[', ']'),
                destPort = legacyMatch.groupValues[5].toIntOrNull() ?: 0,
                isHotspot = isHotspot,
                sourceType = if (isHotspot) "hotspot" else "local_tun"
            )
        }

        return null
    }

    fun auditConnection(context: Context? = null, request: AndroidAuditRequest): AndroidAuditVerdict {
        SentinelNativeRuntime.ensureInitialized(context)
        return try {
            val reqJson = SentinelJson.encodeToString(AndroidAuditRequest.serializer(), request)
            val respJson = SentinelNativeRuntime.callNative { it.SentinelAuditConnection(reqJson) }
            if (!respJson.isNullOrEmpty()) {
                SentinelJson.decodeFromString(AndroidAuditVerdict.serializer(), respJson)
            } else {
                AndroidAuditVerdict(action = "ALLOW")
            }
        } catch (_: Exception) {
            AndroidAuditVerdict(action = "ALLOW")
        }
    }

    fun configureSecurityPolicy(context: Context? = null, policyJson: String): Boolean {
        SentinelNativeRuntime.ensureInitialized(context)
        return try {
            isSuccessJson(SentinelNativeRuntime.callNative { it.SentinelConfigureSecurityPolicy(policyJson) })
        } catch (_: Exception) {
            false
        }
    }

    fun getSecurityPolicy(context: Context? = null): String? {
        SentinelNativeRuntime.ensureInitialized(context)
        return try {
            SentinelNativeRuntime.callNative { it.SentinelGetSecurityPolicy() }
        } catch (_: Exception) {
            null
        }
    }

    fun writePcapPacket(context: Context? = null, filePath: String, rawBytes: ByteArray, timestampMs: Long): Boolean {
        SentinelNativeRuntime.ensureInitialized(context)
        return try {
            val hexStr = rawBytes.joinToString("") { "%02x".format(it) }
            isSuccessJson(SentinelNativeRuntime.callNative { it.SentinelAndroidWritePcap(filePath, hexStr, timestampMs) })
        } catch (_: Exception) {
            false
        }
    }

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
    ): Boolean {
        SentinelNativeRuntime.ensureInitialized(context)
        return try {
            val payloadHex = payload?.joinToString("") { "%02x".format(it) } ?: ""
            isSuccessJson(
                SentinelNativeRuntime.callNative {
                    it.SentinelAndroidSynthesizeAndWritePcap(
                        filePath, proto, srcIP, srcPort, dstIP, dstPort,
                        tcpFlags, seq, ack, window, payloadHex, timestampMs
                    )
                }
            )
        } catch (_: Exception) {
            false
        }
    }

    fun dissectPacket(context: Context? = null, rawBytes: ByteArray): DissectedPacketInfo? {
        SentinelNativeRuntime.ensureInitialized(context)
        return try {
            val hexStr = rawBytes.joinToString("") { "%02x".format(it) }
            val respJson = SentinelNativeRuntime.callNative { it.SentinelAndroidDissectPacket(hexStr) }
            if (respJson != null && !respJson.contains("\"error\":")) {
                SentinelJson.decodeFromString(DissectedPacketInfo.serializer(), respJson)
            } else null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dissect packet via SentinelCore", e)
            null
        }
    }

    fun isAppBlocked(context: Context? = null, packageName: String): Boolean {
        SentinelNativeRuntime.ensureInitialized(context)
        val resp = SentinelNativeRuntime.callNative { it.SentinelAndroidIsAppBlocked(packageName) } ?: return false
        return resp.contains("\"blocked\":true") || resp.contains("\"blocked\": true")
    }

    fun getBlockedApps(context: Context? = null): BlockedAppsResult {
        SentinelNativeRuntime.ensureInitialized(context)
        val resp = SentinelNativeRuntime.callNative { it.SentinelAndroidGetBlockedApps() } ?: return BlockedAppsResult()
        return try {
            SentinelJson.decodeFromString(BlockedAppsResult.serializer(), resp)
        } catch (_: Exception) {
            BlockedAppsResult()
        }
    }

    fun batchPing(targets: List<PingTarget>, timeoutMs: Int = 2500): List<BatchPingResult> {
        if (targets.isEmpty()) return emptyList()
        val jsonStr = try {
            SentinelJson.encodeToString(ListSerializer(PingTarget.serializer()), targets)
        } catch (_: Exception) {
            "[]"
        }
        val respJson = SentinelNativeRuntime.callNative { it.SentinelBatchPing(jsonStr, timeoutMs) }
        if (!respJson.isNullOrEmpty()) {
            try {
                return SentinelJson.decodeFromString(respJson)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode batch ping results: $respJson", e)
            }
        }
        return targets.map {
            BatchPingResult(id = it.id, address = it.address, port = it.port, success = false, error = "Native engine unavailable")
        }
    }

    fun proxyPing(
        socksPort: Int,
        authUsername: String = "",
        authPassword: String = "",
        targetUrl: String = "http://cp.cloudflare.com/generate_204",
        timeoutMs: Int = 3000
    ): ProxyPingResult {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelProxyPing(socksPort, authUsername, authPassword, targetUrl, timeoutMs)
        }
        if (!respJson.isNullOrEmpty()) {
            try {
                return SentinelJson.decodeFromString(respJson)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode proxy ping result: $respJson", e)
            }
        }
        return ProxyPingResult(success = false, error = "Native engine unavailable")
    }

    fun getPublicIP(
        socksPort: Int = 0,
        authUsername: String = "",
        authPassword: String = "",
        timeoutMs: Int = 3500
    ): PublicIPInfo? {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelGetPublicIP(socksPort, authUsername, authPassword, timeoutMs)
        }
        if (!respJson.isNullOrEmpty()) {
            if (respJson.contains("\"error\":") && !respJson.contains("\"ip\":")) {
                Log.w(TAG, "Public IP lookup error from Sentinel-Core: $respJson")
                return null
            }
            try {
                val res = SentinelJson.decodeFromString<PublicIPInfo>(respJson)
                if (res.ip.isNotEmpty()) return res
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode public IP info: $respJson", e)
            }
        }
        return null
    }

    fun pushLog(entry: AndroidLogEntry): Boolean {
        val jsonStr = try {
            SentinelJson.encodeToString(AndroidLogEntry.serializer(), entry)
        } catch (_: Exception) {
            return false
        }
        return isSuccessJson(SentinelNativeRuntime.callNative { it.SentinelAndroidPushLog(jsonStr) })
    }

    fun getLogs(limit: Int = 100, offset: Int = 0, portFilter: Int = 0, query: String = ""): List<AndroidLogEntry> {
        val resp = SentinelNativeRuntime.callNative { it.SentinelAndroidGetLogs(limit, offset, portFilter, query) }
        if (!resp.isNullOrEmpty()) {
            try {
                return SentinelJson.decodeFromString(resp)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode logs from native ring buffer: $resp", e)
            }
        }
        return emptyList()
    }

    fun getLogStats(): AndroidLogStats {
        val resp = SentinelNativeRuntime.callNative { it.SentinelAndroidGetLogStats() }
        if (!resp.isNullOrEmpty()) {
            try {
                return SentinelJson.decodeFromString(resp)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode log stats: $resp", e)
            }
        }
        return AndroidLogStats()
    }

    fun clearLogs(): Boolean = isSuccessJson(SentinelNativeRuntime.callNative { it.SentinelAndroidClearLogs() })
}
