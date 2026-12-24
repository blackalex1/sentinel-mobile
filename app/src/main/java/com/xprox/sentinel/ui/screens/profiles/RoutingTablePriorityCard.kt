package com.xprox.sentinel.ui.screens.profiles

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.model.RoutingTableRule
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.screens.profiles.routingtable.DragGripDots
import com.xprox.sentinel.ui.screens.profiles.routingtable.RoutingRulePriorityRow

@Composable
internal fun RoutingTablePriorityCard(
    tableRules: List<RoutingTableRule>,
    isRu: Boolean,
    onRulesChanged: (List<RoutingTableRule>) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val dragThresholdPx = with(LocalDensity.current) { 72.dp.toPx() }
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val enabledCount = remember(tableRules) { tableRules.count { it.enabled } }
    val hintShape = remember(shapes.sm) { RoundedCornerShape(shapes.sm) }

    fun moveRule(from: Int, to: Int) {
        if (from !in tableRules.indices || to !in tableRules.indices) return
        val mutable = tableRules.toMutableList()
        val item = mutable[from]
        mutable[from] = mutable[to]
        mutable[to] = item
        onRulesChanged(mutable)
    }

    SentinelCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = c.primary.copy(alpha = 0.35f),
        contentPadding = PaddingValues(16.dp)
    ) {
        SentinelSectionHeader(
            title = if (isRu) "ТАБЛИЦА МАРШРУТИЗАЦИИ" else "ROUTING TABLE",
            subtitle = if (isRu) "Приоритет: сверху вниз" else "Priority: top-to-bottom",
            icon = Icons.Default.SwapVert,
            accentColor = c.primary,
            trailing = {
                Spacer(modifier = Modifier.width(8.dp))
                SentinelBadge(
                    text = if (isRu) "$enabledCount/${tableRules.size} АКТИВНО" else "$enabledCount/${tableRules.size} ACTIVE",
                    tone = if (enabledCount > 0) SentinelTone.Primary else SentinelTone.Neutral,
                    showDot = enabledCount > 0,
                    isPill = true
                )
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(hintShape)
                .background(c.bgInput, hintShape)
                .border(0.5.dp, c.border, hintShape)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                DragGripDots(
                    color = c.textMuted,
                    modifier = Modifier.size(width = 10.dp, height = 14.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRu) "Потяните за точки или используйте ▲ ▼" else "Drag grip handle or use ▲ ▼",
                    fontSize = 10.5.sp,
                    color = c.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (tableRules.isNotEmpty()) {
                Text(
                    text = "#1 → #${tableRules.size}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = c.accent,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            tableRules.forEachIndexed { index, rule ->
                RoutingRulePriorityRow(
                    index = index,
                    totalCount = tableRules.size,
                    rule = rule,
                    isRu = isRu,
                    isDraggingThis = draggingIndex == index,
                    dragOffsetY = dragOffsetY,
                    onDragStart = {
                        draggingIndex = index
                        dragOffsetY = 0f
                    },
                    onDragEndOrCancel = {
                        draggingIndex = null
                        dragOffsetY = 0f
                    },
                    onVerticalDrag = { dragAmount ->
                        val currentIdx = draggingIndex ?: return@RoutingRulePriorityRow
                        dragOffsetY += dragAmount
                        if (dragOffsetY < -dragThresholdPx && currentIdx > 0) {
                            moveRule(currentIdx, currentIdx - 1)
                            draggingIndex = currentIdx - 1
                            dragOffsetY += dragThresholdPx
                        } else if (dragOffsetY > dragThresholdPx && currentIdx < tableRules.size - 1) {
                            moveRule(currentIdx, currentIdx + 1)
                            draggingIndex = currentIdx + 1
                            dragOffsetY -= dragThresholdPx
                        }
                    },
                    onMoveUp = { moveRule(index, index - 1) },
                    onMoveDown = { moveRule(index, index + 1) },
                    onActionSelected = { act ->
                        onRulesChanged(tableRules.mapIndexed { i, r -> if (i == index) r.copy(action = act) else r })
                    },
                    onEnabledChanged = { chk ->
                        onRulesChanged(tableRules.mapIndexed { i, r -> if (i == index) r.copy(enabled = chk) else r })
                    }
                )
            }
        }
    }
}
