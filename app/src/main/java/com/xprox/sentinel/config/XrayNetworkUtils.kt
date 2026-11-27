package com.xprox.sentinel.config

import android.content.Context
import android.net.ConnectivityManager
import android.util.Log
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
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

    fun findRandomOpenPort(excludePorts: Set<Int> = emptySet()): Int {
        for (attempt in 1..20) {
            try {
                val socket = ServerSocket()
                socket.reuseAddress = true
                socket.bind(InetSocketAddress(getLoopbackAddress(), 0))
                val port = socket.localPort
                socket.close()
                if (port > 0 && !excludePorts.contains(port)) return port
            } catch (_: Exception) {
                // Ignore and retry
            }
        }
        var fallback = (30000..65000).random()
        while (excludePorts.contains(fallback)) {
            fallback = (30000..65000).random()
        }
        return fallback
    }

    fun generateSecureCredentials(excludePorts: Set<Int> = emptySet()): XrayConfigManager.LocalProxyCredentials {
        val random = SecureRandom()
        val usernameBytes = ByteArray(12)
        val tokenBytes = ByteArray(24)
        random.nextBytes(usernameBytes)
        random.nextBytes(tokenBytes)

        val username = Base64.getEncoder().withoutPadding().encodeToString(usernameBytes)
            .filter { it.isLetterOrDigit() }
        val token = Base64.getEncoder().withoutPadding().encodeToString(tokenBytes)
            .filter { it.isLetterOrDigit() }

        return XrayConfigManager.LocalProxyCredentials(
            port = findRandomOpenPort(excludePorts),
            username = username,
            token = token
        )
    }
}
