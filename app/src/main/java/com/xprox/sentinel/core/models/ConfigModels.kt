package com.xprox.sentinel.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

val SentinelJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
    coerceInputValues = true
    prettyPrint = false
}

@Serializable
data class ConfigSpec(
    @SerialName("targetCore") val targetCore: String = "xray",
    @SerialName("coreVersion") val coreVersion: String? = null,
    @SerialName("workDir") val workDir: String? = null,
    @SerialName("strictMode") val strictMode: Boolean = false,
    @SerialName("serverNode") val serverNode: CoreServerProfile? = null,
    @SerialName("chainNodes") val chainNodes: List<CoreServerProfile>? = null,
    @SerialName("clientInbound") val clientInbound: ClientInboundSpec? = null,
    @SerialName("serverInbounds") val serverInbounds: List<ServerInboundSpec>? = null,
    @SerialName("routing") val routing: RoutingSpec? = null,
    @SerialName("dns") val dns: DNSSpec? = null,
    @SerialName("logLevel") val logLevel: String? = "info",
    @SerialName("logPath") val logPath: String? = null,
    @SerialName("accessLog") val accessLog: String? = null,
    @SerialName("errorLog") val errorLog: String? = null,
    @SerialName("clashApiAddress") val clashApiAddress: String? = null,
    @SerialName("rawJsonConfig") val rawJsonConfig: String? = null
)

@Serializable
data class CoreServerProfile(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("protocol") val protocol: String = "vless",
    @SerialName("address") val address: String = "",
    @SerialName("port") val port: Int = 443,
    @SerialName("transport") val transport: String = "tcp",
    @SerialName("security") val security: String = "none",
    @SerialName("uuid") val uuid: String = "",
    @SerialName("password") val password: String = "",
    @SerialName("username") val username: String = "",
    @SerialName("sni") val sni: String = "",
    @SerialName("alpn") val alpn: List<String> = emptyList(),
    @SerialName("fingerprint") val fingerprint: String = "chrome",
    @SerialName("insecure") val insecure: Boolean = false,
    @SerialName("publicKey") val publicKey: String = "",
    @SerialName("shortId") val shortId: String = "",
    @SerialName("spiderX") val spiderX: String = "",
    @SerialName("postQuantum") val postQuantum: Boolean = false,
    @SerialName("flow") val flow: String = "",
    @SerialName("encryption") val encryption: String = "none",
    @SerialName("mux") val mux: Boolean = false,
    @SerialName("path") val path: String = "",
    @SerialName("host") val host: String = "",
    @SerialName("serviceName") val serviceName: String = "",
    @SerialName("headers") val headers: Map<String, String> = emptyMap(),
    @SerialName("cipher") val cipher: String = "",
    @SerialName("headerType") val headerType: String = "",
    @SerialName("xhttpMode") val xhttpMode: String = "",
    @SerialName("multiMode") val multiMode: Boolean = false,
    @SerialName("shadowTlsVersion") val shadowTlsVersion: Int = 0,
    @SerialName("shadowTlsPassword") val shadowTlsPassword: String = "",
    @SerialName("shadowTlsSni") val shadowTlsSni: String = "",
    @SerialName("bandwidthUp") val bandwidthUp: String = "",
    @SerialName("bandwidthDown") val bandwidthDown: String = "",
    @SerialName("obfsType") val obfsType: String = "",
    @SerialName("obfsPassword") val obfsPassword: String = "",
    @SerialName("portHopping") val portHopping: String = "",
    @SerialName("pinnedPeerCertSha256") val pinnedPeerCertSha256: String = "",
    @SerialName("congestionControl") val congestionControl: String = "",
    @SerialName("udpRelayMode") val udpRelayMode: String = "",
    @SerialName("zeroRttHandshake") val zeroRttHandshake: Boolean = false,
    @SerialName("privateKey") val privateKey: String = "",
    @SerialName("peerPublicKey") val peerPublicKey: String = "",
    @SerialName("preSharedKey") val preSharedKey: String = "",
    @SerialName("localAddress") val localAddress: List<String> = emptyList(),
    @SerialName("mtu") val mtu: Int = 0,
    @SerialName("rawJsonConfig") val rawJsonConfig: String? = null
)

@Serializable
data class ClientInboundSpec(
    @SerialName("mode") val mode: String = "mobile_vpn", // mobile_vpn, desktop_tun, system_proxy
    @SerialName("socksPort") val socksPort: Int = 0,
    @SerialName("httpPort") val httpPort: Int = 0,
    @SerialName("listenAddress") val listenAddress: String? = null,
    @SerialName("authEnabled") val authEnabled: Boolean = false,
    @SerialName("authUsername") val authUsername: String? = null,
    @SerialName("authPassword") val authPassword: String? = null,
    @SerialName("sniffingDisabled") val sniffingDisabled: Boolean = false,
    @SerialName("sniffDestOverride") val sniffDestOverride: List<String>? = null,
    @SerialName("sniffRouteOnly") val sniffRouteOnly: Boolean? = null,
    @SerialName("tunInterfaceName") val tunInterfaceName: String? = null,
    @SerialName("tunStack") val tunStack: String? = null,
    @SerialName("mtu") val mtu: Int = 0,
    @SerialName("strictRoute") val strictRoute: Boolean = true,
    @SerialName("autoRoute") val autoRoute: Boolean = true,
    @SerialName("endpointIp") val endpointIp: String? = null,
    @SerialName("includePackages") val includePackages: List<String>? = null,
    @SerialName("excludePackages") val excludePackages: List<String>? = null,
    @SerialName("lanSharingEnabled") val lanSharingEnabled: Boolean = false,
    @SerialName("lanListenAddress") val lanListenAddress: String? = null,
    @SerialName("lanHttpPort") val lanHttpPort: Int = 0,
    @SerialName("lanSocksPort") val lanSocksPort: Int = 0,
    @SerialName("lanAuthEnabled") val lanAuthEnabled: Boolean = false,
    @SerialName("lanUsername") val lanUsername: String? = null,
    @SerialName("lanPassword") val lanPassword: String? = null
)

@Serializable
data class ServerInboundSpec(
    @SerialName("tag") val tag: String = "",
    @SerialName("protocol") val protocol: String = "socks",
    @SerialName("listenAddress") val listenAddress: String = "0.0.0.0",
    @SerialName("port") val port: Int = 10808
)

@Serializable
data class RoutingSpec(
    @SerialName("defaultAction") val defaultAction: String = "proxy", // proxy, direct, block
    @SerialName("domainStrategy") val domainStrategy: String? = null,
    @SerialName("rules") val rules: List<RoutingRule> = emptyList(),
    @SerialName("autoDetectInterface") val autoDetectInterface: Boolean = true,
    @SerialName("overrideDns") val overrideDns: Boolean = true,
    @SerialName("ruleSets") val ruleSets: List<String>? = null
)

@Serializable
data class RoutingRule(
    @SerialName("action") val action: String = "proxy", // proxy, direct, block
    @SerialName("outboundTag") val outboundTag: String? = null,
    @SerialName("domains") val domains: List<String>? = null,
    @SerialName("ips") val ips: List<String>? = null,
    @SerialName("ports") val ports: List<String>? = null,
    @SerialName("protocols") val protocols: List<String>? = null,
    @SerialName("users") val users: List<String>? = null,
    @SerialName("packageUids") val packageUids: List<String>? = null,
    @SerialName("processNames") val processNames: List<String>? = null,
    @SerialName("inboundTags") val inboundTags: List<String>? = null
)

@Serializable
data class DNSSpec(
    @SerialName("servers") val servers: List<String> = listOf("8.8.8.8", "1.1.1.1"),
    @SerialName("finalServer") val finalServer: String = "8.8.8.8",
    @SerialName("strategy") val strategy: String = "prefer_ipv4",
    @SerialName("disableCache") val disableCache: Boolean = false,
    @SerialName("disableFallback") val disableFallback: Boolean = false
)

@Serializable
data class BuildResult(
    @SerialName("targetCore") val targetCore: String = "",
    @SerialName("configJson") val configJson: String = "",
    @SerialName("warnings") val warnings: List<NegotiationWarning>? = null,
    @SerialName("error") val error: String? = null
)

@Serializable
data class NegotiationWarning(
    @SerialName("feature") val feature: String = "",
    @SerialName("message") val message: String = "",
    @SerialName("action") val action: String = ""
)

@Serializable
data class RoutingPreset(
    @SerialName("id") val id: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("defaultTarget") val defaultTarget: String = "direct",
    @SerialName("domains") val domains: List<String>? = null,
    @SerialName("ips") val ips: List<String>? = null,
    @SerialName("protocols") val protocols: List<String>? = null,
    @SerialName("ports") val ports: List<String>? = null
)

@Serializable
data class CoreRoutingRuleRow(
    @SerialName("id") val id: String? = null,
    @SerialName("order") val order: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("enabled") val enabled: Boolean = true,
    @SerialName("target") val target: String = "proxy",
    @SerialName("inbounds") val inbounds: List<String>? = null,
    @SerialName("domains") val domains: List<String>? = null,
    @SerialName("ips") val ips: List<String>? = null,
    @SerialName("protocols") val protocols: List<String>? = null,
    @SerialName("ports") val ports: List<String>? = null,
    @SerialName("processNames") val processNames: List<String>? = null,
    @SerialName("packageUids") val packageUids: List<String>? = null,
    @SerialName("ipVersion") val ipVersion: Int? = null
)

