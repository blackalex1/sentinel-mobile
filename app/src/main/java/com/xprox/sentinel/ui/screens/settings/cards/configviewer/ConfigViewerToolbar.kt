package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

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
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    var showExportMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = c.bgInput,
            shape = RoundedCornerShape(shapes.inputRadius),
            border = BorderStroke(
                width = 1.dp,
                color = if (searchQuery.isNotEmpty()) c.primary else c.border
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
                    tint = if (searchQuery.isNotEmpty()) c.primary else c.textMuted,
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
                            color = c.textDim,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = c.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        cursorBrush = SolidColor(c.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(RoundedCornerShape(shapes.xs))
                            .clickable { onSearchQueryChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = c.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        ToolbarIconAction(
            icon = Icons.AutoMirrored.Filled.WrapText,
            contentDescription = "Wrap lines",
            tint = if (isWrapLines) c.primary else c.textMuted,
            background = if (isWrapLines) c.primary.copy(alpha = 0.25f) else c.bgSurfaceElevated,
            borderColor = if (isWrapLines) c.primary else c.border,
            onClick = onToggleWrap
        )

        ToolbarIconAction(
            icon = Icons.Default.Download,
            contentDescription = if (isRu) "Сохранить файл в память" else "Save file",
            tint = c.primary,
            background = c.bgSurfaceElevated,
            borderColor = c.primary.copy(alpha = 0.6f),
            onClick = actions.exportCurrentToFile
        )

        ToolbarIconAction(
            icon = Icons.Default.Share,
            contentDescription = if (isRu) "Поделиться файлом" else "Share file",
            tint = c.secondary,
            background = c.bgSurfaceElevated,
            borderColor = c.border,
            onClick = actions.shareCurrentFile
        )

        Box {
            ToolbarIconAction(
                icon = Icons.Default.MoreVert,
                contentDescription = "More actions",
                tint = c.textSecondary,
                background = c.bgSurfaceElevated,
                borderColor = c.border,
                onClick = { showExportMenu = true }
            )

            DropdownMenu(
                expanded = showExportMenu,
                onDismissRequest = { showExportMenu = false },
                modifier = Modifier
                    .background(c.bgSurfaceElevated)
                    .border(1.dp, c.border, RoundedCornerShape(shapes.sm))
            ) {
                if (isChainMode) {
                    ToolbarMenuItem(
                        icon = Icons.Default.Download,
                        label = if (isRu) "Экспорт всех конфигов в ZIP (.zip)" else "Export all configs to ZIP",
                        tint = c.primary,
                        bold = true,
                        onClick = {
                            showExportMenu = false
                            actions.exportAllToZip()
                        }
                    )
                    ToolbarMenuItem(
                        icon = Icons.Default.Download,
                        label = if (isRu) "Экспорт объединенного JSON каскада (.json)" else "Export combined cascade JSON",
                        tint = c.success,
                        bold = true,
                        onClick = {
                            showExportMenu = false
                            actions.exportCombinedBundle()
                        }
                    )
                    ToolbarMenuItem(
                        icon = Icons.Default.Share,
                        label = if (isRu) "Поделиться обоими файлами (Hop 1 + 2)" else "Share both files (Hop 1 + 2)",
                        tint = c.secondary,
                        onClick = {
                            showExportMenu = false
                            actions.shareBothFiles()
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = c.border)
                }

                ToolbarMenuItem(
                    icon = Icons.Default.Download,
                    label = if (isRu) "Сохранить $currentFileName" else "Save $currentFileName",
                    tint = c.textPrimary,
                    onClick = {
                        showExportMenu = false
                        actions.exportCurrentToFile()
                    }
                )
                ToolbarMenuItem(
                    icon = Icons.Default.Share,
                    label = if (isRu) "Поделиться $currentFileName" else "Share $currentFileName",
                    tint = c.textSecondary,
                    labelColor = c.textPrimary,
                    onClick = {
                        showExportMenu = false
                        actions.shareCurrentFile()
                    }
                )
                ToolbarMenuItem(
                    icon = Icons.Default.ContentCopy,
                    label = if (isRu) "Скопировать текст в буфер" else "Copy raw text",
                    tint = c.textMuted,
                    labelColor = c.textSecondary,
                    onClick = {
                        showExportMenu = false
                        actions.copyToClipboard()
                    }
                )
                ToolbarMenuItem(
                    icon = Icons.Default.Refresh,
                    label = if (isRu) "Перечитать с диска" else "Reload from disk",
                    tint = c.warning,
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
    val shape = RoundedCornerShape(SentinelTheme.shapes.inputRadius)
    Surface(
        color = background,
        shape = shape,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(38.dp)
            .clip(shape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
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
