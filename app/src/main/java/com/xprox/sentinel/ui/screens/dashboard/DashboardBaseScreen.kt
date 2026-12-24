package com.xprox.sentinel.ui.screens.dashboard
import com.xprox.sentinel.config.model.ServerProfile

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.net.VpnService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xprox.sentinel.MainActivity
import com.xprox.sentinel.config.ProfileActionsHelper.saveEditedProfileAndSync
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController.startVpn as startVpnService
import com.xprox.sentinel.service.vpn.VpnServiceController.stopVpn as stopVpnService
import com.xprox.sentinel.service.xray.XrayProcessManager
import com.xprox.sentinel.ui.components.ServerProfileDialog
import com.xprox.sentinel.ui.components.profile.ProfileCardActions
import com.xprox.sentinel.ui.designsystem.components.SentinelBackground

@Composable
internal fun DashboardBaseScreen(
    profiles: List<ServerProfile>,
    onProfilesChanged: (List<ServerProfile>) -> Unit,
    activeProfile: ServerProfile,
    onActiveProfileChanged: (ServerProfile) -> Unit,
    subNamesMap: Map<String, String>,
    showFeed: Boolean,
    directProfileName: String,
    parseClipboardLines: (String) -> List<String>,
    onNavigateToSettings: () -> Unit,
    onFeedClick: () -> Unit = {},
    onUpdatesCollected: () -> Unit = {},
    onResumeSync: () -> Unit = {},
    profilesSection: LazyListScope.(
        isRunning: Boolean,
        pingingProfiles: Map<String, Boolean>,
        profilePings: Map<String, Int?>,
        profileActions: ProfileCardActions,
        onPingBatch: (List<ServerProfile>) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val vm: DashboardViewModel = viewModel()
    val sysClipboard = remember(context) {
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    }
    val isRunning by VpnManagerService.isRunningFlow.collectAsState()
    val activePort by VpnManagerService.activePortFlow.collectAsState()

    val profilePings by vm.profilePings.collectAsState()
    val pingingProfiles by vm.pingingProfiles.collectAsState()
    val isChainEnabled by vm.isChainEnabled.collectAsState()
    val chainProfiles by vm.chainProfiles.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<ServerProfile?>(null) }
    var showChainServerPicker by remember { mutableStateOf(false) }
    var chainPickingIndex by remember { mutableStateOf<Int?>(null) }
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showDisconnectConfirmDialog by remember { mutableStateOf(false) }
    val triggerDisconnectConfirm by MainActivity.showDisconnectConfirmFlow.collectAsState()

    LaunchedEffect(triggerDisconnectConfirm) {
        if (triggerDisconnectConfirm) {
            showDisconnectConfirmDialog = true
            MainActivity.showDisconnectConfirmFlow.value = false
        }
    }

    val syncSelectedAndChain: (Boolean) -> Unit = { triggerNetworkChecks ->
        vm.syncSelectedAndChain(
            context = context,
            activeProfile = activeProfile,
            isRunning = isRunning,
            activePort = activePort,
            triggerNetworkChecks = triggerNetworkChecks,
            onProfilesLoaded = onProfilesChanged,
            onActiveProfileResolved = onActiveProfileChanged
        )
    }

    LaunchedEffect(Unit) {
        com.xprox.sentinel.config.persistence.XrayProfilePersistence.updatesFlow.collect {
            syncSelectedAndChain(false)
            onUpdatesCollected()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncSelectedAndChain(true)
                onResumeSync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var isFirstLoad by remember { mutableStateOf(true) }
    LaunchedEffect(activeProfile) {
        val oldId = VpnManagerService.selectedProfile.id
        VpnManagerService.selectedProfile = activeProfile
        if (isFirstLoad) {
            isFirstLoad = false
        } else if (oldId != activeProfile.id) {
            vm.reloadVpnIfActive(context, isRunning, activeProfile.id)
        }
    }

    val vpnPrepareLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            startVpnService(context)
        }
    }

    if (showEditDialog) {
        ServerProfileDialog(
            profile = editingProfile,
            onDismiss = { showEditDialog = false },
            onConfirm = { profile ->
                val (updated, nextActive) = saveEditedProfileAndSync(
                    context = context,
                    profiles = profiles,
                    activeProfile = activeProfile,
                    editingProfile = editingProfile,
                    savedProfile = profile
                )
                onProfilesChanged(updated)
                onActiveProfileChanged(nextActive)
                showEditDialog = false
            }
        )
    }

    if (showDownloadDialog) {
        DownloadRequiredDialog(
            onDismiss = { showDownloadDialog = false },
            onConfirm = {
                showDownloadDialog = false
                onNavigateToSettings()
            }
        )
    }

    if (showDisconnectConfirmDialog) {
        DisconnectConfirmDialog(
            onDismiss = { showDisconnectConfirmDialog = false },
            onConfirm = {
                showDisconnectConfirmDialog = false
                stopVpnService(context)
            }
        )
    }

    val pingProfile: (ServerProfile) -> Unit = remember(vm) { vm::pingProfile }
    val pingBatch: (List<ServerProfile>) -> Unit = remember(vm) { vm::pingBatch }
    val handleEditProfile: (ServerProfile) -> Unit = remember {
        { profile ->
            editingProfile = profile
            showEditDialog = true
        }
    }
    val profileActions = rememberDashboardProfileActions(
        context = context,
        sysClipboard = sysClipboard,
        profiles = profiles,
        activeProfile = activeProfile,
        isRunning = isRunning,
        onProfilesChanged = onProfilesChanged,
        onActiveProfileChanged = onActiveProfileChanged,
        onEditProfile = handleEditProfile,
        onPingProfile = pingProfile
    )

    SentinelBackground(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "brand_header", contentType = "brand_header") {
                SentinelBrandHeader(isRunning = isRunning)
            }

            item(key = "radar_button", contentType = "radar_button") {
                val hasValidChain = isChainEnabled && chainProfiles.size >= 2
                val hasProfile = activeProfile.address.isNotEmpty() ||
                    activeProfile.type.uppercase() == "DIRECT" ||
                    hasValidChain

                DashboardRadarSection(
                    isRunning = isRunning,
                    hasProfile = hasProfile,
                    onRefreshTelemetry = { vm.refreshActiveTelemetry(activeProfile, isRunning, activePort) },
                    onRadarClick = { isConnecting ->
                        if (isConnecting) {
                            stopVpnService(context)
                            return@DashboardRadarSection
                        }
                        val isDirect = activeProfile.type.uppercase() == "DIRECT"
                        if (!isDirect && !hasValidChain && (activeProfile.address.isEmpty() || activeProfile.uuid.isEmpty())) {
                            Toast.makeText(context, LanguageManager.getString("configure_profile_toast"), Toast.LENGTH_LONG).show()
                            return@DashboardRadarSection
                        }
                        if (!XrayProcessManager.isInstalled(context)) {
                            showDownloadDialog = true
                            return@DashboardRadarSection
                        }
                        if (isRunning) {
                            if (ThreatDetectionManager.isAnyAppCapturingPcap()) {
                                showDisconnectConfirmDialog = true
                            } else {
                                stopVpnService(context)
                            }
                        } else {
                            val intent = VpnService.prepare(context)
                            if (intent != null) vpnPrepareLauncher.launch(intent) else startVpnService(context)
                        }
                    }
                )
            }

            item(key = "active_profile", contentType = "active_profile") {
                ActiveProfileBox(
                    activeProfile = activeProfile,
                    isRunning = isRunning,
                    isChainActive = isChainEnabled,
                    chainProfiles = chainProfiles,
                    subNamesMap = subNamesMap
                )
            }

            item(key = "vpn_chain", contentType = "vpn_chain") {
                DashboardVpnChainSection(
                    context = context,
                    profiles = profiles,
                    subNamesMap = subNamesMap,
                    isRunning = isRunning,
                    isChainEnabled = isChainEnabled,
                    chainProfiles = chainProfiles,
                    showChainServerPicker = showChainServerPicker,
                    chainPickingIndex = chainPickingIndex,
                    onChainEnabledChanged = vm::setChainEnabled,
                    onChainProfilesChanged = vm::setChainProfiles,
                    onShowPickerChanged = { showChainServerPicker = it },
                    onPickingIndexChanged = { chainPickingIndex = it }
                )
            }

            item(key = "profiles_actions", contentType = "actions_header") {
                ProfileActionsHeader(
                    onImportClipboard = {
                        val clipData = sysClipboard?.primaryClip
                        val clipText = if (clipData != null && clipData.itemCount > 0) {
                            clipData.getItemAt(0).coerceToText(context)?.toString()
                        } else null
                        if (clipText.isNullOrEmpty()) {
                            Toast.makeText(context, LanguageManager.getString("clipboard_empty"), Toast.LENGTH_SHORT).show()
                        } else {
                            ProfileUiActions.applyImportedProfiles(context, profiles, parseClipboardLines(clipText))?.let { (u, a) ->
                                onProfilesChanged(u)
                                onActiveProfileChanged(a)
                            }
                        }
                    },
                    onAddProfile = {
                        editingProfile = null
                        showEditDialog = true
                    },
                    onAddDirectProfile = {
                        val (updated, directProfile) = ProfileUiActions.createAndSelectDirectProfile(context, profiles, directProfileName)
                        onProfilesChanged(updated)
                        onActiveProfileChanged(directProfile)
                    },
                    onFeedClick = onFeedClick,
                    showFeed = showFeed,
                    showAddDirect = !profiles.any { it.type.uppercase() == "DIRECT" }
                )
            }

            profilesSection(
                isRunning,
                pingingProfiles,
                profilePings,
                profileActions,
                pingBatch
            )

            item(key = "bottom_spacer", contentType = "spacer") {
                Spacer(modifier = Modifier.height(64.dp))
            }
        }
    }
}
