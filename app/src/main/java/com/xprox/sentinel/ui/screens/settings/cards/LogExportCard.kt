package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.persistence.SecurityAuditPrefs
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelToggleRow
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LogExportCard(context: Context) {
    var saveAllLogs by remember { mutableStateOf(SecurityAuditPrefs.isSaveAllLogsEnabled(context)) }
    var xrayLogLevel by remember { mutableStateOf(SecurityAuditPrefs.loadXrayLogLevel(context)) }
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val c = SentinelTheme.colors

    SentinelCard {
        Text(
            text = string("log_path"),
            fontSize = 12.sp,
            color = c.primary,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = LogManager.getLogFilePath(context),
            fontSize = 11.sp,
            color = c.textMuted,
            fontFamily = FontFamily.Monospace
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = string("session_history_title") + ":",
            fontSize = 12.sp,
            color = c.textPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = string("backups_desc"),
            fontSize = 11.sp,
            color = c.textMuted
        )

        HorizontalDivider(
            color = c.border,
            thickness = 0.5.dp,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        SentinelToggleRow(
            title = if (isRu) "Записывать весь трафик на диск" else "Log All Traffic to Disk",
            subtitle = if (isRu) {
                "Сохранять даже обычные HTTPS/HTTP запросы (может занимать память)"
            } else {
                "Logs even standard HTTPS/HTTP requests (can use more storage)"
            },
            checked = saveAllLogs,
            onCheckedChange = { checked ->
                saveAllLogs = checked
                SecurityAuditPrefs.setSaveAllLogsEnabled(context, checked)
            },
            accentColor = c.primary
        )

        HorizontalDivider(
            color = c.border,
            thickness = 0.5.dp,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        val levels = listOf("debug", "info", "warning", "error", "none")

        Text(
            text = if (isRu) "Уровень логов Xray-core" else "Xray-core Log Level",
            fontSize = 12.sp,
            color = c.textPrimary,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (isRu) "Выберите детализацию системного ядра Xray" else "Select verbosity for Xray native process",
            fontSize = 11.sp,
            color = c.textMuted
        )
        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            color = c.bgSurfaceElevated,
            shape = RoundedCornerShape(SentinelTheme.shapes.inputRadius),
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                levels.forEach { level ->
                    val isSelected = xrayLogLevel.equals(level, ignoreCase = true)
                    val chipColor = when (level) {
                        "debug" -> c.secondary
                        "info" -> c.success
                        "warning" -> c.warning
                        "error" -> c.danger
                        else -> c.textMuted
                    }
                    val chipShape = RoundedCornerShape(SentinelTheme.shapes.xs)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(chipShape)
                            .clickable {
                                xrayLogLevel = level
                                SecurityAuditPrefs.saveXrayLogLevel(context, level)
                            },
                        shape = chipShape,
                        color = if (isSelected) chipColor.copy(alpha = 0.2f) else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, chipColor) else null
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) chipColor else c.textMuted,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}
