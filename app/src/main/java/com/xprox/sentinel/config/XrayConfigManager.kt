package com.xprox.sentinel.config

import android.content.Context
import android.util.Log
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.ClientInboundSpec
import com.xprox.sentinel.core.models.ConfigSpec
import com.xprox.sentinel.core.models.DNSSpec
import com.xprox.sentinel.core.models.RoutingRule
import com.xprox.sentinel.core.models.RoutingSpec
import com.xprox.sentinel.core.models.ServerInboundSpec
import com.xprox.sentinel.core.toCoreProfile
import com.xprox.sentinel.service.ThreatDetectionManager
import com.xprox.sentinel.service.XrayCoreDownloader
import java.io.File
import java.util.UUID

/**
 * Handles creation and manipulation of proxy server profiles and client configurations.
 * Delegates parsing, outbounds, inbounds, DNS, and preset routing compilation to Sentinel-Core.
 */
object XrayConfigManager {
    private const val TAG = "XrayConfigManager"
    private const val SECURE_CONFIG_NAME = "secure_xray_config.json"

    data class ServerProfile(
        val id: String = UUID.randomUUID().toString(),
        val name: String,
        val address: String,
        val port: Int,
        val type: String = "VLESS",
        val uuid: String = "",
        val username: String = "",
        val password: String = "",
        val path: String = "",
        val security: String = "none",
        val sni: String = "",
        val pbk: String = "",
        val sid: String = "",
        val fp: String = "chrome",
        val network: String = "tcp",
        val flow: String = "",
        val encryption: String = "none",
        val spx: String = "",
        val host: String = "",
        val allowInsecure: Boolean = false,
        val alpn: String = "",
        val headerType: String = "",
        val xhttpMode: String = "",
        val multiMode: Boolean = false,
        val pinnedPeerCertSha256: String = "",
        val serviceName: String = "",
        val obfsType: String = "",
        val obfsPassword: String = "",
        val portHopping: String = "",
        val bandwidthUp: String = "",
        val bandwidthDown: String = "",
        val udpRelayMode: String = "",
        val groupId: String? = null,
        val fullJsonConfig: String = ""
    )

    data class LocalProxyCredentials(
        val port: Int,
        val username: String,
        val token: String
    )

    fun getLoopbackAddress(): String = XrayNetworkUtils.getLoopbackAddress()

    fun resolveDynamicDnsServers(context: Context): List<String> =
        XrayNetworkUtils.resolveDynamicDnsServers(context)

    fun resolveActiveNetworkDns(context: Context): List<String> =
        XrayNetworkUtils.resolveActiveNetworkDns(context)

    fun isNumericIpAddress(address: String): Boolean =
        XrayNetworkUtils.isNumericIpAddress(address)

    fun findRandomOpenPort(excludePorts: Set<Int> = emptySet()): Int =
        XrayNetworkUtils.findRandomOpenPort(excludePorts)

    fun generateSecureCredentials(excludePorts: Set<Int> = emptySet()): LocalProxyCredentials =
        XrayNetworkUtils.generateSecureCredentials(excludePorts)

    fun getActiveConfigFile(context: Context): File = File(context.filesDir, SECURE_CONFIG_NAME)

    fun readActiveConfigJson(context: Context): String? {
        val file = getActiveConfigFile(context)
        return if (file.exists() && file.length() > 0) {
            try {
                file.readText(Charsets.UTF_8)
            } catch (_: Exception) {
                null
            }
        } else null
    }

    fun getEntryConfigFile(context: Context): File =
        XrayEntryGatewayBuilder.getEntryConfigFile(context)

    fun deleteEntryConfigIfExists(context: Context) =
        XrayEntryGatewayBuilder.deleteEntryConfigIfExists(context)

    internal fun ensureEntryGatewaySocksForwarding(configJson: String): String =
        XrayEntryGatewayBuilder.ensureEntryGatewaySocksForwarding(configJson)

    internal fun hardenEntryGatewayConfig(configJson: String): String =
        XrayEntryGatewayBuilder.hardenEntryGatewayConfig(configJson)

    fun compileEntryGatewayConfig(
        context: Context,
        profile: ServerProfile,
        entryCreds: LocalProxyCredentials
    ): File = XrayEntryGatewayBuilder.compileEntryGatewayConfig(context, profile, entryCreds)

    fun buildPreviewEntryGatewayJson(
        context: Context,
        profile: ServerProfile? = null,
        entryCreds: LocalProxyCredentials? = null
    ): Pair<String, String?> = XrayEntryGatewayBuilder.buildPreviewEntryGatewayJson(context, profile, entryCreds)

    fun buildConfigSpec(
        context: Context,
        profile: ServerProfile,
        creds: LocalProxyCredentials,
        allowedApps: List<String> = emptyList(),
        blockedApps: List<String> = emptyList(),
        geoipRules: List<String> = emptyList(),
        geositeRules: List<String> = emptyList(),
        lanAuthEnabled: Boolean = false,
        lanCreds: LocalProxyCredentials? = null,
        tetheringIps: List<String> = emptyList(),
        lanHttpPort: Int = 0,
        lanSocksPort: Int = 0,
        captureProxyPort: Int = 0,
        chainProfiles: List<ServerProfile>? = null,
        entryHopCreds: LocalProxyCredentials? = null
    ): ConfigSpec {
        val isChain = !chainProfiles.isNullOrEmpty() && chainProfiles.size >= 2
        val effectiveChain = if (isChain && entryHopCreds != null) {
            val entryHopProfile = ServerProfile(
                id = "chain_entry_gateway",
                name = "entry-gateway",
                type = "SOCKS",
                address = getLoopbackAddress(),
                port = entryHopCreds.port,
                username = entryHopCreds.username,
                password = entryHopCreds.token
            )
            listOf(entryHopProfile) + chainProfiles.drop(1)
        } else chainProfiles

        val activeTargetProfile = if (isChain) effectiveChain!!.last() else profile
        val clientInbound = ClientInboundSpec(
            mode = "mobile_vpn",
            socksPort = creds.port,
            authEnabled = true,
            authUsername = creds.username,
            authPassword = creds.token,
            lanSharingEnabled = XrayProfilePersistence.loadLanSharing(context),
            lanHttpPort = if (XrayProfilePersistence.loadLanSharingHttp(context)) lanHttpPort else 0,
            lanSocksPort = if (XrayProfilePersistence.loadLanSharingSocks(context)) lanSocksPort else 0,
            lanAuthEnabled = lanAuthEnabled,
            lanUsername = lanCreds?.username,
            lanPassword = lanCreds?.token
        )
        val serverInbounds: List<ServerInboundSpec>? = null
        val routingRules = buildRoutingRules(context, allowedApps, blockedApps)

        val dnsServers = resolveDynamicDnsServers(context)
        val dnsSpec = DNSSpec(
            servers = dnsServers.ifEmpty { listOf("https://1.1.1.1/dns-query") },
            finalServer = dnsServers.firstOrNull() ?: "1.1.1.1",
            strategy = "prefer_ipv4"
        )

        val routingSpec = RoutingSpec(
            defaultAction = if (profile.type.equals("DIRECT", ignoreCase = true)) "direct" else "proxy",
            rules = routingRules,
            autoDetectInterface = true,
            overrideDns = true
        )

        val coreServerNode = if (isChain) {
            activeTargetProfile.toCoreProfile().copy(rawJsonConfig = null)
        } else {
            activeTargetProfile.toCoreProfile()
        }

        val coreVersion = XrayCoreDownloader.getInstalledVersion(context).takeIf { it != "Not Installed" }

        return ConfigSpec(
            targetCore = "xray",
            coreVersion = coreVersion,
            serverNode = coreServerNode,
            chainNodes = if (isChain) effectiveChain!!.map { it.toCoreProfile().copy(rawJsonConfig = null) } else null,
            clientInbound = clientInbound,
            serverInbounds = serverInbounds,
            routing = routingSpec,
            dns = dnsSpec,
            logLevel = "info",
            rawJsonConfig = if (!isChain && profile.fullJsonConfig.isNotEmpty()) profile.fullJsonConfig else null
        )
    }

    private fun buildRoutingRules(
        context: Context,
        allowedApps: List<String>,
        blockedApps: List<String>
    ): List<RoutingRule> {
        val routingRules = mutableListOf<RoutingRule>()

        val blockedDests = ThreatDetectionManager.getBlockedDestinations().toList()
        if (blockedDests.isNotEmpty()) {
            val ips = blockedDests.filter { it.matches(Regex("^[0-9.]+$")) || it.contains(":") }
            val domains = blockedDests.filter { !it.matches(Regex("^[0-9.]+$")) && !it.contains(":") }
            if (ips.isNotEmpty()) routingRules.add(RoutingRule(action = "block", ips = ips))
            if (domains.isNotEmpty()) routingRules.add(RoutingRule(action = "block", domains = domains))
        }

        val blockedPorts = ThreatDetectionManager.getBlockedPorts().toList()
        if (blockedPorts.isNotEmpty()) {
            routingRules.add(RoutingRule(action = "block", ports = blockedPorts.map { it.toString() }))
        }

        val pm = context.packageManager
        val allBlockedApps = (blockedApps + ThreatDetectionManager.getBlockedAppsList()).distinct()
        val blockedUids = allBlockedApps.mapNotNull { pkg ->
            try {
                if (pkg.isNotEmpty() && !pkg.startsWith("android.system.") && !pkg.startsWith("android.uid.")) {
                    pm.getPackageUid(pkg, 0).toString()
                } else null
            } catch (_: Exception) {
                null
            }
        }
        if (blockedUids.isNotEmpty()) {
            routingRules.add(RoutingRule(action = "block", packageUids = blockedUids))
        }

        addCustomRoutingRules(routingRules, "block", XrayProfilePersistence.loadCustomBlockRules(context))
        addCustomRoutingRules(routingRules, "direct", XrayProfilePersistence.loadCustomDirectRules(context))
        addCustomRoutingRules(routingRules, "proxy", XrayProfilePersistence.loadCustomProxyRules(context))

        val quickPrefs = context.getSharedPreferences("sentinel_quick_actions_prefs", Context.MODE_PRIVATE)
        val isBypassRu = XrayProfilePersistence.loadBypassRuSites(context)
        val isBypassTorrents = XrayProfilePersistence.loadBypassTorrents(context)
        val isBypassLan = XrayProfilePersistence.loadBypassLan(context)
        val isBlockQuic = XrayProfilePersistence.loadBlockQuic(context)

        for (p in SentinelCore.listPresets()) {
            val presetId = p.id
            val isEnabled = when (presetId) {
                "ru" -> isBypassRu
                "bittorrent" -> isBypassTorrents
                "lan" -> isBypassLan
                "quic" -> isBlockQuic
                "ip_checkers" -> quickPrefs.getBoolean("enabled_$presetId", true)
                else -> quickPrefs.getBoolean("enabled_$presetId", false)
            }
            if (!isEnabled) continue

            val actionKey = if (presetId == "bittorrent") "action_bt" else "action_$presetId"
            val savedAction = quickPrefs.getString(actionKey, p.defaultTarget)?.lowercase() ?: p.defaultTarget.lowercase()
            val target = when (savedAction) {
                "blocked", "block" -> "block"
                "vpn", "proxy" -> "proxy"
                else -> "direct"
            }

            val fullPreset = SentinelCore.getPreset(presetId) ?: p
            if (!fullPreset.domains.isNullOrEmpty()) {
                routingRules.add(RoutingRule(action = target, domains = fullPreset.domains, protocols = fullPreset.protocols, ports = fullPreset.ports))
            }
            if (!fullPreset.ips.isNullOrEmpty()) {
                routingRules.add(RoutingRule(action = target, ips = fullPreset.ips, protocols = fullPreset.protocols, ports = fullPreset.ports))
            }
            if (fullPreset.domains.isNullOrEmpty() && fullPreset.ips.isNullOrEmpty() &&
                (!fullPreset.protocols.isNullOrEmpty() || !fullPreset.ports.isNullOrEmpty())
            ) {
                routingRules.add(RoutingRule(action = target, protocols = fullPreset.protocols, ports = fullPreset.ports))
            }
        }

        if (!XrayProfilePersistence.loadBypassMode(context) && allowedApps.isEmpty()) {
            routingRules.add(RoutingRule(action = "direct", inboundTags = listOf("tun-in")))
        }
        return routingRules
    }

    private fun addCustomRoutingRules(
        routingRules: MutableList<RoutingRule>,
        action: String,
        rules: List<String>
    ) {
        if (rules.isEmpty()) return
        val domains = mutableListOf<String>()
        val ips = mutableListOf<String>()
        for (raw in rules) {
            val tr = raw.trim()
            if (tr.isEmpty()) continue
            if (tr.startsWith("geoip:") || tr.contains("/") || tr.matches(Regex("^[0-9.]+$")) || tr.matches(Regex("^[0-9a-f:]+$"))) {
                ips.add(tr)
            } else {
                domains.add(tr)
            }
        }
        if (domains.isNotEmpty()) routingRules.add(RoutingRule(action = action, domains = domains))
        if (ips.isNotEmpty()) routingRules.add(RoutingRule(action = action, ips = ips))
    }

    fun compileSecureConfig(
        context: Context,
        profile: ServerProfile,
        creds: LocalProxyCredentials,
        allowedApps: List<String> = emptyList(),
        blockedApps: List<String> = emptyList(),
        geoipRules: List<String> = emptyList(),
        geositeRules: List<String> = emptyList(),
        lanAuthEnabled: Boolean = false,
        lanCreds: LocalProxyCredentials? = null,
        tetheringIps: List<String> = emptyList(),
        lanHttpPort: Int = 0,
        lanSocksPort: Int = 0,
        captureProxyPort: Int = 0,
        chainProfiles: List<ServerProfile>? = null,
        entryHopCreds: LocalProxyCredentials? = null
    ): File {
        val configFile = getActiveConfigFile(context)
        val spec = buildConfigSpec(
            context = context,
            profile = profile,
            creds = creds,
            allowedApps = allowedApps,
            blockedApps = blockedApps,
            geoipRules = geoipRules,
            geositeRules = geositeRules,
            lanAuthEnabled = lanAuthEnabled,
            lanCreds = lanCreds,
            tetheringIps = tetheringIps,
            lanHttpPort = lanHttpPort,
            lanSocksPort = lanSocksPort,
            captureProxyPort = captureProxyPort,
            chainProfiles = chainProfiles,
            entryHopCreds = entryHopCreds
        )
        val buildResult = SentinelCore.buildConfig(spec)
        if (buildResult.configJson.isNotEmpty()) {
            configFile.writeText(buildResult.configJson, Charsets.UTF_8)
            Log.i(TAG, "Successfully compiled client configuration via Sentinel-Core (${buildResult.targetCore})")
            return configFile
        }
        throw IllegalStateException("Sentinel-Core failed to compile configuration: ${buildResult.error}")
    }

    fun buildPreviewConfigJson(
        context: Context,
        profile: ServerProfile? = null,
        chainProfiles: List<ServerProfile>? = null,
        entryHopCreds: LocalProxyCredentials? = null
    ): Pair<String, String?> {
        return try {
            val effectiveChain = chainProfiles ?: if (profile == null && XrayProfilePersistence.loadChainEnabled(context)) {
                XrayProfilePersistence.resolveChainProfiles(context).takeIf { it.size >= 2 }
            } else null

            val targetProfile = profile
                ?: effectiveChain?.lastOrNull()
                ?: XrayProfilePersistence.resolveActiveProfile(context)
                ?: ServerProfile(name = "Direct", address = getLoopbackAddress(), port = findRandomOpenPort(), type = "DIRECT")

            val savedPort = XrayProfilePersistence.loadLocalProxyPort(context)
            val creds = if (savedPort > 0) {
                LocalProxyCredentials(
                    port = savedPort,
                    username = XrayProfilePersistence.loadLocalProxyUsername(context).ifEmpty { generateSecureCredentials().username },
                    token = XrayProfilePersistence.loadLocalProxyPassword(context).ifEmpty { generateSecureCredentials().token }
                )
            } else {
                generateSecureCredentials()
            }

            val effectiveEntryCreds = entryHopCreds ?: if (effectiveChain != null) {
                generateSecureCredentials(excludePorts = setOf(creds.port))
            } else null

            val isLanAuth = XrayProfilePersistence.loadLanSharingAuth(context)
            val lanCreds = if (isLanAuth) {
                val lanUser = XrayProfilePersistence.loadLanSharingUsername(context)
                val lanToken = XrayProfilePersistence.loadLanSharingPassword(context)
                if (lanUser.isNotEmpty() && lanToken.isNotEmpty()) {
                    LocalProxyCredentials(port = 0, username = lanUser, token = lanToken)
                } else {
                    val gen = generateSecureCredentials()
                    LocalProxyCredentials(port = 0, username = gen.username, token = gen.token)
                }
            } else null

            val spec = buildConfigSpec(
                context = context,
                profile = targetProfile,
                creds = creds,
                allowedApps = XrayProfilePersistence.loadAllowedApps(context),
                blockedApps = XrayProfilePersistence.loadBlockedApps(context).toList(),
                geoipRules = XrayProfilePersistence.loadGeoIpRules(context),
                geositeRules = XrayProfilePersistence.loadGeoSiteRules(context),
                lanAuthEnabled = isLanAuth,
                lanCreds = lanCreds,
                lanHttpPort = if (XrayProfilePersistence.loadLanSharingHttp(context)) XrayProfilePersistence.loadLanSharingHttpPort(context) else 0,
                lanSocksPort = if (XrayProfilePersistence.loadLanSharingSocks(context)) XrayProfilePersistence.loadLanSharingSocksPort(context) else 0,
                chainProfiles = effectiveChain,
                entryHopCreds = effectiveEntryCreds
            )

            val buildResult = SentinelCore.buildConfig(spec)
            if (buildResult.configJson.isNotEmpty()) {
                Pair(buildResult.configJson, null)
            } else {
                Pair("", buildResult.error ?: "Sentinel-Core compilation error")
            }
        } catch (e: Exception) {
            Pair("", e.message ?: "Failed to generate preview")
        }
    }
}
