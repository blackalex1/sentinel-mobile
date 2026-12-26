package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import android.content.Context
import android.util.Log
import com.xprox.sentinel.config.model.LocalProxyCredentials
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.ClientInboundSpec
import com.xprox.sentinel.core.models.ConfigSpec
import com.xprox.sentinel.core.models.DNSSpec
import com.xprox.sentinel.core.models.RoutingSpec
import com.xprox.sentinel.core.models.ServerInboundSpec
import com.xprox.sentinel.core.toCoreProfile
import com.xprox.sentinel.service.downloader.XrayCoreDownloader
import java.io.File

/**
 * Handles creation and manipulation of proxy server profiles and client configurations.
 * Delegates parsing, outbounds, inbounds, DNS, and preset routing compilation to Sentinel-Core.
 */
object XrayConfigManager {
    private const val TAG = "XrayConfigManager"
    private const val SECURE_CONFIG_NAME = "secure_xray_config.json"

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
        val sniffEnabled = XrayProfilePersistence.loadSniffingEnabled(context)
        val sniffDestOverride = buildList {
            if (XrayProfilePersistence.loadSniffHttp(context)) add("http")
            if (XrayProfilePersistence.loadSniffTls(context)) add("tls")
            if (XrayProfilePersistence.loadSniffQuic(context)) add("quic")
        }
        val sniffRouteOnly = XrayProfilePersistence.loadSniffRouteOnly(context)
        val clientInbound = ClientInboundSpec(
            mode = "mobile_vpn",
            socksPort = creds.port,
            authEnabled = true,
            authUsername = creds.username,
            authPassword = creds.token,
            sniffingDisabled = !sniffEnabled || sniffDestOverride.isEmpty(),
            sniffDestOverride = sniffDestOverride,
            sniffRouteOnly = sniffRouteOnly,
            lanSharingEnabled = XrayProfilePersistence.loadLanSharing(context),
            lanHttpPort = if (XrayProfilePersistence.loadLanSharingHttp(context)) lanHttpPort else 0,
            lanSocksPort = if (XrayProfilePersistence.loadLanSharingSocks(context)) lanSocksPort else 0,
            lanAuthEnabled = lanAuthEnabled,
            lanUsername = lanCreds?.username,
            lanPassword = lanCreds?.token
        )
        val serverInbounds: List<ServerInboundSpec>? = null
        val targetCore = "xray"
        val routingRules = XrayRoutingCompiler.buildRoutingRules(
            context = context,
            allowedApps = allowedApps,
            blockedApps = blockedApps,
            targetCore = targetCore
        )

        val dnsServers = resolveDynamicDnsServers(context)
        val dnsSpec = DNSSpec(
            servers = dnsServers.ifEmpty { listOf("https://1.1.1.1/dns-query") },
            finalServer = dnsServers.firstOrNull() ?: "1.1.1.1",
            strategy = "prefer_ipv4"
        )

        val routingSpec = RoutingSpec(
            defaultAction = if (!isChain && profile.type.equals("DIRECT", ignoreCase = true)) "direct" else "proxy",
            domainStrategy = "IPOnDemand",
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

        val workDir = if (targetCore.equals("sing-box", ignoreCase = true)) {
            context.filesDir.absolutePath
        } else {
            null
        }

        return ConfigSpec(
            targetCore = targetCore,
            coreVersion = coreVersion,
            workDir = workDir,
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

    fun compileSecureConfig(
        context: Context,
        profile: ServerProfile,
        creds: LocalProxyCredentials,
        allowedApps: List<String> = emptyList(),
        blockedApps: List<String> = emptyList(),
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
        buildResult.warnings.orEmpty().forEach { warning ->
            Log.w(
                TAG,
                "Core negotiation warning [${warning.feature}] (${warning.action}): ${warning.message}"
            )
        }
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
                lanAuthEnabled = isLanAuth,
                lanCreds = lanCreds,
                lanHttpPort = if (XrayProfilePersistence.loadLanSharingHttp(context)) XrayProfilePersistence.loadLanSharingHttpPort(context) else 0,
                lanSocksPort = if (XrayProfilePersistence.loadLanSharingSocks(context)) XrayProfilePersistence.loadLanSharingSocksPort(context) else 0,
                chainProfiles = effectiveChain,
                entryHopCreds = effectiveEntryCreds
            )

            val buildResult = SentinelCore.buildConfig(spec)
            buildResult.warnings.orEmpty().forEach { warning ->
                Log.w(
                    TAG,
                    "Preview negotiation warning [${warning.feature}] (${warning.action}): ${warning.message}"
                )
            }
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
