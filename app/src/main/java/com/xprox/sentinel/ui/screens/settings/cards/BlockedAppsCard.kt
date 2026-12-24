package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.log.LogExporter
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import com.xprox.sentinel.ui.screens.settings.cards.blockedapps.ThreatAppRow
import com.xprox.sentinel.ui.screens.settings.cards.blockedapps.UnblockConfirmationDialog
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun BlockedAppsCard(context: Context) {
    val blockedApps by ThreatDetectionManager.blockedAppsFlow.collectAsState()
    val flaggedSystemApps by ThreatDetectionManager.flaggedSystemAppsFlow.collectAsState()
    var pkgToUnblock by remember { mutableStateOf<String?>(null) }
    val c = SentinelTheme.colors

    SentinelCard {
        SentinelSectionHeader(
            title = "ОБНАРУЖЕННЫЕ УГРОЗЫ И АУДИТ",
            subtitle = "Раздел сетевой форензики и изоляции угроз безопасности устройства.",
            accentColor = c.danger
        )

        Column(modifier = Modifier.padding(top = 12.dp)) {
            if (blockedApps.isEmpty() && flaggedSystemApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(SentinelTheme.shapes.sm))
                        .background(c.bgSurfaceElevated)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Активных угроз не обнаружено",
                        color = c.textMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (blockedApps.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ИЗОЛИРОВАННЫЕ УГРОЗЫ (ZERO TRUST) - ${blockedApps.size}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.danger,
                                letterSpacing = 0.5.sp
                            )
                            blockedApps.forEach { pkgName ->
                                ThreatAppRow(
                                    pkgName = pkgName,
                                    context = context,
                                    statusLabel = "ИЗОЛИРОВАН",
                                    tone = SentinelTone.Danger,
                                    dismissActionLabel = "Разблокировать",
                                    onReportClick = { LogExporter.exportThreatReport(context, pkgName) },
                                    onPcapClick = { LogExporter.exportPcapReport(context, pkgName) },
                                    onDismissActionClick = { pkgToUnblock = pkgName }
                                )
                            }
                        }
                    }

                    if (flaggedSystemApps.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "СИСТЕМНЫЕ УГРОЗЫ (ТОЛЬКО АУДИТ) - ${flaggedSystemApps.size}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.warning,
                                letterSpacing = 0.5.sp
                            )
                            flaggedSystemApps.forEach { pkgName ->
                                ThreatAppRow(
                                    pkgName = pkgName,
                                    context = context,
                                    statusLabel = "АУДИТ",
                                    tone = SentinelTone.Warning,
                                    dismissActionLabel = "Скрыть",
                                    onReportClick = { LogExporter.exportThreatReport(context, pkgName) },
                                    onPcapClick = { LogExporter.exportPcapReport(context, pkgName) },
                                    onDismissActionClick = { ThreatDetectionManager.dismissFlaggedSystemApp(context, pkgName) }
                                )
                            }
                        }
                    }
                }
            }

            if (pkgToUnblock != null) {
                UnblockConfirmationDialog(
                    targetPkg = pkgToUnblock!!,
                    context = context,
                    onConfirm = {
                        ThreatDetectionManager.unblockApp(context, pkgToUnblock!!)
                        pkgToUnblock = null
                    },
                    onDismiss = { pkgToUnblock = null }
                )
            }
        }
    }
}
