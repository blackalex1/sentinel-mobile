package com.xprox.sentinel.service

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.net.Authenticator
import java.net.InetAddress
import java.net.PasswordAuthentication

private const val SESSION_TAG = "VpnManagerService"

/**
 * Shared helpers for VPN notifications, LAN/proxy session configuration, Xray config compilation,
 * and hotspot reload dispatching.
 */
internal fun VpnManagerService.resolveEntryTargetProfile(): XrayConfigManager.ServerProfile {
    return if (VpnManagerService.isChainModeActive && VpnManagerService.activeChainProfiles.size >= 2) {
        VpnManagerService.activeChainProfiles.first()
    } else {
        VpnManagerService.selectedProfile
    }
}

internal fun VpnManagerService.buildVpnNotification(speedText: String = ""): Notification {
    val status = VpnManagerService._connectionStatusFlow.value
    val endpoint = VpnNotificationHelper.resolveEndpointDisplay(
        selectedProfile = VpnManagerService.selectedProfile,
        isChainModeActive = VpnManagerService.isChainModeActive,
        chainProfiles = VpnManagerService.activeChainProfiles
    )
    val isRu = LanguageManager.currentLanguage.value.code == "ru"
    val displayAddress = if (status.phase.isConnecting) {
        status.formatStageDetail(isRu).ifBlank { endpoint.displayAddress }
    } else {
        endpoint.displayAddress
    }
    return VpnNotificationHelper.createNotification(
        context = this,
        profileName = endpoint.displayName,
        profileAddress = displayAddress,
        socksPort = VpnManagerService._activePortFlow.value,
        speedText = speedText
    )
}

internal fun VpnManagerService.refreshVpnNotification(speedText: String = "") {
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.notify(VpnNotificationHelper.NOTIFICATION_ID, buildVpnNotification(speedText))
}

internal fun preResolveEntryHostname(address: String): String? {
    if (address.isEmpty()) return null
    return try {
        val resolved = InetAddress.getByName(address).hostAddress
        Log.i(SESSION_TAG, "Pre-resolved entry VPN server hostname $address to $resolved")
        resolved
    } catch (e: Exception) {
        Log.w(SESSION_TAG, "Failed to pre-resolve entry VPN server hostname: $address", e)
        null
    }
}

internal fun registerLocalProxyAuthenticator(creds: XrayConfigManager.LocalProxyCredentials) {
    val loopbackHost = XrayConfigManager.getLoopbackAddress()
    Authenticator.setDefault(object : Authenticator() {
        override fun getPasswordAuthentication(): PasswordAuthentication {
            val isLoopback = requestingHost == "127.0.0.1" ||
                requestingHost == "::1" ||
                requestingHost == "localhost" ||
                requestingHost == loopbackHost
            if (isLoopback && requestingPort == creds.port) {
                return PasswordAuthentication(creds.username, creds.token.toCharArray())
            }
            return super.getPasswordAuthentication()
        }
    })
}

internal fun VpnManagerService.resolveLanSessionConfig(
    forceNewPort: Boolean,
    preserveExistingPorts: Boolean,
    primaryLocalPort: Int
): Triple<Int, Int, XrayConfigManager.LocalProxyCredentials?> {
    val isLanSharingRandomize = XrayProfilePersistence.loadLanSharingRandomize(this)
    val canReusePorts = !forceNewPort &&
        preserveExistingPorts &&
        VpnManagerService._activeLanHttpPort.value > 0 &&
        VpnManagerService._activeLanSocksPort.value > 0

    val lanHttpPort: Int
    val lanSocksPort: Int
    if (canReusePorts) {
        lanHttpPort = VpnManagerService._activeLanHttpPort.value
        lanSocksPort = VpnManagerService._activeLanSocksPort.value
    } else if (isLanSharingRandomize || forceNewPort) {
        val excludeHttp = mutableSetOf(primaryLocalPort)
        if (activeCapturePort > 0) excludeHttp.add(activeCapturePort)
        if (forceNewPort && VpnManagerService._activeLanHttpPort.value > 0) {
            excludeHttp.add(VpnManagerService._activeLanHttpPort.value)
        }
        lanHttpPort = XrayConfigManager.findRandomOpenPort(excludeHttp)

        val excludeSocks = excludeHttp + lanHttpPort +
            if (forceNewPort && VpnManagerService._activeLanSocksPort.value > 0) {
                setOf(VpnManagerService._activeLanSocksPort.value)
            } else {
                emptySet()
            }
        lanSocksPort = XrayConfigManager.findRandomOpenPort(excludeSocks)
    } else {
        lanHttpPort = XrayProfilePersistence.loadLanSharingHttpPort(this)
        lanSocksPort = XrayProfilePersistence.loadLanSharingSocksPort(this)
    }

    VpnManagerService._activeLanHttpPort.value = lanHttpPort
    VpnManagerService._activeLanSocksPort.value = lanSocksPort

    val isLanAuthEnabled = XrayProfilePersistence.loadLanSharingAuth(this)
    val lanCreds = if (isLanAuthEnabled) {
        val creds = if (isLanSharingRandomize) {
            val existing = if (!forceNewPort) VpnManagerService._activeLanCredentials.value else null
            if (existing != null && existing.username.isNotEmpty() && existing.token.isNotEmpty()) {
                existing.copy(port = lanSocksPort)
            } else {
                val tempCreds = XrayConfigManager.generateSecureCredentials()
                XrayConfigManager.LocalProxyCredentials(
                    port = lanSocksPort,
                    username = tempCreds.username,
                    token = tempCreds.token
                )
            }
        } else {
            XrayConfigManager.LocalProxyCredentials(
                port = lanSocksPort,
                username = XrayProfilePersistence.loadLanSharingUsername(this),
                token = XrayProfilePersistence.loadLanSharingPassword(this)
            )
        }
        VpnManagerService._activeLanCredentials.value = creds
        creds
    } else {
        VpnManagerService._activeLanCredentials.value = null
        null
    }

    return Triple(lanHttpPort, lanSocksPort, lanCreds)
}

internal fun VpnManagerService.compileActiveConfigurations(
    creds: XrayConfigManager.LocalProxyCredentials,
    lanHttpPort: Int,
    lanSocksPort: Int,
    lanCreds: XrayConfigManager.LocalProxyCredentials?,
    tetherIps: List<String>
): Pair<File, File?> {
    val isLanAuthEnabled = XrayProfilePersistence.loadLanSharingAuth(this)
    val isMultiHop = VpnManagerService.isChainModeActive && VpnManagerService.activeChainProfiles.size >= 2

    val entryCreds: XrayConfigManager.LocalProxyCredentials?
    val entryConfigFile: File?
    if (isMultiHop) {
        entryCreds = XrayConfigManager.generateSecureCredentials(
            excludePorts = setOf(creds.port, lanHttpPort, lanSocksPort, activeCapturePort)
        )
        entryConfigFile = XrayConfigManager.compileEntryGatewayConfig(
            context = this,
            profile = VpnManagerService.activeChainProfiles.first(),
            entryCreds = entryCreds
        )
    } else {
        XrayConfigManager.deleteEntryConfigIfExists(this)
        entryCreds = null
        entryConfigFile = null
    }

    val configFile = XrayConfigManager.compileSecureConfig(
        context = this,
        profile = VpnManagerService.selectedProfile,
        creds = creds,
        allowedApps = VpnManagerService.allowedAppsList,
        blockedApps = VpnManagerService.blockedAppsList,
        geoipRules = VpnManagerService.geoipRulesList,
        geositeRules = VpnManagerService.geositeRulesList,
        lanAuthEnabled = isLanAuthEnabled,
        lanCreds = lanCreds,
        tetheringIps = tetherIps,
        lanHttpPort = lanHttpPort,
        lanSocksPort = lanSocksPort,
        captureProxyPort = activeCapturePort,
        chainProfiles = if (isMultiHop) VpnManagerService.activeChainProfiles else null,
        entryHopCreds = entryCreds
    )
    return Pair(configFile, entryConfigFile)
}

internal fun VpnManagerService.dispatchHotspotConfigReload(delayMs: Long, requireNonEmptyIps: Boolean) {
    serviceScope.launch(kotlinx.coroutines.Dispatchers.Main) {
        delay(delayMs)
        if (!VpnManagerService._isRunningFlow.value) return@launch
        if (requireNonEmptyIps) {
            val updatedIps = TetheringScanner.getActiveTetheringIps()
            VpnManagerService._activeTetheringIps.value = updatedIps
            if (updatedIps.isEmpty()) return@launch
        }
        val restartIntent = Intent(this@dispatchHotspotConfigReload, VpnManagerService::class.java).apply {
            action = VpnManagerService.ACTION_RELOAD_CONFIG
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(restartIntent)
        } else {
            startService(restartIntent)
        }
    }
}
