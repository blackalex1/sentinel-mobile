package com.xprox.sentinel.ui.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemeId
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemes
import com.xprox.sentinel.ui.designsystem.theme.ThemeManager
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeManagerTest {

    @Test
    fun builtInThemesHaveDistinctSpecsAndUniqueIds() {
        val builtIn = SentinelThemes.allBuiltIn
        assertEquals(4, builtIn.size)
        assertEquals(4, builtIn.map { it.id }.toSet().size)

        assertTrue(SentinelThemes.CyberpunkDark.isDark)
        assertEquals(SentinelSurfaceStyle.DoubleBezel, SentinelThemes.CyberpunkDark.surface.style)

        assertTrue(SentinelThemes.ObsidianGlass.isDark)
        assertEquals(SentinelSurfaceStyle.ObsidianGlass, SentinelThemes.ObsidianGlass.surface.style)
        assertTrue(SentinelThemes.ObsidianGlass.surface.useGridBackdrop)
        assertTrue(SentinelThemes.ObsidianGlass.surface.useCosmicAura)
        assertTrue(SentinelThemes.ObsidianGlass.surface.useSpecularRim)
        assertEquals(24.dp, SentinelThemes.ObsidianGlass.surface.gridStepDp)
        assertEquals(Color(0xFF0C0D11), SentinelThemes.ObsidianGlass.colors.bgMain)
        assertEquals(Color(0xFF6975E0), SentinelThemes.ObsidianGlass.colors.primary)
        assertEquals(Color(0xFF38B266), SentinelThemes.ObsidianGlass.colors.success)

        assertTrue(SentinelThemes.MinimalBlueprint.isDark)
        assertEquals(SentinelSurfaceStyle.MinimalOutline, SentinelThemes.MinimalBlueprint.surface.style)

        assertFalse(SentinelThemes.LightClean.isDark)
        assertEquals(SentinelSurfaceStyle.FlatClean, SentinelThemes.LightClean.surface.style)
    }

    @Test
    fun themeIdResolutionAndCustomSpecApplication() {
        assertEquals(SentinelThemeId.OBSIDIAN_GLASS, SentinelThemeId.fromId("obsidian_glass"))
        assertEquals(SentinelThemeId.CYBERPUNK_DARK, SentinelThemeId.fromId("cyberpunk_dark"))
        assertEquals(SentinelThemeId.MINIMAL_BLUEPRINT, SentinelThemeId.fromId("minimal_blueprint"))
        assertEquals(SentinelThemeId.LIGHT_CLEAN, SentinelThemeId.fromId("light_clean"))
        assertEquals(SentinelThemeId.OBSIDIAN_GLASS, SentinelThemeId.fromId("nonexistent_theme"))
        assertEquals(SentinelThemeId.OBSIDIAN_GLASS, SentinelThemeId.fromId(null))
        assertEquals(SentinelThemeId.OBSIDIAN_GLASS, ThemeManager.currentThemeId.value)

        val original = ThemeManager.currentThemeSpec.value
        try {
            ThemeManager.applyCustomSpec(SentinelThemes.MinimalBlueprint)
            assertEquals(SentinelThemeId.MINIMAL_BLUEPRINT, ThemeManager.currentThemeId.value)
            assertEquals(SentinelThemes.MinimalBlueprint.colors.primary, ThemeManager.currentThemeSpec.value.colors.primary)
        } finally {
            ThemeManager.applyCustomSpec(original)
        }
    }
}
