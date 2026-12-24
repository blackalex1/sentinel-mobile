package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

private val SpecularRimBrush = Brush.horizontalGradient(
    colors = listOf(
        Color.Transparent,
        Color.White.copy(alpha = 0.14f),
        Color.Transparent
    )
)

/**
 * Universal adaptive container card that renders according to the active theme's
 * [SentinelSurfaceStyle] (DoubleBezel, ObsidianGlass, MinimalOutline, or FlatClean).
 *
 * For dense scrolling lists, set [animateBorder] = false and [preferOpaque] = true
 * to bypass per-item border color animations, Material Surface overhead, and alpha blending.
 */
@Composable
fun SentinelCard(
    modifier: Modifier = Modifier,
    isHighlighted: Boolean = false,
    highlightColor: Color? = null,
    borderColor: Color? = null,
    innerBackgroundColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(SentinelTheme.spacing.cardPadding),
    animateBorder: Boolean = true,
    preferOpaque: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val surface = SentinelTheme.surface
    val activeAccent = highlightColor ?: colors.primary

    val targetBorder = when {
        highlightColor != null && isHighlighted -> highlightColor.copy(alpha = 0.55f)
        highlightColor != null -> highlightColor.copy(alpha = 0.45f)
        isHighlighted -> activeAccent.copy(alpha = 0.6f)
        borderColor != null -> borderColor
        surface.style == SentinelSurfaceStyle.DoubleBezel -> colors.shellBorder
        else -> colors.border
    }

    val resolvedBorder = if (animateBorder) {
        animateColorAsState(
            targetValue = targetBorder,
            animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
            label = "sentinelCardBorder"
        ).value
    } else {
        targetBorder
    }

    when (surface.style) {
        SentinelSurfaceStyle.DoubleBezel -> {
            val outerShape = remember(shapes.cardOuterRadius) { RoundedCornerShape(shapes.cardOuterRadius) }
            val innerShape = remember(shapes.cardInnerRadius) { RoundedCornerShape(shapes.cardInnerRadius) }

            if (preferOpaque) {
                val baseInner = innerBackgroundColor ?: colors.bgSurface
                val innerSolid = remember(baseInner, colors.bgMain, isHighlighted, highlightColor, activeAccent) {
                    val opaque = baseInner.compositeOver(colors.bgMain)
                    if (isHighlighted || highlightColor != null) lerp(opaque, activeAccent, 0.08f) else opaque
                }
                val outerSolid = remember(colors.shellBg, colors.bgMain) {
                    colors.shellBg.compositeOver(colors.bgMain)
                }
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .background(outerSolid, outerShape)
                        .border(surface.outerBorderWidth, resolvedBorder, outerShape)
                        .then(if (onClick != null) Modifier.clip(outerShape).clickable(onClick = onClick) else Modifier)
                        .padding(surface.outerPadding)
                        .background(innerSolid, innerShape)
                        .border(surface.innerBorderWidth, colors.border, innerShape)
                        .padding(contentPadding),
                    content = content
                )
            } else {
                val base = innerBackgroundColor ?: colors.bgSurface
                val innerBrush = remember(isHighlighted, highlightColor, activeAccent, base) {
                    if (isHighlighted || highlightColor != null) {
                        Brush.verticalGradient(
                            colors = listOf(
                                activeAccent.copy(alpha = 0.10f),
                                base
                            )
                        )
                    } else {
                        Brush.verticalGradient(colors = listOf(base, base))
                    }
                }

                Surface(
                    color = colors.shellBg,
                    shape = outerShape,
                    border = BorderStroke(surface.outerBorderWidth, resolvedBorder),
                    modifier = modifier.then(
                        if (onClick != null) Modifier.clip(outerShape).clickable(onClick = onClick) else Modifier
                    )
                ) {
                    Box(
                        modifier = Modifier
                            .padding(surface.outerPadding)
                            .clip(innerShape)
                            .background(innerBrush, innerShape)
                            .border(surface.innerBorderWidth, colors.border, innerShape)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(contentPadding),
                            content = content
                        )
                    }
                }
            }
        }

        SentinelSurfaceStyle.ObsidianGlass -> {
            val shape = remember(shapes.cardOuterRadius) { RoundedCornerShape(shapes.cardOuterRadius) }
            if (preferOpaque) {
                val base = innerBackgroundColor ?: colors.bgSurface
                val solidBg = remember(base, colors.bgMain, isHighlighted, highlightColor, activeAccent) {
                    val opaque = base.compositeOver(colors.bgMain)
                    if (isHighlighted || highlightColor != null) lerp(opaque, activeAccent, 0.08f) else opaque
                }
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .background(solidBg, shape)
                        .border(surface.outerBorderWidth, resolvedBorder, shape)
                        .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier)
                        .padding(contentPadding),
                    content = content
                )
            } else {
                val topTint = innerBackgroundColor ?: colors.bgSurfaceElevated
                val bottomTint = innerBackgroundColor ?: colors.bgSurface
                val bgBrush = remember(topTint, bottomTint) {
                    Brush.verticalGradient(
                        colors = listOf(
                            topTint.copy(alpha = 0.86f),
                            bottomTint.copy(alpha = 0.80f)
                        )
                    )
                }
                Surface(
                    color = Color.Transparent,
                    shape = shape,
                    border = BorderStroke(surface.outerBorderWidth, resolvedBorder),
                    modifier = modifier
                        .clip(shape)
                        .background(bgBrush, shape)
                        .drawWithContent {
                            drawContent()
                            if (surface.useSpecularRim) {
                                val strokePx = 1.dp.toPx()
                                drawLine(
                                    brush = SpecularRimBrush,
                                    start = Offset(0f, strokePx),
                                    end = Offset(size.width, strokePx),
                                    strokeWidth = strokePx
                                )
                            }
                        }
                        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(contentPadding),
                        content = content
                    )
                }
            }
        }

        SentinelSurfaceStyle.MinimalOutline,
        SentinelSurfaceStyle.FlatClean -> {
            val shape = remember(shapes.cardOuterRadius) { RoundedCornerShape(shapes.cardOuterRadius) }
            val borderWidth = if (isHighlighted) 1.5.dp else 1.dp
            val bgColor = innerBackgroundColor ?: colors.bgSurface
            if (preferOpaque) {
                val solidBg = remember(bgColor, colors.bgMain) { bgColor.compositeOver(colors.bgMain) }
                Column(
                    modifier = modifier
                        .fillMaxWidth()
                        .background(solidBg, shape)
                        .border(borderWidth, resolvedBorder, shape)
                        .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier)
                        .padding(contentPadding),
                    content = content
                )
            } else {
                Surface(
                    color = bgColor,
                    shape = shape,
                    border = BorderStroke(borderWidth, resolvedBorder),
                    modifier = modifier
                        .clip(shape)
                        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(contentPadding),
                        content = content
                    )
                }
            }
        }
    }
}
