package com.xprox.sentinel.ui.screens
import com.xprox.sentinel.config.model.ServerProfile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.screens.dashboard.DashboardBaseScreen
import com.xprox.sentinel.ui.screens.dashboard.manualConnectionsItems

@Composable
fun DashboardScreen(onNavigateToSettings: () -> Unit = {}) {
    val c = SentinelTheme.colors
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    var profiles by remember { mutableStateOf<List<ServerProfile>>(emptyList()) }
    var activeProfile by remember { mutableStateOf(VpnManagerService.selectedProfile) }
    val onProfilesChangedStable: (List<ServerProfile>) -> Unit = remember { { profiles = it } }
    val onActiveProfileChangedStable: (ServerProfile) -> Unit = remember { { activeProfile = it } }

    DashboardBaseScreen(
        profiles = profiles,
        onProfilesChanged = onProfilesChangedStable,
        activeProfile = activeProfile,
        onActiveProfileChanged = onActiveProfileChangedStable,
        subNamesMap = emptyMap(),
        showFeed = false,
        directProfileName = if (isRu) "Анализ трафика" else "Traffic Analysis",
        parseClipboardLines = { clipText ->
            clipText.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
        },
        onNavigateToSettings = onNavigateToSettings,
        profilesSection = { _, pingingProfiles, profilePings, profileActions, pingBatch ->
            if (profiles.isEmpty()) {
                item(key = "empty_profiles", contentType = "empty_profiles") {
                    SentinelCard(
                        contentPadding = PaddingValues(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = string("no_profile_warning"),
                                fontSize = 11.sp,
                                color = c.textMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                manualConnectionsItems(
                    manualProfiles = profiles,
                    activeProfileId = activeProfile.id,
                    pingingProfiles = pingingProfiles,
                    profilePings = profilePings,
                    isRu = isRu,
                    actions = profileActions,
                    onPingAll = { pingBatch(profiles) }
                )
            }
        }
    )
}
