package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.config.model.LocalProxyCredentials

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import com.xprox.sentinel.core.SentinelCore
import java.net.Inet6Address
import java.net.InetAddress
import java.security.SecureRandom
import java.util.Base64

internal object XrayNetworkUtils {
    private const val TAG = "XrayConfigManager"

    fun getLoopbackAddress(): String {
        return try {
            InetAddress.getLoopbackAddress().hostAddress ?: "127.0.0.1"
        } catch (_: Exception) {
            "127.0.0.1"
        }
    }

    fun resolveDynamicDnsServers(context: Context): List<String> {
        val userDns = XrayProfilePersistence.loadDnsServers(context)
        if (userDns.isNotEmpty()) return userDns
        return resolveActiveNetworkDns(context)
    }

    fun resolveActiveNetworkDns(context: Context): List<String> {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val activeNet = cm?.activeNetwork
            if (activeNet != null) {
                val lp = cm.getLinkProperties(activeNet)
                val servers = lp?.dnsServers?.mapNotNull { it.hostAddress }?.filter { it.isNotBlank() }
                if (!servers.isNullOrEmpty()) return servers
            }
        } catch (e: Exception) {
            Log.w(TAG, "Dynamic DNS query from active network failed: ${e.message}")
        }
        return emptyList()
    }

    fun isNumericIpAddress(address: String): Boolean {
        if (address.isBlank() ||
            address.startsWith("http://", ignoreCase = true) ||
            address.startsWith("https://", ignoreCase = true)
        ) {
            return false
        }
        val clean = address.trim()
        val ipv4Parts = clean.split('.')
        if (ipv4Parts.size == 4) {
            return ipv4Parts.all { part ->
                val num = part.toIntOrNull()
                num != null && num in 0..255 && (part == "0" || !part.startsWith("0"))
            }
        }
        if (clean.contains(':')) {
            return try {
                val addr = InetAddress.getByName(clean)
                addr is Inet6Address && (addr.hostAddress == clean || clean.startsWith("["))
            } catch (_: Exception) {
                false
            }
        }
        return false
    }

    fun isIpOrGeoIpMatcher(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("ext:")) {
            val filePart = trimmed.removePrefix("ext:").substringBefore(':', "")
            return filePart.contains("geoip", ignoreCase = true)
        }
        return trimmed.startsWith("geoip:") || trimmed.contains('/') || isNumericIpAddress(trimmed)
    }

    fun findRandomOpenPort(excludePorts: Set<Int> = emptySet()): Int =
        SentinelCore.pickFreePort(excludePorts)

    fun generateSecureCredentials(excludePorts: Set<Int> = emptySet()): LocalProxyCredentials {
        val random = SecureRandom()
        val usernameBytes = ByteArray(12)
        val tokenBytes = ByteArray(24)
        random.nextBytes(usernameBytes)
        random.nextBytes(tokenBytes)

        val username = Base64.getEncoder().withoutPadding().encodeToString(usernameBytes)
            .filter { it.isLetterOrDigit() }
        val token = Base64.getEncoder().withoutPadding().encodeToString(tokenBytes)
            .filter { it.isLetterOrDigit() }

        return LocalProxyCredentials(
            port = findRandomOpenPort(excludePorts),
            username = username,
            token = token
        )
    }
}
