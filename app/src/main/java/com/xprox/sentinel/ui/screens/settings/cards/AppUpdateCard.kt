package com.xprox.sentinel.ui.screens.settings.cards

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.updater.AppUpdateManager
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.launch

@Composable
fun AppUpdateCard(
    modifier: Modifier = Modifier,
    onOpenUpdateDetails: () -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val c = SentinelTheme.colors

    val hasUpdate by AppUpdateManager.hasUpdate.collectAsState()
    val latestVersion by AppUpdateManager.latestVersion.collectAsState()
    val isChecking by AppUpdateManager.isChecking.collectAsState()
    val statusMsg by AppUpdateManager.statusMessage.collectAsState()

    val iconTint = if (hasUpdate) c.danger else c.primary

    SentinelCard(
        modifier = modifier.fillMaxWidth(),
        isHighlighted = hasUpdate,
        highlightColor = if (hasUpdate) c.danger else c.primary
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(SentinelTheme.shapes.sm))
                            .background(iconTint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hasUpdate) Icons.Default.SystemUpdate else Icons.Default.CloudDownload,
                            contentDescription = "Update",
                            tint = iconTint,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isRu) "Обновление приложения" else "App Update",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textPrimary,
                                fontFamily = FontFamily.Monospace
                            )
                            if (hasUpdate) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(c.danger),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "!",
                                        color = c.onPrimary,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isRu) "Текущая версия: v${AppUpdateManager.CURRENT_VERSION}" else "Current version: v${AppUpdateManager.CURRENT_VERSION}",
                            fontSize = 11.sp,
                            color = c.textMuted,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                SentinelBadge(
                    text = if (hasUpdate) "v$latestVersion" else (if (isRu) "Актуально" else "Up to date"),
                    tone = if (hasUpdate) SentinelTone.Danger else SentinelTone.Success
                )
            }

            AnimatedVisibility(visible = hasUpdate) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                ) {
                    Surface(
                        color = c.dangerContainer,
                        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
                        border = BorderStroke(1.dp, c.danger.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isRu) "Доступна новая сборка Sentinel v$latestVersion на GitHub." else "A new Sentinel v$latestVersion release is available on GitHub.",
                            fontSize = 11.5.sp,
                            color = c.danger,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    SentinelButton(
                        text = if (isRu) "Обновить до v$latestVersion" else "Update to v$latestVersion",
                        onClick = onOpenUpdateDetails,
                        variant = SentinelButtonVariant.Primary,
                        leadingIcon = Icons.Default.SystemUpdate,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = statusMsg,
                    fontSize = 10.sp,
                    color = c.textMuted,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(SentinelTheme.shapes.xs))
                        .clickable(enabled = !isChecking) {
                            coroutineScope.launch { AppUpdateManager.checkForUpdates(force = true) }
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Check",
                        tint = if (isChecking) c.textMuted else c.secondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRu) "Проверить" else "Check",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isChecking) c.textMuted else c.secondary,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
