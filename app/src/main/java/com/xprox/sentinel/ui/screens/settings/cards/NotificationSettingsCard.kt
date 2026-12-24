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
fun NotificationSettingsCard(context: Context) {
    var showSpeed by remember { mutableStateOf(XrayProfilePersistence.loadShowSpeedInNotification(context)) }

    SentinelCard {
        SentinelToggleRow(
            title = string("show_speed_in_notification_title"),
            subtitle = string("show_speed_in_notification_desc"),
            checked = showSpeed,
            onCheckedChange = { checked ->
                showSpeed = checked
                XrayProfilePersistence.saveShowSpeedInNotification(context, checked)
            },
            accentColor = SentinelTheme.colors.primary
        )
    }
}
