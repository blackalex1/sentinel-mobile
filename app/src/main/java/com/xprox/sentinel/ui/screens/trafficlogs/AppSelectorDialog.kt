package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun AppSelectorDialog(
    showAppSelector: Boolean,
    activeSelectorApps: List<AppSelectorItem>,
    selectedAppPackage: String,
    allAppsText: String,
    logsList: List<VisualLogEntry>,
    logCounts: Map<String, Int>,
    onDismissRequest: () -> Unit,
    onAppSelected: (String, String) -> Unit
) {
    if (!showAppSelector) return

    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = RoundedCornerShape(shapes.lg),
            color = c.bgSurface,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.75f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select App Filter",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary
                    )
                    IconButton(onClick = onDismissRequest) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = c.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        Surface(
                            color = c.bgSurfaceElevated,
                            shape = RoundedCornerShape(shapes.sm),
                            border = BorderStroke(
                                1.dp,
                                if (selectedAppPackage == "all") c.secondary else c.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAppSelected("all", allAppsText) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = allAppsText,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.secondary
                                )
                                if (logsList.isNotEmpty()) {
                                    SentinelBadge(
                                        text = "${logsList.size}",
                                        tone = SentinelTone.Secondary
                                    )
                                }
                            }
                        }
                    }

                    items(activeSelectorApps) { app ->
                        val count = logCounts[app.packageName] ?: 0
                        val isSelected = selectedAppPackage == app.packageName
                        Surface(
                            color = c.bgSurfaceElevated,
                            shape = RoundedCornerShape(shapes.sm),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) c.secondary else c.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAppSelected(app.packageName, app.appName) }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (app.icon != null) {
                                        Image(
                                            bitmap = app.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column {
                                        Text(
                                            text = app.appName,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = c.textPrimary
                                        )
                                        Text(
                                            text = app.packageName,
                                            fontSize = 10.sp,
                                            color = c.textMuted
                                        )
                                    }
                                }

                                if (count > 0) {
                                    SentinelBadge(
                                        text = "$count",
                                        tone = SentinelTone.Secondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
