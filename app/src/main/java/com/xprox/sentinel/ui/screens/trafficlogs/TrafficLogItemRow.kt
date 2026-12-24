package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun TrafficLogItemRow(
    entry: VisualLogEntry,
    onClick: () -> Unit
) {
    val c = SentinelTheme.colors

    Surface(
        color = c.bgSurface,
        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
        border = BorderStroke(
            1.dp,
            if (entry.isSensitive) c.danger.copy(alpha = 0.4f) else c.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.appName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.isSensitive) c.danger else c.secondary
                    )
                    if (entry.port != null) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = ":${entry.port}",
                            fontSize = 10.sp,
                            color = c.textMuted
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.line,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = c.textPrimary
                )
            }

            if (entry.isSensitive) {
                SentinelBadge(
                    text = "SECURITY",
                    tone = SentinelTone.Danger
                )
            }
        }
    }
}
