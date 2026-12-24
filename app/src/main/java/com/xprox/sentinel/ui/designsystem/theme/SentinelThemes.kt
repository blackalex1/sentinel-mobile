package com.xprox.sentinel.ui.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors
import com.xprox.sentinel.ui.designsystem.tokens.SentinelShapes
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSpacing
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceConfig
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import com.xprox.sentinel.ui.designsystem.tokens.SentinelTypography

object SentinelThemes {

    /**
     * Classic Deep Space Cosmic Cyberpunk (Double-Bezel architecture, Electric Violet & Cyber Cyan).
     */
    val CyberpunkDark = SentinelThemeSpec(
        id = SentinelThemeId.CYBERPUNK_DARK,
        displayNameRu = "Cosmic Cyberpunk",
        displayNameEn = "Cosmic Cyberpunk",
        subtitleRu = "Двойной кант, неон и глубокий космос",
        subtitleEn = "Double-bezel neon & deep space backdrop",
        isDark = true,
        colors = SentinelColors(
            bgMain = Color(0xFF06060A),
            bgElevated = Color(0xFF08061A),
            bgAuraTop = Color(0xFF150938),
            bgSurface = Color(0xFF0D0D15),
            bgSurfaceElevated = Color(0xFF131320),
            bgSurfaceGlass = Color(0x73120C2A),
            bgInput = Color(0xFF0B0B14),
            bgInputFocus = Color(0xFF131326),
            shellBg = Color(0x08FFFFFF),
            shellBorder = Color(0x12FFFFFF),
            shellBorderHighlight = Color(0x24FFFFFF),
            border = Color(0x14FFFFFF),
            borderHighlight = Color(0x738B5CF6),
            primary = Color(0xFF8B5CF6),
            primaryGlow = Color(0x358B5CF6),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF06B6D4),
            secondaryGlow = Color(0x3306B6D4),
            accent = Color(0xFF6366F1),
            success = Color(0xFF10B981),
            successContainer = Color(0x1F10B981),
            warning = Color(0xFFF59E0B),
            warningContainer = Color(0x1FF59E0B),
            danger = Color(0xFFF43F5E),
            dangerContainer = Color(0x1FF43F5E),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFCBD5E1),
            textMuted = Color(0xFF64748B),
            textDim = Color(0xFF475569),
            switchCheckedThumb = Color(0xFFFFFFFF),
            switchCheckedTrack = Color(0xFF06B6D4),
            switchUncheckedThumb = Color(0xFF64748B),
            switchUncheckedTrack = Color(0xFF131320),
            scrim = Color(0xB3000000)
        ),
        shapes = SentinelShapes(
            cardOuterRadius = 18.dp,
            cardInnerRadius = 14.dp,
            buttonRadius = 12.dp,
            inputRadius = 10.dp
        ),
        typography = SentinelTypography(
            sectionLabel = SentinelTypography().sectionLabel.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.2.sp
            )
        ),
        surface = SentinelSurfaceConfig(
            style = SentinelSurfaceStyle.DoubleBezel,
            outerPadding = 2.dp,
            useCosmicAura = true,
            useGridBackdrop = false
        )
    )

    /**
     * Frosted Obsidian Glass (aligned with Spectre Panel Obsidian Glass theme).
     */
    val ObsidianGlass = SentinelThemeSpec(
        id = SentinelThemeId.OBSIDIAN_GLASS,
        displayNameRu = "Obsidian Glass",
        displayNameEn = "Obsidian Glass",
        subtitleRu = "Современная панель: графитовое стекло, сетка и Linear Indigo",
        subtitleEn = "Modern panel: obsidian glass, 24dp grid & Linear Indigo",
        isDark = true,
        colors = SentinelColors(
            bgMain = Color(0xFF0C0D11),
            bgElevated = Color(0xFF111319),
            bgAuraTop = Color(0xFF131626),
            bgSurface = Color(0xC215161C),
            bgSurfaceElevated = Color(0xBF22242E),
            bgSurfaceGlass = Color(0xEB0E1016),
            bgInput = Color(0xC208090D),
            bgInputFocus = Color(0xEB08090D),
            shellBg = Color(0x0DFFFFFF),
            shellBorder = Color(0x18FFFFFF),
            shellBorderHighlight = Color(0x2BFFFFFF),
            border = Color(0x17FFFFFF),
            borderHighlight = Color(0x668A92E6),
            primary = Color(0xFF6975E0),
            primaryGlow = Color(0x385E6AD2),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF38BDF8),
            secondaryGlow = Color(0x2E38BDF8),
            accent = Color(0xFF8A92E6),
            success = Color(0xFF38B266),
            successContainer = Color(0x2638B266),
            warning = Color(0xFFD99A2B),
            warningContainer = Color(0x26D99A2B),
            danger = Color(0xFFE0453F),
            dangerContainer = Color(0x26E0453F),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFFE8E9EF),
            textMuted = Color(0xFF9FA3B2),
            textDim = Color(0xFF6B7080),
            switchCheckedThumb = Color(0xFFFFFFFF),
            switchCheckedTrack = Color(0xFF5E6AD2),
            switchUncheckedThumb = Color(0xFF9FA3B2),
            switchUncheckedTrack = Color(0xC208090D),
            scrim = Color(0xD105060A)
        ),
        shapes = SentinelShapes(
            xs = 4.dp,
            sm = 6.dp,
            md = 10.dp,
            lg = 14.dp,
            xl = 16.dp,
            cardOuterRadius = 14.dp,
            cardInnerRadius = 14.dp,
            buttonRadius = 8.dp,
            inputRadius = 8.dp,
            badgeRadius = 6.dp
        ),
        surface = SentinelSurfaceConfig(
            style = SentinelSurfaceStyle.ObsidianGlass,
            outerBorderWidth = 1.dp,
            innerBorderWidth = 1.dp,
            outerPadding = 1.dp,
            useCosmicAura = true,
            useGridBackdrop = true,
            useSpecularRim = true,
            gridStepDp = 24.dp
        )
    )

    /**
     * Minimal Technical Blueprint (aligned with Spectre Panel Minimal Blueprint theme).
     */
    val MinimalBlueprint = SentinelThemeSpec(
        id = SentinelThemeId.MINIMAL_BLUEPRINT,
        displayNameRu = "Minimal Blueprint",
        displayNameEn = "Minimal Blueprint",
        subtitleRu = "Чёткая инженерная сетка и акценты Sky Blue",
        subtitleEn = "Sharp blueprint strokes & Sky Blue accents",
        isDark = true,
        colors = SentinelColors(
            bgMain = Color(0xFF090D16),
            bgElevated = Color(0xFF0B1120),
            bgAuraTop = Color(0xFF0F172A),
            bgSurface = Color(0xE00F172A),
            bgSurfaceElevated = Color(0xF2141E36),
            bgSurfaceGlass = Color(0xD60F172A),
            bgInput = Color(0xFF0B1120),
            bgInputFocus = Color(0xFF111A2E),
            shellBg = Color(0x1038BDF8),
            shellBorder = Color(0x2E38BDF8),
            shellBorderHighlight = Color(0x8C38BDF8),
            border = Color(0x2E38BDF8),
            borderHighlight = Color(0x8C38BDF8),
            primary = Color(0xFF0EA5E9),
            primaryGlow = Color(0x450EA5E9),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF38BDF8),
            secondaryGlow = Color(0x3838BDF8),
            accent = Color(0xFF0284C7),
            success = Color(0xFF10B981),
            successContainer = Color(0x1F10B981),
            warning = Color(0xFFF59E0B),
            warningContainer = Color(0x1FF59E0B),
            danger = Color(0xFFF43F5E),
            dangerContainer = Color(0x1FF43F5E),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFFCBD5E1),
            textMuted = Color(0xFF94A3B8),
            textDim = Color(0xFF64748B),
            switchCheckedThumb = Color(0xFFFFFFFF),
            switchCheckedTrack = Color(0xFF0EA5E9),
            switchUncheckedThumb = Color(0xFF64748B),
            switchUncheckedTrack = Color(0xFF1E293B),
            scrim = Color(0xC0090D16)
        ),
        shapes = SentinelShapes(
            xs = 4.dp,
            sm = 6.dp,
            md = 8.dp,
            lg = 10.dp,
            xl = 12.dp,
            cardOuterRadius = 8.dp,
            cardInnerRadius = 8.dp,
            buttonRadius = 8.dp,
            inputRadius = 6.dp,
            badgeRadius = 4.dp
        ),
        spacing = SentinelSpacing(
            cardPadding = 14.dp
        ),
        surface = SentinelSurfaceConfig(
            style = SentinelSurfaceStyle.MinimalOutline,
            outerPadding = 0.dp,
            useCosmicAura = false,
            useGridBackdrop = true
        )
    )

    /**
     * Crisp High-Contrast Light Theme.
     */
    val LightClean = SentinelThemeSpec(
        id = SentinelThemeId.LIGHT_CLEAN,
        displayNameRu = "Light Clean",
        displayNameEn = "Light Clean",
        subtitleRu = "Светлый минимализм с высокой читаемостью",
        subtitleEn = "High-contrast crisp daylight workspace",
        isDark = false,
        colors = SentinelColors(
            bgMain = Color(0xFFF1F5F9),
            bgElevated = Color(0xFFE2E8F0),
            bgAuraTop = Color(0xFFE0E7FF),
            bgSurface = Color(0xFFFFFFFF),
            bgSurfaceElevated = Color(0xFFF8FAFC),
            bgSurfaceGlass = Color(0xE6FFFFFF),
            bgInput = Color(0xFFF8FAFC),
            bgInputFocus = Color(0xFFFFFFFF),
            shellBg = Color(0x0A0F172A),
            shellBorder = Color(0x1A0F172A),
            shellBorderHighlight = Color(0x334F46E5),
            border = Color(0x1F0F172A),
            borderHighlight = Color(0x804F46E5),
            primary = Color(0xFF4F46E5),
            primaryGlow = Color(0x284F46E5),
            onPrimary = Color(0xFFFFFFFF),
            secondary = Color(0xFF0891B2),
            secondaryGlow = Color(0x260891B2),
            accent = Color(0xFF6366F1),
            success = Color(0xFF059669),
            successContainer = Color(0x1A059669),
            warning = Color(0xFFD97706),
            warningContainer = Color(0x1AD97706),
            danger = Color(0xFFE11D48),
            dangerContainer = Color(0x1AE11D48),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF334155),
            textMuted = Color(0xFF64748B),
            textDim = Color(0xFF94A3B8),
            switchCheckedThumb = Color(0xFFFFFFFF),
            switchCheckedTrack = Color(0xFF4F46E5),
            switchUncheckedThumb = Color(0xFF94A3B8),
            switchUncheckedTrack = Color(0xFFE2E8F0),
            scrim = Color(0x800F172A)
        ),
        shapes = SentinelShapes(
            cardOuterRadius = 16.dp,
            cardInnerRadius = 14.dp,
            buttonRadius = 12.dp,
            inputRadius = 10.dp
        ),
        surface = SentinelSurfaceConfig(
            style = SentinelSurfaceStyle.FlatClean,
            outerPadding = 0.dp,
            useCosmicAura = false,
            useGridBackdrop = false
        )
    )

    val allBuiltIn: List<SentinelThemeSpec> = listOf(
        ObsidianGlass,
        CyberpunkDark,
        MinimalBlueprint,
        LightClean
    )

    fun byId(themeId: SentinelThemeId): SentinelThemeSpec = when (themeId) {
        SentinelThemeId.CYBERPUNK_DARK -> CyberpunkDark
        SentinelThemeId.OBSIDIAN_GLASS -> ObsidianGlass
        SentinelThemeId.MINIMAL_BLUEPRINT -> MinimalBlueprint
        SentinelThemeId.LIGHT_CLEAN -> LightClean
    }
}
