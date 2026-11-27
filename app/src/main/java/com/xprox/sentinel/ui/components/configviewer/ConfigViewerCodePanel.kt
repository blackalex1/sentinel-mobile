package com.xprox.sentinel.ui.components.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.theme.*

@Composable
internal fun ConfigQuickJumpTags(
    effectiveHop: ConfigHopTab,
    currentJson: String,
    isRu: Boolean,
    selectedSection: String?,
    onSelectSection: (String?) -> Unit
) {
    val chips = remember(effectiveHop, currentJson, isRu) {
        ConfigJsonSectionFilter.buildSectionChips(effectiveHop, currentJson, isRu)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        chips.forEach { chip ->
            val isFilterActive = selectedSection == chip.key
            Surface(
                color = if (isFilterActive) ElectricViolet.copy(alpha = 0.3f) else DarkCardElevated,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, if (isFilterActive) ElectricViolet else CardBorder),
                modifier = Modifier.clickable {
                    val nextKey = if (chip.key != null && isFilterActive) null else chip.key
                    onSelectSection(nextKey)
                }
            ) {
                Text(
                    text = chip.label,
                    fontSize = 10.sp,
                    fontWeight = if (isFilterActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFilterActive) ElectricViolet else TextGray,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun ConfigJsonCodeBox(
    isRu: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    currentJson: String,
    filteredJson: String?,
    selectedSection: String?,
    onClearSection: () -> Unit,
    currentFileName: String,
    isWrapLines: Boolean,
    searchQuery: String
) {
    Surface(
        color = VoidBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        when {
            isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(
                            color = ElectricViolet,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isRu) "Чтение конфигурации ядра с диска..." else "Reading runtime config from disk...",
                            fontSize = 11.sp,
                            color = TextGray,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
            errorMessage != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = WarningRose,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isRu) "Ошибка чтения файла конфигурации" else "Failed to read config file",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = WarningRose
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = errorMessage,
                            fontSize = 11.sp,
                            color = TextSecondary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
            currentJson.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = TextDim,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isRu) "Ядро Xray не запущено" else "Xray core is not running",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isRu) {
                                "Файл конфигурации ядра $currentFileName появится здесь сразу после включения VPN на главном экране."
                            } else {
                                "The runtime configuration file $currentFileName will appear here once VPN is started."
                            },
                            fontSize = 11.sp,
                            color = TextGray,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            selectedSection != null && filteredJson.isNullOrEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.FilterAltOff,
                            contentDescription = null,
                            tint = TextDim,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isRu) {
                                "Блок #$selectedSection отсутствует в $currentFileName"
                            } else {
                                "Section #$selectedSection is not present in $currentFileName"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            color = ElectricViolet.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ElectricViolet),
                            modifier = Modifier.clickable(onClick = onClearSection)
                        ) {
                            Text(
                                text = if (isRu) "Показать весь JSON" else "Show full JSON",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ElectricViolet,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
            else -> {
                val visibleJson = filteredJson ?: currentJson
                val lines = remember(visibleJson) { visibleJson.lines() }
                val horizontalScroll = rememberScrollState()

                SelectionContainer {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(end = 12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            lines.indices.forEach { index ->
                                Text(
                                    text = (index + 1).toString(),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextDim,
                                    lineHeight = 17.sp
                                )
                            }
                        }

                        val codeModifier = if (isWrapLines) {
                            Modifier.weight(1f)
                        } else {
                            Modifier
                                .weight(1f)
                                .horizontalScroll(horizontalScroll)
                        }

                        Column(modifier = codeModifier) {
                            lines.forEach { line ->
                                val annotatedLine = remember(line, searchQuery) {
                                    highlightJsonLine(line, searchQuery)
                                }
                                Text(
                                    text = annotatedLine,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 17.sp,
                                    softWrap = isWrapLines
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
