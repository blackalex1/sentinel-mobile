package com.xprox.sentinel.ui.screens.settings.cards.lansharing

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.pairing.TetheringScanner
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal sealed interface HotspotToggleOutcome {
    data object Enabled : HotspotToggleOutcome
    data object Disabled : HotspotToggleOutcome
    data object RedirectToSettings : HotspotToggleOutcome
}

internal object LanSharingController {
    private const val PENDING_ACTIVATION_TTL_MS = 5 * 60_000L

    @Volatile
    private var pendingActivationRequestedAtMs: Long = 0L

    @Volatile
    private var lastObservedWifiApState: Int? = null

    @Volatile
    private var lastObservedWifiApStateAtMs: Long = 0L

    fun isHotspotActive(): Boolean = TetheringScanner.isHotspotInterfaceActive()

    fun isHotspotActive(context: Context): Boolean = TetheringScanner.isHotspotActive(context)

    fun isHotspotEnabling(context: Context): Boolean {
        val freshEnabling = lastObservedWifiApState == TetheringScanner.WIFI_AP_STATE_ENABLING &&
            lastObservedWifiApStateAtMs >= pendingActivationRequestedAtMs
        return freshEnabling || TetheringScanner.isHotspotEnabling(context)
    }

    fun recordWifiApState(state: Int, nowMs: Long = System.currentTimeMillis()) {
        if (state in TetheringScanner.WIFI_AP_STATE_DISABLING..TetheringScanner.WIFI_AP_STATE_FAILED) {
            lastObservedWifiApState = state
            lastObservedWifiApStateAtMs = nowMs
        }
    }

    fun markPendingHotspotActivation(nowMs: Long = System.currentTimeMillis()) {
        pendingActivationRequestedAtMs = nowMs
        lastObservedWifiApState = null
        lastObservedWifiApStateAtMs = 0L
    }

    fun hasPendingHotspotActivation(nowMs: Long = System.currentTimeMillis()): Boolean {
        val requestedAt = pendingActivationRequestedAtMs
        if (requestedAt <= 0L) return false
        if (nowMs - requestedAt > PENDING_ACTIVATION_TTL_MS) {
            pendingActivationRequestedAtMs = 0L
            return false
        }
        return true
    }

    fun clearPendingHotspotActivation() {
        pendingActivationRequestedAtMs = 0L
    }

    fun handleMainToggle(
        checked: Boolean,
        isHotspotCurrentlyActive: () -> Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): HotspotToggleOutcome {
        if (!checked) {
            clearPendingHotspotActivation()
            return HotspotToggleOutcome.Disabled
        }
        return if (isHotspotCurrentlyActive()) {
            clearPendingHotspotActivation()
            HotspotToggleOutcome.Enabled
        } else {
            markPendingHotspotActivation(nowMs)
            HotspotToggleOutcome.RedirectToSettings
        }
    }

    suspend fun awaitHotspotActivationOnResume(
        context: Context,
        maxWaitMs: Long = 1500L,
        enablingMaxWaitMs: Long = 4500L,
        pollIntervalMs: Long = 250L
    ): Boolean {
        val startedAt = System.currentTimeMillis()
        while (hasPendingHotspotActivation()) {
            // Prefer waiting briefly for the tethering interface + IP to come up so UI/Xray see active IPs immediately
            if (TetheringScanner.isHotspotInterfaceActive(context)) {
                return true
            }
            val elapsed = System.currentTimeMillis() - startedAt
            val apEnabledReported = (
                lastObservedWifiApState == TetheringScanner.WIFI_AP_STATE_ENABLED &&
                    lastObservedWifiApStateAtMs >= pendingActivationRequestedAtMs
                ) || TetheringScanner.getWifiApState(context) == TetheringScanner.WIFI_AP_STATE_ENABLED
            if (apEnabledReported && elapsed >= 600L) {
                return true
            }
            val effectiveTimeout = if (isHotspotEnabling(context) || apEnabledReported) {
                enablingMaxWaitMs
            } else {
                maxWaitMs
            }
            if (elapsed >= effectiveTimeout) {
                return TetheringScanner.isHotspotActive(context)
            }
            delay(pollIntervalMs)
        }
        return false
    }

    fun restartTunnelWithFeedback(
        ctx: Context,
        isVpnActive: Boolean = VpnManagerService.isRunningFlow.value,
        scope: CoroutineScope
    ) {
        if (!isVpnActive) return
        scope.launch {
            VpnServiceController.reloadConfigIfRunning(ctx)
            Toast.makeText(
                ctx,
                if (LanguageManager.currentLanguage.value.code == "ru") {
                    "Применение настроек LAN-раздачи..."
                } else {
                    "Applying LAN sharing settings..."
                },
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun showHotspotRequiredToast(ctx: Context) {
        val msg = if (LanguageManager.currentLanguage.value.code == "ru") {
            "Сначала включите точку доступа в настройках и вернитесь в Sentinel"
        } else {
            "Turn on Hotspot in Settings first, then return to Sentinel"
        }
        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
    }

    fun showHotspotEnabledToast(ctx: Context) {
        val msg = if (LanguageManager.currentLanguage.value.code == "ru") {
            "Точка доступа активна — проксирование включено"
        } else {
            "Hotspot is active — proxy sharing enabled"
        }
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    fun showHotspotNotEnabledToast(ctx: Context) {
        val msg = if (LanguageManager.currentLanguage.value.code == "ru") {
            "Точка доступа не включена — проксирование не запущено"
        } else {
            "Hotspot is not enabled — sharing stays off"
        }
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
    }

    fun regenerateRandomCredentials(
        ctx: Context,
        isVpnActive: Boolean,
        scope: CoroutineScope,
        onCompleted: () -> Unit
    ) {
        val httpPort = XrayConfigManager.findRandomOpenPort()
        var socksPort = XrayConfigManager.findRandomOpenPort()
        val localPort = VpnManagerService.activeCredentials.value?.port ?: 0
        while (socksPort == httpPort || socksPort == localPort) {
            socksPort = XrayConfigManager.findRandomOpenPort()
        }
        val newCreds = XrayConfigManager.generateSecureCredentials()

        XrayProfilePersistence.saveLanSharingHttpPort(ctx, httpPort)
        XrayProfilePersistence.saveLanSharingSocksPort(ctx, socksPort)
        XrayProfilePersistence.saveLanSharingUsername(ctx, newCreds.username)
        XrayProfilePersistence.saveLanSharingPassword(ctx, newCreds.token)

        onCompleted()
        restartTunnelWithFeedback(ctx, isVpnActive, scope)
    }

    fun registerWifiApReceiver(
        context: Context,
        onStateChanged: (Context, Int) -> Unit
    ): BroadcastReceiver {
        val filter = IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED")
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val state = intent.getIntExtra("wifi_state", -1)
                if (state != -1) {
                    onStateChanged(ctx, state)
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        return receiver
    }

    fun openHotspotSettings(context: Context): Boolean {
        val candidateActions = listOf(
            "android.settings.TETHER_SETTINGS",
            Settings.ACTION_WIRELESS_SETTINGS,
            Settings.ACTION_SETTINGS
        )
        for (action in candidateActions) {
            try {
                val intent = Intent(action).apply {
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
            }
        }
        return false
    }
}
