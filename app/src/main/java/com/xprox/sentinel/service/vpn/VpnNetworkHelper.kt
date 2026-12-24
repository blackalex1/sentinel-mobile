package com.xprox.sentinel.service.vpn
import com.xprox.sentinel.config.model.ServerProfile

import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.PingTarget
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.net.Socket

object VpnNetworkHelper {
    private const val TAG = "VpnNetworkHelper"

    fun measureProfileTcpPingAsync(
        profile: ServerProfile,
        coroutineScope: CoroutineScope,
        onStart: () -> Unit,
        onComplete: (Int?) -> Unit
    ) {
        if (profile.address.isBlank()) return
        onStart()
        coroutineScope.launch {
            val measured = withContext(Dispatchers.IO) {
                val res = SentinelCore.pingHost(profile.address, profile.port, timeoutMs = 2000)
                if (res.success) maxOf(1, res.latencyMs.toInt()) else null
            }
            onComplete(measured)
        }
    }

    fun batchPingProfilesAsync(
        profiles: List<ServerProfile>,
        coroutineScope: CoroutineScope,
        onStart: (List<String>) -> Unit,
        onComplete: (Map<String, Int?>) -> Unit
    ) {
        val valid = profiles.filter { it.address.isNotBlank() }
        if (valid.isEmpty()) return
        onStart(valid.map { it.id })
        coroutineScope.launch {
            val resultMap = withContext(Dispatchers.IO) {
                val targets = valid.map { PingTarget(id = it.id, address = it.address, port = it.port) }
                val results = SentinelCore.batchPing(targets, timeoutMs = 2500)
                valid.associate { p ->
                    val hit = results.firstOrNull { it.id == p.id }
                    p.id to if (hit != null && hit.success) maxOf(1, hit.latencyMs.toInt()) else null
                }
            }
            onComplete(resultMap)
        }
    }

    fun measureProfilePing(
        profile: ServerProfile,
        pingMsFlow: MutableStateFlow<Int?>,
        bypassSocketProtect: ((Socket) -> Unit)? = null
    ) {
        pingMsFlow.value = null
        if (profile.address.isEmpty()) {
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            val results = com.xprox.sentinel.core.SentinelCore.batchPing(
                listOf(com.xprox.sentinel.core.models.PingTarget(id = profile.id, address = profile.address, port = profile.port)),
                timeoutMs = 2000
            )
            val first = results.firstOrNull()
            if (first != null && first.success) {
                pingMsFlow.value = first.latencyMs.toInt()
            } else {
                pingMsFlow.value = null
            }
        }
    }

    /**
     * Obtains the public IP address strictly delegated to Sentinel-Core Go engine.
     */
    suspend fun suspendFetchPublicIp(
        socksPort: Int = 0,
        username: String? = null,
        token: String? = null
    ): String? = withContext(Dispatchers.IO) {
        val nativeInfo = com.xprox.sentinel.core.SentinelCore.getPublicIP(
            socksPort = socksPort,
            authUsername = username ?: "",
            authPassword = token ?: "",
            timeoutMs = 3500
        )
        nativeInfo?.ip?.takeIf { it.isNotEmpty() }
    }

    fun fetchPublicIp(
        socksPort: Int = 0,
        username: String? = null,
        token: String? = null,
        publicIpFlow: MutableStateFlow<String?>
    ) {
        publicIpFlow.value = null
        CoroutineScope(Dispatchers.IO).launch {
            val ip = suspendFetchPublicIp(socksPort, username, token)
            if (ip != null) {
                publicIpFlow.value = ip
            }
        }
    }
}

