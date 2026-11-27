package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.theme.CardBorder
import com.xprox.sentinel.theme.ElectricViolet
import com.xprox.sentinel.theme.SecureGreen
import com.xprox.sentinel.theme.TextGray
import com.xprox.sentinel.theme.WarningAmber
import com.xprox.sentinel.theme.WarningRose
import com.xprox.sentinel.ui.components.DoppelrandCard
import com.xprox.sentinel.ui.screens.VisualLogEntry

@Composable
internal fun TrafficLogsConsoleCard(
    selectedLogSource: String,
    filteredLogs: List<VisualLogEntry>,
    xrayLogsList: List<String>,
    activePorts: Set<Int>,
    modifier: Modifier = Modifier
) {
    DoppelrandCard(
        modifier = modifier,
        borderColor = ElectricViolet.copy(alpha = 0.35f),
        shellPadding = 4.dp,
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
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(WarningRose))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(WarningAmber))
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(SecureGreen))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedLogSource == "traffic") "AUDIT TRAFFIC STREAM" else "XRAY CORE PROCESS LOGS",
                        color = ElectricViolet,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                val count = if (selectedLogSource == "traffic") filteredLogs.size else xrayLogsList.size
                Surface(
                    color = SecureGreen.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(0.5.dp, SecureGreen.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "LIVE • $count",
                        color = SecureGreen,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = CardBorder.copy(alpha = 0.5f), thickness = 0.5.dp)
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
                                    color = TextGray,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        items(filteredLogs) { logLine ->
                            TrafficLogItem(logLine = logLine, activePorts = activePorts)
                        }
                    }
                } else {
                    if (xrayLogsList.isEmpty()) {
                        item {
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
                                    color = TextGray,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    } else {
                        items(xrayLogsList) { line ->
                            XrayLogItem(line = line)
                        }
                    }
                }
            }
        }
    }
}
