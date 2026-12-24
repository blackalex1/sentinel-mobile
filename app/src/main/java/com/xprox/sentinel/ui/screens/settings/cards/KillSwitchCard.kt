package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelToggleRow
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun KillSwitchCard(context: Context) {
    var isKillSwitch by remember { mutableStateOf(XrayProfilePersistence.loadKillSwitch(context)) }

    SentinelCard {
        SentinelToggleRow(
            title = string("kill_switch_title"),
            subtitle = string("kill_switch_desc"),
            checked = isKillSwitch,
            onCheckedChange = { checked ->
                isKillSwitch = checked
                XrayProfilePersistence.saveKillSwitch(context, checked)
            },
            accentColor = SentinelTheme.colors.primary
        )
    }
}
