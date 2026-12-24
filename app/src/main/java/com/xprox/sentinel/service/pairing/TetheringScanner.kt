package com.xprox.sentinel.service.pairing

import android.content.Context
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.util.Log
import java.net.Inet4Address
import java.net.NetworkInterface

internal data class NetworkInterfaceSnapshot(
    val name: String,
    val isUp: Boolean,
    val isLoopback: Boolean,
    val ipv4Addresses: List<String>
)

object TetheringScanner {
    private const val TAG = "TetheringScanner"
    private const val ACTION_WIFI_AP_STATE_CHANGED = "android.net.wifi.WIFI_AP_STATE_CHANGED"
    private const val EXTRA_WIFI_AP_STATE = "wifi_state"

    const val WIFI_AP_STATE_DISABLING = 10
    const val WIFI_AP_STATE_DISABLED = 11
    const val WIFI_AP_STATE_ENABLING = 12
    const val WIFI_AP_STATE_ENABLED = 13
    const val WIFI_AP_STATE_FAILED = 14

    internal fun isExcludedInterfaceName(name: String): Boolean {
        return name.contains("tun") ||
            name.contains("tap") ||
            name.startsWith("rmnet") ||
            name.startsWith("ccmni") ||
            name.startsWith("pdp") ||
            name.startsWith("wwan") ||
            name.startsWith("clat") ||
            name.startsWith("v4-") ||
            name.startsWith("dummy") ||
            name.startsWith("sit") ||
            name.startsWith("ip6") ||
            name.startsWith("gre") ||
            name.startsWith("p2p") ||
            name.startsWith("wifi-aware")
    }

    internal fun isExplicitHotspotInterfaceName(name: String): Boolean {
        if (isExcludedInterfaceName(name)) return false
        val isSecondaryWlan = name.startsWith("wlan") &&
            name.length >= 5 &&
            name[4] in '1'..'9'
        return name.startsWith("ap") ||
            name.contains("softap") ||
            name.contains("wlan_ap") ||
            name.contains("wlanap") ||
            name.startsWith("uap") ||
            name.contains("swlan") ||
            isSecondaryWlan ||
            name.contains("rndis") ||
            name.contains("tether") ||
            name.contains("bridge") ||
            name.startsWith("usb") ||
            name.startsWith("ncm") ||
            name.startsWith("bt-pan")
    }

    internal fun snapshotNetworkInterfaces(): List<NetworkInterfaceSnapshot> {
        return try {
            val result = mutableListOf<NetworkInterfaceSnapshot>()
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                val ipv4s = mutableListOf<String>()
                val addresses = iface.inetAddresses
                while (addresses.hasMoreElements()) {
                    val addr = addresses.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        addr.hostAddress?.let { ipv4s.add(it) }
                    }
                }
                result.add(
                    NetworkInterfaceSnapshot(
                        name = iface.name.lowercase(),
                        isUp = iface.isUp,
                        isLoopback = iface.isLoopback,
                        ipv4Addresses = ipv4s
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    internal fun getClientNetworkInterfaceNames(context: Context?): Set<String> {
        if (context == null) return emptySet()
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return emptySet()
            cm.allNetworks.mapNotNull { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@mapNotNull null
                // Android 15+ exposes tethered hotspot interfaces (e.g. wlan2) as LOCAL_NETWORK
                // in ConnectivityManager without NET_CAPABILITY_INTERNET. Only treat networks
                // carrying NET_CAPABILITY_INTERNET as upstream/client interfaces.
                if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return@mapNotNull null
                }
                cm.getLinkProperties(network)?.interfaceName?.lowercase()
            }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    @Suppress("DEPRECATION")
    internal fun hasConnectivityHotspotNetwork(
        context: Context?,
        isWifiClientEnabled: Boolean?
    ): Boolean {
        if (context == null) return false
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            cm.allNetworks.any { network ->
                val caps = cm.getNetworkCapabilities(network) ?: return@any false
                if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return@any false
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return@any false
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return@any false

                val lp = cm.getLinkProperties(network) ?: return@any false
                val ifaceName = lp.interfaceName?.lowercase() ?: return@any false
                if (isExcludedInterfaceName(ifaceName)) return@any false
                val matchesApName = isExplicitHotspotInterfaceName(ifaceName) ||
                    (ifaceName == "wlan0" && isWifiClientEnabled == false)
                if (!matchesApName) return@any false

                lp.linkAddresses.any { linkAddr ->
                    val addr = linkAddr.address
                    addr is Inet4Address && !addr.isLoopbackAddress &&
                        addr.hostAddress?.let { isPrivateIp(it) } == true
                }
            }
        } catch (_: Exception) {
            false
        }
    }

    internal fun isWifiClientEnabled(context: Context?): Boolean? {
        if (context == null) return null
        return try {
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            wm?.isWifiEnabled
        } catch (_: Exception) {
            null
        }
    }

    internal fun isHotspotInterfaceActiveFromSnapshots(
        snapshots: List<NetworkInterfaceSnapshot>,
        clientInterfaceNames: Set<String> = emptySet(),
        isWifiClientEnabled: Boolean? = null
    ): Boolean {
        return snapshots.any { iface ->
            if (iface.isLoopback || !iface.isUp) return@any false
            val name = iface.name.lowercase()
            if (isExcludedInterfaceName(name)) return@any false
            if (name in clientInterfaceNames) return@any false
            val hasPrivateIpv4 = iface.ipv4Addresses.any { isPrivateIp(it) }
            if (!hasPrivateIpv4) return@any false

            isExplicitHotspotInterfaceName(name) ||
                (name == "wlan0" && isWifiClientEnabled == false)
        }
    }

    fun isHotspotInterfaceActive(): Boolean = isHotspotInterfaceActive(context = null)

    fun isHotspotInterfaceActive(context: Context?): Boolean {
        val wifiClientEnabled = isWifiClientEnabled(context)
        if (isHotspotInterfaceActiveFromSnapshots(
                snapshots = snapshotNetworkInterfaces(),
                clientInterfaceNames = getClientNetworkInterfaceNames(context),
                isWifiClientEnabled = wifiClientEnabled
            )
        ) {
            return true
        }
        return hasConnectivityHotspotNetwork(context, wifiClientEnabled)
    }

    @Suppress("UnspecifiedRegisterReceiverFlag")
    fun getWifiApState(context: Context): Int? {
        return try {
            val filter = IntentFilter(ACTION_WIFI_AP_STATE_CHANGED)
            val sticky = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(null, filter, Context.RECEIVER_EXPORTED)
            } else {
                context.registerReceiver(null, filter)
            }
            if (sticky != null && sticky.hasExtra(EXTRA_WIFI_AP_STATE)) {
                sticky.getIntExtra(EXTRA_WIFI_AP_STATE, -1).takeIf { it != -1 }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isHotspotEnabling(context: Context): Boolean =
        getWifiApState(context) == WIFI_AP_STATE_ENABLING

    fun isNonWifiTetheringActive(): Boolean {
        return snapshotNetworkInterfaces().any { iface ->
            if (iface.isLoopback || !iface.isUp) return@any false
            val name = iface.name.lowercase()
            val isNonWifiTether = name.contains("rndis") ||
                name.startsWith("usb") ||
                name.startsWith("ncm") ||
                name.startsWith("bt-pan") ||
                name.contains("tether")
            isNonWifiTether && !isExcludedInterfaceName(name) && iface.ipv4Addresses.any { isPrivateIp(it) }
        }
    }

    fun isHotspotActive(context: Context): Boolean {
        if (isHotspotInterfaceActive(context)) return true
        return getWifiApState(context) == WIFI_AP_STATE_ENABLED
    }

    private fun isPrivateIp(ipAddress: String): Boolean {
        return try {
            val parts = ipAddress.split(".")
            if (parts.size != 4 || parts.any { it.toIntOrNull() == null }) return false
            val p0 = parts[0].toInt()
            val p1 = parts[1].toInt()

            // Exclude loopback 127.0.0.0/8
            if (p0 == 127) return false
            // Exclude VPN internal range 10.0.0.0/24
            if (p0 == 10 && p1 == 0) return false

            // 10.0.0.0/8
            if (p0 == 10) return true
            // 172.16.0.0/12
            if (p0 == 172 && p1 in 16..31) return true
            // 192.168.0.0/16
            if (p0 == 192 && p1 == 168) return true
            // 100.64.0.0/10 (CGNAT)
            if (p0 == 100 && p1 in 64..127) return true

            false
        } catch (e: Exception) {
            false
        }
    }

    fun getActiveTetheringIps(): List<String> {
        val ips = mutableListOf<String>()
        try {
            for (iface in snapshotNetworkInterfaces()) {
                val name = iface.name
                // Ignore loopback, down adapters, VPN TUN/TAP, and cellular WAN modem interfaces
                if (iface.isLoopback || !iface.isUp || isExcludedInterfaceName(name)) continue

                for (ip in iface.ipv4Addresses) {
                    if (isPrivateIp(ip) && !ips.contains(ip)) {
                        if (isExplicitHotspotInterfaceName(name)) {
                            ips.add(0, ip)
                        } else {
                            ips.add(ip)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to scan network interfaces", e)
        }
        return ips
    }
}
