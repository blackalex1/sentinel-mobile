package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

enum class SentinelButtonVariant {
    Primary,
    Secondary,
    Ghost,
    Success,
    Danger
}

enum class SentinelButtonSize {
    Small,
    Medium,
    Large
}

@Composable
fun SentinelButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: SentinelButtonVariant = SentinelButtonVariant.Primary,
    size: SentinelButtonSize = SentinelButtonSize.Medium,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val colors = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (isPressed && enabled) 0.97f else 1f, label = "btnScale")

    val heightDp = when (size) {
        SentinelButtonSize.Small -> 34.dp
        SentinelButtonSize.Medium -> 42.dp
        SentinelButtonSize.Large -> 48.dp
    }
    val fontSizeSp = when (size) {
        SentinelButtonSize.Small -> 11.5.sp
        SentinelButtonSize.Medium -> 13.sp
        SentinelButtonSize.Large -> 14.sp
    }
    val shape = RoundedCornerShape(shapes.buttonRadius)

    val containerColor = when (variant) {
        SentinelButtonVariant.Primary -> colors.primary
        SentinelButtonVariant.Secondary -> colors.bgSurfaceElevated
        SentinelButtonVariant.Ghost -> Color.Transparent
        SentinelButtonVariant.Success -> colors.success
        SentinelButtonVariant.Danger -> colors.danger
    }
    val contentColor = when (variant) {
        SentinelButtonVariant.Primary,
        SentinelButtonVariant.Success,
        SentinelButtonVariant.Danger -> colors.onPrimary
        SentinelButtonVariant.Secondary -> colors.textPrimary
        SentinelButtonVariant.Ghost -> colors.textSecondary
    }
    val contentPadding = PaddingValues(
        horizontal = if (size == SentinelButtonSize.Small) 10.dp else 14.dp,
        vertical = 0.dp
    )

    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val buttonContent: @Composable () -> Unit = {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
                Spacer(Modifier.width(6.dp))
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(if (size == SentinelButtonSize.Small) 14.dp else 16.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = text,
                fontSize = fontSizeSp,
                fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    if (variant == SentinelButtonVariant.Ghost || variant == SentinelButtonVariant.Secondary) {
        val borderColor = if (variant == SentinelButtonVariant.Secondary) {
            if (isObsidian) colors.shellBorder else colors.border
        } else {
            colors.border.copy(alpha = 0.7f)
        }
        val secContainer = if (isObsidian && variant == SentinelButtonVariant.Secondary) {
            colors.shellBg
        } else {
            containerColor
        }
        OutlinedButton(
            onClick = { if (!loading) onClick() },
            enabled = enabled && !loading,
            interactionSource = interactionSource,
            shape = shape,
            border = BorderStroke(1.dp, borderColor),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = secContainer,
                contentColor = contentColor,
                disabledContainerColor = secContainer.copy(alpha = 0.5f),
                disabledContentColor = colors.textMuted
            ),
            contentPadding = contentPadding,
            modifier = modifier
                .height(heightDp)
                .scale(scale)
        ) { buttonContent() }
    } else if (isObsidian) {
        val topStop = lerp(containerColor, Color.White, 0.08f)
        val bottomStop = lerp(containerColor, Color.Black, 0.16f)
        val borderStrokeColor = if (variant == SentinelButtonVariant.Primary) {
            colors.borderHighlight
        } else {
            containerColor.copy(alpha = 0.65f)
        }
        Surface(
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderStrokeColor),
            modifier = modifier
                .height(heightDp)
                .scale(scale)
                .alpha(if (enabled && !loading) 1f else 0.55f)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(topStop, bottomStop)), shape)
                .drawWithContent {
                    drawContent()
                    val strokePx = 1.dp.toPx()
                    drawLine(
                        color = Color.White.copy(alpha = 0.16f),
                        start = Offset(0f, strokePx),
                        end = Offset(this.size.width, strokePx),
                        strokeWidth = strokePx
                    )
                }
                .clickable(
                    enabled = enabled && !loading,
                    interactionSource = interactionSource,
                    indication = null
                ) { onClick() }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(contentPadding)
            ) {
                buttonContent()
            }
        }
    } else {
        Button(
            onClick = { if (!loading) onClick() },
            enabled = enabled && !loading,
            interactionSource = interactionSource,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = containerColor,
                contentColor = contentColor,
                disabledContainerColor = containerColor.copy(alpha = 0.35f),
                disabledContentColor = contentColor.copy(alpha = 0.55f)
            ),
            contentPadding = contentPadding,
            modifier = modifier
                .height(heightDp)
                .scale(scale)
        ) { buttonContent() }
    }
}

/**
 * Compact header/toolbar pill button aligned with dashboard & panel quick actions.
 */
@Composable
fun SentinelActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = SentinelTheme.colors.secondary,
    isActive: Boolean = false
) {
    val colors = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val shape = RoundedCornerShape(SentinelTheme.shapes.badgeRadius)
    val bgColor = when {
        isActive -> accentColor.copy(alpha = 0.22f)
        isObsidian -> colors.bgInput
        else -> accentColor.copy(alpha = 0.12f)
    }
    val borderColor = when {
        isActive -> accentColor.copy(alpha = 0.55f)
        isObsidian -> colors.shellBorder
        else -> accentColor.copy(alpha = 0.38f)
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = text,
                fontSize = 10.5.sp,
                fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
                fontFamily = if (isObsidian) FontFamily.SansSerif else FontFamily.Monospace,
                color = if (isActive) colors.textPrimary else if (isObsidian) colors.textSecondary else accentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SentinelIconActionButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = SentinelTheme.colors.secondary,
    containerColor: Color = tint.copy(alpha = 0.12f)
) {
    val shape = RoundedCornerShape(SentinelTheme.shapes.sm)
    Surface(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.3f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}
