package com.xprox.sentinel.ui.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Semantic color palette tokens for Sentinel Mobile design themes.
 * Decouples UI primitives and screens from raw hex values.
 */
@Immutable
data class SentinelColors(
    val bgMain: Color,
    val bgElevated: Color,
    val bgAuraTop: Color,
    val bgSurface: Color,
    val bgSurfaceElevated: Color,
    val bgSurfaceGlass: Color,
    val bgInput: Color,
    val bgInputFocus: Color,

    // Double-Bezel / Shell tokens
    val shellBg: Color,
    val shellBorder: Color,
    val shellBorderHighlight: Color,

    // General borders & dividers
    val border: Color,
    val borderHighlight: Color,

    // Brand & semantic accents
    val primary: Color,
    val primaryGlow: Color,
    val onPrimary: Color,
    val secondary: Color,
    val secondaryGlow: Color,
    val accent: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,

    // Typography hierarchy
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textDim: Color,

    // Interactive states
    val switchCheckedThumb: Color,
    val switchCheckedTrack: Color,
    val switchUncheckedThumb: Color,
    val switchUncheckedTrack: Color,
    val scrim: Color
)
