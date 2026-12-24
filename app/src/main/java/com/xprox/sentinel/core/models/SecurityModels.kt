package com.xprox.sentinel.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AndroidAuditRequest(
    @SerialName("package_name") val packageName: String,
    @SerialName("app_name") val appName: String,
    @SerialName("destination_ip") val destinationIp: String,
    @SerialName("port") val port: Int,
    @SerialName("protocol") val protocol: String = "TCP",
    @SerialName("ip_length") val ipLength: Int = 0,
    @SerialName("ttl") val ttl: Int = 0,
    @SerialName("ip_flags") val ipFlags: String = "N/A",
    @SerialName("tcp_flags") val tcpFlags: String = "N/A",
    @SerialName("tcp_seq") val tcpSeq: Long = 0L,
    @SerialName("tcp_ack") val tcpAck: Long = 0L,
    @SerialName("tcp_window") val tcpWindow: Int = 0,
    @SerialName("audit_ports") val auditPorts: List<Int>? = null,
    @SerialName("max_threshold") val maxThreshold: Int = 2,
    @SerialName("is_explicit_block") val isExplicitBlock: Boolean = false
)

@Serializable
data class AndroidAuditVerdict(
    @SerialName("is_blocked") val isBlocked: Boolean = false,
    @SerialName("should_block") val shouldBlock: Boolean = false,
    @SerialName("is_system_flagged") val isSystemFlagged: Boolean = false,
    @SerialName("threat_detected") val threatDetected: Boolean = false,
    @SerialName("threat_type") val threatType: String = "NONE",
    @SerialName("description") val description: String = "",
    @SerialName("action") val action: String = "ALLOW",
    @SerialName("risk_score") val riskScore: Int = 0,
    @SerialName("attempts_count") val attemptsCount: Int = 0,
    @SerialName("timestamp") val timestamp: Long = 0L
)

@Serializable
data class DissectedPacketInfo(
    @SerialName("timestamp") val timestamp: Long = 0L,
    @SerialName("ip_version") val ipVersion: Int = 4,
    @SerialName("header_length") val headerLength: Int = 20,
    @SerialName("total_length") val totalLength: Int = 0,
    @SerialName("ttl") val ttl: Int = 64,
    @SerialName("protocol") val protocol: String = "TCP",
    @SerialName("ip_flags") val ipFlags: String = "None",
    @SerialName("source_ip") val sourceIp: String = "",
    @SerialName("destination_ip") val destinationIp: String = "",
    @SerialName("source_port") val sourcePort: Int = 0,
    @SerialName("destination_port") val destinationPort: Int = 0,
    @SerialName("tcp_flags") val tcpFlags: String = "",
    @SerialName("tcp_seq") val tcpSeq: Long = 0L,
    @SerialName("tcp_ack") val tcpAck: Long = 0L,
    @SerialName("tcp_window") val tcpWindow: Int = 0,
    @SerialName("payload_length") val payloadLength: Int = 0,
    @SerialName("payload_hex") val payloadHex: String = "",
    @SerialName("payload_ascii") val payloadAscii: String = "",
    @SerialName("detected_protocol") val detectedProtocol: String = "",
    @SerialName("app_info") val appInfo: String = "",
    @SerialName("extra_metadata") val extraMetadata: Map<String, String> = emptyMap()
)

@Serializable
data class ParsedConnectionLog(
    @SerialName("protocol") val protocol: String = "TCP",
    @SerialName("src_ip") val srcIp: String = "",
    @SerialName("src_port") val srcPort: Int = 0,
    @SerialName("dest_ip") val destIp: String = "",
    @SerialName("dest_port") val destPort: Int = 0,
    @SerialName("is_hotspot") val isHotspot: Boolean = false,
    @SerialName("source_type") val sourceType: String = "local_tun"
)

@Serializable
data class AndroidLogEntry(
    @SerialName("id") val id: String = "",
    @SerialName("timestamp") val timestamp: Long = 0L,
    @SerialName("packageName") val packageName: String,
    @SerialName("appName") val appName: String,
    @SerialName("sourceIp") val sourceIp: String? = null,
    @SerialName("sourcePort") val sourcePort: Int? = null,
    @SerialName("destinationIp") val destinationIp: String,
    @SerialName("destinationPort") val destinationPort: Int,
    @SerialName("protocol") val protocol: String = "TCP",
    @SerialName("serviceName") val serviceName: String? = null,
    @SerialName("action") val action: String = "direct",
    @SerialName("threatType") val threatType: String = "NONE",
    @SerialName("riskScore") val riskScore: Int = 0
)

@Serializable
data class AppStat(
    @SerialName("packageName") val packageName: String,
    @SerialName("appName") val appName: String,
    @SerialName("count") val count: Long
)

@Serializable
data class PortStat(
    @SerialName("port") val port: Int,
    @SerialName("serviceName") val serviceName: String,
    @SerialName("count") val count: Long
)

@Serializable
data class AndroidLogStats(
    @SerialName("totalConnections") val totalConnections: Long = 0L,
    @SerialName("activeAppsCount") val activeAppsCount: Int = 0,
    @SerialName("threatCount") val threatCount: Long = 0L,
    @SerialName("protocolBreakdown") val protocolBreakdown: Map<String, Long> = emptyMap(),
    @SerialName("topApps") val topApps: List<AppStat> = emptyList(),
    @SerialName("topPorts") val topPorts: List<PortStat> = emptyList()
)

@Serializable
data class BlockedAppsResult(
    @SerialName("blocked_apps") val blockedApps: List<String> = emptyList(),
    @SerialName("blocked_destinations") val blockedDestinations: List<String> = emptyList(),
    @SerialName("blocked_ports") val blockedPorts: List<Int> = emptyList()
)

@Serializable
data class PortShieldCatalogItem(
    @SerialName("port") val port: Int = 0,
    @SerialName("protocol") val protocol: String = "TCP",
    @SerialName("name") val name: String = "",
    @SerialName("threat_risk") val threatRisk: String = "",
    @SerialName("severity") val severity: String = "medium",
    @SerialName("default_on") val defaultOn: Boolean = false,
    @SerialName("category") val category: String = ""
)
