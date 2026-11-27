package com.xprox.sentinel.ui.screens.profiles

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xprox.sentinel.theme.CardBorder
import com.xprox.sentinel.theme.DarkCardElevated
import com.xprox.sentinel.theme.ElectricViolet
import com.xprox.sentinel.theme.SecureGreen
import com.xprox.sentinel.theme.TextGray
import com.xprox.sentinel.theme.TextWhite
import com.xprox.sentinel.theme.WarningRose
import com.xprox.sentinel.ui.components.DoppelrandCard

@Composable
internal fun RoutingTablePriorityCard(
    tableRules: List<RoutingTableRule>,
    isRu: Boolean,
    onRulesChanged: (List<RoutingTableRule>) -> Unit
) {
    var draggingIndex by remember { mutableStateOf<Int?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    fun moveRule(from: Int, to: Int) {
        if (from !in tableRules.indices || to !in tableRules.indices) return
        val mutable = tableRules.toMutableList()
        val item = mutable[from]
        mutable[from] = mutable[to]
        mutable[to] = item
        onRulesChanged(mutable)
    }

    DoppelrandCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = ElectricViolet.copy(alpha = 0.35f),
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            text = if (isRu) "🛡️ ТАБЛИЦА МАРШРУТИЗАЦИИ (ПРИОРИТЕТ СВЕРХУ ВНИЗ)" else "🛡️ ROUTING TABLE (TOP-DOWN PRIORITY)",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = ElectricViolet,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.5.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isRu) "Зажмите :: для плавного перетаскивания или используйте ▲ ▼" else "Press & hold :: to drag smoothly or use ▲ ▼",
            fontSize = 11.sp,
            color = TextGray
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tableRules.forEachIndexed { index, rule ->
                RoutingRulePriorityRow(
                    index = index,
                    totalCount = tableRules.size,
                    rule = rule,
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
                        val thresholdPx = 140f
                        if (dragOffsetY < -thresholdPx && currentIdx > 0) {
                            moveRule(currentIdx, currentIdx - 1)
                            draggingIndex = currentIdx - 1
                            dragOffsetY += thresholdPx
                        } else if (dragOffsetY > thresholdPx && currentIdx < tableRules.size - 1) {
                            moveRule(currentIdx, currentIdx + 1)
                            draggingIndex = currentIdx + 1
                            dragOffsetY -= thresholdPx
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

@Composable
private fun RoutingRulePriorityRow(
    index: Int,
    totalCount: Int,
    rule: RoutingTableRule,
    isDraggingThis: Boolean,
    dragOffsetY: Float,
    onDragStart: () -> Unit,
    onDragEndOrCancel: () -> Unit,
    onVerticalDrag: (Float) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onActionSelected: (String) -> Unit,
    onEnabledChanged: (Boolean) -> Unit
) {
    var ruleMenuExpanded by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isDraggingThis) 1.04f else 1.0f, label = "scale")
    val elevation by animateDpAsState(if (isDraggingThis) 12.dp else 0.dp, label = "elevation")

    val actionColor = when (rule.action) {
        "BLOCKED" -> WarningRose
        "DIRECT" -> SecureGreen
        else -> ElectricViolet
    }

    Surface(
        color = if (isDraggingThis) DarkCardElevated.copy(alpha = 0.95f) else DarkCardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (isDraggingThis) 2.dp else 1.dp,
            color = if (isDraggingThis) ElectricViolet else if (rule.enabled) actionColor.copy(alpha = 0.35f) else CardBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDraggingThis) 10f else 1f)
            .graphicsLayer {
                translationY = if (isDraggingThis) dragOffsetY else 0f
                scaleX = scale
                scaleY = scale
                shadowElevation = elevation.toPx()
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Drag Handle",
                tint = if (isDraggingThis) ElectricViolet else TextWhite.copy(alpha = 0.6f),
                modifier = Modifier
                    .size(22.dp)
                    .padding(end = 4.dp)
                    .pointerInput(totalCount) {
                        detectVerticalDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = onDragEndOrCancel,
                            onDragCancel = onDragEndOrCancel,
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                onVerticalDrag(dragAmount)
                            }
                        )
                    }
            )

            Text(
                text = "#${index + 1}",
                color = ElectricViolet,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(end = 6.dp)
            )

            Column(
                modifier = Modifier.padding(end = 8.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowUp,
                    contentDescription = "Move Up",
                    tint = if (index > 0) TextWhite else TextGray.copy(alpha = 0.25f),
                    modifier = Modifier
                        .size(13.dp)
                        .clickable(enabled = index > 0, onClick = onMoveUp)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Move Down",
                    tint = if (index < totalCount - 1) TextWhite else TextGray.copy(alpha = 0.25f),
                    modifier = Modifier
                        .size(13.dp)
                        .clickable(enabled = index < totalCount - 1, onClick = onMoveDown)
                )
            }

            Text(
                text = rule.name,
                color = TextWhite,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Box(modifier = Modifier.padding(end = 6.dp)) {
                Surface(
                    color = actionColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, actionColor.copy(alpha = 0.45f)),
                    modifier = Modifier.clickable { ruleMenuExpanded = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = rule.action,
                            color = actionColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Action",
                            tint = actionColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = ruleMenuExpanded,
                    onDismissRequest = { ruleMenuExpanded = false },
                    modifier = Modifier.background(DarkCardElevated)
                ) {
                    listOf("BLOCKED", "DIRECT", "VPN").forEach { act ->
                        val actColor = when (act) {
                            "BLOCKED" -> WarningRose
                            "DIRECT" -> SecureGreen
                            else -> ElectricViolet
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = act,
                                    color = actColor,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            },
                            onClick = {
                                onActionSelected(act)
                                ruleMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Switch(
                checked = rule.enabled,
                onCheckedChange = onEnabledChanged,
                modifier = Modifier.scale(0.85f),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = actionColor,
                    checkedTrackColor = actionColor.copy(alpha = 0.35f),
                    uncheckedThumbColor = TextGray,
                    uncheckedTrackColor = CardBorder
                )
            )
        }
    }
}
