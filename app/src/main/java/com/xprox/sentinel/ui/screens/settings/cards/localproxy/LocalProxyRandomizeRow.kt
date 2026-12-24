package com.xprox.sentinel.ui.screens.settings.cards.localproxy

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.components.SentinelToggleRow
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LocalProxyRandomizeRow(
    isRandomizeEnabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    SentinelToggleRow(
        title = if (isRu) "Рандомизировать при каждом запуске" else "Randomize on every launch",
        subtitle = if (isRu) {
            "Генерировать новый случайный порт и пароль при каждом старте VPN"
        } else {
            "Generate a new random port and password every time the VPN starts"
        },
        checked = isRandomizeEnabled,
        onCheckedChange = onCheckedChange,
        accentColor = SentinelTheme.colors.secondary,
        modifier = modifier
    )
}
