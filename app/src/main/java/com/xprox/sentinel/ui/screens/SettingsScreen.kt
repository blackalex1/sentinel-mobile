package com.xprox.sentinel.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.updater.AppUpdateManager
import com.xprox.sentinel.ui.screens.settings.cards.AboutAppCard
import com.xprox.sentinel.ui.screens.settings.cards.AppUpdateBottomSheet
import com.xprox.sentinel.ui.screens.settings.cards.AppUpdateCard
import com.xprox.sentinel.ui.screens.settings.cards.BatteryOptimizationCard
import com.xprox.sentinel.ui.screens.settings.cards.BlockedAppsCard
import com.xprox.sentinel.ui.screens.settings.cards.ConfigJsonViewerCard
import com.xprox.sentinel.ui.screens.settings.cards.DnsSettingsCard
import com.xprox.sentinel.ui.screens.settings.cards.KillSwitchCard
import com.xprox.sentinel.ui.screens.settings.cards.LanSharingCard
import com.xprox.sentinel.ui.screens.settings.cards.LanguageSelectorCard
import com.xprox.sentinel.ui.screens.settings.cards.LocalProxyCard
import com.xprox.sentinel.ui.screens.settings.cards.LogExportCard
import com.xprox.sentinel.ui.screens.settings.cards.NotificationSettingsCard
import com.xprox.sentinel.ui.screens.settings.cards.SecurityPolicyCard
import com.xprox.sentinel.ui.screens.settings.cards.SensitivePortsCard
import com.xprox.sentinel.ui.screens.settings.cards.XrayCoreCard
import com.xprox.sentinel.ui.designsystem.components.SentinelBackground
import com.xprox.sentinel.ui.designsystem.components.SentinelSegmentedTabs
import com.xprox.sentinel.ui.designsystem.components.SentinelTabItem
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import com.xprox.sentinel.ui.screens.settings.cards.ThemeSelectorCard

@Composable
fun SettingsScreen() {
    val context = LocalContext.current
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val isVpnActive by VpnManagerService.isRunningFlow.collectAsState()
    val scrollState = rememberScrollState()
    val c = SentinelTheme.colors

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    val hasAppUpdate by AppUpdateManager.hasUpdate.collectAsState()

    val tabs = listOf(
        SentinelTabItem(
            id = "general",
            label = if (isRu) (if (hasAppUpdate) "Основные (!)" else "Основные") else (if (hasAppUpdate) "General (!)" else "General"),
            testTag = "settings.tab.general"
        ),
        SentinelTabItem(
            id = "security",
            label = if (isRu) "Защита" else "Security",
            testTag = "settings.tab.security"
        ),
        SentinelTabItem(
            id = "system",
            label = if (isRu) "Система" else "System",
            testTag = "settings.tab.system"
        ),
        SentinelTabItem(
            id = "json",
            label = "{ } JSON",
            testTag = "settings.tab.json"
        )
    )

    SentinelBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
            Text(
                text = if (isObsidian) string("settings_title") else string("settings_title").uppercase(),
                style = if (isObsidian) SentinelTheme.typography.display else SentinelTheme.typography.headline,
                color = if (isObsidian) c.textPrimary else c.primary,
                fontFamily = if (isObsidian) SentinelTheme.typography.display.fontFamily else FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = string("settings_subtitle"),
                fontSize = 11.sp,
                color = c.textMuted
            )

            Spacer(modifier = Modifier.height(14.dp))

            SentinelSegmentedTabs(
                tabs = tabs,
                selectedIndex = selectedTabIndex,
                onSelect = { selectedTabIndex = it },
                accentColor = c.primary
            )

            Spacer(modifier = Modifier.height(16.dp))

            when (selectedTabIndex) {
                0 -> {
                    SettingsGroupLabel("01 // TUNNEL, THEME & CORE")
                    LanguageSelectorCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    ThemeSelectorCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    XrayCoreCard(context = context, isVpnActive = isVpnActive)
                    Spacer(modifier = Modifier.height(14.dp))
                    DnsSettingsCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    AppUpdateCard(onOpenUpdateDetails = { showUpdateSheet = true })
                    Spacer(modifier = Modifier.height(14.dp))
                    AboutAppCard()
                }
                1 -> {
                    SettingsGroupLabel("02 // ZERO TRUST SECURITY AUDITS")
                    KillSwitchCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    LocalProxyCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    SecurityPolicyCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    SensitivePortsCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    BlockedAppsCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    LogExportCard(context = context)
                }
                2 -> {
                    SettingsGroupLabel("03 // SYSTEM INTEGRATION & LAN")
                    BatteryOptimizationCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    NotificationSettingsCard(context = context)
                    Spacer(modifier = Modifier.height(14.dp))
                    LanSharingCard(context = context)
                }
                3 -> {
                    SettingsGroupLabel("04 // XRAY RUNTIME JSON CONFIG")
                    ConfigJsonViewerCard(context = context, isVpnActive = isVpnActive)
                }
            }

            Spacer(modifier = Modifier.height(96.dp))
        }

        if (showUpdateSheet) {
            AppUpdateBottomSheet(onDismissRequest = { showUpdateSheet = false })
        }
    }
}

@Composable
private fun SettingsGroupLabel(text: String) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    Text(
        text = text,
        fontSize = if (isObsidian) 10.5.sp else 10.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (isObsidian) c.accent else c.primary,
        letterSpacing = if (isObsidian) 1.2.sp else 1.5.sp,
        fontFamily = FontFamily.Monospace
    )
    Spacer(modifier = Modifier.height(10.dp))
}
