package com.xprox.sentinel.service.vpn
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.xprox.sentinel.MainActivity
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import kotlinx.coroutines.*

class SentinelTileService : TileService() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var job: Job? = null

    companion object {
        private const val TAG = "SentinelTileService"

        fun requestTileUpdate(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    requestListeningState(
                        context,
                        android.content.ComponentName(context, SentinelTileService::class.java)
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to request tile update", e)
                }
            }
        }
    }

    override fun onStartListening() {
        super.onStartListening()
        Log.i(TAG, "Tile started listening")
        
        // Listen to VPN running state changes reactively and update the tile
        job?.cancel()
        job = serviceScope.launch {
            VpnManagerService.isRunningFlow.collect { isRunning ->
                updateTileState(isRunning)
            }
        }
    }

    override fun onStopListening() {
        job?.cancel()
        super.onStopListening()
        Log.i(TAG, "Tile stopped listening")
    }

    @Suppress("DEPRECATION")
    override fun onClick() {
        super.onClick()
        Log.i(TAG, "Tile clicked")
        
        val isRunning = VpnManagerService.isRunningFlow.value
        val context = applicationContext

        if (isRunning) {
            val isCapturing = com.xprox.sentinel.service.threats.ThreatDetectionManager.isAnyAppCapturingPcap()
            if (isCapturing) {
                val intent = Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra("EXTRA_SHOW_DISCONNECT_CONFIRM", true)
                }
                try {
                    if (Build.VERSION.SDK_INT >= 34) {
                        val pendingIntent = android.app.PendingIntent.getActivity(
                            this, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE
                        )
                        startActivityAndCollapse(pendingIntent)
                    } else {
                        startActivityAndCollapse(intent)
                    }
                } catch (e: Exception) {
                    startActivityAndCollapse(intent)
                }
            } else {
                // Disconnect VPN tunnel
                VpnServiceController.stopVpn(context)
            }
        } else {
            // Connect VPN tunnel
            // First load active server profile to ensure one is configured
            val isChainEnabled = XrayProfilePersistence.loadChainEnabled(context)
            val chainProfiles = if (isChainEnabled) XrayProfilePersistence.resolveChainProfiles(context) else emptyList()
            val hasValidChain = isChainEnabled && chainProfiles.size >= 2

            val selected = XrayProfilePersistence.resolveActiveProfile(context)
            val isDirect = selected?.type?.uppercase() == "DIRECT"
            val hasValidSingle = selected != null && (isDirect || (selected.address.isNotEmpty() && selected.uuid.isNotEmpty()))

            if (!hasValidChain && !hasValidSingle) {
                // No profile or valid chain configured: launch MainActivity to configure one
                launchApp()
                return
            }

            // Check if VPN permission is granted
            val vpnIntent = VpnService.prepare(context)
            if (vpnIntent != null) {
                // Permission not granted yet: launch MainActivity to request it
                launchApp()
            } else {
                // Permission granted: load selected profile & chain details and start the service
                if (selected != null) {
                    VpnManagerService.selectedProfile = selected
                }
                VpnManagerService.isChainModeActive = hasValidChain
                VpnManagerService.activeChainProfiles = if (hasValidChain) chainProfiles else emptyList()

                // Load all routing options in case the service starts fresh
                VpnManagerService.allowedAppsList = XrayProfilePersistence.loadAllowedApps(context)
                VpnManagerService.isBypassMode = XrayProfilePersistence.loadBypassMode(context)

                VpnServiceController.startVpn(context)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun launchApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                val pendingIntent = android.app.PendingIntent.getActivity(
                    this, 0, intent, android.app.PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                startActivityAndCollapse(intent)
            }
        } catch (e: Exception) {
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTileState(isRunning: Boolean) {
        val tile = qsTile ?: return
        
        if (isRunning) {
            tile.state = Tile.STATE_ACTIVE
            val isCapturing = com.xprox.sentinel.service.threats.ThreatDetectionManager.isAnyAppCapturingPcap()
            val chain = VpnManagerService.activeChainProfiles
            tile.label = if (VpnManagerService.isChainModeActive && chain.size >= 2) {
                "${chain.first().name} ➔ ${chain.last().name}"
            } else {
                VpnManagerService.selectedProfile.name.ifEmpty { "Sentinel" }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (isCapturing) {
                    if (com.xprox.sentinel.data.LanguageManager.currentLanguage.value.code == "ru") "🔴 Идет сбор трафика" else "🔴 Capturing"
                } else {
                    "Connected"
                }
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = "Sentinel"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = "Disconnected"
            }
        }
        
        tile.updateTile()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
