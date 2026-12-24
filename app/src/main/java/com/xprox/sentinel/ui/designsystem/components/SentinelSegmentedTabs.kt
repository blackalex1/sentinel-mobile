package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

data class SentinelTabItem(
    val id: String,
    val label: String,
    val testTag: String? = null
)

@Composable
fun SentinelSegmentedTabs(
    tabs: List<SentinelTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = SentinelTheme.colors.primary
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val containerShape = RoundedCornerShape(SentinelTheme.shapes.md)
    val pillShape = RoundedCornerShape(SentinelTheme.shapes.sm)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .background(if (isObsidian) c.bgInput else c.bgSurfaceElevated, containerShape)
            .border(1.dp, if (isObsidian) c.shellBorder else c.border, containerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            val tagMod = if (tab.testTag != null) Modifier.testTag(tab.testTag) else Modifier
            val selectedBg = if (isObsidian) accentColor.copy(alpha = 0.24f) else accentColor.copy(alpha = 0.22f)
            val selectedBorder = if (isObsidian) c.borderHighlight else accentColor.copy(alpha = 0.65f)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .then(tagMod)
                    .clip(pillShape)
                    .clickable { onSelect(index) },
                shape = pillShape,
                color = if (selected) selectedBg else Color.Transparent,
                border = if (selected) BorderStroke(1.dp, selectedBorder) else null
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        fontSize = if (isObsidian) 12.sp else 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontFamily = if (isObsidian) FontFamily.SansSerif else FontFamily.Monospace,
                        color = if (selected) c.textPrimary else c.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
