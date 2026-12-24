package com.xprox.sentinel.service.pairing

import android.content.Context
import android.util.Log
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

class SentinelPairingServer(
    private val context: Context,
    private val preferredPort: Int = 18080,
    private val onReloadSync: (() -> Boolean)? = null,
    private val onTryEnsureVpnRunning: (() -> Boolean)? = null
) {
    private var serverSocket: ServerSocket? = null
    private val executor = Executors.newCachedThreadPool()
    private val routeHandler = PairingRouteHandler(
        context = context,
        activePortProvider = { activePort },
        onReloadSync = onReloadSync,
        onTryEnsureVpnRunning = onTryEnsureVpnRunning
    )

    @Volatile
    private var isRunning = false
    var activePort: Int = preferredPort
        private set

    companion object {
        private const val TAG = "SentinelPairingServer"
        val CANDIDATE_PORTS = listOf(18080, 18081, 18082, 19080, 19081)
    }

    fun isAlive(): Boolean = isRunning && serverSocket?.isClosed == false

    fun start(
        socksPort: Int = 0,
        httpPort: Int = 0,
        username: String? = null,
        token: String? = null
    ) {
        stop()

        val portsToTry = listOf(preferredPort) + CANDIDATE_PORTS.filter { it != preferredPort }
        var boundSocket: ServerSocket? = null
        var boundPort = preferredPort

        for (p in portsToTry) {
            try {
                // nosemgrep: kotlin.lang.security.unencrypted-socket.unencrypted-socket
                // nosemgrep: unencrypted-socket
                val ss = ServerSocket(p)
                ss.reuseAddress = true
                boundSocket = ss
                boundPort = p
                break
            } catch (_: Exception) {
                Log.w(TAG, "Port $p is busy or unavailable, trying next...")
            }
        }

        if (boundSocket == null) {
            Log.e(TAG, "All candidate pairing ports are occupied!")
            return
        }

        serverSocket = boundSocket
        activePort = boundPort
        isRunning = true

        executor.execute {
            while (isRunning) {
                try {
                    val client = serverSocket?.accept() ?: break
                    executor.execute {
                        handleClient(client, socksPort, httpPort, username, token)
                    }
                } catch (e: Exception) {
                    if (!isRunning) break
                    Log.e(TAG, "Error accepting client", e)
                }
            }
        }
        Log.i(TAG, "Sentinel Pairing Server successfully started on port $activePort")
    }

    private fun handleClient(
        socket: Socket,
        socksPort: Int,
        httpPort: Int,
        username: String?,
        token: String?
    ) {
        try {
            socket.use { s ->
                val request = PairingHttpProtocol.readRequest(s) ?: return
                routeHandler.handle(request, s.getOutputStream(), socksPort, httpPort, username, token)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error handling socket request", e)
        }
    }

    fun stop() {
        try {
            isRunning = false
            serverSocket?.close()
            serverSocket = null
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping pairing server", e)
        }
    }
}
