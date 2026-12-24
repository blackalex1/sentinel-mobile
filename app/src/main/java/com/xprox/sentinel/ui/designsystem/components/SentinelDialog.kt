package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
fun SentinelDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    usePlatformDefaultWidth: Boolean = true,
    accentColor: Color = SentinelTheme.colors.primary,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val shape = RoundedCornerShape(if (isObsidian) SentinelTheme.shapes.lg else SentinelTheme.shapes.xl)
    val surfaceColor = if (isObsidian) lerp(c.bgMain, c.bgElevated, 0.9f).copy(alpha = 0.97f) else c.bgSurface
    val borderColor = if (isObsidian) c.shellBorderHighlight else accentColor.copy(alpha = 0.45f)

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = usePlatformDefaultWidth)
    ) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .then(
                    if (isObsidian) {
                        Modifier.drawWithContent {
                            drawContent()
                            val strokePx = 1.dp.toPx()
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent)
                                ),
                                start = Offset(0f, strokePx),
                                end = Offset(size.width, strokePx),
                                strokeWidth = strokePx
                            )
                        }
                    } else {
                        Modifier
                    }
                ),
            shape = shape,
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SentinelTheme.spacing.lg),
                content = content
            )
        }
    }
}

@Composable
fun SentinelConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmVariant: SentinelButtonVariant = SentinelButtonVariant.Danger
) {
    val c = SentinelTheme.colors
    val accent = when (confirmVariant) {
        SentinelButtonVariant.Danger -> c.danger
        SentinelButtonVariant.Success -> c.success
        else -> c.primary
    }

    SentinelDialog(onDismissRequest = onDismiss, accentColor = accent) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = message,
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = c.textSecondary
        )
        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SentinelButton(
                text = dismissText,
                onClick = onDismiss,
                variant = SentinelButtonVariant.Ghost,
                modifier = Modifier.weight(1f)
            )
            SentinelButton(
                text = confirmText,
                onClick = onConfirm,
                variant = confirmVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
