package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
fun SentinelSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accentColor: Color = SentinelTheme.colors.secondary,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val resolvedAccent = if (isObsidian && accentColor == c.primary) c.accent else accentColor

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                if (isObsidian) {
                    Surface(
                        color = resolvedAccent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
                        border = BorderStroke(1.dp, resolvedAccent.copy(alpha = 0.28f)),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = resolvedAccent,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = resolvedAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Column {
                Text(
                    text = title,
                    style = SentinelTheme.typography.sectionLabel,
                    color = if (isObsidian) c.textPrimary else resolvedAccent
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = c.textMuted
                    )
                }
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}
