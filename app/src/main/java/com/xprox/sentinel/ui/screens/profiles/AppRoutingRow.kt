package com.xprox.sentinel.ui.screens.profiles

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.InstalledAppEntry
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors

enum class AppRouteAction(val label: String) {
    PROXY("PROXY"),
    DIRECT("DIRECT"),
    BLOCK("BLOCK")
}

internal fun AppRouteAction.color(colors: SentinelColors): Color = when (this) {
    AppRouteAction.PROXY -> colors.primary
    AppRouteAction.DIRECT -> colors.success
    AppRouteAction.BLOCK -> colors.danger
}

@Composable
fun AppRoutingRow(
    app: InstalledAppEntry,
    action: AppRouteAction,
    onActionSelect: (AppRouteAction) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val badgeShape = remember(shapes.sm) { RoundedCornerShape(shapes.sm) }
    val actionColor = action.color(c)
    var menuExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(badgeShape)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = null,
                        tint = c.secondary,
                        modifier = Modifier
                            .size(36.dp)
                            .background(c.bgSurfaceElevated, badgeShape)
                            .padding(8.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.padding(end = 8.dp)) {
                    Text(
                        text = app.appName,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        fontSize = 10.sp,
                        color = c.textMuted,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(badgeShape)
                        .background(actionColor.copy(alpha = 0.18f), badgeShape)
                        .border(1.dp, actionColor.copy(alpha = 0.45f), badgeShape)
                        .clickable { menuExpanded = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = action.label,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = actionColor,
                        fontFamily = FontFamily.Monospace
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Select Action",
                        tint = actionColor,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (menuExpanded) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuExpanded = false },
                        modifier = Modifier.background(c.bgSurfaceElevated)
                    ) {
                        AppRouteAction.entries
                            .filter { it != AppRouteAction.BLOCK }
                            .forEach { act ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = act.label,
                                        color = act.color(c),
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp
                                    )
                                },
                                onClick = {
                                    onActionSelect(act)
                                    menuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = c.border, thickness = 0.5.dp)
    }
}
