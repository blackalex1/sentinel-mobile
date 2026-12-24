package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.components.SentinelSegmentedTabs
import com.xprox.sentinel.ui.designsystem.components.SentinelTabItem
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LanguageSelectorCard(context: Context) {
    val currentLang by LanguageManager.currentLanguage.collectAsState()
    val languages = LanguageManager.Language.entries
    val tabs = languages.map { SentinelTabItem(it.code, it.displayName) }

    SentinelCard {
        SentinelSectionHeader(
            title = string("lang_card_title"),
            subtitle = string("lang_card_desc"),
            accentColor = SentinelTheme.colors.primary
        )
        Spacer(modifier = Modifier.height(12.dp))
        SentinelSegmentedTabs(
            tabs = tabs,
            selectedIndex = languages.indexOf(currentLang).coerceAtLeast(0),
            onSelect = { idx ->
                LanguageManager.setLanguage(context, languages[idx])
            },
            accentColor = SentinelTheme.colors.primary
        )
    }
}
