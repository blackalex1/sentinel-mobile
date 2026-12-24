package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import kotlin.math.max

/**
 * Tracks whether a parent container (such as MainScreen) already paints the themed
 * backdrop, avoiding redundant 200% Canvas/gradient overdraw on nested screens.
 */
val LocalSentinelBackgroundProvided = compositionLocalOf { false }

/**
 * Fullscreen themed backdrop supporting Obsidian Glass ambient glows + 24dp grid,
 * Cosmic Aura, Blueprint Grid, and Clean Flat modes with cached GPU shaders and grid paths.
 */
@Composable
fun SentinelBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    if (LocalSentinelBackgroundProvided.current) {
        Box(modifier = modifier.fillMaxSize(), content = content)
        return
    }

    val colors = SentinelTheme.colors
    val surface = SentinelTheme.surface

    val baseBrush = if (surface.useCosmicAura && surface.style != SentinelSurfaceStyle.ObsidianGlass) {
        Brush.verticalGradient(
            colors = listOf(colors.bgAuraTop, colors.bgMain, colors.bgMain)
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(colors.bgMain, colors.bgMain)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBrush)
    ) {
        if (surface.useCosmicAura || surface.useGridBackdrop) {
            Spacer(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithCache {
                        val isObsidian = surface.style == SentinelSurfaceStyle.ObsidianGlass
                        val scale = max(size.width, size.height)

                        val auraCircles = if (surface.useCosmicAura) {
                            if (isObsidian) {
                                listOf(
                                    Triple(
                                        Offset(size.width * 0.14f, size.height * 0.12f),
                                        scale * 0.72f,
                                        Brush.radialGradient(
                                            colors = listOf(
                                                colors.primary.copy(alpha = 0.20f),
                                                colors.primary.copy(alpha = 0.06f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.14f, size.height * 0.12f),
                                            radius = scale * 0.72f
                                        )
                                    ),
                                    Triple(
                                        Offset(size.width * 0.86f, size.height * 0.22f),
                                        scale * 0.60f,
                                        Brush.radialGradient(
                                            colors = listOf(
                                                colors.success.copy(alpha = 0.12f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.86f, size.height * 0.22f),
                                            radius = scale * 0.60f
                                        )
                                    ),
                                    Triple(
                                        Offset(size.width * 0.52f, size.height * 0.92f),
                                        scale * 0.62f,
                                        Brush.radialGradient(
                                            colors = listOf(
                                                colors.primary.copy(alpha = 0.13f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.52f, size.height * 0.92f),
                                            radius = scale * 0.62f
                                        )
                                    )
                                )
                            } else {
                                val topCenter = Offset(size.width * 0.5f, 0f)
                                val topRadius = size.width * 0.9f
                                listOf(
                                    Triple(
                                        topCenter,
                                        topRadius,
                                        Brush.radialGradient(
                                            colors = listOf(
                                                colors.primary.copy(alpha = 0.14f),
                                                colors.secondary.copy(alpha = 0.05f),
                                                Color.Transparent
                                            ),
                                            center = topCenter,
                                            radius = topRadius
                                        )
                                    )
                                )
                            }
                        } else {
                            emptyList()
                        }

                        val gridPath = if (surface.useGridBackdrop) {
                            Path().apply {
                                val step = surface.gridStepDp.toPx()
                                if (step > 0f) {
                                    var x = 0f
                                    while (x <= size.width) {
                                        moveTo(x, 0f)
                                        lineTo(x, size.height)
                                        x += step
                                    }
                                    var y = 0f
                                    while (y <= size.height) {
                                        moveTo(0f, y)
                                        lineTo(size.width, y)
                                        y += step
                                    }
                                }
                            }
                        } else {
                            null
                        }

                        val gridLineColor = if (isObsidian) {
                            Color.White.copy(alpha = 0.030f)
                        } else {
                            colors.border.copy(alpha = 0.25f)
                        }

                        onDrawBehind {
                            for ((center, radius, brush) in auraCircles) {
                                drawCircle(brush = brush, center = center, radius = radius)
                            }
                            if (gridPath != null) {
                                drawPath(
                                    path = gridPath,
                                    color = gridLineColor,
                                    style = Stroke(width = 1f)
                                )
                            }
                        }
                    }
            )
        }
        content()
    }
}
