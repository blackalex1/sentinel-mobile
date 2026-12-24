package com.xprox.sentinel.service.vpn

import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Unified coordinator for starting, stopping, and hot-reloading [VpnManagerService].
 */
object VpnServiceController {
    fun startVpn(context: Context) {
        val intent = Intent(context, VpnManagerService::class.java)
        startForegroundCompat(context, intent)
    }

    fun stopVpn(context: Context) {
        if (!VpnManagerService.isRunningFlow.value &&
            !VpnManagerService.connectionStatusFlow.value.phase.isConnecting
        ) {
            return
        }
        val intent = Intent(context, VpnManagerService::class.java).apply {
            action = VpnManagerService.ACTION_DISCONNECT
        }
        startForegroundCompat(context, intent)
    }

    fun reloadConfigIfRunning(
        context: Context,
        isRunning: Boolean = VpnManagerService.isRunningFlow.value,
        profileId: String? = null
    ) {
        if (!isRunning) return
        val reloadIntent = Intent(context, VpnManagerService::class.java).apply {
            action = VpnManagerService.ACTION_RELOAD_CONFIG
            if (!profileId.isNullOrEmpty()) {
                putExtra("EXTRA_PROFILE_ID", profileId)
            }
        }
        startForegroundCompat(context, reloadIntent)
    }

    fun restartProcess(
        context: Context,
        isEntryCore: Boolean,
        portBindFailed: Boolean
    ) {
        if (!VpnManagerService.isRunningFlow.value) return
        val intent = Intent(context, VpnManagerService::class.java).apply {
            action = VpnManagerService.ACTION_RESTART_PROCESS
            putExtra("EXTRA_PORT_BIND_FAILED", portBindFailed)
            putExtra("EXTRA_IS_ENTRY_CORE", isEntryCore)
        }
        startForegroundCompat(context, intent)
    }

    fun restartIfActive(context: Context) {
        if (VpnManagerService.isRunningFlow.value) {
            stopVpn(context)
            startVpn(context)
        }
    }

    suspend fun restartIfActiveAsync(context: Context, delayMs: Long = 600L) {
        if (!VpnManagerService.isRunningFlow.value) return
        stopVpn(context)
        kotlinx.coroutines.delay(delayMs)
        startVpn(context)
    }

    private fun startForegroundCompat(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            intent.putExtra(VpnManagerService.EXTRA_STARTED_FOREGROUND, true)
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
