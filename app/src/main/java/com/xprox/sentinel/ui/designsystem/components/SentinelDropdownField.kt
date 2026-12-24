package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

data class DropdownOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
    val badge: String? = null,
    val badgeColor: Color? = null
)

@Composable
fun <T> SentinelDropdownField(
    label: String,
    selectedValue: T,
    options: List<DropdownOption<T>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = SentinelTheme.colors.secondary,
    enabled: Boolean = true,
    fallbackLabel: (T) -> String = { it.toString() }
) {
    val c = SentinelTheme.colors
    val inputShape = RoundedCornerShape(SentinelTheme.shapes.inputRadius)
    var expanded by remember { mutableStateOf(false) }
    var anchorWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val anchorWidthDp: Dp = with(density) { anchorWidthPx.toDp() }
    val selectedOption = options.firstOrNull { it.value == selectedValue }
    val displayText = selectedOption?.label ?: fallbackLabel(selectedValue)

    val borderColor by animateColorAsState(
        targetValue = when {
            !enabled -> c.border.copy(alpha = 0.5f)
            expanded -> accentColor
            else -> c.border
        },
        animationSpec = tween(200),
        label = "dropdownBorder"
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(200),
        label = "dropdownChevron"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { anchorWidthPx = it.size.width }
    ) {
        Surface(
            color = if (enabled) c.bgInput else c.bgInput.copy(alpha = 0.5f),
            shape = inputShape,
            border = BorderStroke(if (expanded) 1.5.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .clip(inputShape)
                .clickable(enabled = enabled) { expanded = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (expanded) accentColor else c.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            color = if (expanded) accentColor else c.textMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = displayText,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (enabled) c.textPrimary else c.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val badge = selectedOption?.badge
                            if (!badge.isNullOrBlank()) {
                                OptionBadgeChip(
                                    text = badge,
                                    color = selectedOption.badgeColor ?: c.secondary,
                                    bordered = true,
                                    fontSizeSp = 9f
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (expanded) accentColor else c.textMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }
        }

        val menuModifier = if (anchorWidthDp > 0.dp) {
            Modifier.widthIn(min = anchorWidthDp, max = anchorWidthDp.coerceAtLeast(340.dp))
        } else {
            Modifier.widthIn(min = 240.dp, max = 340.dp)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = c.bgSurfaceElevated,
            shape = RoundedCornerShape(SentinelTheme.shapes.md),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
            modifier = menuModifier
        ) {
            options.forEach { option ->
                val isSelected = option.value == selectedValue
                DropdownMenuItem(
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = option.label,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) accentColor else c.textPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (!option.badge.isNullOrBlank()) {
                                        OptionBadgeChip(
                                            text = option.badge,
                                            color = option.badgeColor ?: c.secondary,
                                            bordered = true,
                                            fontSizeSp = 8.5f
                                        )
                                    }
                                }
                                if (!option.subtitle.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = option.subtitle,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        color = c.textMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.size(16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    },
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    },
                    modifier = Modifier.background(
                        if (isSelected) accentColor.copy(alpha = 0.10f) else Color.Transparent
                    )
                )
            }
        }
    }
}

@Composable
private fun OptionBadgeChip(
    text: String,
    color: Color,
    bordered: Boolean,
    fontSizeSp: Float
) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(5.dp),
        border = if (bordered) BorderStroke(0.7.dp, color.copy(alpha = 0.35f)) else null
    ) {
        Text(
            text = text,
            fontSize = fontSizeSp.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun SentinelDropdownOrCustomField(
    label: String,
    value: String,
    presets: List<DropdownOption<String>>,
    onValueChange: (String) -> Unit,
    customOptionLabel: String,
    customPlaceholder: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = SentinelTheme.colors.secondary
) {
    val c = SentinelTheme.colors
    val isPreset = presets.any { it.value.equals(value, ignoreCase = true) }
    var customMode by remember(value) { mutableStateOf(value.isNotEmpty() && !isPreset) }

    val sentinelCustomKey = "__SENTINEL_CUSTOM__"
    val dropdownOptions = remember(presets, customOptionLabel, c.primary) {
        presets + DropdownOption(
            value = sentinelCustomKey,
            label = customOptionLabel,
            badge = "RAW",
            badgeColor = c.primary
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!customMode) {
            val matchedValue = presets.firstOrNull { it.value.equals(value, ignoreCase = true) }?.value ?: value
            SentinelDropdownField(
                label = label,
                selectedValue = matchedValue,
                options = dropdownOptions,
                onSelect = { picked ->
                    if (picked == sentinelCustomKey) {
                        customMode = true
                    } else {
                        onValueChange(picked)
                    }
                },
                icon = icon,
                accentColor = accentColor
            )
        }

        AnimatedVisibility(visible = customMode) {
            SentinelTextField(
                value = value,
                onValueChange = onValueChange,
                label = label,
                placeholder = customPlaceholder,
                accentColor = accentColor,
                useMonospace = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            customMode = false
                            if (!presets.any { it.value.equals(value, ignoreCase = true) }) {
                                onValueChange(presets.firstOrNull()?.value ?: "")
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Back to presets",
                            tint = c.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )
        }
    }
}
