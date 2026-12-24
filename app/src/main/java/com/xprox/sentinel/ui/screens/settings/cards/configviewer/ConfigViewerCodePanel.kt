package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
internal fun ConfigQuickJumpTags(
    effectiveHop: ConfigHopTab,
    currentJson: String,
    isRu: Boolean,
    selectedSection: String?,
    onSelectSection: (String?) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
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
                color = if (isFilterActive) c.primary.copy(alpha = 0.28f) else c.bgSurfaceElevated,
                shape = RoundedCornerShape(shapes.xs),
                border = BorderStroke(1.dp, if (isFilterActive) c.primary else c.border),
                modifier = Modifier.clickable {
                    val nextKey = if (chip.key != null && isFilterActive) null else chip.key
                    onSelectSection(nextKey)
                }
            ) {
                Text(
                    text = chip.label,
                    fontSize = 10.sp,
                    fontWeight = if (isFilterActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isFilterActive) c.primary else c.textSecondary,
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
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    Surface(
        color = c.bgElevated,
        shape = RoundedCornerShape(shapes.md),
        border = BorderStroke(1.dp, c.border),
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
                            color = c.primary,
                            modifier = Modifier.size(32.dp),
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isRu) "Чтение конфигурации ядра с диска..." else "Reading runtime config from disk...",
                            fontSize = 11.sp,
                            color = c.textSecondary,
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
                            tint = c.danger,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (isRu) "Ошибка чтения файла конфигурации" else "Failed to read config file",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.danger
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = errorMessage,
                            fontSize = 11.sp,
                            color = c.textSecondary,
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
                            tint = c.textDim,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = if (isRu) "Ядро Xray не запущено" else "Xray core is not running",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isRu) {
                                "Файл конфигурации ядра $currentFileName появится здесь сразу после включения VPN на главном экране."
                            } else {
                                "The runtime configuration file $currentFileName will appear here once VPN is started."
                            },
                            fontSize = 11.sp,
                            color = c.textSecondary,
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
                            tint = c.textDim,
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
                            color = c.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SentinelButton(
                            text = if (isRu) "Показать весь JSON" else "Show full JSON",
                            onClick = onClearSection,
                            variant = SentinelButtonVariant.Primary,
                            size = SentinelButtonSize.Small
                        )
                    }
                }
            }
            else -> {
                val visibleJson = filteredJson ?: currentJson
                val highlightedLines = remember(visibleJson, searchQuery, c) {
                    visibleJson.lines().mapIndexed { index, line ->
                        (index + 1) to highlightJsonLine(line, searchQuery, c)
                    }
                }
                val lineNumberWidth = remember(highlightedLines.size) {
                    when {
                        highlightedLines.size >= 10000 -> 44.dp
                        highlightedLines.size >= 1000 -> 36.dp
                        highlightedLines.size >= 100 -> 28.dp
                        else -> 22.dp
                    }
                }
                val horizontalScroll = rememberScrollState()
                val baseListModifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 460.dp)
                    .padding(12.dp)
                val listModifier = if (isWrapLines) {
                    baseListModifier
                } else {
                    baseListModifier.horizontalScroll(horizontalScroll)
                }

                SelectionContainer {
                    LazyColumn(modifier = listModifier) {
                        itemsIndexed(
                            items = highlightedLines,
                            key = { _, (lineNum, _) -> lineNum },
                            contentType = { _, _ -> "json_line" }
                        ) { _, (lineNum, annotatedLine) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = lineNum.toString(),
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = c.textDim,
                                    lineHeight = 17.sp,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier
                                        .width(lineNumberWidth)
                                        .padding(end = 10.dp)
                                )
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
