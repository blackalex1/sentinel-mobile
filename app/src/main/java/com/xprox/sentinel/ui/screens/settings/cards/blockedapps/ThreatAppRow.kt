package com.xprox.sentinel.ui.screens.settings.cards.blockedapps

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import com.xprox.sentinel.ui.designsystem.components.SentinelActionPill
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun ThreatAppRow(
    pkgName: String,
    context: Context,
    statusLabel: String,
    tone: SentinelTone,
    dismissActionLabel: String,
    onReportClick: () -> Unit,
    onPcapClick: () -> Unit,
    onDismissActionClick: () -> Unit
) {
    val c = SentinelTheme.colors
    val rowAccent = if (tone == SentinelTone.Danger) c.danger else c.warning

    val appLabel = remember(pkgName) {
        try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(pkgName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkgName
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(SentinelTheme.shapes.sm))
            .background(c.bgSurfaceElevated)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appLabel,
                    color = c.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = pkgName,
                    color = c.textMuted,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            SentinelBadge(text = statusLabel, tone = tone)
        }

        Spacer(modifier = Modifier.height(10.dp))

        val triggerTime = remember(pkgName) { ThreatDetectionManager.getTriggerTime(pkgName) }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SentinelActionPill(
                text = "Отчет",
                onClick = onReportClick,
                accentColor = rowAccent,
                modifier = Modifier.weight(1f)
            )

            if (triggerTime != null) {
                val currentTime = remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(pkgName) {
                    while (true) {
                        currentTime.longValue = System.currentTimeMillis()
                        delay(1000L)
                    }
                }

                val isCapturing = (currentTime.longValue - triggerTime) < 300000L
                val remainingSec = if (isCapturing) (300000L - (currentTime.longValue - triggerTime)) / 1000L else 0L
                if (isCapturing) {
                    val min = remainingSec / 60
                    val sec = remainingSec % 60
                    val timerText = String.format(Locale.US, "%d:%02d", min, sec)
                    SentinelActionPill(
                        text = "Сбор ($timerText)",
                        onClick = onPcapClick,
                        accentColor = c.warning,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    SentinelActionPill(
                        text = "PCAP дамп",
                        onClick = onPcapClick,
                        accentColor = c.secondary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            SentinelActionPill(
                text = dismissActionLabel,
                onClick = onDismissActionClick,
                accentColor = c.textSecondary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
