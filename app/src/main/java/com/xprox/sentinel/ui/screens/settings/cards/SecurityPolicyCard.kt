package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelDialog
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.components.SentinelToggleRow
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun SecurityPolicyCard(context: Context) {
    val c = SentinelTheme.colors
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    var shieldMode by remember { mutableStateOf(LogManager.loadShieldMode(context)) }
    var blockThreshold by remember { mutableIntStateOf(LogManager.loadBlockThreshold(context)) }
    var autoPcap by remember { mutableStateOf(LogManager.loadAutoPcap(context)) }

    var showCustomThresholdDialog by remember { mutableStateOf(false) }
    var customThresholdText by remember { mutableStateOf(blockThreshold.toString()) }

    if (showCustomThresholdDialog) {
        val parsed = customThresholdText.toIntOrNull()
        val isValid = parsed != null && parsed in 1..100
        val isError = customThresholdText.isNotEmpty() && !isValid

        SentinelDialog(onDismissRequest = { showCustomThresholdDialog = false }) {
            Text(
                text = if (isRu) "Порог попыток до блока" else "Block Threshold",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = c.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isRu) {
                    "Укажите количество попыток (1 - 100) до автоматической блокировки:"
                } else {
                    "Specify number of attempts (1 - 100) before dropping connection:"
                },
                fontSize = 12.sp,
                color = c.textMuted
            )
            Spacer(modifier = Modifier.height(10.dp))
            SentinelTextField(
                value = customThresholdText,
                onValueChange = { input ->
                    customThresholdText = input.filter { it.isDigit() }.take(3)
                },
                label = if (isRu) "Лимит" else "Threshold",
                isError = isError || customThresholdText.isEmpty(),
                errorText = if (isRu) "Введите число от 1 до 100" else "Enter number 1 - 100",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                accentColor = c.primary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SentinelButton(
                    text = if (isRu) "Отмена" else "Cancel",
                    onClick = { showCustomThresholdDialog = false },
                    variant = SentinelButtonVariant.Ghost,
                    size = SentinelButtonSize.Small,
                    modifier = Modifier.weight(1f)
                )
                SentinelButton(
                    text = if (isRu) "Применить" else "Apply",
                    onClick = {
                        if (parsed != null && parsed in 1..100) {
                            blockThreshold = parsed
                            LogManager.saveBlockThreshold(context, parsed)
                        }
                        showCustomThresholdDialog = false
                    },
                    enabled = isValid,
                    variant = SentinelButtonVariant.Primary,
                    size = SentinelButtonSize.Small,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    SentinelCard {
        SentinelSectionHeader(
            title = if (isRu) "ПОЛИТИКА ЗАЩИТЫ И ПОРОГИ" else "SECURITY POLICY & THRESHOLDS",
            subtitle = if (isRu) {
                "Настройка алгоритма реагирования ядра Zero Trust на несанкционированные сетевые запросы"
            } else {
                "Configure zero trust core reaction policy to unauthorized network probes"
            },
            icon = Icons.Default.Tune,
            accentColor = c.primary
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = c.border)
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (isRu) "Режим экранирования портов:" else "Port Shielding Mode:",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = c.textPrimary
        )
        Spacer(modifier = Modifier.height(8.dp))

        val modes = listOf(
            Triple(
                "threshold_block",
                if (isRu) "Пороговый ($blockThreshold ${if (blockThreshold == 1) "попытка" else if (blockThreshold in 2..4) "попытки" else "попыток"})"
                else "Threshold ($blockThreshold attempts)",
                if (isRu) "Предупреждение, блок при превышении лимита" else "Alert first, block upon exceeding limit"
            ),
            Triple(
                "strict_block",
                if (isRu) "Строгий Zero Trust" else "Strict Zero Trust",
                if (isRu) "Мгновенная блокировка с 1-й попытки" else "Immediate block on 1st attempt"
            ),
            Triple(
                "alert_only",
                if (isRu) "Только аудит" else "Alert Only",
                if (isRu) "Только мониторинг и логирование без блокировок" else "Audit and logging without drops"
            )
        )

        modes.forEach { (modeKey, modeTitle, modeDesc) ->
            val isSelected = shieldMode == modeKey
            val modeShape = RoundedCornerShape(SentinelTheme.shapes.inputRadius)
            Surface(
                color = if (isSelected) c.primary.copy(alpha = 0.15f) else c.bgSurfaceElevated,
                shape = modeShape,
                border = BorderStroke(1.dp, if (isSelected) c.primary else c.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(modeShape)
                    .clickable {
                        shieldMode = modeKey
                        LogManager.saveShieldMode(context, modeKey)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = {
                            shieldMode = modeKey
                            LogManager.saveShieldMode(context, modeKey)
                        },
                        colors = RadioButtonDefaults.colors(
                            selectedColor = c.primary,
                            unselectedColor = c.textMuted
                        )
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = modeTitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) c.textPrimary else c.textMuted
                        )
                        Text(text = modeDesc, fontSize = 9.5.sp, color = c.textMuted)
                    }
                }
            }
        }

        if (shieldMode == "threshold_block") {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRu) "Порог попыток до блока:" else "Block Threshold:",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = c.textPrimary
                    )
                    Text(
                        text = if (isRu) "Количество попыток до блокировки" else "Probes before dropping connection",
                        fontSize = 9.5.sp,
                        color = c.textMuted
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    val chipShape = RoundedCornerShape(SentinelTheme.shapes.xs)
                    listOf(1, 2, 3, 5, 10).forEach { limit ->
                        val isSel = blockThreshold == limit
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(chipShape)
                                .background(if (isSel) c.primary else c.bgSurfaceElevated)
                                .border(1.dp, if (isSel) c.primary else c.border, chipShape)
                                .clickable {
                                    blockThreshold = limit
                                    LogManager.saveBlockThreshold(context, limit)
                                }
                        ) {
                            Text(
                                text = limit.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) c.onPrimary else c.textMuted
                            )
                        }
                    }

                    val isCustom = !listOf(1, 2, 3, 5, 10).contains(blockThreshold)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .height(28.dp)
                            .clip(chipShape)
                            .background(if (isCustom) c.primary else c.bgSurfaceElevated)
                            .border(1.dp, if (isCustom) c.primary else c.border, chipShape)
                            .clickable {
                                customThresholdText = blockThreshold.toString()
                                showCustomThresholdDialog = true
                            }
                            .padding(horizontal = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = if (isCustom) c.onPrimary else c.textMuted,
                                modifier = Modifier.size(10.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (isCustom) blockThreshold.toString() else (if (isRu) "Свой" else "Custom"),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isCustom) c.onPrimary else c.textMuted
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = c.border)
        Spacer(modifier = Modifier.height(10.dp))

        SentinelToggleRow(
            title = if (isRu) "Автосбор дампов PCAP" else "Auto PCAP Capture",
            subtitle = if (isRu) "Запись сетевых пакетов при атаках и сканировании" else "Record packets upon threat detection & port scans",
            checked = autoPcap,
            onCheckedChange = {
                autoPcap = it
                LogManager.saveAutoPcap(context, it)
            },
            accentColor = c.primary
        )
    }
}
