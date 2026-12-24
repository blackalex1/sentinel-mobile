package com.xprox.sentinel.ui.screens.settings.cards.sensitiveports

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SensitivePortItem(
    port: Int,
    serviceName: String,
    isActive: Boolean,
    isCustom: Boolean,
    onToggle: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val portColor = getPortColor(port, isCustom, c)
    val portTag = getPortTag(port, isCustom)

    val transition = updateTransition(targetState = isActive, label = "portItem")
    val animBgColor by transition.animateColor(
        transitionSpec = { tween(250) },
        label = "portBg"
    ) { active ->
        if (active) portColor.copy(alpha = 0.12f) else c.bgSurfaceElevated
    }
    val animBorderColor by transition.animateColor(
        transitionSpec = { tween(250) },
        label = "portBorder"
    ) { active ->
        if (active) portColor.copy(alpha = 0.6f) else c.border
    }
    val animStripeColor by transition.animateColor(
        transitionSpec = { tween(250) },
        label = "portStripe"
    ) { active ->
        if (active) portColor else c.border.copy(alpha = 0.35f)
    }
    val animPortColor by transition.animateColor(
        transitionSpec = { tween(250) },
        label = "portText"
    ) { active ->
        if (active) portColor else c.textPrimary
    }
    val animToggleBgColor by transition.animateColor(
        transitionSpec = { tween(250) },
        label = "portTickBg"
    ) { active ->
        if (active) portColor.copy(alpha = 0.2f) else Color.Transparent
    }

    val clickableModifier = if (isCustom) {
        Modifier.combinedClickable(
            onClick = onToggle,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(onClick = onToggle)
    }

    val shape = remember(shapes.sm) { RoundedCornerShape(shapes.sm) }
    val tagShape = remember(shapes.xs) { RoundedCornerShape(shapes.xs) }
    val checkDotShape = remember(shapes.xs) { RoundedCornerShape(shapes.xs / 2) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(animBgColor)
            .drawBehind {
                drawRect(
                    color = animStripeColor,
                    size = Size(width = 3.dp.toPx(), height = size.height)
                )
            }
            .border(width = 1.dp, color = animBorderColor, shape = shape)
            .then(clickableModifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$port",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = animPortColor
                    )

                    Text(
                        text = portTag,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (isActive) portColor else c.textPrimary.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(tagShape)
                            .background(portColor.copy(alpha = if (isActive) 0.25f else 0.14f), tagShape)
                            .border(0.5.dp, portColor.copy(alpha = if (isActive) 0.6f else 0.4f), tagShape)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = serviceName,
                    fontSize = 9.5.sp,
                    color = if (isActive) c.textPrimary else c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(tagShape)
                    .background(animToggleBgColor)
                    .border(width = 1.dp, color = animBorderColor, shape = tagShape),
                contentAlignment = Alignment.Center
            ) {
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(checkDotShape)
                            .background(portColor)
                    )
                }
            }
        }
    }
}

private fun getPortColor(port: Int, isCustom: Boolean, c: SentinelColors): Color {
    if (isCustom) return c.secondary
    return when (port) {
        21, 23, 25, 80, 110, 143, 445, 3389 -> c.danger
        3306, 6379, 27017 -> c.accent
        22, 53, 443, 853 -> c.secondary
        else -> c.primary
    }
}

private fun getPortTag(port: Int, isCustom: Boolean = false): String {
    if (isCustom) return "CUSTOM"
    return when (port) {
        21, 23, 25, 80, 110, 143 -> "PLAIN"
        445, 3389 -> "EXPLOIT"
        3306, 6379, 27017 -> "DBMS"
        22, 443, 853 -> "SECURE"
        53 -> "SYSTEM"
        else -> "AUDIT"
    }
}
