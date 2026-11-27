package com.xprox.sentinel.ui.components.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.theme.*

@Composable
internal fun ConfigViewerToolbar(
    isRu: Boolean,
    isChainMode: Boolean,
    currentFileName: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    isWrapLines: Boolean,
    onToggleWrap: () -> Unit,
    actions: ConfigViewerActions,
    onReload: () -> Unit
) {
    var showExportMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = DarkBg.copy(alpha = 0.65f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (searchQuery.isNotEmpty()) ElectricViolet else CardBorder
            ),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 40.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = if (searchQuery.isNotEmpty()) ElectricViolet else TextGray,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (isRu) "Поиск в JSON..." else "Search JSON...",
                            fontSize = 11.5.sp,
                            color = TextDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = TextWhite,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(ElectricViolet),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSearchQueryChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = TextGray,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        ToolbarIconAction(
            icon = Icons.AutoMirrored.Filled.WrapText,
            contentDescription = "Wrap lines",
            tint = if (isWrapLines) ElectricViolet else TextGray,
            background = if (isWrapLines) ElectricViolet.copy(alpha = 0.25f) else DarkCardElevated,
            borderColor = if (isWrapLines) ElectricViolet else CardBorder,
            onClick = onToggleWrap
        )

        ToolbarIconAction(
            icon = Icons.Default.Download,
            contentDescription = if (isRu) "Сохранить файл в память" else "Save file",
            tint = ElectricViolet,
            background = DarkCardElevated,
            borderColor = ElectricViolet.copy(alpha = 0.6f),
            onClick = actions.exportCurrentToFile
        )

        ToolbarIconAction(
            icon = Icons.Default.Share,
            contentDescription = if (isRu) "Поделиться файлом" else "Share file",
            tint = CyberCyan,
            background = DarkCardElevated,
            borderColor = CardBorder,
            onClick = actions.shareCurrentFile
        )

        Box {
            ToolbarIconAction(
                icon = Icons.Default.MoreVert,
                contentDescription = "More actions",
                tint = TextSecondary,
                background = DarkCardElevated,
                borderColor = CardBorder,
                onClick = { showExportMenu = true }
            )

            DropdownMenu(
                expanded = showExportMenu,
                onDismissRequest = { showExportMenu = false },
                modifier = Modifier
                    .background(DarkCardElevated)
                    .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
            ) {
                if (isChainMode) {
                    ToolbarMenuItem(
                        icon = Icons.Default.Download,
                        label = if (isRu) "Экспорт всех конфигов в ZIP (.zip)" else "Export all configs to ZIP",
                        tint = ElectricViolet,
                        bold = true,
                        onClick = {
                            showExportMenu = false
                            actions.exportAllToZip()
                        }
                    )
                    ToolbarMenuItem(
                        icon = Icons.Default.Download,
                        label = if (isRu) "Экспорт объединенного JSON каскада (.json)" else "Export combined cascade JSON",
                        tint = SecureGreen,
                        bold = true,
                        onClick = {
                            showExportMenu = false
                            actions.exportCombinedBundle()
                        }
                    )
                    ToolbarMenuItem(
                        icon = Icons.Default.Share,
                        label = if (isRu) "Поделиться обоими файлами (Hop 1 + 2)" else "Share both files (Hop 1 + 2)",
                        tint = CyberCyan,
                        onClick = {
                            showExportMenu = false
                            actions.shareBothFiles()
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = CardBorder)
                }

                ToolbarMenuItem(
                    icon = Icons.Default.Download,
                    label = if (isRu) "Сохранить $currentFileName" else "Save $currentFileName",
                    tint = TextWhite,
                    onClick = {
                        showExportMenu = false
                        actions.exportCurrentToFile()
                    }
                )
                ToolbarMenuItem(
                    icon = Icons.Default.Share,
                    label = if (isRu) "Поделиться $currentFileName" else "Share $currentFileName",
                    tint = TextSecondary,
                    labelColor = TextWhite,
                    onClick = {
                        showExportMenu = false
                        actions.shareCurrentFile()
                    }
                )
                ToolbarMenuItem(
                    icon = Icons.Default.ContentCopy,
                    label = if (isRu) "Скопировать текст в буфер" else "Copy raw text",
                    tint = TextGray,
                    labelColor = TextSecondary,
                    onClick = {
                        showExportMenu = false
                        actions.copyToClipboard()
                    }
                )
                ToolbarMenuItem(
                    icon = Icons.Default.Refresh,
                    label = if (isRu) "Перечитать с диска" else "Reload from disk",
                    tint = WarningAmber,
                    onClick = {
                        showExportMenu = false
                        onReload()
                    }
                )
            }
        }
    }
}

@Composable
private fun ToolbarIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    background: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .border(1.dp, borderColor, RoundedCornerShape(10.dp))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun ToolbarMenuItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    labelColor: Color = tint,
    bold: Boolean = false,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    fontSize = 11.5.sp,
                    color = labelColor,
                    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
                )
            }
        },
        onClick = onClick
    )
}
