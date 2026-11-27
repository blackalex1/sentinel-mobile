package com.xprox.sentinel.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.VpnService
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xprox.sentinel.MainActivity
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.XrayProfilePersistence
import com.xprox.sentinel.config.parser.ProxyLinkParser
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.ThreatDetectionManager
import com.xprox.sentinel.service.VpnManagerService
import com.xprox.sentinel.service.XrayProcessManager
import com.xprox.sentinel.theme.CardBorder
import com.xprox.sentinel.theme.DarkBg
import com.xprox.sentinel.theme.DarkCard
import com.xprox.sentinel.theme.TextGray
import com.xprox.sentinel.ui.components.DashboardRadarButton
import com.xprox.sentinel.ui.components.ServerProfileDialog
import com.xprox.sentinel.ui.screens.dashboard.ActiveProfileBox
import com.xprox.sentinel.ui.screens.dashboard.DashboardVpnChainSection
import com.xprox.sentinel.ui.screens.dashboard.DisconnectConfirmDialog
import com.xprox.sentinel.ui.screens.dashboard.DownloadRequiredDialog
import com.xprox.sentinel.ui.screens.dashboard.ManualConnectionsBlock
import com.xprox.sentinel.ui.screens.dashboard.ProfileActionsHeader
import com.xprox.sentinel.ui.screens.dashboard.SentinelBrandHeader
import com.xprox.sentinel.ui.screens.dashboard.applyImportedProfiles
import com.xprox.sentinel.ui.screens.dashboard.createAndSelectDirectProfile
import com.xprox.sentinel.ui.screens.dashboard.emptyDefaultProfile
import com.xprox.sentinel.ui.screens.dashboard.measureProfileTcpPingAsync
import com.xprox.sentinel.ui.screens.dashboard.reloadVpnConfigIfRunning
import com.xprox.sentinel.ui.screens.dashboard.resolveActiveOrFallbackProfile
import com.xprox.sentinel.ui.screens.dashboard.saveEditedProfileAndSync
import com.xprox.sentinel.ui.screens.dashboard.startVpnService
import com.xprox.sentinel.ui.screens.dashboard.stopVpnService

@Composable
fun DashboardScreen(onNavigateToSettings: () -> Unit = {}) {
    val context = LocalContext.current
    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val isRunning by VpnManagerService.isRunningFlow.collectAsState()
    val connectionStatus by VpnManagerService.connectionStatusFlow.collectAsState()
    val activePort by VpnManagerService.activePortFlow.collectAsState()

    var profiles by remember { mutableStateOf<List<XrayConfigManager.ServerProfile>>(emptyList()) }
    var activeProfile by remember { mutableStateOf(VpnManagerService.selectedProfile) }
    var profilePings by remember { mutableStateOf<Map<String, Int?>>(emptyMap()) }
    var pingingProfiles by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val coroutineScope = rememberCoroutineScope()
    var showEditDialog by remember { mutableStateOf(false) }
    var editingProfile by remember { mutableStateOf<XrayConfigManager.ServerProfile?>(null) }
    val pingMs by VpnManagerService.pingMsFlow.collectAsState()
    val publicIp by VpnManagerService.publicIpFlow.collectAsState()
    val connectionSpeed by VpnManagerService.speedFlow.collectAsState()
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    var isChainEnabled by remember { mutableStateOf(false) }
    var chainProfiles by remember { mutableStateOf<List<XrayConfigManager.ServerProfile>>(emptyList()) }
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

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(Unit) {
        XrayProfilePersistence.updatesFlow.collect {
            profiles = XrayProfilePersistence.loadProfiles(context)
            isChainEnabled = XrayProfilePersistence.loadChainEnabled(context)
            chainProfiles = XrayProfilePersistence.resolveChainProfiles(context)

            val selected = XrayProfilePersistence.resolveActiveProfile(context)
            if (selected != null) {
                if (activeProfile.id != selected.id || activeProfile.name != selected.name || activeProfile.address != selected.address) {
                    activeProfile = selected
                    VpnManagerService.selectedProfile = selected
                }
            } else if (activeProfile.address.isNotEmpty()) {
                val empty = emptyDefaultProfile()
                activeProfile = empty
                VpnManagerService.selectedProfile = empty
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                profiles = XrayProfilePersistence.loadProfiles(context)
                isChainEnabled = XrayProfilePersistence.loadChainEnabled(context)
                chainProfiles = XrayProfilePersistence.resolveChainProfiles(context)

                val selected = XrayProfilePersistence.resolveActiveProfile(context)
                if (selected != null) {
                    activeProfile = selected
                    VpnManagerService.selectedProfile = selected
                    VpnManagerService.measureProfilePing(selected)
                    VpnManagerService.fetchPublicIp(socksPort = if (isRunning) activePort else 0)
                } else {
                    VpnManagerService.fetchPublicIp(socksPort = 0)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var isFirstLoad by remember { mutableStateOf(true) }
    LaunchedEffect(activeProfile) {
        if (isFirstLoad) {
            isFirstLoad = false
        } else {
            reloadVpnConfigIfRunning(context, isRunning, activeProfile.id)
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
                profiles = updated
                activeProfile = nextActive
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

    val pingProfile: (XrayConfigManager.ServerProfile) -> Unit = { profile ->
        measureProfileTcpPingAsync(
            profile = profile,
            coroutineScope = coroutineScope,
            onStart = { pingingProfiles = pingingProfiles + (profile.id to true) },
            onComplete = { measured ->
                profilePings = profilePings + (profile.id to measured)
                pingingProfiles = pingingProfiles + (profile.id to false)
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SentinelBrandHeader(isRunning = isRunning)

        DashboardRadarButton(
            isRunning = isRunning,
            connectionStatus = connectionStatus,
            pingMs = pingMs,
            publicIp = publicIp,
            speedText = connectionSpeed,
            hasProfile = activeProfile.address.isNotEmpty() || activeProfile.type.uppercase() == "DIRECT" || (isChainEnabled && chainProfiles.size >= 2),
            onPingClick = {
                if (activeProfile.type.uppercase() != "DIRECT" && activeProfile.address.isNotEmpty()) {
                    VpnManagerService.measureProfilePing(activeProfile)
                    VpnManagerService.fetchPublicIp(socksPort = if (isRunning) activePort else 0)
                } else if (activeProfile.type.uppercase() == "DIRECT") {
                    VpnManagerService.fetchPublicIp(socksPort = if (isRunning) activePort else 0)
                }
            },
            onClick = {
                if (connectionStatus.phase.isConnecting) {
                    stopVpnService(context)
                    return@DashboardRadarButton
                }
                val isDirect = activeProfile.type.uppercase() == "DIRECT"
                val hasValidChain = isChainEnabled && chainProfiles.size >= 2
                if (!isDirect && !hasValidChain && (activeProfile.address.isEmpty() || activeProfile.uuid.isEmpty())) {
                    Toast.makeText(context, LanguageManager.getString("configure_profile_toast"), Toast.LENGTH_LONG).show()
                    return@DashboardRadarButton
                }
                if (!XrayProcessManager.isInstalled(context)) {
                    showDownloadDialog = true
                    return@DashboardRadarButton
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

        ActiveProfileBox(
            activeProfile = activeProfile,
            isRunning = isRunning,
            isChainActive = isChainEnabled,
            chainProfiles = chainProfiles
        )

        DashboardVpnChainSection(
            context = context,
            profiles = profiles,
            subNamesMap = emptyMap(),
            isRunning = isRunning,
            isChainEnabled = isChainEnabled,
            chainProfiles = chainProfiles,
            showChainServerPicker = showChainServerPicker,
            chainPickingIndex = chainPickingIndex,
            onChainEnabledChanged = { isChainEnabled = it },
            onChainProfilesChanged = { chainProfiles = it },
            onShowPickerChanged = { showChainServerPicker = it },
            onPickingIndexChanged = { chainPickingIndex = it }
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            ProfileActionsHeader(
                onImportClipboard = {
                    val clipData = sysClipboard?.primaryClip
                    val clipText = if (clipData != null && clipData.itemCount > 0) {
                        clipData.getItemAt(0).coerceToText(context)?.toString()
                    } else null
                    if (clipText.isNullOrEmpty()) {
                        Toast.makeText(context, LanguageManager.getString("clipboard_empty"), Toast.LENGTH_SHORT).show()
                    } else {
                        val lines = clipText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                        applyImportedProfiles(context, profiles, lines)?.let { (u, a) ->
                            profiles = u
                            activeProfile = a
                        }
                    }
                },
                onAddProfile = {
                    editingProfile = null
                    showEditDialog = true
                },
                onAddDirectProfile = {
                    val directName = if (isRu) "Анализ трафика" else "Traffic Analysis"
                    val (updated, directProfile) = createAndSelectDirectProfile(context, profiles, directName)
                    profiles = updated
                    activeProfile = directProfile
                },
                onFeedClick = {},
                showFeed = false,
                showAddDirect = !profiles.any { it.type.uppercase() == "DIRECT" }
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (profiles.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = DarkCard),
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = string("no_profile_warning"),
                            fontSize = 11.sp,
                            color = TextGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ManualConnectionsBlock(
                        manualProfiles = profiles,
                        activeProfile = activeProfile,
                        pingingProfiles = pingingProfiles,
                        profilePings = profilePings,
                        isRu = isRu,
                        onSelect = { profile ->
                            val previousId = activeProfile.id
                            activeProfile = profile
                            VpnManagerService.selectedProfile = profile
                            XrayProfilePersistence.setSelectedProfileId(context, profile.id)
                            VpnManagerService.measureProfilePing(profile)
                            if (previousId != profile.id) {
                                reloadVpnConfigIfRunning(context, isRunning, profile.id)
                            }
                        },
                        onEdit = { profile ->
                            editingProfile = profile
                            showEditDialog = true
                        },
                        onDelete = { profile ->
                            val updatedList = profiles.filter { it.id != profile.id }
                            profiles = updatedList
                            XrayProfilePersistence.saveProfiles(context, updatedList)
                            if (profile.id == activeProfile.id) {
                                activeProfile = resolveActiveOrFallbackProfile(context, updatedList)
                            }
                            Toast.makeText(context, "Profile deleted.", Toast.LENGTH_SHORT).show()
                        },
                        onClone = { profile ->
                            val cloned = profile.copy(
                                id = java.util.UUID.randomUUID().toString(),
                                name = "${profile.name} (Copy)"
                            )
                            val updatedList = profiles.toMutableList()
                            val index = updatedList.indexOfFirst { it.id == profile.id }
                            if (index != -1) updatedList.add(index + 1, cloned) else updatedList.add(cloned)
                            profiles = updatedList
                            XrayProfilePersistence.saveProfiles(context, updatedList)
                            Toast.makeText(context, "Соединение клонировано: ${cloned.name}", Toast.LENGTH_SHORT).show()
                        },
                        onExport = { profile ->
                            if (profile.type.uppercase() == "DIRECT") {
                                Toast.makeText(context, LanguageManager.getString("direct_export_error"), Toast.LENGTH_SHORT).show()
                            } else {
                                val link = ProxyLinkParser.export(profile)
                                sysClipboard?.setPrimaryClip(ClipData.newPlainText("Proxy Link", link))
                                val protocol = profile.type.uppercase()
                                Toast.makeText(
                                    context,
                                    if (LanguageManager.currentLanguage.value.code == "ru") "Ссылка $protocol скопирована!" else "$protocol link copied!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onPing = pingProfile,
                        onPingAll = { profiles.forEach { pingProfile(it) } }
                    )
                }
            }
        }
    }
}
