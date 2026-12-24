package com.xprox.sentinel.service.pairing

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.net.InetAddress

class TetheringScannerTest {

    private fun invokeIsPrivateIp(ip: String): Boolean {
        val method = TetheringScanner::class.java.getDeclaredMethod("isPrivateIp", String::class.java).apply {
            isAccessible = true
        }
        return method.invoke(TetheringScanner, ip) as Boolean
    }

    @Test
    fun testIsPrivateIpStandardRanges() {
        // Class C private range 192.168.0.0/16
        assertTrue(invokeIsPrivateIp("192.168.1.1"))
        assertTrue(invokeIsPrivateIp("192.168.254.254"))

        // Class A private range 10.0.0.0/8 (excluding VPN range 10.0.0.x)
        assertTrue(invokeIsPrivateIp("10.5.5.5"))
        assertTrue(invokeIsPrivateIp("10.254.254.254"))

        // Class B private range 172.16.0.0/12
        assertTrue(invokeIsPrivateIp("172.16.0.1"))
        assertTrue(invokeIsPrivateIp("172.31.255.254"))

        // CGNAT range 100.64.0.0/10
        assertTrue(invokeIsPrivateIp("100.64.0.1"))
        assertTrue(invokeIsPrivateIp("100.127.255.254"))
    }

    @Test
    fun testIsPrivateIpExcludedAndPublicRanges() {
        // Excluded loopback range 127.0.0.0/8
        assertFalse(invokeIsPrivateIp("127.0.0.1"))
        assertFalse(invokeIsPrivateIp("127.255.255.255"))

        // Excluded VPN range 10.0.0.0/24
        assertFalse(invokeIsPrivateIp("10.0.0.1"))
        assertFalse(invokeIsPrivateIp("10.0.0.50"))
        assertFalse(invokeIsPrivateIp("10.0.0.254"))

        // Public WAN ranges
        assertFalse(invokeIsPrivateIp("8.8.8.8"))
        assertFalse(invokeIsPrivateIp("203.0.113.8"))
        assertFalse(invokeIsPrivateIp("198.51.100.33"))
    }

    @Test
    fun testIsPrivateIpInvalidFormats() {
        // Invalid IP patterns or characters
        assertFalse(invokeIsPrivateIp("abc"))
        assertFalse(invokeIsPrivateIp("192.168.1"))
        assertFalse(invokeIsPrivateIp("192.168.1.1.1"))
        assertFalse(invokeIsPrivateIp("192.168.1.abc"))
    }

    @Test
    fun testGetActiveTetheringIpsExecutesSuccessfully() {
        // Verify that calling getActiveTetheringIps completes without throwing exceptions on local JVM
        val ips = TetheringScanner.getActiveTetheringIps()
        // The JVM environment may return an empty list or local adapter IPs; verify entries are valid if present
        assertTrue("Returned adapter IPs should be non-blank", ips.all { it.isNotBlank() })
    }

    @Test
    fun testRegularWifiClientDoesNotReportHotspotActive() {
        val snapshots = listOf(
            NetworkInterfaceSnapshot("wlan0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.1.42")),
            NetworkInterfaceSnapshot("rmnet_data0", isUp = true, isLoopback = false, ipv4Addresses = listOf("10.120.5.9")),
            NetworkInterfaceSnapshot("tun0", isUp = true, isLoopback = false, ipv4Addresses = listOf("10.0.0.2")),
            NetworkInterfaceSnapshot("tap0", isUp = true, isLoopback = false, ipv4Addresses = listOf("172.16.10.2"))
        )

        assertFalse(
            "Connected Wi-Fi client on wlan0 must NOT count as active hotspot",
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = snapshots,
                clientInterfaceNames = setOf("wlan0", "rmnet_data0", "tun0"),
                isWifiClientEnabled = true
            )
        )
    }

    @Test
    fun testDualBandClientWlan1IsNotTreatedAsHotspot() {
        val snapshots = listOf(
            NetworkInterfaceSnapshot("wlan0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.1.42")),
            NetworkInterfaceSnapshot("wlan1", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.1.43"))
        )

        assertFalse(
            "Secondary client Wi-Fi interface registered in ConnectivityManager must NOT count as hotspot",
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = snapshots,
                clientInterfaceNames = setOf("wlan0", "wlan1"),
                isWifiClientEnabled = true
            )
        )
    }

    @Test
    fun testConcurrentSoftApAndUsbTetheringReportHotspotActive() {
        val wifiAndSoftAp = listOf(
            NetworkInterfaceSnapshot("wlan0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.1.42")),
            NetworkInterfaceSnapshot("swlan0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.43.1"))
        )
        assertTrue(
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = wifiAndSoftAp,
                clientInterfaceNames = setOf("wlan0"),
                isWifiClientEnabled = true
            )
        )

        val usbTethering = listOf(
            NetworkInterfaceSnapshot("rndis0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.42.129"))
        )
        assertTrue(
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = usbTethering,
                clientInterfaceNames = emptySet(),
                isWifiClientEnabled = false
            )
        )
    }

    @Test
    fun testSinglePhyWlan0HotspotWhenWifiClientDisabled() {
        val singlePhyAp = listOf(
            NetworkInterfaceSnapshot("wlan0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.43.1"))
        )
        assertTrue(
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = singlePhyAp,
                clientInterfaceNames = emptySet(),
                isWifiClientEnabled = false
            )
        )

        // Down interface or link-local only must NOT report active
        val downOrApipa = listOf(
            NetworkInterfaceSnapshot("ap0", isUp = false, isLoopback = false, ipv4Addresses = listOf("192.168.43.1")),
            NetworkInterfaceSnapshot("ap1", isUp = true, isLoopback = false, ipv4Addresses = listOf("169.254.12.3"))
        )
        assertFalse(
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = downOrApipa,
                clientInterfaceNames = emptySet(),
                isWifiClientEnabled = false
            )
        )
    }

    @Test
    @Suppress("DEPRECATION")
    fun testAndroid15LocalNetworkTetheredWlan2NotExcludedAsClientAndDetectedViaConnectivity() {
        val context = mock(Context::class.java)
        val cm = mock(ConnectivityManager::class.java)
        `when`(context.getSystemService(Context.CONNECTIVITY_SERVICE)).thenReturn(cm)

        val wifiClientNet = mock(Network::class.java)
        val wifiClientCaps = mock(NetworkCapabilities::class.java)
        `when`(wifiClientCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).thenReturn(true)
        `when`(wifiClientCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)).thenReturn(true)
        val wifiClientLp = mock(LinkProperties::class.java)
        `when`(wifiClientLp.interfaceName).thenReturn("wlan0")

        val hotspotNet = mock(Network::class.java)
        val hotspotCaps = mock(NetworkCapabilities::class.java)
        `when`(hotspotCaps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).thenReturn(true)
        `when`(hotspotCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)).thenReturn(false)
        `when`(hotspotCaps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)).thenReturn(false)
        val hotspotAddr = mock(LinkAddress::class.java)
        `when`(hotspotAddr.address).thenReturn(InetAddress.getByName("172.20.46.208"))
        val hotspotLp = mock(LinkProperties::class.java)
        `when`(hotspotLp.interfaceName).thenReturn("wlan2")
        `when`(hotspotLp.linkAddresses).thenReturn(listOf(hotspotAddr))

        `when`(cm.allNetworks).thenReturn(arrayOf(wifiClientNet, hotspotNet))
        `when`(cm.getNetworkCapabilities(wifiClientNet)).thenReturn(wifiClientCaps)
        `when`(cm.getLinkProperties(wifiClientNet)).thenReturn(wifiClientLp)
        `when`(cm.getNetworkCapabilities(hotspotNet)).thenReturn(hotspotCaps)
        `when`(cm.getLinkProperties(hotspotNet)).thenReturn(hotspotLp)

        val clientIfaces = TetheringScanner.getClientNetworkInterfaceNames(context)
        assertEquals(setOf("wlan0"), clientIfaces)

        val snapshots = listOf(
            NetworkInterfaceSnapshot("wlan0", isUp = true, isLoopback = false, ipv4Addresses = listOf("192.168.1.50")),
            NetworkInterfaceSnapshot("wlan2", isUp = true, isLoopback = false, ipv4Addresses = listOf("172.20.46.208"))
        )
        assertTrue(
            "Hotspot wlan2 registered as LOCAL_NETWORK without NET_CAPABILITY_INTERNET must be detected",
            TetheringScanner.isHotspotInterfaceActiveFromSnapshots(
                snapshots = snapshots,
                clientInterfaceNames = clientIfaces,
                isWifiClientEnabled = true
            )
        )
        assertTrue(
            "ConnectivityManager fallback must also recognize tethered wlan2 network",
            TetheringScanner.hasConnectivityHotspotNetwork(context, isWifiClientEnabled = true)
        )
    }
}
