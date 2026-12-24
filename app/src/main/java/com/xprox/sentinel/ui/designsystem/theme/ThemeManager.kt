package com.xprox.sentinel.ui.designsystem.theme

import android.content.Context
import com.xprox.sentinel.config.persistence.SentinelPrefsStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Runtime theme state holder backed by [SentinelPrefsStore].
 * Allows instant theme switching across all Compose screens and runtime override specs.
 */
object ThemeManager {
    private const val KEY_THEME_ID = "ui_selected_theme_id"

    private val _currentThemeId = MutableStateFlow(SentinelThemeId.OBSIDIAN_GLASS)
    val currentThemeId: StateFlow<SentinelThemeId> = _currentThemeId.asStateFlow()

    private val _currentThemeSpec = MutableStateFlow(SentinelThemes.ObsidianGlass)
    val currentThemeSpec: StateFlow<SentinelThemeSpec> = _currentThemeSpec.asStateFlow()

    fun init(context: Context) {
        val rawId = SentinelPrefsStore.getEncryptedPrefs(context).getString(KEY_THEME_ID, null)
        val resolved = SentinelThemeId.fromId(rawId)
        _currentThemeId.value = resolved
        _currentThemeSpec.value = SentinelThemes.byId(resolved)
    }

    fun setTheme(context: Context, themeId: SentinelThemeId) {
        SentinelPrefsStore.getEncryptedPrefs(context)
            .edit()
            .putString(KEY_THEME_ID, themeId.id)
            .apply()
        _currentThemeId.value = themeId
        _currentThemeSpec.value = SentinelThemes.byId(themeId)
    }

    /**
     * Applies an arbitrary runtime custom [SentinelThemeSpec] (e.g. for previewing or external skins).
     */
    fun applyCustomSpec(spec: SentinelThemeSpec) {
        _currentThemeId.value = spec.id
        _currentThemeSpec.value = spec
    }
}
