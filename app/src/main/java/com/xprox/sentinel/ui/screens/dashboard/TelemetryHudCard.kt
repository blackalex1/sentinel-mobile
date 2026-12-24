package com.xprox.sentinel.ui.screens.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
fun TelemetryHudCard(
    isRunning: Boolean,
    speedText: String,
    isRu: Boolean
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    AnimatedVisibility(
        visible = isRunning && speedText.isNotEmpty(),
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val c = SentinelTheme.colors
        val shapes = SentinelTheme.shapes
        val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
        val cellContainer = if (isObsidian) c.bgInput else c.bgSurfaceElevated
        val cellBorder = if (isObsidian) c.shellBorder else c.border
        val speeds = speedText.split("|")
        val downSpeed = speeds.getOrNull(0)?.trim()?.removePrefix("↓")?.trim() ?: "0.0 B/s"
        val upSpeed = speeds.getOrNull(1)?.trim()?.removePrefix("↑")?.trim() ?: "0.0 B/s"

        SentinelCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (isObsidian) c.shellBorderHighlight else c.secondary.copy(alpha = 0.35f),
            contentPadding = PaddingValues(14.dp)
        ) {
            SentinelSectionHeader(
                title = if (isRu) "АКТИВНАЯ ТЕЛЕМЕТРИЯ СЕТИ" else "LIVE NETWORK TELEMETRY",
                accentColor = if (isObsidian) c.accent else c.primary
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = cellContainer,
                    shape = RoundedCornerShape(shapes.md),
                    border = BorderStroke(1.dp, cellBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isRu) "ЗАГРУЗКА" else "DOWNLOAD",
                            fontSize = 9.sp,
                            color = c.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Down",
                                tint = c.success,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = downSpeed,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Surface(
                    color = cellContainer,
                    shape = RoundedCornerShape(shapes.md),
                    border = BorderStroke(1.dp, cellBorder),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isRu) "ОТДАЧА" else "UPLOAD",
                            fontSize = 9.sp,
                            color = c.textMuted,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Up",
                                tint = c.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = upSpeed,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = c.textPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}
