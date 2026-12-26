package com.xprox.sentinel.ui.screens.profiles.routingtable

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.xprox.sentinel.config.model.RoutingTableRule
import com.xprox.sentinel.config.persistence.RoutingTablePrefs
import com.xprox.sentinel.ui.designsystem.components.SentinelSwitch
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
internal fun RoutingRulePriorityRow(
    index: Int,
    totalCount: Int,
    rule: RoutingTableRule,
    isRu: Boolean,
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
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    var ruleMenuExpanded by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (isDraggingThis) 1.03f else 1.0f, label = "scale")
    val elevation by animateDpAsState(if (isDraggingThis) 12.dp else 0.dp, label = "elevation")

    val actionColor = ruleActionColor(rule.action, c)
    val rowShape = remember(shapes.md) { RoundedCornerShape(shapes.md) }
    val pillShape = remember(shapes.sm) { RoundedCornerShape(shapes.sm) }
    val iconBadgeShape = remember(shapes.sm) { RoundedCornerShape(shapes.sm) }

    val transition = updateTransition(targetState = rule.enabled, label = "ruleRowState")
    val animStripeColor by transition.animateColor(
        transitionSpec = { tween(220) },
        label = "stripeColor"
    ) { enabled ->
        if (enabled) actionColor.copy(alpha = 0.85f) else c.textDim.copy(alpha = 0.35f)
    }
    val animBorderColor by transition.animateColor(
        transitionSpec = { tween(220) },
        label = "borderColor"
    ) { enabled ->
        if (enabled) c.shellBorderHighlight else c.border
    }

    val containerBg = when {
        isDraggingThis -> c.bgInputFocus
        rule.enabled -> c.bgSurfaceElevated
        else -> c.bgSurface
    }
    val finalBorderColor = if (isDraggingThis) c.accent else animBorderColor
    val ruleIcon = remember(rule.id, rule.name) { resolveRuleIcon(rule) }
    val matcherLabel = remember(rule.id, rule.conditions, isRu) { resolveMatcherLabel(rule, isRu) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDraggingThis) 10f else 1f)
            .graphicsLayer {
                translationY = if (isDraggingThis) dragOffsetY else 0f
                scaleX = scale
                scaleY = scale
                shadowElevation = elevation.toPx()
            }
            .clip(rowShape)
            .background(containerBg, rowShape)
            .drawBehind {
                drawRect(
                    color = animStripeColor,
                    size = Size(width = 3.dp.toPx(), height = size.height)
                )
            }
            .border(
                width = if (isDraggingThis) 1.5.dp else 1.dp,
                color = finalBorderColor,
                shape = rowShape
            )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top zone: Grip handle, priority pill, icon, rule title + matcher, enable switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 24.dp, height = 34.dp)
                        .clip(pillShape)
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
                ) {
                    DragGripDots(
                        color = if (isDraggingThis) c.accent else c.textMuted,
                        modifier = Modifier.size(width = 10.dp, height = 16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(min = 28.dp)
                        .height(24.dp)
                        .clip(pillShape)
                        .background(
                            if (rule.enabled) c.primary.copy(alpha = 0.14f) else c.bgInput,
                            pillShape
                        )
                        .border(
                            0.8.dp,
                            if (rule.enabled) c.primary.copy(alpha = 0.35f) else c.border,
                            pillShape
                        )
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = "#${index + 1}",
                        color = if (rule.enabled) c.accent else c.textMuted,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(iconBadgeShape)
                        .background(
                            if (rule.enabled) actionColor.copy(alpha = 0.12f) else c.bgInput,
                            iconBadgeShape
                        )
                        .border(
                            0.8.dp,
                            if (rule.enabled) actionColor.copy(alpha = 0.28f) else c.border,
                            iconBadgeShape
                        )
                ) {
                    Icon(
                        imageVector = ruleIcon,
                        contentDescription = null,
                        tint = if (rule.enabled) actionColor else c.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = rule.name,
                        color = if (rule.enabled) c.textPrimary else c.textMuted,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (matcherLabel.isNotEmpty()) {
                        Text(
                            text = matcherLabel,
                            color = if (rule.enabled) c.textMuted else c.textDim,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                SentinelSwitch(
                    checked = rule.enabled,
                    onCheckedChange = onEnabledChanged,
                    accentColor = actionColor,
                    modifier = Modifier.scale(0.84f)
                )
            }

            // Hairline divider separating metadata row from controls footer
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .height(0.5.dp)
                    .background(c.border.copy(alpha = 0.65f))
            )

            // Bottom zone: Action selector pill + segmented Up/Down stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 10.dp, top = 7.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    val isCustomRow = rule.id == RoutingTablePrefs.CUSTOM_RULES_ID
                    val pillAlphaBg = if (rule.enabled) 0.15f else 0.06f
                    val pillAlphaBorder = if (rule.enabled) 0.40f else 0.20f
                    val contentAlpha = if (rule.enabled) 1f else 0.65f

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(pillShape)
                            .background(actionColor.copy(alpha = pillAlphaBg), pillShape)
                            .border(1.dp, actionColor.copy(alpha = pillAlphaBorder), pillShape)
                            .let { mod ->
                                if (isCustomRow) mod else mod.clickable { ruleMenuExpanded = true }
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .alpha(contentAlpha)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(actionColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isCustomRow) (if (isRu) "СВОИ ЦЕЛИ" else "PER-RULE") else rule.action,
                            color = actionColor,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        if (!isCustomRow) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Select Action",
                                tint = actionColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    if (ruleMenuExpanded) {
                        DropdownMenu(
                            expanded = true,
                            onDismissRequest = { ruleMenuExpanded = false },
                            modifier = Modifier.background(c.bgSurfaceElevated)
                        ) {
                            listOf("BLOCKED", "DIRECT", "VPN").forEach { act ->
                                val actColor = ruleActionColor(act, c)
                                val isCurrent = rule.action == act
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(actColor)
                                            )
                                            Text(
                                                text = act,
                                                color = actColor,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp
                                            )
                                        }
                                    },
                                    trailingIcon = if (isCurrent) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = actColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        onActionSelected(act)
                                        ruleMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Segmented Up / Down priority stepper with comfortable touch targets
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(pillShape)
                        .background(c.bgInput, pillShape)
                        .border(0.8.dp, c.border, pillShape)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 34.dp, height = 26.dp)
                            .clickable(enabled = index > 0, onClick = onMoveUp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = "Move Up",
                            tint = if (index > 0) c.textPrimary else c.textMuted.copy(alpha = 0.25f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(0.8.dp)
                            .height(16.dp)
                            .background(c.border)
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(width = 34.dp, height = 26.dp)
                            .clickable(enabled = index < totalCount - 1, onClick = onMoveDown)
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Move Down",
                            tint = if (index < totalCount - 1) c.textPrimary else c.textMuted.copy(alpha = 0.25f),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
        }
    }
}
