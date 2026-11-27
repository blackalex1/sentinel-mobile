package com.xprox.sentinel.ui.components.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.theme.*
import com.xprox.sentinel.ui.components.DoppelrandCard
import java.text.SimpleDateFormat
import java.util.*

@Composable
internal fun ConfigViewerMetadataCard(
    isRu: Boolean,
    isLiveConfig: Boolean,
    isChainMode: Boolean,
    effectiveHop: ConfigHopTab,
    onSelectHop: (ConfigHopTab) -> Unit,
    currentJson: String,
    currentFileSize: Long,
    currentLastModified: Long?,
    actions: ConfigViewerActions
) {
    DoppelrandCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isLiveConfig) SecureGreen.copy(alpha = 0.5f) else ElectricViolet.copy(alpha = 0.35f),
        contentPadding = PaddingValues(14.dp)
    ) {
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(if (isLiveConfig) SecureGreen else WarningAmber)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isLiveConfig) {
                        if (isRu) "РАБОЧИЙ КОНФИГ ЯДРА (LIVE)" else "ACTIVE RUNTIME CONFIG (LIVE)"
                    } else {
                        if (isRu) "КОНФИГ НА ДИСКЕ (ОФФЛАЙН)" else "SAVED CORE CONFIG (OFFLINE)"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isLiveConfig) SecureGreen else WarningAmber,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.6.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isChainMode) {
                    StatusBadgePill(
                        text = if (isRu) "КАСКАД (2 УЗЛА)" else "CHAIN (2 HOPS)",
                        textColor = ElectricViolet,
                        borderColor = ElectricViolet.copy(alpha = 0.6f)
                    )
                }

                StatusBadgePill(
                    text = "CORE: XRAY",
                    textColor = CyberCyan,
                    borderColor = CardBorder
                )
            }
        }

        if (isChainMode) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DarkCardElevated)
                    .border(1.dp, ElectricViolet.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HopSelectorTab(
                    selected = effectiveHop == ConfigHopTab.HOP_1_ENTRY,
                    title = if (isRu) "HOP 1: ШЛЮЗ" else "HOP 1: GATEWAY",
                    subtitle = "entry_xray_config.json",
                    icon = Icons.Default.Layers,
                    unselectedIconTint = CyberCyan,
                    onClick = { onSelectHop(ConfigHopTab.HOP_1_ENTRY) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )

                HopSelectorTab(
                    selected = effectiveHop == ConfigHopTab.HOP_2_MAIN,
                    title = if (isRu) "HOP 2: ТУННЕЛЬ" else "HOP 2: MAIN VPN",
                    subtitle = "secure_xray_config.json",
                    icon = Icons.Default.Shield,
                    unselectedIconTint = SecureGreen,
                    onClick = { onSelectHop(ConfigHopTab.HOP_2_MAIN) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = DarkCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ElectricViolet.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Layers,
                            contentDescription = null,
                            tint = ElectricViolet,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRu) "ЭКСПОРТ ВСЕХ КОНФИГУРАЦИЙ КАСКАДА" else "EXPORT ALL CASCADE CONFIGS",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextWhite,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 14.sp
                            )
                            Text(
                                text = if (isRu) "Сохранить сразу оба узла (Hop 1 + Hop 2)" else "Save both nodes simultaneously",
                                fontSize = 9.5.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CascadeExportChip(
                            label = "ZIP",
                            icon = Icons.Default.Download,
                            accentColor = ElectricViolet,
                            labelColor = TextWhite,
                            onClick = actions.exportAllToZip,
                            modifier = Modifier.weight(1f)
                        )
                        CascadeExportChip(
                            label = if (isRu) "ОБА" else "ALL",
                            icon = Icons.Default.Share,
                            accentColor = CyberCyan,
                            labelColor = TextWhite,
                            onClick = actions.shareBothFiles,
                            modifier = Modifier.weight(1f)
                        )
                        CascadeExportChip(
                            label = "JSON+",
                            icon = Icons.Default.Download,
                            accentColor = SecureGreen,
                            labelColor = SecureGreen,
                            onClick = actions.exportCombinedBundle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = configViewerSubtitle(isRu, isChainMode, isLiveConfig, effectiveHop),
            fontSize = 11.sp,
            color = TextSecondary,
            lineHeight = 15.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = DarkCardElevated,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isChainMode) Icons.Default.Layers else Icons.Default.Tune,
                        contentDescription = null,
                        tint = ElectricViolet,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isChainMode) {
                            if (effectiveHop == ConfigHopTab.HOP_1_ENTRY) "Hop 1: Входной узел" else "Hop 2: Выходной узел"
                        } else {
                            if (isLiveConfig) "Запущенное ядро" else "Файл ядра на диске"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "%.1f KB // %d строк".format(currentFileSize / 1024.0, currentJson.lines().size),
                    fontSize = 10.5.sp,
                    color = TextGray,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                currentLastModified?.let { timestamp ->
                    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    Text(
                        text = (if (isRu) "Обновлен: " else "Modified: ") + sdf.format(Date(timestamp)),
                        fontSize = 9.5.sp,
                        color = TextDim,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

private fun configViewerSubtitle(
    isRu: Boolean,
    isChainMode: Boolean,
    isLiveConfig: Boolean,
    effectiveHop: ConfigHopTab
): String {
    if (isChainMode) {
        return if (effectiveHop == ConfigHopTab.HOP_1_ENTRY) {
            if (isRu) {
                "Входной шлюз (Xray Core 1): исполняемый конфиг подписки с балансировщиком leastLoad/burstObservatory и локальным защищенным SOCKS5-интерфейсом."
            } else {
                "Entry Gateway (Xray Core 1): active subscription config with leastLoad balancer & burstObservatory, exposing local SOCKS5 proxy."
            }
        } else {
            if (isRu) {
                "Основной VPN туннель (Xray Core 2): исполняемый конфиг tun0, DNS, правил маршрутизации приложений и выхода через шлюз Hop 1."
            } else {
                "Main VPN Core (Xray Core 2): active tun0 routing, DNS & split-tunnel rules chaining exit proxy via Entry Gateway (Hop 1)."
            }
        }
    }
    return if (isLiveConfig) {
        if (isRu) {
            "Конфигурация, загруженная в данный момент в запущенный нативный процесс Xray-core из файла на диске."
        } else {
            "The exact JSON configuration currently running inside the native Xray-core process from disk."
        }
    } else {
        if (isRu) {
            "Файл конфигурации Xray ядра, сохраненный на диске устройства."
        } else {
            "Xray core configuration file loaded from device disk."
        }
    }
}
