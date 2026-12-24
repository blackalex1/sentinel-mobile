package com.xprox.sentinel.ui.screens.settings.cards.lansharing

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelToggleRow
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LanSharingSwitches(
    context: Context,
    isHttpEnabled: Boolean,
    onHttpChanged: (Boolean) -> Unit,
    isSocksEnabled: Boolean,
    onSocksChanged: (Boolean) -> Unit,
    isAuthEnabled: Boolean,
    onAuthChanged: (Boolean) -> Unit,
    isRandomizeEnabled: Boolean,
    onRandomizeChanged: (Boolean) -> Unit
) {
    val c = SentinelTheme.colors

    SentinelToggleRow(
        title = string("lan_enable_http"),
        subtitle = string("lan_enable_http_desc"),
        checked = isHttpEnabled,
        onCheckedChange = { checked ->
            if (!checked && !isSocksEnabled) {
                Toast.makeText(
                    context,
                    if (LanguageManager.currentLanguage.value.code == "ru") {
                        "Пожалуйста, оставьте активным хотя бы один протокол"
                    } else {
                        "Please keep at least one protocol active"
                    },
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                onHttpChanged(checked)
            }
        },
        accentColor = c.secondary
    )

    Spacer(modifier = Modifier.height(8.dp))

    SentinelToggleRow(
        title = string("lan_enable_socks"),
        subtitle = string("lan_enable_socks_desc"),
        checked = isSocksEnabled,
        onCheckedChange = { checked ->
            if (!checked && !isHttpEnabled) {
                Toast.makeText(
                    context,
                    if (LanguageManager.currentLanguage.value.code == "ru") {
                        "Пожалуйста, оставьте активным хотя бы один протокол"
                    } else {
                        "Please keep at least one protocol active"
                    },
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                onSocksChanged(checked)
            }
        },
        accentColor = c.secondary
    )

    Spacer(modifier = Modifier.height(8.dp))
    HorizontalDivider(color = c.border.copy(alpha = 0.4f), thickness = 0.5.dp)
    Spacer(modifier = Modifier.height(8.dp))

    SentinelToggleRow(
        title = string("lan_sharing_auth_title"),
        subtitle = string("lan_sharing_auth_desc"),
        checked = isAuthEnabled,
        onCheckedChange = onAuthChanged,
        accentColor = c.secondary
    )

    Spacer(modifier = Modifier.height(8.dp))

    SentinelToggleRow(
        title = if (LanguageManager.currentLanguage.value.code == "ru") {
            "Рандомизировать при каждом запуске"
        } else {
            "Randomize on every launch"
        },
        subtitle = if (LanguageManager.currentLanguage.value.code == "ru") {
            "Генерировать новый случайный порт и пароль при каждом старте VPN"
        } else {
            "Generate a new random port and password every time the VPN starts"
        },
        checked = isRandomizeEnabled,
        onCheckedChange = onRandomizeChanged,
        accentColor = c.secondary
    )
}
