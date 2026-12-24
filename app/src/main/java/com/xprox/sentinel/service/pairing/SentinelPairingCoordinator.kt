package com.xprox.sentinel.service.pairing

import android.content.Context
import android.net.VpnService
import android.util.Log
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController

/**
 * Coordinates the lifecycle of a single [SentinelPairingServer] instance across both
 * foreground Activity UI ([com.xprox.sentinel.MainActivity]) and [VpnManagerService].
 * This ensures Windows desktop clients can discover and pair with the phone even while
 * Sentinel Mobile is open before connecting VPN, without port conflicts when VPN starts.
 */
internal object SentinelPairingCoordinator {
    private const val TAG = "SentinelPairingCoordinator"
    private const val VPN_START_WAIT_TIMEOUT_MS = 8_000L

    private var server: SentinelPairingServer? = null
    private var appContext: Context? = null
    private var activeFromActivity = false
    private var activeFromVpn = false
    private var syncReloadHandler: (() -> Boolean)? = null

    @Synchronized
    fun acquireFromActivity(context: Context) {
        activeFromActivity = true
        ensureServerRunning(context.applicationContext)
    }

    @Synchronized
    fun releaseFromActivity() {
        activeFromActivity = false
        stopServerIfUnused()
    }

    @Synchronized
    fun acquireFromVpn(context: Context, onReloadSync: () -> Boolean) {
        activeFromVpn = true
        syncReloadHandler = onReloadSync
        ensureServerRunning(context.applicationContext)
    }

    @Synchronized
    fun releaseFromVpn() {
        activeFromVpn = false
        syncReloadHandler = null
        stopServerIfUnused()
    }

    @Synchronized
    fun getActivePort(): Int = server?.activePort ?: 18080

    private fun ensureServerRunning(context: Context) {
        appContext = context
        val current = server
        if (current != null && current.isAlive()) {
            return
        }
        server = SentinelPairingServer(
            context = context,
            preferredPort = 18080,
            onReloadSync = { invokeReloadSync() },
            onTryEnsureVpnRunning = { tryEnsureVpnRunning() }
        ).apply {
            start()
        }
    }

    private fun stopServerIfUnused() {
        if (!activeFromActivity && !activeFromVpn) {
            try {
                server?.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping pairing server", e)
            }
            server = null
        }
    }

    private fun invokeReloadSync(): Boolean {
        val handler = synchronized(this) { syncReloadHandler }
        return handler?.invoke() ?: false
    }

    private fun tryEnsureVpnRunning(): Boolean {
        if (VpnManagerService.isRunningFlow.value) return true
        val ctx = synchronized(this) { appContext } ?: return false

        val alreadyConnecting = VpnManagerService.connectionStatusFlow.value.phase.isConnecting
        if (!alreadyConnecting) {
            val needsUserConsent = try {
                VpnService.prepare(ctx) != null
            } catch (e: Exception) {
                Log.w(TAG, "Unable to inspect VpnService consent", e)
                true
            }
            if (needsUserConsent) {
                return false
            }
            try {
                VpnServiceController.startVpn(ctx)
            } catch (e: Exception) {
                Log.w(TAG, "Could not auto-start VpnManagerService from pairing request: ${e.message}")
                return false
            }
        }

        val deadline = System.currentTimeMillis() + VPN_START_WAIT_TIMEOUT_MS
        while (System.currentTimeMillis() < deadline) {
            if (VpnManagerService.isRunningFlow.value) {
                return true
            }
            val phase = VpnManagerService.connectionStatusFlow.value.phase
            if (!phase.isConnecting && !alreadyConnecting && phase.name == "ERROR") {
                return false
            }
            try {
                Thread.sleep(150)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return false
            }
        }
        return VpnManagerService.isRunningFlow.value
    }
}
