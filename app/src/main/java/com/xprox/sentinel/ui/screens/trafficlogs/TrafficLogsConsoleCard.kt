package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.core.models.AndroidLogStats
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
internal fun TrafficLogsConsoleCard(
    selectedLogSource: String,
    filteredLogs: List<VisualLogEntry>,
    xrayLogsList: List<String>,
    activePorts: Set<Int>,
    coreStats: AndroidLogStats? = null,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    SentinelCard(
        modifier = modifier,
        borderColor = c.primary.copy(alpha = 0.35f),
        contentPadding = PaddingValues(10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.danger))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.warning))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.success))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedLogSource == "traffic") "AUDIT TRAFFIC STREAM" else "XRAY CORE PROCESS LOGS",
                        color = c.primary,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                val count = if (selectedLogSource == "traffic") filteredLogs.size else xrayLogsList.size
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (selectedLogSource == "traffic" && coreStats != null && coreStats.threatCount > 0L) {
                        SentinelBadge(
                            text = "THREATS • ${coreStats.threatCount}",
                            tone = SentinelTone.Danger
                        )
                    }
                    SentinelBadge(
                        text = "LIVE • $count",
                        tone = SentinelTone.Success
                    )
                }
            }

            HorizontalDivider(color = c.border, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                if (selectedLogSource == "traffic") {
                    if (filteredLogs.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillParentMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = string("hud_idle"),
                                    color = c.textMuted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        items(
                            items = filteredLogs,
                            contentType = { "traffic_log" }
                        ) { logLine ->
                            TrafficLogItem(logLine = logLine, activePorts = activePorts)
                        }
                    }
                } else {
                    if (xrayLogsList.isEmpty()) {
                        item(contentType = "empty_xray") {
                            Box(
                                modifier = Modifier
                                    .fillParentMaxSize()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (LanguageManager.currentLanguage.value.code == "ru") {
                                        "[ЛОГИ XRAY ПУСТЫ]"
                                    } else {
                                        "[XRAY PROCESS LOGS EMPTY]"
                                    },
                                    color = c.textMuted,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        items(
                            items = xrayLogsList,
                            contentType = { "xray_log" }
                        ) { line ->
                            XrayLogItem(line = line)
                        }
                    }
                }
            }
        }
    }
}
