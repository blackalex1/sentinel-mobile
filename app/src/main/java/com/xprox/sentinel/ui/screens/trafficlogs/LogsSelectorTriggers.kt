package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LogsSelectorTriggers(
    showSessionSelector: Boolean,
    selectedSessionName: String,
    onSessionClick: () -> Unit,
    showAppSelector: Boolean,
    selectedAppName: String,
    onAppClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SelectorTriggerBox(
            label = string("filter_session"),
            value = selectedSessionName,
            isActive = showSessionSelector,
            onClick = onSessionClick,
            modifier = Modifier.weight(1f)
        )

        SelectorTriggerBox(
            label = string("filter_app"),
            value = selectedAppName,
            isActive = showAppSelector,
            onClick = onAppClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SelectorTriggerBox(
    label: String,
    value: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    Surface(
        color = c.bgSurface,
        border = BorderStroke(1.dp, if (isActive) c.secondary else c.border),
        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
        modifier = modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textMuted
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = value,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "▼",
                color = c.secondary,
                fontSize = 10.sp
            )
        }
    }
}
