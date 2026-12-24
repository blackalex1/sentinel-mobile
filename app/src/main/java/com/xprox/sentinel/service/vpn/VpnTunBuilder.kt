package com.xprox.sentinel.service.vpn
import android.os.ParcelFileDescriptor
import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence

private const val TUN_TAG = "VpnManagerService"

/**
 * Configures and establishes the Android VPN TUN interface with dynamic DNS, Kill Switch,
 * and split-tunneling rules derived from the active [VpnManagerService] routing configuration.
 */
internal fun VpnManagerService.establishTunInterface(): ParcelFileDescriptor? {
    val builder = Builder()
        .setSession("Sentinel Secure Shield")
        .addAddress("10.0.0.2", 24)
        .addAddress("fd00::2", 64)
        .addRoute("0.0.0.0", 0)
        .addRoute("::", 0)

    configureDnsServers(builder)
    configureKillSwitch(builder)
    configureSplitTunneling(builder)
    return builder.establish()
}

private fun VpnManagerService.configureDnsServers(builder: android.net.VpnService.Builder) {
    // Numeric IPv4/IPv6 literals only; DoH URLs are handled internally by Xray-core.
    val dynamicDnsServers = XrayConfigManager.resolveDynamicDnsServers(this)
    var numericDnsCount = 0
    for (dns in dynamicDnsServers) {
        if (XrayConfigManager.isNumericIpAddress(dns)) {
            try {
                builder.addDnsServer(dns)
                numericDnsCount++
            } catch (e: Exception) {
                Log.w(TUN_TAG, "Could not add numeric DNS server $dns to VPN builder", e)
            }
        }
    }
    if (numericDnsCount == 0) {
        val activeNetDns = XrayConfigManager.resolveActiveNetworkDns(this)
            .filter { XrayConfigManager.isNumericIpAddress(it) }
        val fallbackDns = activeNetDns.firstOrNull() ?: "1.1.1.1"
        try {
            builder.addDnsServer(fallbackDns)
        } catch (e: Exception) {
            Log.w(TUN_TAG, "Could not add fallback DNS server $fallbackDns to VPN builder", e)
        }
    }
}

private fun VpnManagerService.configureKillSwitch(builder: android.net.VpnService.Builder) {
    val isKillSwitchActive = XrayProfilePersistence.loadKillSwitch(this)
    if (!isKillSwitchActive) {
        builder.allowBypass()
        Log.i(TUN_TAG, "VPN Kill Switch is inactive. Allowing bypass for direct traffic.")
    } else {
        Log.i(TUN_TAG, "VPN Kill Switch is active. Disallowing bypass for all traffic.")
    }
}

private fun VpnManagerService.configureSplitTunneling(builder: android.net.VpnService.Builder) {
    // Android VpnService.Builder forbids mixing addAllowedApplication and addDisallowedApplication.
    val splitTargets = VpnManagerService.allowedAppsList.filter { it != packageName && it.isNotBlank() }
    if (VpnManagerService.isBypassMode || splitTargets.isEmpty()) {
        try {
            builder.addDisallowedApplication(packageName)
            Log.i(TUN_TAG, "Successfully excluded VPN app $packageName from global routing to prevent loops")
        } catch (e: Exception) {
            Log.w(TUN_TAG, "Could not exclude own VPN app from routing", e)
        }
        if (VpnManagerService.isBypassMode) {
            splitTargets.forEach { appPackage ->
                try {
                    builder.addDisallowedApplication(appPackage)
                    Log.d(TUN_TAG, "Bypass mode: Excluded app $appPackage")
                } catch (e: Exception) {
                    Log.w(TUN_TAG, "Could not exclude app: $appPackage", e)
                }
            }
        } else {
            Log.i(TUN_TAG, "Selection mode with 0 selected apps: routing TUN traffic direct via Xray policy")
        }
        return
    }

    // Selection Mode: proxy only selected apps (own app is implicitly excluded)
    var addedCount = 0
    splitTargets.forEach { appPackage ->
        try {
            builder.addAllowedApplication(appPackage)
            addedCount++
            Log.d(TUN_TAG, "Selection mode: Allowed app $appPackage")
        } catch (e: Exception) {
            Log.w(TUN_TAG, "Could not allow app: $appPackage", e)
        }
    }
    if (addedCount == 0) {
        try {
            builder.addDisallowedApplication(packageName)
        } catch (e: Exception) {
            Log.w(TUN_TAG, "Could not exclude own VPN app after empty selection fallback", e)
        }
    }
}
