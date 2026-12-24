package com.xprox.sentinel.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation3.runtime.NavKey
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.pairing.SentinelPairingManager
import com.xprox.sentinel.service.updater.AppUpdateManager
import com.xprox.sentinel.ui.designsystem.components.LocalSentinelBackgroundProvided
import com.xprox.sentinel.ui.designsystem.components.SentinelBackground
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelDialog
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import com.xprox.sentinel.ui.screens.DashboardScreen
import com.xprox.sentinel.ui.screens.ProfilesScreen
import com.xprox.sentinel.ui.screens.SettingsScreen
import com.xprox.sentinel.ui.screens.TrafficLogsScreen

sealed class Tab(val id: String, val key: String, val icon: ImageVector) {
    object Dashboard : Tab("dashboard", "tab_dashboard", Icons.Default.Home)
    object Profiles : Tab("profiles", "tab_profiles", Icons.Default.Info)
    object Logs : Tab("logs", "tab_logs", Icons.AutoMirrored.Filled.List)
    object Settings : Tab("settings", "tab_settings", Icons.Default.Settings)
}

@Composable
fun MainScreen(
    onItemClick: (NavKey) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf<Tab>(Tab.Dashboard) }
    val activePairingRequest by SentinelPairingManager.activePairingRequest.collectAsState()
    val hasAppUpdate by AppUpdateManager.hasUpdate.collectAsState()
    val c = SentinelTheme.colors

    SentinelBackground {
        CompositionLocalProvider(LocalSentinelBackgroundProvided provides true) {
            Scaffold(
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = 8.dp, top = 2.dp)
                ) {
                    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
                    val dockShape = RoundedCornerShape(SentinelTheme.shapes.xl)
                    Surface(
                        color = c.bgSurfaceGlass,
                        shape = dockShape,
                        border = BorderStroke(1.dp, if (isObsidian) c.shellBorderHighlight else c.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .clip(dockShape)
                            .then(
                                if (isObsidian) {
                                    Modifier.drawWithContent {
                                        drawContent()
                                        val strokePx = 1.dp.toPx()
                                        drawLine(
                                            brush = Brush.horizontalGradient(
                                                listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent)
                                            ),
                                            start = Offset(0f, strokePx),
                                            end = Offset(size.width, strokePx),
                                            strokeWidth = strokePx
                                        )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val tabs = listOf(Tab.Dashboard, Tab.Profiles, Tab.Logs, Tab.Settings)
                            tabs.forEach { tab ->
                                val isSelected = selectedTab == tab
                                val iconTint by animateColorAsState(
                                    targetValue = when {
                                        isSelected && isObsidian -> c.accent
                                        isSelected -> c.primary
                                        else -> c.textMuted
                                    },
                                    label = "iconTint"
                                )
                                val labelTint by animateColorAsState(
                                    targetValue = when {
                                        isSelected && isObsidian -> c.textPrimary
                                        isSelected -> c.primary
                                        else -> c.textMuted
                                    },
                                    label = "labelTint"
                                )
                                val bgPillColor by animateColorAsState(
                                    targetValue = if (isSelected) {
                                        c.primary.copy(alpha = if (isObsidian) 0.18f else 0.16f)
                                    } else {
                                        Color.Transparent
                                    },
                                    label = "bgPillColor"
                                )
                                val tabShape = RoundedCornerShape(SentinelTheme.shapes.md)

                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("nav.tab.${tab.id}")
                                        .padding(vertical = 1.dp, horizontal = 2.dp)
                                        .clip(tabShape)
                                        .background(bgPillColor, tabShape)
                                        .then(
                                            if (isSelected && isObsidian) {
                                                Modifier.border(1.dp, c.borderHighlight, tabShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null
                                        ) { selectedTab = tab }
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = string(tab.key),
                                            tint = iconTint,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = string(tab.key),
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = labelTint,
                                            maxLines = 1,
                                            softWrap = false,
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    if (tab == Tab.Settings && hasAppUpdate) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 4.dp, end = 10.dp)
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
                            }
                        }
                    }
                }
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    Tab.Dashboard -> DashboardScreen(onNavigateToSettings = { selectedTab = Tab.Settings })
                    Tab.Profiles -> ProfilesScreen()
                    Tab.Logs -> TrafficLogsScreen()
                    Tab.Settings -> SettingsScreen()
                }
            }
        }
        }

        activePairingRequest?.let { req ->
            SentinelDialog(
                onDismissRequest = { SentinelPairingManager.rejectCurrent() },
                accentColor = c.primary
            ) {
                Text(
                    text = "ЗАПРОС НА СОПРЯЖЕНИЕ",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.primary,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Компьютер '${req.clientName}' запрашивает защищенное подключение к VPN и передачу настроек прокси.",
                    fontSize = 13.sp,
                    color = c.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = c.bgSurfaceElevated,
                    shape = RoundedCornerShape(SentinelTheme.shapes.md),
                    border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "КОД ПОДТВЕРЖДЕНИЯ",
                            fontSize = 10.sp,
                            color = c.textMuted,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = req.pinCode,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.secondary,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 4.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SentinelButton(
                        text = "ОТКЛОНИТЬ",
                        onClick = { SentinelPairingManager.rejectCurrent() },
                        variant = SentinelButtonVariant.Ghost,
                        modifier = Modifier.weight(1f)
                    )
                    SentinelButton(
                        text = "РАЗРЕШИТЬ",
                        onClick = { SentinelPairingManager.approveCurrent() },
                        variant = SentinelButtonVariant.Success,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
