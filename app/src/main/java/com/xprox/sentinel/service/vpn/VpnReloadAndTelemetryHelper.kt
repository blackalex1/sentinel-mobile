package com.xprox.sentinel.service.vpn
import com.xprox.sentinel.service.pairing.TetheringScanner
import com.xprox.sentinel.service.xray.XrayProcessManager
import com.xprox.sentinel.config.model.LocalProxyCredentials

import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val RELOAD_TAG = "VpnManagerService"

/**
 * Dynamic VPN/Xray configuration reload and post-connect speed, public-IP, and ping telemetry helpers.
 */
internal fun VpnManagerService.startSpeedMonitorInternal() {
    speedMonitorJob?.cancel()
    var lastShowSpeed = XrayProfilePersistence.loadShowSpeedInNotification(this)
    var lastNotifUpdateTime = 0L
    var lastSpeedText: String? = null
    speedMonitorJob = VpnSpeedMonitor.start(serviceScope, VpnManagerService._isRunningFlow) { speedText ->
        VpnManagerService._speedFlow.value = speedText
        val showSpeed = XrayProfilePersistence.loadShowSpeedInNotification(this)
        val now = System.currentTimeMillis()

        // Only update notification every 5+ seconds if speed changed, to eliminate SystemUI alarm thrashing
        if (showSpeed) {
            if ((now - lastNotifUpdateTime > 5000L && speedText != lastSpeedText) || !lastShowSpeed) {
                refreshVpnNotification(speedText)
                lastSpeedText = speedText
                lastNotifUpdateTime = now
            }
        } else if (lastShowSpeed) {
            // Reset once to standard static notification when toggled off
            refreshVpnNotification("")
            lastSpeedText = null
            lastNotifUpdateTime = now
        }
        lastShowSpeed = showSpeed
    }
}

internal fun VpnManagerService.launchPostConnectProbes(
    creds: LocalProxyCredentials,
    cancelExistingPingJob: Boolean = false
) {
    val entryTarget = resolveEntryTargetProfile()
    val probeBlock: suspend CoroutineScope.() -> Unit = {
        // Task 1: Fetch public IP address through SOCKS5 proxy tunnel once using DNS-free endpoints
        launch {
            delay(1500)
            val port = creds.port
            if (port > 0) {
                for (attempt in 1..4) {
                    val ip = VpnNetworkHelper.suspendFetchPublicIp(
                        socksPort = port,
                        username = creds.username,
                        token = creds.token
                    )
                    if (ip != null) {
                        VpnManagerService._publicIpFlow.value = ip
                        break
                    }
                    if (!VpnManagerService._isRunningFlow.value) break
                    delay(3000)
                }
            }
        }

        // Task 2: Latency ping measurement with socket protection & DNS-free IP connection once
        launch {
            delay(1500)
            VpnNetworkHelper.measureProfilePing(entryTarget, VpnManagerService._pingMsFlow) { socket ->
                protect(socket)
            }
        }
    }

    if (cancelExistingPingJob) {
        pingJob?.cancel()
        pingJob = serviceScope.launch(block = probeBlock)
    } else {
        serviceScope.launch(block = probeBlock)
    }
}

internal fun VpnManagerService.reloadVpnConfigInternal(forceNewPort: Boolean = false) {
    if (!VpnManagerService._isRunningFlow.value) return
    try {
        Log.i(
            RELOAD_TAG,
            "Reloading VPN and Xray config dynamically for profile: ${VpnManagerService.selectedProfile.name} (${VpnManagerService.selectedProfile.id})..."
        )
        val prevAllowedApps = VpnManagerService.allowedAppsList
        val prevBypassMode = VpnManagerService.isBypassMode
        VpnManagerService.loadRoutingRules(this)
        if (VpnManagerService.allowedAppsList != prevAllowedApps || VpnManagerService.isBypassMode != prevBypassMode) {
            Log.i(
                RELOAD_TAG,
                "App split tunneling changed (bypass=${VpnManagerService.isBypassMode}, apps=${VpnManagerService.allowedAppsList.size}); recreating TUN interface."
            )
            stopVpnInternal()
            startVpnForegroundCompat()
            startVpnInternal()
            return
        }

        VpnManagerService.isChainModeActive = XrayProfilePersistence.loadChainEnabled(this)
        VpnManagerService.activeChainProfiles = if (VpnManagerService.isChainModeActive) {
            XrayProfilePersistence.resolveChainProfiles(this)
        } else {
            emptyList()
        }

        val isMultiHop = VpnManagerService.isChainModeActive && VpnManagerService.activeChainProfiles.size >= 2
        val newEntryProfile = VpnManagerService.activeChainProfiles.firstOrNull()
        val canReuseEntry = isMultiHop &&
            !forceNewPort &&
            newEntryProfile != null &&
            activeEntryCredentials != null &&
            activeEntryProfile == newEntryProfile &&
            XrayProcessManager.isEntryProcessRunning() &&
            XrayConfigManager.getEntryConfigFile(this).exists()

        // Pre-resolve server hostname for entry node (runs off Main thread via scheduleReload)
        resolvedServerIp = preResolveEntryHostname(resolveEntryTargetProfile().address)

        // 1. Re-compile secure configuration file with fresh cryptographically secure credentials
        val currentPort = VpnManagerService._activeCredentials.value?.port ?: 0
        val runningEntryPort = if (canReuseEntry) activeEntryCredentials?.port else null
        val creds = XrayConfigManager.generateSecureCredentials(
            excludePorts = setOfNotNull(
                currentPort.takeIf { it > 0 },
                runningEntryPort?.takeIf { it > 0 }
            )
        )
        VpnManagerService._activeCredentials.value = creds
        VpnManagerService._activePortFlow.value = creds.port

        registerLocalProxyAuthenticator(creds)

        val tetherIps = TetheringScanner.getActiveTetheringIps()
        VpnManagerService._activeTetheringIps.value = tetherIps
        val (lanHttpPort, lanSocksPort, lanCreds) = resolveLanSessionConfig(
            forceNewPort = forceNewPort,
            preserveExistingPorts = true,
            primaryLocalPort = creds.port
        )

        val (configFile, entryConfigFile) = compileActiveConfigurations(
            creds = creds,
            lanHttpPort = lanHttpPort,
            lanSocksPort = lanSocksPort,
            lanCreds = lanCreds,
            tetherIps = tetherIps,
            reuseEntryCreds = if (canReuseEntry) activeEntryCredentials else null
        )

        // 2. Restart native Xray core subprocess on active raw FD without revoking VPN interface
        if (!VpnManagerService._isRunningFlow.value) return
        if (XrayProcessManager.isInstalled(this) && activeRawFd != -1) {
            val tunFdSnapshot = if (activeRawFd == 0) vpnInterface?.fileDescriptor else null
            if (activeRawFd == 0 && (tunFdSnapshot == null || !tunFdSnapshot.valid())) {
                Log.e(RELOAD_TAG, "Aborting native Xray core reload: TUN file descriptor is null or invalid")
            } else {
                val isReloadMultiHop = entryConfigFile != null
                val restarted = if (canReuseEntry && isReloadMultiHop) {
                    VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
                        phase = VpnPhase.STARTING_EXIT,
                        isMultiHop = true,
                        stageNumber = 2,
                        totalStages = 2
                    )
                    Log.i(RELOAD_TAG, "Reusing healthy EntryCore (Hop 1 unchanged); restarting MainCore seamlessly on Raw FD: $activeRawFd")
                    XrayProcessManager.startMainProcess(
                        context = this,
                        configFilePath = configFile.absolutePath,
                        tunFd = activeRawFd,
                        tunFileDescriptor = tunFdSnapshot,
                        keepEntryProcess = true
                    )
                } else {
                    VpnManagerService._connectionStatusFlow.value = if (isReloadMultiHop) {
                        VpnConnectionStatus(
                            phase = VpnPhase.VERIFYING_ENTRY,
                            isMultiHop = true,
                            stageNumber = 1,
                            totalStages = 2
                        )
                    } else {
                        VpnConnectionStatus(
                            phase = VpnPhase.STARTING_EXIT,
                            isMultiHop = false,
                            stageNumber = 1,
                            totalStages = 1
                        )
                    }
                    Log.i(RELOAD_TAG, "Restarting native Xray core dynamically using Raw FD: $activeRawFd (entry: ${entryConfigFile?.name})")
                    XrayProcessManager.startProcess(
                        context = this,
                        configFilePath = configFile.absolutePath,
                        tunFd = activeRawFd,
                        entryConfigFilePath = entryConfigFile?.absolutePath,
                        tunFileDescriptor = tunFdSnapshot,
                        nextHop = if (isReloadMultiHop) resolveSecondChainHopTarget() else null,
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
                        },
                        onStage2Starting = {
                            VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
                                phase = VpnPhase.STARTING_EXIT,
                                isMultiHop = isReloadMultiHop,
                                stageNumber = if (isReloadMultiHop) 2 else 1,
                                totalStages = if (isReloadMultiHop) 2 else 1
                            )
                        }
                    )
                }
                if (restarted) {
                    VpnManagerService._activeLanSharingCompiled.value = computeLanSharingCompiled(lanHttpPort, lanSocksPort)
                    VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
                        phase = VpnPhase.CONNECTED,
                        isMultiHop = isReloadMultiHop,
                        stageNumber = if (isReloadMultiHop) 2 else 1,
                        totalStages = if (isReloadMultiHop) 2 else 1
                    )
                    Log.i(RELOAD_TAG, "Native Xray core successfully restarted for profile: ${VpnManagerService.selectedProfile.name}")
                } else {
                    val reason = XrayProcessManager.lastEntryFailureReason ?: "Failed to reload Xray core"
                    Log.e(RELOAD_TAG, "Native Xray core failed to restart during reload for profile: ${VpnManagerService.selectedProfile.name} ($reason). Tearing down VPN.")
                    VpnManagerService._connectionStatusFlow.value = VpnConnectionStatus(
                        phase = VpnPhase.ERROR,
                        isMultiHop = isReloadMultiHop,
                        stageNumber = 1,
                        totalStages = if (isReloadMultiHop) 2 else 1,
                        errorMessage = reason
                    )
                    stopVpnInternal(preserveErrorStatus = true)
                    stopSelf()
                    return
                }
            }

            VpnManagerService._publicIpFlow.value = null
            VpnManagerService._pingMsFlow.value = null
            launchPostConnectProbes(creds = creds, cancelExistingPingJob = false)
        } else {
            Log.w(RELOAD_TAG, "Cannot reload dynamically: Xray not installed or active raw FD is invalid")
        }

        if (VpnManagerService._isRunningFlow.value) {
            val currentSpeedText = if (XrayProfilePersistence.loadShowSpeedInNotification(this)) {
                VpnManagerService._speedFlow.value
            } else {
                ""
            }
            refreshVpnNotification(currentSpeedText)
        }
    } catch (e: Exception) {
        Log.e(RELOAD_TAG, "Failed to reload VPN config dynamically", e)
    }
}
