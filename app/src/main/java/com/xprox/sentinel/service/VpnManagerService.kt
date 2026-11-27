package com.xprox.sentinel.service

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Standard Android VpnService implementation. Handles loopback protection credentials,
 * dynamic rules compile, routing initialization, and starts the background package tracker.
 */
class VpnManagerService : VpnService() {

    companion object {
        private const val TAG = "VpnManagerService"

        const val ACTION_DISCONNECT = "com.xprox.sentinel.action.DISCONNECT"
        const val ACTION_RELOAD_CONFIG = "com.xprox.sentinel.action.RELOAD_CONFIG"
        const val ACTION_RESTART_PROCESS = "com.xprox.sentinel.action.RESTART_PROCESS"

        // Live connection statistics & credentials visible to Jetpack Compose UI
        internal val _isRunningFlow = MutableStateFlow(false)
        val isRunningFlow: StateFlow<Boolean> = _isRunningFlow.asStateFlow()

        internal val _connectionStatusFlow = MutableStateFlow(VpnConnectionStatus())
        val connectionStatusFlow: StateFlow<VpnConnectionStatus> = _connectionStatusFlow.asStateFlow()

        internal val _activePortFlow = MutableStateFlow(0)
        val activePortFlow: StateFlow<Int> = _activePortFlow.asStateFlow()

        internal val _activeCredentials = MutableStateFlow<XrayConfigManager.LocalProxyCredentials?>(null)
        val activeCredentials: StateFlow<XrayConfigManager.LocalProxyCredentials?> = _activeCredentials.asStateFlow()

        internal val _activeLanCredentials = MutableStateFlow<XrayConfigManager.LocalProxyCredentials?>(null)
        val activeLanCredentials: StateFlow<XrayConfigManager.LocalProxyCredentials?> = _activeLanCredentials.asStateFlow()

        internal val _activeTetheringIps = MutableStateFlow<List<String>>(emptyList())
        val activeTetheringIps: StateFlow<List<String>> = _activeTetheringIps.asStateFlow()

        internal val _activeLanHttpPort = MutableStateFlow(0)
        val activeLanHttpPort: StateFlow<Int> = _activeLanHttpPort.asStateFlow()

        internal val _activeLanSocksPort = MutableStateFlow(0)
        val activeLanSocksPort: StateFlow<Int> = _activeLanSocksPort.asStateFlow()

        internal val _pingMsFlow = MutableStateFlow<Int?>(null)
        val pingMsFlow: StateFlow<Int?> = _pingMsFlow.asStateFlow()

        internal val _publicIpFlow = MutableStateFlow<String?>(null)
        val publicIpFlow: StateFlow<String?> = _publicIpFlow.asStateFlow()

        internal val _speedFlow = MutableStateFlow("")
        val speedFlow: StateFlow<String> = _speedFlow.asStateFlow()

        var selectedProfile = XrayConfigManager.ServerProfile(
            name = "My Connection",
            address = "",
            port = 443,
            uuid = "",
            type = "VLESS",
            security = "none",
            path = ""
        )

        var isChainModeActive: Boolean = false
        var activeChainProfiles: List<XrayConfigManager.ServerProfile> = emptyList()

        fun loadSelectedProfile(context: Context, forceProfileId: String? = null) {
            try {
                val selected = XrayProfilePersistence.resolveActiveProfile(context, forceProfileId)
                if (selected != null) {
                    selectedProfile = selected
                    Log.i(TAG, "Successfully loaded active profile from persistence: ${selected.name} (${selected.id})")
                }
                isChainModeActive = XrayProfilePersistence.loadChainEnabled(context)
                activeChainProfiles = if (isChainModeActive) {
                    XrayProfilePersistence.resolveChainProfiles(context)
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load selected profile from persistence", e)
            }
        }

        var allowedAppsList = listOf<String>()
        var blockedAppsList = listOf<String>()
        var isBypassMode = true
        var geoipRulesList = listOf("geoip:private", "geoip:ru")
        var geositeRulesList = listOf("geosite:google", "geosite:category-ads-all")

        fun loadRoutingRules(context: Context) {
            try {
                allowedAppsList = XrayProfilePersistence.loadAllowedApps(context)
                blockedAppsList = XrayProfilePersistence.loadBlockedApps(context).toList()
                isBypassMode = XrayProfilePersistence.loadBypassMode(context)
                geoipRulesList = XrayProfilePersistence.loadGeoIpRules(context)
                geositeRulesList = XrayProfilePersistence.loadGeoSiteRules(context)
                Log.d(
                    TAG,
                    "Loaded routing rules from persistence: ${geoipRulesList.size} geoip, ${geositeRulesList.size} geosite, ${allowedAppsList.size} allowed apps, bypassMode=$isBypassMode"
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load routing rules from persistence", e)
            }
        }

        fun measureProfilePing(profile: XrayConfigManager.ServerProfile) {
            VpnNetworkHelper.measureProfilePing(profile, _pingMsFlow)
        }

        fun fetchPublicIp(socksPort: Int = 0) {
            val creds = _activeCredentials.value
            VpnNetworkHelper.fetchPublicIp(
                socksPort = socksPort,
                username = creds?.username,
                token = creds?.token,
                publicIpFlow = _publicIpFlow
            )
        }
    }

    internal var vpnInterface: ParcelFileDescriptor? = null
    internal var vpnThread: Thread? = null
    internal var packetProcessor: VpnPacketProcessor? = null
    internal var activeRawFd: Int = -1

    internal val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    internal val reloadMutex = Mutex()
    internal var pingJob: Job? = null
    internal var speedMonitorJob: Job? = null
    internal var resolvedServerIp: String? = null
    internal var captureProxyServer: CaptureProxyServer? = null
    internal var activeCapturePort: Int = 0
    internal var sentinelPairingServer: SentinelPairingServer? = null
    internal var protectServer: ProtectServer? = null

    // WakeLock keeps CPU active during VPN session to prevent Doze from killing Xray
    internal var wakeLock: PowerManager.WakeLock? = null

    @Volatile
    internal var userCancelledConnect: Boolean = false

    override fun onCreate() {
        super.onCreate()
        LanguageManager.init(this)
        ThreatDetectionManager.init(this)
        loadSelectedProfile(this)
        loadRoutingRules(this)
        VpnNotificationHelper.createNotificationChannel(this)
        registerHotspotReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                Log.i(TAG, "Disconnect action received. Stopping VPN tunnel.")
                userCancelledConnect = true
                stopVpnInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_RELOAD_CONFIG -> {
                Log.i(TAG, "Reload config action received. Scheduling serialized Xray reload on background dispatcher.")
                scheduleReload(profileId = intent.getStringExtra("EXTRA_PROFILE_ID"))
                return START_STICKY
            }
            ACTION_RESTART_PROCESS -> {
                handleRestartProcessActionInternal(intent)
                return START_STICKY
            }
        }

        Log.i(TAG, "Starting VpnManagerService service")
        userCancelledConnect = false
        loadSelectedProfile(this)
        val initialMultiHop = isChainModeActive && activeChainProfiles.size >= 2
        _connectionStatusFlow.value = VpnConnectionStatus(
            phase = VpnPhase.PREPARING,
            isMultiHop = initialMultiHop,
            stageNumber = 1,
            totalStages = if (initialMultiHop) 2 else 1
        )

        startForeground(VpnNotificationHelper.NOTIFICATION_ID, buildVpnNotification())

        serviceScope.launch {
            reloadMutex.withLock {
                if (!userCancelledConnect) {
                    startVpnInternal()
                }
            }
        }
        return START_STICKY
    }

    internal fun scheduleReload(forceNewPort: Boolean = false, profileId: String? = null) {
        serviceScope.launch {
            reloadMutex.withLock {
                // Always re-read selected profile from persistence so we switch to the picked profile
                loadSelectedProfile(this@VpnManagerService, profileId)
                reloadVpnConfigInternal(forceNewPort = forceNewPort)
            }
        }
    }

    override fun onDestroy() {
        stopVpnInternal()
        VpnNetworkMonitor.unregisterHotspotReceiver(this)
        try {
            serviceScope.cancel()
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun registerHotspotReceiver() {
        VpnNetworkMonitor.registerHotspotReceiver(
            context = this,
            onEnabled = { ips ->
                Log.i(TAG, "System Hotspot turned on! Scanning IPs.")
                _activeTetheringIps.value = ips
                if (_isRunningFlow.value && ips.isNotEmpty()) {
                    dispatchHotspotConfigReload(delayMs = 1200, requireNonEmptyIps = true)
                }
            },
            onDisabled = {
                Log.i(TAG, "System Hotspot turned off! Disabling LAN sharing.")
                XrayProfilePersistence.saveLanSharing(this, false)
                _activeTetheringIps.value = emptyList()
                _activeLanCredentials.value = null
                if (_isRunningFlow.value) {
                    dispatchHotspotConfigReload(delayMs = 500, requireNonEmptyIps = false)
                }
            }
        )
    }
}
