package com.xprox.sentinel.ui.components.radar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.vpn.VpnConnectionStatus
import com.xprox.sentinel.service.vpn.VpnPhase
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
internal fun RadarStatusPillAndStages(
    isRunning: Boolean,
    isConnecting: Boolean,
    isError: Boolean,
    connectionStatus: VpnConnectionStatus
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val statusColor = when {
        isRunning -> c.success
        connectionStatus.phase == VpnPhase.STARTING_EXIT -> c.secondary
        isConnecting -> c.warning
        isError -> c.danger
        else -> if (isObsidian) c.accent else c.primary
    }
    val statusText = when {
        isRunning -> string("shield_active")
        connectionStatus.phase == VpnPhase.PREPARING -> string("connecting_preparing")
        connectionStatus.phase == VpnPhase.VERIFYING_ENTRY -> string("stage_verifying_entry")
        connectionStatus.phase == VpnPhase.STARTING_EXIT -> if (connectionStatus.isMultiHop) {
            string("stage_starting_exit")
        } else {
            string("connecting")
        }
        isError -> string("connection_failed")
        else -> string("disconnected")
    }

    Surface(
        color = statusColor.copy(alpha = if (isObsidian) 0.15f else 0.14f),
        shape = if (isObsidian) CircleShape else RoundedCornerShape(shapes.sm),
        border = BorderStroke(1.dp, statusColor.copy(alpha = if (isObsidian) 0.34f else 0.42f)),
        modifier = Modifier.padding(horizontal = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isObsidian && (isRunning || isConnecting)) {
                    Canvas(modifier = Modifier.size(12.dp)) {
                        drawCircle(color = statusColor.copy(alpha = 0.28f))
                    }
                }
                Canvas(modifier = Modifier.size(6.dp)) {
                    drawCircle(color = statusColor)
                }
            }
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = statusText,
                fontSize = 11.sp,
                fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
                color = if (isRunning || isConnecting || isError) statusColor else c.textSecondary,
                fontFamily = if (isObsidian) FontFamily.SansSerif else FontFamily.Monospace,
                letterSpacing = if (isObsidian) 0.2.sp else 0.8.sp,
                maxLines = 1,
                softWrap = false
            )
        }
    }

    val detailText = connectionStatus.formatStageDetail(isRu)
    AnimatedVisibility(
        visible = isConnecting || (isError && detailText.isNotEmpty()),
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Surface(
            color = statusColor.copy(alpha = 0.08f),
            shape = RoundedCornerShape(shapes.sm),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (connectionStatus.isMultiHop && isConnecting) {
                    val stage1Done = connectionStatus.phase == VpnPhase.STARTING_EXIT
                    val stage1Active = connectionStatus.phase == VpnPhase.VERIFYING_ENTRY
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isRu) {
                                if (stage1Done) "✓ 1. ВХОД (DIRECT)" else "● 1. ВХОД (DIRECT)"
                            } else {
                                if (stage1Done) "✓ 1. ENTRY (DIRECT)" else "● 1. ENTRY (DIRECT)"
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = when {
                                stage1Done -> c.success
                                stage1Active -> c.warning
                                else -> c.textMuted
                            }
                        )
                        Text(
                            text = "→",
                            fontSize = 10.sp,
                            color = c.textMuted,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = if (isRu) {
                                if (stage1Done) "● 2. ВЫХОД (TUN)" else "○ 2. ВЫХОД (TUN)"
                            } else {
                                if (stage1Done) "● 2. EXIT (TUN)" else "○ 2. EXIT (TUN)"
                            },
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (stage1Done) c.secondary else c.textMuted
                        )
                    }
                }

                if (detailText.isNotEmpty()) {
                    Text(
                        text = detailText,
                        fontSize = 10.5.sp,
                        color = if (isError) c.danger else c.textPrimary.copy(alpha = 0.88f),
                        fontFamily = FontFamily.Monospace,
                        textAlign = TextAlign.Center
                    )
                }

                if (isConnecting) {
                    Text(
                        text = if (isRu) "Нажмите на радар для отмены" else "Tap radar to cancel",
                        fontSize = 9.5.sp,
                        color = c.textMuted,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
internal fun RadarTelemetryHudCard(
    context: Context,
    sysClipboard: ClipboardManager?,
    isRunning: Boolean,
    pingMs: Int?,
    publicIp: String?,
    speedText: String,
    hasProfile: Boolean,
    isRefreshing: Boolean,
    refreshRotation: Float,
    onCopyHaptic: () -> Unit,
    onRefreshTriggered: () -> Unit,
    onPingClick: (() -> Unit)?
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val buttonWell = if (isObsidian) c.bgInput else c.bgSurfaceElevated

    SentinelCard(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        isHighlighted = isRunning,
        highlightColor = if (isRunning) c.success else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Canvas(modifier = Modifier.size(7.dp)) {
                        drawCircle(color = if (publicIp != null) c.success else c.warning)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = string("public_ip"),
                        fontSize = 11.sp,
                        color = c.textMuted,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = publicIp ?: string("checking_ip"),
                        fontSize = 13.sp,
                        color = if (publicIp != null) c.textPrimary else c.warning,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (publicIp != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(buttonWell)
                                .then(if (isObsidian) Modifier.border(1.dp, c.shellBorder, CircleShape) else Modifier)
                                .clickable {
                                    onCopyHaptic()
                                    val clip = ClipData.newPlainText("Public IP", publicIp)
                                    sysClipboard?.setPrimaryClip(clip)
                                    Toast.makeText(context, LanguageManager.getString("ip_copied"), Toast.LENGTH_SHORT).show()
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy IP",
                                tint = c.secondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    if (onPingClick != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(buttonWell)
                                .then(if (isObsidian) Modifier.border(1.dp, c.shellBorder, CircleShape) else Modifier)
                                .clickable {
                                    onRefreshTriggered()
                                    onPingClick()
                                }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh IP & Ping",
                                tint = if (isRefreshing) c.success else c.textMuted,
                                modifier = Modifier
                                    .size(14.dp)
                                    .rotate(refreshRotation)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pingColor = when {
                    pingMs == null -> c.textMuted
                    pingMs < 70 -> c.success
                    pingMs < 150 -> c.secondary
                    pingMs < 250 -> c.warning
                    else -> c.danger
                }

                Surface(
                    color = if (isObsidian) c.bgInput else pingColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(shapes.sm),
                    border = BorderStroke(1.dp, if (isObsidian) c.shellBorder else pingColor.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(if (isRunning && speedText.isNotEmpty()) 0.8f else 1f)
                        .clip(RoundedCornerShape(shapes.sm))
                        .clickable(enabled = hasProfile && onPingClick != null) {
                            onCopyHaptic()
                            onPingClick?.invoke()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "Ping",
                            tint = pingColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = when {
                                !hasProfile -> "${string("ping")}: ${string("ping_na")}"
                                pingMs != null -> "${string("ping")}: ${pingMs}ms"
                                else -> string("checking_ping")
                            },
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = pingColor,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1
                        )
                    }
                }

                if (isRunning && speedText.isNotEmpty()) {
                    Surface(
                        color = if (isObsidian) c.bgInput else c.secondary.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(shapes.sm),
                        border = BorderStroke(1.dp, if (isObsidian) c.shellBorder else c.secondary.copy(alpha = 0.30f)),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = speedText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.secondary,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}
