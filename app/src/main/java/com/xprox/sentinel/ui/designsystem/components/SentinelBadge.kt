package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

enum class SentinelTone {
    Neutral,
    Primary,
    Secondary,
    Success,
    Warning,
    Danger
}

@Composable
fun SentinelBadge(
    text: String,
    modifier: Modifier = Modifier,
    tone: SentinelTone = SentinelTone.Neutral,
    icon: ImageVector? = null,
    filled: Boolean = false,
    showDot: Boolean = false,
    isPill: Boolean = false
) {
    val c = SentinelTheme.colors
    val badgeRadius = SentinelTheme.shapes.badgeRadius
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val tint = when (tone) {
        SentinelTone.Neutral -> c.textMuted
        SentinelTone.Primary -> c.primary
        SentinelTone.Secondary -> c.secondary
        SentinelTone.Success -> c.success
        SentinelTone.Warning -> c.warning
        SentinelTone.Danger -> c.danger
    }
    val containerColor = when {
        filled -> tint
        isObsidian -> tint.copy(alpha = 0.15f)
        else -> tint.copy(alpha = 0.14f)
    }
    val contentColor = when {
        filled -> c.onPrimary
        isObsidian && tone == SentinelTone.Primary -> c.accent
        else -> tint
    }
    val shape = if (isPill) CircleShape else remember(badgeRadius) { RoundedCornerShape(badgeRadius) }
    val borderMod = if (!filled) {
        Modifier.border(1.dp, tint.copy(alpha = if (isObsidian) 0.28f else 0.35f), shape)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .background(containerColor, shape)
            .then(borderMod)
            .padding(horizontal = if (isPill) 9.dp else 7.dp, vertical = if (isPill) 3.dp else 2.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showDot) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
        }
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(11.dp)
            )
        }
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
            fontFamily = if (showDot && isObsidian) FontFamily.SansSerif else FontFamily.Monospace,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SentinelStatusDot(
    color: Color,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
