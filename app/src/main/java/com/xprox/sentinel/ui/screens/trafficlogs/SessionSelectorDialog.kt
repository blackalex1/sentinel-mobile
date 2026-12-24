package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun SessionSelectorDialog(
    showSessionSelector: Boolean,
    sessionHistoryList: List<LogManager.SessionInfo>,
    selectedSessionIndex: Int,
    onDismissRequest: () -> Unit,
    onSessionSelected: (index: Int, name: String) -> Unit
) {
    if (!showSessionSelector) return

    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            color = c.bgSurface,
            shape = RoundedCornerShape(shapes.lg),
            border = BorderStroke(1.5.dp, c.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = string("session_history_title"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.secondary
                        )
                        Text(
                            text = string("session_history_desc"),
                            fontSize = 11.sp,
                            color = c.textMuted
                        )
                    }
                    IconButton(onClick = onDismissRequest) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = c.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp)
                        .clip(RoundedCornerShape(shapes.sm))
                        .background(c.bgElevated)
                        .padding(4.dp)
                ) {
                    items(sessionHistoryList) { session ->
                        val isSelected = selectedSessionIndex == session.index
                        val sizeFormatted = if (session.exists) {
                            SentinelCore.formatByteSize(session.sizeBytes)
                        } else {
                            string("no_file")
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val sessionName = if (session.index == 0) {
                                        LanguageManager.getString("active_session_name")
                                    } else {
                                        "${LanguageManager.getString("prev_session_name")} ${session.index}"
                                    }
                                    onSessionSelected(session.index, sessionName)
                                }
                                .background(
                                    if (isSelected) c.secondary.copy(alpha = 0.15f) else Color.Transparent
                                )
                                .padding(vertical = 12.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(c.bgSurfaceElevated, RoundedCornerShape(shapes.sm)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (session.index == 0) "ACT" else "S${session.index}",
                                    color = if (session.index == 0) c.secondary else c.textPrimary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (session.index == 0) string("active_session_name") else "${string("prev_session_name")} ${session.index}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) c.secondary else c.textPrimary
                                )
                                Text(
                                    text = "${string("size")}: $sizeFormatted | ${string("lines")}: ${session.logCount}",
                                    fontSize = 10.sp,
                                    color = c.textMuted
                                )
                            }
                            if (session.index == 0) {
                                SentinelBadge(
                                    text = "LIVE",
                                    tone = SentinelTone.Secondary
                                )
                            }
                        }
                        HorizontalDivider(color = c.border, thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}
