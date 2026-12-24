package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.CoreConfigSummary
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    coreSummary: CoreConfigSummary?,
    actions: ConfigViewerActions
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    SentinelCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (isLiveConfig) c.success.copy(alpha = 0.5f) else c.primary.copy(alpha = 0.35f),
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
                        .background(if (isLiveConfig) c.success else c.warning)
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
                    color = if (isLiveConfig) c.success else c.warning,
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
                        textColor = c.accent,
                        borderColor = c.accent.copy(alpha = 0.6f)
                    )
                }

                StatusBadgePill(
                    text = "CORE: XRAY",
                    textColor = c.secondary,
                    borderColor = c.border
                )
            }
        }

        coreSummary?.let { summary ->
            val inboundsCount = summary.inbounds.items.size
            val outboundsCount = summary.outbounds.items.size
            val rulesCount = summary.routing.rules.size
            if (inboundsCount > 0 || outboundsCount > 0 || rulesCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusBadgePill(
                        text = if (isRu) "Вход: $inboundsCount" else "In: $inboundsCount",
                        textColor = c.textPrimary,
                        borderColor = c.border
                    )
                    StatusBadgePill(
                        text = if (isRu) "Выход: $outboundsCount" else "Out: $outboundsCount",
                        textColor = c.primary,
                        borderColor = c.primary.copy(alpha = 0.4f)
                    )
                    StatusBadgePill(
                        text = if (isRu) "Правил: $rulesCount" else "Rules: $rulesCount",
                        textColor = c.secondary,
                        borderColor = c.secondary.copy(alpha = 0.4f)
                    )
                }
            }
        }

        if (isChainMode) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .clip(RoundedCornerShape(shapes.sm))
                    .background(c.bgSurfaceElevated)
                    .border(1.dp, c.primary.copy(alpha = 0.4f), RoundedCornerShape(shapes.sm))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HopSelectorTab(
                    selected = effectiveHop == ConfigHopTab.HOP_1_ENTRY,
                    title = if (isRu) "HOP 1: ШЛЮЗ" else "HOP 1: GATEWAY",
                    subtitle = "entry_xray_config.json",
                    icon = Icons.Default.Layers,
                    unselectedIconTint = c.secondary,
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
                    unselectedIconTint = c.success,
                    onClick = { onSelectHop(ConfigHopTab.HOP_2_MAIN) },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                color = c.bgSurfaceElevated,
                shape = RoundedCornerShape(shapes.sm),
                border = BorderStroke(1.dp, c.primary.copy(alpha = 0.45f)),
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
                            tint = c.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRu) "ЭКСПОРТ ВСЕХ КОНФИГУРАЦИЙ КАСКАДА" else "EXPORT ALL CASCADE CONFIGS",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 14.sp
                            )
                            Text(
                                text = if (isRu) "Сохранить сразу оба узла (Hop 1 + Hop 2)" else "Save both nodes simultaneously",
                                fontSize = 9.5.sp,
                                color = c.textSecondary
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
                            accentColor = c.primary,
                            labelColor = c.textPrimary,
                            onClick = actions.exportAllToZip,
                            modifier = Modifier.weight(1f)
                        )
                        CascadeExportChip(
                            label = if (isRu) "ОБА" else "ALL",
                            icon = Icons.Default.Share,
                            accentColor = c.secondary,
                            labelColor = c.textPrimary,
                            onClick = actions.shareBothFiles,
                            modifier = Modifier.weight(1f)
                        )
                        CascadeExportChip(
                            label = "JSON+",
                            icon = Icons.Default.Download,
                            accentColor = c.success,
                            labelColor = c.success,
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
            color = c.textSecondary,
            lineHeight = 15.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = c.bgSurfaceElevated,
                shape = RoundedCornerShape(shapes.sm),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isChainMode) Icons.Default.Layers else Icons.Default.Tune,
                        contentDescription = null,
                        tint = c.primary,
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
                        color = c.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(horizontalAlignment = Alignment.End) {
                val formattedSize = SentinelCore.formatByteSize(currentFileSize)
                Text(
                    text = "$formattedSize // ${currentJson.lines().size} строк",
                    fontSize = 10.5.sp,
                    color = c.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
                currentLastModified?.let { timestamp ->
                    val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                    Text(
                        text = (if (isRu) "Обновлен: " else "Modified: ") + sdf.format(Date(timestamp)),
                        fontSize = 9.5.sp,
                        color = c.textDim,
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
