package com.xprox.sentinel.ui.screens.profiles

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.core.models.RoutingPreset
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun SmartRoutingPanel(
    context: Context,
    corePresets: List<RoutingPreset>,
    presetStates: Map<String, Pair<Boolean, QuickAction>>,
    onPresetCheckedChange: (presetId: String, checked: Boolean) -> Unit,
    onPresetActionSelect: (presetId: String, action: QuickAction) -> Unit,
    onConfigChanged: () -> Unit
) {
    val c = SentinelTheme.colors
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (isRu) {
                    "⚡ АТОМАРНЫЕ ПРАВИЛА МАРШРУТИЗАЦИИ (SENTINEL-CORE)"
                } else {
                    "⚡ ATOMIC ROUTING PRESETS (SENTINEL-CORE)"
                },
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = c.primary,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
        }

        item {
            GlobalSniffingCard(
                context = context,
                isRu = isRu,
                onConfigChanged = onConfigChanged
            )
        }

        items(
            items = corePresets,
            key = { it.id },
            contentType = { "routing_preset_card" }
        ) { preset ->
            val state = presetStates[preset.id]
            val isRuleChecked = state?.first ?: (preset.id == "ip_checkers")
            val ruleAction = state?.second ?: QuickAction.DIRECT

            val badge = when (preset.id) {
                "ru" -> "GEOSITE / GEOIP: RU"
                "bittorrent" -> "P2P / TRACKERS"
                "ads" -> "ADBLOCK CATEGORY"
                "ip_checkers" -> "IP LOOKUP SERVICES"
                "lan" -> "192.168.X.X / 10.X.X.X"
                "quic" -> "HTTP/2 FALLBACK (ANTI-DPI)"
                "cn" -> "GEOSITE / GEOIP: CN"
                "us" -> "GEOIP: US"
                else -> "${preset.id.uppercase()} RULE"
            }

            RoutingPresetCard(
                title = preset.name,
                description = preset.description,
                badgeText = badge,
                isChecked = isRuleChecked,
                action = ruleAction,
                onCheckedChange = { checked -> onPresetCheckedChange(preset.id, checked) },
                onActionSelect = { act -> onPresetActionSelect(preset.id, act) }
            )
        }
    }
}
