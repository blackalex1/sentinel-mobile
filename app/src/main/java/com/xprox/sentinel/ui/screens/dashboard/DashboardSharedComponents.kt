package com.xprox.sentinel.ui.screens.dashboard
import com.xprox.sentinel.config.model.ServerProfile

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController.reloadConfigIfRunning as reloadVpnConfigIfRunning
import com.xprox.sentinel.ui.components.DashboardRadarButton
import com.xprox.sentinel.ui.components.chain.ChainServerPickerDialog
import com.xprox.sentinel.ui.components.chain.VpnChainCard
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

/**
 * Isolated telemetry observer around [DashboardRadarButton] so periodic speed ticks
 * and ping/IP updates recompose only this row instead of the entire Dashboard LazyColumn.
 */
@Composable
internal fun DashboardRadarSection(
    isRunning: Boolean,
    hasProfile: Boolean,
    onRefreshTelemetry: () -> Unit,
    onRadarClick: (isConnecting: Boolean) -> Unit
) {
    val connectionStatus by VpnManagerService.connectionStatusFlow.collectAsState()
    val pingMs by VpnManagerService.pingMsFlow.collectAsState()
    val publicIp by VpnManagerService.publicIpFlow.collectAsState()
    val connectionSpeed by VpnManagerService.speedFlow.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dashboard.connect_btn"),
        contentAlignment = Alignment.Center
    ) {
        DashboardRadarButton(
            isRunning = isRunning,
            connectionStatus = connectionStatus,
            pingMs = pingMs,
            publicIp = publicIp,
            speedText = connectionSpeed,
            hasProfile = hasProfile,
            onPingClick = onRefreshTelemetry,
            onClick = { onRadarClick(connectionStatus.phase.isConnecting) }
        )
    }
}

@Composable
internal fun SentinelBrandHeader(isRunning: Boolean) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    if (isObsidian) {
        SentinelCard(
            modifier = Modifier.fillMaxWidth(),
            isHighlighted = isRunning,
            highlightColor = if (isRunning) c.success else null,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val emblemShape = RoundedCornerShape(shapes.md)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(emblemShape)
                            .background(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        lerp(c.primary, Color.White, 0.08f),
                                        lerp(c.primary, Color.Black, 0.16f)
                                    )
                                ),
                                shape = emblemShape
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = "Sentinel",
                            tint = c.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "Sentinel",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = c.textPrimary,
                            letterSpacing = (-0.2).sp
                        )
                        Text(
                            text = if (isRu) "Защищённый туннель" else "Secure Tunnel Core",
                            fontSize = 11.sp,
                            color = c.textDim
                        )
                    }
                }

                SentinelBadge(
                    text = if (isRu) {
                        if (isRunning) "ЗАЩИТА" else "ГОТОВ"
                    } else {
                        if (isRunning) "ACTIVE" else "READY"
                    },
                    tone = if (isRunning) SentinelTone.Success else SentinelTone.Primary,
                    showDot = true,
                    isPill = true
                )
            }
        }
    } else {
        Surface(
            color = c.bgSurface,
            shape = RoundedCornerShape(shapes.md),
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(if (isRunning) c.success else c.secondary, CircleShape)
                )
                Spacer(modifier = Modifier.width(9.dp))

                Text(
                    text = "SENTINEL",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = c.textPrimary,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.4.sp
                )
                Spacer(modifier = Modifier.width(6.dp))

                SentinelBadge(
                    text = "MOBILE",
                    tone = SentinelTone.Primary
                )
            }
        }
    }
}

@Composable
internal fun DashboardVpnChainSection(
    context: Context,
    profiles: List<ServerProfile>,
    subNamesMap: Map<String, String>,
    isRunning: Boolean,
    isChainEnabled: Boolean,
    chainProfiles: List<ServerProfile>,
    showChainServerPicker: Boolean,
    chainPickingIndex: Int?,
    onChainEnabledChanged: (Boolean) -> Unit,
    onChainProfilesChanged: (List<ServerProfile>) -> Unit,
    onShowPickerChanged: (Boolean) -> Unit,
    onPickingIndexChanged: (Int?) -> Unit
) {
    if (showChainServerPicker) {
        ChainServerPickerDialog(
            title = if (chainPickingIndex == null) {
                "ДОБАВИТЬ УЗЕЛ В ЦЕПОЧКУ"
            } else {
                "СМЕНИТЬ УЗЕЛ ${chainPickingIndex + 1}"
            },
            profiles = profiles,
            subscriptionNames = subNamesMap,
            onDismiss = { onShowPickerChanged(false) },
            onSelectProfile = { selected ->
                val list = chainProfiles.toMutableList()
                val idx = chainPickingIndex
                if (idx != null && idx in list.indices) {
                    list[idx] = selected
                } else {
                    list.add(selected)
                }
                onChainProfilesChanged(list)
                XrayProfilePersistence.saveChainProfileIds(context, list.map { it.id })
                onShowPickerChanged(false)
                reloadVpnConfigIfRunning(context, isRunning && isChainEnabled)
            }
        )
    }

    fun updateChainList(updated: List<ServerProfile>) {
        onChainProfilesChanged(updated)
        XrayProfilePersistence.saveChainProfileIds(context, updated.map { it.id })
        reloadVpnConfigIfRunning(context, isRunning && isChainEnabled)
    }

    VpnChainCard(
        isChainEnabled = isChainEnabled,
        chainProfiles = chainProfiles,
        subscriptionNames = subNamesMap,
        onToggleChain = { enabled ->
            onChainEnabledChanged(enabled)
            XrayProfilePersistence.saveChainEnabled(context, enabled)
            if (enabled && chainProfiles.size < 2) {
                val validProxies = profiles.filter { it.type.uppercase() != "DIRECT" && it.address.isNotEmpty() }
                if (validProxies.size >= 2) {
                    val initial = listOf(validProxies[0], validProxies[1])
                    onChainProfilesChanged(initial)
                    XrayProfilePersistence.saveChainProfileIds(context, initial.map { it.id })
                }
            }
            reloadVpnConfigIfRunning(context, isRunning)
        },
        onAddNodeClick = {
            onPickingIndexChanged(null)
            onShowPickerChanged(true)
        },
        onChangeNodeClick = { idx ->
            onPickingIndexChanged(idx)
            onShowPickerChanged(true)
        },
        onMoveUp = { idx ->
            if (idx > 0 && idx < chainProfiles.size) {
                val list = chainProfiles.toMutableList()
                val temp = list[idx]
                list[idx] = list[idx - 1]
                list[idx - 1] = temp
                updateChainList(list)
            }
        },
        onMoveDown = { idx ->
            if (idx >= 0 && idx < chainProfiles.size - 1) {
                val list = chainProfiles.toMutableList()
                val temp = list[idx]
                list[idx] = list[idx + 1]
                list[idx + 1] = temp
                updateChainList(list)
            }
        },
        onDeleteNode = { idx ->
            if (chainProfiles.size > 2 && idx in chainProfiles.indices) {
                val list = chainProfiles.toMutableList()
                list.removeAt(idx)
                updateChainList(list)
            }
        }
    )
}
