package com.xprox.sentinel.service.vpn
import com.xprox.sentinel.service.pairing.HotspotNotificationHelper
import com.xprox.sentinel.service.threats.ConnectionTracker
import com.xprox.sentinel.service.pairing.CaptureProxyServer
import com.xprox.sentinel.service.pairing.TetheringScanner
import com.xprox.sentinel.service.pairing.SentinelPairingCoordinator
import com.xprox.sentinel.service.xray.XrayProcessManager
import com.xprox.sentinel.service.threats.AppResolver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.PowerManager
import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.service.vpn.VpnProcessSupervisor
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.net.Authenticator

private const val LIFECYCLE_TAG = "VpnManagerService"

/**
 * Startup, teardown, and core-process recovery helpers for [VpnManagerService].
 */
internal fun VpnManagerService.handleRestartProcessActionInternal(intent: Intent) {
    val portFailed = intent.getBooleanExtra("EXTRA_PORT_BIND_FAILED", false)
    val isEntryCoreCrash = intent.getBooleanExtra("EXTRA_IS_ENTRY_CORE", false)
    Log.i(LIFECYCLE_TAG, "Restart process action received (portFailed=$portFailed, isEntry=$isEntryCoreCrash). Scheduling native core relaunch.")
    serviceScope.launch {
        reloadMutex.withLock {
            if (!VpnManagerService._isRunningFlow.value) return@withLock
            if (portFailed) {
                Log.w(LIFECYCLE_TAG, "Port bind failure detected! Regenerating local proxy credentials and reloading config.")
                reloadVpnConfigInternal(forceNewPort = true)
                return@withLock
            }
            val configFile = File(filesDir, "secure_xray_config.json")
            val isChainActive = VpnManagerService.isChainModeActive && VpnManagerService.activeChainProfiles.size >= 2
            val entryFile = if (isChainActive) XrayConfigManager.getEntryConfigFile(this@handleRestartProcessActionInternal) else null
            if (isChainActive && (entryFile == null || !entryFile.exists())) {
                Log.w(LIFECYCLE_TAG, "Multihop entry config missing during restart; falling back to full config reload.")
                reloadVpnConfigInternal()
                return@withLock
            }
            val restarted = VpnProcessSupervisor.startOrRestartCoreProcess(
                context = this@handleRestartProcessActionInternal,
                configFile = configFile,
                activeRawFd = activeRawFd,
                entryConfigFile = entryFile,
                tunFileDescriptor = if (activeRawFd == 0) vpnInterface?.fileDescriptor else null,
                keepAliveEntry = isChainActive && !isEntryCoreCrash && XrayProcessManager.isEntryProcessRunning(),
                nextHop = resolveSecondChainHopTarget()
            )
            if (!restarted) {
                reloadVpnConfigInternal()
            }
        }
    }
}

internal fun VpnManagerService.startVpnInternal() {
    if (VpnManagerService._isRunningFlow.value || userCancelledConnect) return
    XrayProcessManager.resetFailureCounters()

    val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
    wakeLock?.release()
    wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Sentinel:VpnSession").also {
        it.setReferenceCounted(false)
        it.acquire()
    }

    try {
        LogManager.rotateLogs(this)
        VpnManagerService.loadSelectedProfile(this)
        VpnManagerService.loadRoutingRules(this)
        VpnLifecycleProvider.listener?.onServiceStart(this, serviceScope, VpnManagerService.selectedProfile.id)
        resolvedServerIp = preResolveEntryHostname(resolveEntryTargetProfile().address)

        val creds = XrayConfigManager.generateSecureCredentials()
        VpnManagerService._activeCredentials.value = creds
        VpnManagerService._activePortFlow.value = creds.port
        registerLocalProxyAuthenticator(creds)

        if (XrayProfilePersistence.loadLanSharing(this) &&
            XrayProfilePersistence.activeHotspotSessionClient.value.isNullOrEmpty() &&
            !TetheringScanner.isHotspotActive(this)
        ) {
            Log.i(LIFECYCLE_TAG, "Hotspot is inactive at VPN start; clearing stale LAN sharing flag.")
            XrayProfilePersistence.saveLanSharing(this, false)
        }

        val tetherIps = TetheringScanner.getActiveTetheringIps()
        VpnManagerService._activeTetheringIps.value = tetherIps
        val (lanHttpPort, lanSocksPort, lanCreds) = resolveLanSessionConfig(
            forceNewPort = false,
            preserveExistingPorts = false,
            primaryLocalPort = creds.port
        )

        activeCapturePort = XrayConfigManager.findRandomOpenPort(
            excludePorts = setOf(creds.port, lanHttpPort, lanSocksPort)
        )
        captureProxyServer = CaptureProxyServer(
            context = this,
            listenPort = activeCapturePort,
            targetSocksPort = creds.port,
            targetSocksUsername = creds.username,
            targetSocksToken = creds.token
        ).apply { start() }

        SentinelPairingCoordinator.acquireFromVpn(this) {
            reloadSyncBlocking()
        }
        protectServer = ProtectServer(this).apply { start() }

        val (configFile, entryConfigFile) = compileActiveConfigurations(
            creds = creds,
            lanHttpPort = lanHttpPort,
            lanSocksPort = lanSocksPort,
            lanCreds = lanCreds,
            tetherIps = tetherIps
        )

        val isMultiHop = entryConfigFile != null
        val secondHopTarget = if (isMultiHop) resolveSecondChainHopTarget() else null
        if (entryConfigFile != null && XrayProcessManager.isInstalled(this)) {
            if (!verifyAndStartEntryStage(entryConfigFile, secondHopTarget)) return
        }

        VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
            phase = VpnPhase.STARTING_EXIT,
            isMultiHop = isMultiHop,
            stageNumber = if (isMultiHop) 2 else 1,
            totalStages = if (isMultiHop) 2 else 1
        )
        refreshVpnNotification()

        val pfd = establishTunInterface()
        if (pfd == null) {
            Log.e(LIFECYCLE_TAG, "Failed to establish TUN interface")
            abortWithStartupError(isMultiHop, "Failed to establish Android TUN interface")
            return
        }
        vpnInterface = pfd

        if (!launchMainCoreOrStandby(pfd, configFile, entryConfigFile, isMultiHop)) return

        VpnManagerService._activeLanSharingCompiled.value = computeLanSharingCompiled(lanHttpPort, lanSocksPort)
        VpnManagerService._isRunningFlow.value = true
        VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
            phase = VpnPhase.CONNECTED,
            isMultiHop = isMultiHop,
            stageNumber = if (isMultiHop) 2 else 1,
            totalStages = if (isMultiHop) 2 else 1
        )
        refreshVpnNotification()
        Log.i(LIFECYCLE_TAG, "Sentinel secure tunnel established and active")

        VpnNetworkMonitor.registerNetworkCallback(this) { scheduleReload() }
        startSpeedMonitorInternal()
        launchPostConnectProbes(creds = creds, cancelExistingPingJob = true)
    } catch (e: Exception) {
        Log.e(LIFECYCLE_TAG, "Error starting VPN interface", e)
        abortWithStartupError(
            isMultiHop = VpnManagerService.isChainModeActive && VpnManagerService.activeChainProfiles.size >= 2,
            errorMessage = e.message ?: "Error starting VPN interface"
        )
    }
}

private fun VpnManagerService.verifyAndStartEntryStage(
    entryConfigFile: File,
    nextHop: com.xprox.sentinel.service.xray.EntryGatewayProber.NextHopTarget? = null
): Boolean {
    VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
        phase = VpnPhase.VERIFYING_ENTRY,
        isMultiHop = true,
        stageNumber = 1,
        totalStages = 2,
        probeAttempt = 0,
        elapsedMs = 0L
    )
    refreshVpnNotification()

    val entryVerified = XrayProcessManager.startAndVerifyEntryProcess(
        context = this,
        entryConfigFilePath = entryConfigFile.absolutePath,
        nextHop = nextHop,
        onVerifyProgress = { attempt, targetHost, elapsedMs ->
            VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
                phase = VpnPhase.VERIFYING_ENTRY,
                isMultiHop = true,
                stageNumber = 1,
                totalStages = 2,
                probeAttempt = attempt,
                elapsedMs = elapsedMs,
                targetHost = targetHost
            )
        }
    )
    if (!entryVerified || userCancelledConnect) {
        val wasCancelled = userCancelledConnect
        val failureReason = XrayProcessManager.lastEntryFailureReason ?: "Entry gateway check failed"
        Log.e(LIFECYCLE_TAG, "Multi-hop Stage 1 aborted (cancelled=$wasCancelled): $failureReason. Skipping MainCore/TUN setup.")
        if (!wasCancelled) {
            VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
                phase = VpnPhase.ERROR,
                isMultiHop = true,
                stageNumber = 1,
                totalStages = 2,
                errorMessage = failureReason
            )
        }
        stopVpnInternal(preserveErrorStatus = !wasCancelled)
        stopSelf()
        return false
    }
    return true
}

private fun VpnManagerService.launchMainCoreOrStandby(
    pfd: ParcelFileDescriptor,
    configFile: File,
    entryConfigFile: File?,
    isMultiHop: Boolean
): Boolean {
    if (!XrayProcessManager.isInstalled(this)) {
        Log.w(LIFECYCLE_TAG, "Xray-core binary not downloaded yet. Running in tunnel-auditor standby mode.")
        val appResolver = AppResolver(this)
        val tracker = ConnectionTracker(this, appResolver) { }
        packetProcessor = VpnPacketProcessor(this, pfd, tracker)
        vpnThread = Thread(packetProcessor).apply {
            name = "sentinel-packet-thread"
            start()
        }
        return true
    }

    if (!XrayProcessManager.bindTunStdinFd(pfd.fileDescriptor)) {
        Log.e(LIFECYCLE_TAG, "Failed to dup2 TUN FD to STDIN")
        activeRawFd = -1
        abortWithStartupError(isMultiHop, "Failed to bind TUN file descriptor to Xray STDIN")
        return false
    }

    activeRawFd = 0
    Log.i(LIFECYCLE_TAG, "Successfully dup2'd TUN FD to STDIN (FD 0)")

    val started = if (entryConfigFile != null) {
        XrayProcessManager.startMainProcess(
            context = this,
            configFilePath = configFile.absolutePath,
            tunFd = 0,
            tunFileDescriptor = pfd.fileDescriptor,
            keepEntryProcess = true
        )
    } else {
        XrayProcessManager.startProcess(
            context = this,
            configFilePath = configFile.absolutePath,
            tunFd = 0,
            entryConfigFilePath = null,
            tunFileDescriptor = pfd.fileDescriptor
        )
    }
    if (!started) {
        Log.e(LIFECYCLE_TAG, "Failed to start native Xray MainCore process. Tearing down VPN.")
        abortWithStartupError(isMultiHop, "Failed to start Xray MainCore exit process")
        return false
    }
    Log.i(LIFECYCLE_TAG, "Native Xray active. Bypassing Java packet processor thread to let Xray handle TUN exclusively.")
    return true
}

private fun VpnManagerService.abortWithStartupError(isMultiHop: Boolean, errorMessage: String) {
    if (!userCancelledConnect) {
        VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
            phase = VpnPhase.ERROR,
            isMultiHop = isMultiHop,
            stageNumber = if (isMultiHop) 2 else 1,
            totalStages = if (isMultiHop) 2 else 1,
            errorMessage = errorMessage
        )
    }
    stopVpnInternal(preserveErrorStatus = !userCancelledConnect)
    stopSelf()
}

internal fun VpnManagerService.computeLanSharingCompiled(lanHttpPort: Int, lanSocksPort: Int): Boolean {
    if (!XrayProcessManager.isInstalled(this)) return false
    if (!XrayProfilePersistence.loadLanSharing(this)) return false
    val hasSocks = XrayProfilePersistence.loadLanSharingSocks(this) && lanSocksPort > 0
    val hasHttp = XrayProfilePersistence.loadLanSharingHttp(this) && lanHttpPort > 0
    return hasSocks || hasHttp
}

internal fun VpnManagerService.stopVpnInternal(preserveErrorStatus: Boolean = false) {
    Log.i(LIFECYCLE_TAG, "Stopping VpnManagerService service")
    VpnManagerService._isRunningFlow.value = false
    VpnManagerService._activeLanSharingCompiled.value = false
    if (!preserveErrorStatus) {
        VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(phase = VpnPhase.DISCONNECTED)
    }
    try {
        wakeLock?.release()
    } catch (e: Exception) {
        Log.w(LIFECYCLE_TAG, "WakeLock already released", e)
    }
    wakeLock = null
    pingJob?.cancel()
    pingJob = null
    speedMonitorJob?.cancel()
    speedMonitorJob = null
    VpnLifecycleProvider.listener?.onServiceStop()
    VpnManagerService._pingMsFlow.value = null
    VpnManagerService._publicIpFlow.value = null
    VpnManagerService._speedFlow.value = ""
    Authenticator.setDefault(null)
    captureProxyServer?.stop()
    captureProxyServer = null
    activeCapturePort = 0
    SentinelPairingCoordinator.releaseFromVpn()
    protectServer?.stop()
    protectServer = null
    activeEntryCredentials = null
    activeEntryProfile = null
    HotspotNotificationHelper.dismissHotspotProxyingNotification(this)
    XrayProfilePersistence.setHotspotActiveSession(null)

    XrayProcessManager.stopProcess()
    packetProcessor?.stop()
    vpnThread?.interrupt()

    try {
        vpnInterface?.close()
    } catch (_: Exception) {
    }
    vpnInterface = null

    if (activeRawFd != -1) {
        XrayProcessManager.restoreStdinToDevNull()
        activeRawFd = -1
    }

    packetProcessor = null
    vpnThread = null
    VpnManagerService._activePortFlow.value = 0
    VpnManagerService._activeCredentials.value = null
    VpnManagerService._activeLanCredentials.value = null
    VpnManagerService._activeTetheringIps.value = emptyList()
    VpnManagerService._activeLanHttpPort.value = 0
    VpnManagerService._activeLanSocksPort.value = 0
    VpnNetworkMonitor.unregisterNetworkCallback()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
    } else {
        @Suppress("DEPRECATION")
        stopForeground(true)
    }
}
