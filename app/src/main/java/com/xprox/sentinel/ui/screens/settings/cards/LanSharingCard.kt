package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.pairing.TetheringScanner
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.HotspotToggleOutcome
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.LanSharingActiveIpsBox
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.LanSharingController
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.LanSharingCredentialsBox
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.LanSharingInstructionsBox
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.LanSharingProxyUrlsBox
import com.xprox.sentinel.ui.screens.settings.cards.lansharing.LanSharingSwitches
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSwitch
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.delay

@Composable
fun LanSharingCard(context: Context) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    var isEnabled by remember { mutableStateOf(XrayProfilePersistence.loadLanSharing(context)) }
    var isAuthEnabled by remember { mutableStateOf(XrayProfilePersistence.loadLanSharingAuth(context)) }
    var isHttpEnabled by remember { mutableStateOf(XrayProfilePersistence.loadLanSharingHttp(context)) }
    var isSocksEnabled by remember { mutableStateOf(XrayProfilePersistence.loadLanSharingSocks(context)) }
    var isRandomizeEnabled by remember { mutableStateOf(XrayProfilePersistence.loadLanSharingRandomize(context)) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val activeTetherIps by VpnManagerService.activeTetheringIps.collectAsState()
    val activeLanCreds by VpnManagerService.activeLanCredentials.collectAsState()
    val lanHttpPort by VpnManagerService.activeLanHttpPort.collectAsState()
    val lanSocksPort by VpnManagerService.activeLanSocksPort.collectAsState()
    val activeClient by XrayProfilePersistence.activeHotspotSessionClient.collectAsState()
    val isVpnActive by VpnManagerService.isRunningFlow.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    val currentIsEnabled by rememberUpdatedState(isEnabled)
    val currentActiveClient by rememberUpdatedState(activeClient)

    val displayUsername = remember(isVpnActive, activeLanCreds, isRandomizeEnabled, refreshTrigger) {
        if (isVpnActive && activeLanCreds != null) {
            activeLanCreds!!.username
        } else if (isRandomizeEnabled) {
            "sentinel_random"
        } else {
            XrayProfilePersistence.loadLanSharingUsername(context)
        }
    }

    val displayPassword = remember(isVpnActive, activeLanCreds, isRandomizeEnabled, refreshTrigger) {
        if (isVpnActive && activeLanCreds != null) {
            activeLanCreds!!.token
        } else if (isRandomizeEnabled) {
            "••••••••"
        } else {
            XrayProfilePersistence.loadLanSharingPassword(context)
        }
    }

    val displayHttpPort = remember(isVpnActive, lanHttpPort, isRandomizeEnabled, refreshTrigger) {
        if (isVpnActive) {
            lanHttpPort
        } else if (isRandomizeEnabled) {
            0
        } else {
            XrayProfilePersistence.loadLanSharingHttpPort(context)
        }
    }

    val displaySocksPort = remember(isVpnActive, lanSocksPort, isRandomizeEnabled, refreshTrigger) {
        if (isVpnActive) {
            lanSocksPort
        } else if (isRandomizeEnabled) {
            0
        } else {
            XrayProfilePersistence.loadLanSharingSocksPort(context)
        }
    }

    val notifyTunnelChange: (Context) -> Unit = { ctx ->
        LanSharingController.restartTunnelWithFeedback(
            ctx = ctx,
            isVpnActive = VpnManagerService.isRunningFlow.value,
            scope = coroutineScope
        )
    }

    LaunchedEffect(context) {
        XrayProfilePersistence.updatesFlow.collect {
            isEnabled = XrayProfilePersistence.loadLanSharing(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context) {
        val receiver = LanSharingController.registerWifiApReceiver(context) { ctx, state ->
            LanSharingController.recordWifiApState(state)
            when (state) {
                TetheringScanner.WIFI_AP_STATE_DISABLED,
                TetheringScanner.WIFI_AP_STATE_FAILED -> {
                    if (currentIsEnabled &&
                        currentActiveClient.isNullOrEmpty() &&
                        !TetheringScanner.isNonWifiTetheringActive()
                    ) {
                        isEnabled = false
                        XrayProfilePersistence.saveLanSharing(ctx, false)
                        VpnManagerService.refreshTetheringIps()
                        notifyTunnelChange(ctx)
                    }
                }
                TetheringScanner.WIFI_AP_STATE_ENABLED -> {
                    if (LanSharingController.hasPendingHotspotActivation()) {
                        resumeTick++
                    }
                }
            }
        }
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(Unit) {
        if (isEnabled &&
            !LanSharingController.hasPendingHotspotActivation() &&
            activeClient.isNullOrEmpty() &&
            !LanSharingController.isHotspotActive(context)
        ) {
            isEnabled = false
            XrayProfilePersistence.saveLanSharing(context, false)
            notifyTunnelChange(context)
        }
    }

    LaunchedEffect(resumeTick) {
        if (resumeTick <= 0) return@LaunchedEffect
        if (LanSharingController.hasPendingHotspotActivation()) {
            val activated = LanSharingController.awaitHotspotActivationOnResume(context)
            LanSharingController.clearPendingHotspotActivation()
            if (activated) {
                isEnabled = true
                XrayProfilePersistence.saveLanSharing(context, true)
                VpnManagerService.refreshTetheringIps()
                notifyTunnelChange(context)
                LanSharingController.showHotspotEnabledToast(context)
            } else {
                isEnabled = false
                XrayProfilePersistence.saveLanSharing(context, false)
                LanSharingController.showHotspotNotEnabledToast(context)
            }
        } else if (isEnabled &&
            activeClient.isNullOrEmpty() &&
            !LanSharingController.isHotspotActive(context)
        ) {
            isEnabled = false
            XrayProfilePersistence.saveLanSharing(context, false)
            notifyTunnelChange(context)
        } else if (isEnabled && VpnManagerService.isRunningFlow.value && activeTetherIps.isEmpty()) {
            VpnManagerService.refreshTetheringIps()
        }
    }

    LaunchedEffect(isEnabled) {
        if (!isEnabled) return@LaunchedEffect
        while (true) {
            delay(2000)
            if (currentActiveClient.isNullOrEmpty() && !LanSharingController.isHotspotActive(context)) {
                isEnabled = false
                XrayProfilePersistence.saveLanSharing(context, false)
                notifyTunnelChange(context)
                break
            } else if (VpnManagerService.isRunningFlow.value && VpnManagerService.activeTetheringIps.value.isEmpty()) {
                VpnManagerService.refreshTetheringIps()
            }
        }
    }

    SentinelCard(
        isHighlighted = isEnabled,
        highlightColor = c.secondary,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = string("lan_sharing_card_title"),
                    fontSize = 14.sp,
                    color = c.textPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = string("lan_sharing_card_desc"),
                    fontSize = 11.sp,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (!activeClient.isNullOrEmpty()) {
                    SentinelBadge(
                        text = "ПК подключен: $activeClient",
                        tone = SentinelTone.Success,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
            SentinelSwitch(
                checked = isEnabled,
                accentColor = c.secondary,
                onCheckedChange = { checked ->
                    when (
                        LanSharingController.handleMainToggle(
                            checked = checked,
                            isHotspotCurrentlyActive = { LanSharingController.isHotspotActive(context) }
                        )
                    ) {
                        HotspotToggleOutcome.Enabled -> {
                            isEnabled = true
                            XrayProfilePersistence.saveLanSharing(context, true)
                            VpnManagerService.refreshTetheringIps()
                            notifyTunnelChange(context)
                        }
                        HotspotToggleOutcome.Disabled -> {
                            isEnabled = false
                            XrayProfilePersistence.saveLanSharing(context, false)
                            notifyTunnelChange(context)
                        }
                        HotspotToggleOutcome.RedirectToSettings -> {
                            isEnabled = false
                            XrayProfilePersistence.saveLanSharing(context, false)
                            LanSharingController.showHotspotRequiredToast(context)
                            if (!LanSharingController.openHotspotSettings(context)) {
                                LanSharingController.clearPendingHotspotActivation()
                            }
                        }
                    }
                }
            )
        }

        AnimatedVisibility(
            visible = isEnabled,
            enter = expandVertically(),
            exit = shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            ) {
                HorizontalDivider(color = c.border, thickness = 0.5.dp)
                Spacer(modifier = Modifier.height(12.dp))

                LanSharingSwitches(
                    context = context,
                    isHttpEnabled = isHttpEnabled,
                    onHttpChanged = { checked ->
                        isHttpEnabled = checked
                        XrayProfilePersistence.saveLanSharingHttp(context, checked)
                        notifyTunnelChange(context)
                    },
                    isSocksEnabled = isSocksEnabled,
                    onSocksChanged = { checked ->
                        isSocksEnabled = checked
                        XrayProfilePersistence.saveLanSharingSocks(context, checked)
                        notifyTunnelChange(context)
                    },
                    isAuthEnabled = isAuthEnabled,
                    onAuthChanged = { checked ->
                        isAuthEnabled = checked
                        XrayProfilePersistence.saveLanSharingAuth(context, checked)
                        notifyTunnelChange(context)
                    },
                    isRandomizeEnabled = isRandomizeEnabled,
                    onRandomizeChanged = { checked ->
                        isRandomizeEnabled = checked
                        XrayProfilePersistence.saveLanSharingRandomize(context, checked)
                        notifyTunnelChange(context)
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                LanSharingActiveIpsBox(context, isVpnActive, activeTetherIps)

                LanSharingCredentialsBox(
                    context = context,
                    isAuthEnabled = isAuthEnabled,
                    isRandomizeEnabled = isRandomizeEnabled,
                    displayUsername = displayUsername,
                    displayPassword = displayPassword,
                    onRegenerateClick = {
                        LanSharingController.regenerateRandomCredentials(context, isVpnActive, coroutineScope) {
                            refreshTrigger++
                        }
                    }
                )

                LanSharingProxyUrlsBox(
                    context = context,
                    isVpnActive = isVpnActive,
                    activeTetherIps = activeTetherIps,
                    isHttpEnabled = isHttpEnabled,
                    isSocksEnabled = isSocksEnabled,
                    isAuthEnabled = isAuthEnabled,
                    displayUsername = displayUsername,
                    displayPassword = displayPassword,
                    displayHttpPort = displayHttpPort,
                    displaySocksPort = displaySocksPort
                )

                Surface(
                    color = c.bgElevated,
                    shape = RoundedCornerShape(shapes.sm),
                    border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = string("binding_stealth"),
                        fontSize = 9.5.sp,
                        color = c.secondary,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                LanSharingInstructionsBox(
                    isVpnActive = isVpnActive,
                    activeTetherIps = activeTetherIps,
                    isHttpEnabled = isHttpEnabled,
                    displayHttpPort = displayHttpPort,
                    displaySocksPort = displaySocksPort
                )
            }
        }
    }
}
