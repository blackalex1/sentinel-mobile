package com.xprox.sentinel.ui.components.chain
import com.xprox.sentinel.config.model.ServerProfile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSwitch
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun VpnChainCard(
    isChainEnabled: Boolean,
    chainProfiles: List<ServerProfile>,
    subscriptionNames: Map<String, String> = emptyMap(),
    onToggleChain: (Boolean) -> Unit,
    onAddNodeClick: () -> Unit,
    onChangeNodeClick: (index: Int) -> Unit,
    onMoveUp: (index: Int) -> Unit,
    onMoveDown: (index: Int) -> Unit,
    onDeleteNode: (index: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    SentinelCard(
        isHighlighted = isChainEnabled,
        highlightColor = if (isChainEnabled) c.primary else null,
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                if (isChainEnabled) c.primary.copy(alpha = 0.2f) else c.bgSurfaceElevated,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = "VPN Chain",
                            tint = if (isChainEnabled) c.primary else c.textMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "VPN-ЦЕПОЧКА (MULTI-HOP)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isChainEnabled) c.textPrimary else c.textMuted,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp
                            )
                            if (isChainEnabled) {
                                SentinelBadge(
                                    text = "${chainProfiles.size} ХОПА",
                                    tone = SentinelTone.Success
                                )
                            }
                        }
                        Text(
                            text = if (isChainEnabled) {
                                "Трафик дважды зашифрован через каскад узлов"
                            } else {
                                "Выключено: подключение через один узел"
                            },
                            fontSize = 10.5.sp,
                            color = c.textSecondary
                        )
                    }
                }

                SentinelSwitch(
                    checked = isChainEnabled,
                    onCheckedChange = onToggleChain,
                    accentColor = c.primary
                )
            }

            AnimatedVisibility(
                visible = isChainEnabled,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = c.border, thickness = 0.8.dp)

                    if (chainProfiles.size < 2) {
                        Surface(
                            color = c.warningContainer,
                            shape = RoundedCornerShape(SentinelTheme.shapes.sm),
                            border = BorderStroke(0.8.dp, c.warning.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = c.warning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Для работы цепочки выберите минимум 2 сервера (Входной и Выходной).",
                                    fontSize = 11.sp,
                                    color = c.textPrimary
                                )
                            }
                        }
                    }

                    if (chainProfiles.size >= 2) {
                        ChainRibbonFlow(chainProfiles = chainProfiles)
                    }

                    chainProfiles.forEachIndexed { index, profile ->
                        val isEntry = index == 0
                        val isExit = index == chainProfiles.size - 1
                        val roleBadge = when {
                            isEntry -> "1. ВХОД (ENTRY)"
                            isExit -> "${index + 1}. ВЫХОД (EXIT)"
                            else -> "${index + 1}. РЕЛЕ (HOP ${index + 1})"
                        }
                        val roleColor = when {
                            isEntry -> c.secondary
                            isExit -> c.success
                            else -> c.primary
                        }

                        ChainNodeRow(
                            index = index,
                            totalCount = chainProfiles.size,
                            profile = profile,
                            roleBadge = roleBadge,
                            roleColor = roleColor,
                            subscriptionName = profile.groupId?.let { subscriptionNames[it] },
                            onMoveUp = { onMoveUp(index) },
                            onMoveDown = { onMoveDown(index) },
                            onChange = { onChangeNodeClick(index) },
                            onDelete = { onDeleteNode(index) }
                        )
                    }

                    SentinelButton(
                        text = if (chainProfiles.isEmpty()) "ВЫБРАТЬ ВХОДНОЙ СЕРВЕР" else "ДОБАВИТЬ УЗЕЛ В ЦЕПОЧКУ",
                        onClick = onAddNodeClick,
                        variant = SentinelButtonVariant.Secondary,
                        size = SentinelButtonSize.Medium,
                        leadingIcon = Icons.Default.Add,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ChainRibbonFlow(chainProfiles: List<ServerProfile>) {
    val c = SentinelTheme.colors
    Surface(
        color = c.bgElevated,
        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
        border = BorderStroke(0.6.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            chainProfiles.forEachIndexed { i, p ->
                val color = when {
                    i == 0 -> c.secondary
                    i == chainProfiles.size - 1 -> c.success
                    else -> c.primary
                }
                Text(
                    text = p.name.take(12),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                if (i < chainProfiles.size - 1) {
                    Text(
                        text = "➔",
                        fontSize = 11.sp,
                        color = c.textMuted,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChainNodeRow(
    index: Int,
    totalCount: Int,
    profile: ServerProfile,
    roleBadge: String,
    roleColor: Color,
    subscriptionName: String?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onChange: () -> Unit,
    onDelete: () -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    Surface(
        color = c.bgSurfaceElevated,
        shape = RoundedCornerShape(shapes.sm),
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onChange() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = roleColor.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(SentinelTheme.shapes.xs),
                        border = BorderStroke(0.6.dp, roleColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = roleBadge,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = roleColor,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }

                    if (!subscriptionName.isNullOrEmpty()) {
                        SentinelBadge(
                            text = subscriptionName,
                            tone = SentinelTone.Primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = profile.name.ifEmpty { "Без названия" },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = "${profile.type.uppercase()} • ${profile.address}:${profile.port}",
                    fontSize = 10.sp,
                    color = c.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                val nodeWarning = when {
                    profile.fullJsonConfig.isNotEmpty() -> "RAW JSON в цепочке не используется"
                    index > 0 && (profile.type.equals("WIREGUARD", ignoreCase = true) || profile.type.equals("WG", ignoreCase = true)) ->
                        "WireGuard на выходе (Hop ${index + 1}) нестабилен поверх прокси"
                    else -> null
                }
                if (nodeWarning != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = nodeWarning,
                        fontSize = 9.sp,
                        color = c.warning,
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (index > 0) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Move Up",
                            tint = c.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (index < totalCount - 1) {
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Move Down",
                            tint = c.textMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (totalCount > 2) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = c.danger,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
