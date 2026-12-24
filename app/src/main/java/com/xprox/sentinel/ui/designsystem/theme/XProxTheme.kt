package com.xprox.sentinel.ui.designsystem.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors
import com.xprox.sentinel.ui.designsystem.tokens.SentinelShapes
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSpacing
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceConfig
import com.xprox.sentinel.ui.designsystem.tokens.SentinelTypography

val LocalSentinelTheme = staticCompositionLocalOf { SentinelThemes.ObsidianGlass }

object SentinelTheme {
    val spec: SentinelThemeSpec
        @Composable
        @ReadOnlyComposable
        get() = LocalSentinelTheme.current

    val colors: SentinelColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSentinelTheme.current.colors

    val shapes: SentinelShapes
        @Composable
        @ReadOnlyComposable
        get() = LocalSentinelTheme.current.shapes

    val typography: SentinelTypography
        @Composable
        @ReadOnlyComposable
        get() = LocalSentinelTheme.current.typography

    val spacing: SentinelSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSentinelTheme.current.spacing

    val surface: SentinelSurfaceConfig
        @Composable
        @ReadOnlyComposable
        get() = LocalSentinelTheme.current.surface
}

@Composable
fun XProxTheme(
    themeSpec: SentinelThemeSpec? = null,
    content: @Composable () -> Unit
) {
    val managedSpec by ThemeManager.currentThemeSpec.collectAsState()
    val activeSpec = themeSpec ?: managedSpec
    val c = activeSpec.colors

    val materialScheme = if (activeSpec.isDark) {
        darkColorScheme(
            primary = c.primary,
            onPrimary = c.onPrimary,
            secondary = c.secondary,
            tertiary = c.accent,
            background = c.bgMain,
            onBackground = c.textPrimary,
            surface = c.bgSurface,
            onSurface = c.textPrimary,
            surfaceVariant = c.bgSurfaceElevated,
            onSurfaceVariant = c.textSecondary,
            outline = c.border,
            error = c.danger
        )
    } else {
        lightColorScheme(
            primary = c.primary,
            onPrimary = c.onPrimary,
            secondary = c.secondary,
            tertiary = c.accent,
            background = c.bgMain,
            onBackground = c.textPrimary,
            surface = c.bgSurface,
            onSurface = c.textPrimary,
            surfaceVariant = c.bgSurfaceElevated,
            onSurfaceVariant = c.textSecondary,
            outline = c.border,
            error = c.danger
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !activeSpec.isDark
                controller.isAppearanceLightNavigationBars = !activeSpec.isDark
            }
        }
    }

    CompositionLocalProvider(LocalSentinelTheme provides activeSpec) {
        MaterialTheme(
            colorScheme = materialScheme,
            shapes = activeSpec.shapes.toMaterialShapes(),
            typography = activeSpec.typography.toMaterialTypography(),
            content = content
        )
    }
}
