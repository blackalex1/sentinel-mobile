package com.xprox.sentinel.ui.designsystem.tokens

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class SentinelSurfaceStyle {
    DoubleBezel,
    ObsidianGlass,
    MinimalOutline,
    FlatClean
}

@Immutable
data class SentinelSurfaceConfig(
    val style: SentinelSurfaceStyle = SentinelSurfaceStyle.ObsidianGlass,
    val outerBorderWidth: Dp = 1.dp,
    val innerBorderWidth: Dp = 1.dp,
    val outerPadding: Dp = 1.dp,
    val useCosmicAura: Boolean = true,
    val useGridBackdrop: Boolean = true,
    val useSpecularRim: Boolean = true,
    val gridStepDp: Dp = 24.dp
)
