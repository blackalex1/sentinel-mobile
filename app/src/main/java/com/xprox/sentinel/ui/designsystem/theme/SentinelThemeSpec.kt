package com.xprox.sentinel.ui.designsystem.theme

import androidx.compose.runtime.Immutable
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors
import com.xprox.sentinel.ui.designsystem.tokens.SentinelShapes
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSpacing
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceConfig
import com.xprox.sentinel.ui.designsystem.tokens.SentinelTypography

enum class SentinelThemeId(val id: String) {
    CYBERPUNK_DARK("cyberpunk_dark"),
    OBSIDIAN_GLASS("obsidian_glass"),
    MINIMAL_BLUEPRINT("minimal_blueprint"),
    LIGHT_CLEAN("light_clean");

    companion object {
        fun fromId(rawId: String?): SentinelThemeId =
            entries.firstOrNull { it.id == rawId } ?: OBSIDIAN_GLASS
    }
}

@Immutable
data class SentinelThemeSpec(
    val id: SentinelThemeId,
    val displayNameRu: String,
    val displayNameEn: String,
    val subtitleRu: String,
    val subtitleEn: String,
    val isDark: Boolean,
    val colors: SentinelColors,
    val shapes: SentinelShapes = SentinelShapes(),
    val typography: SentinelTypography = SentinelTypography(),
    val spacing: SentinelSpacing = SentinelSpacing(),
    val surface: SentinelSurfaceConfig = SentinelSurfaceConfig()
)
