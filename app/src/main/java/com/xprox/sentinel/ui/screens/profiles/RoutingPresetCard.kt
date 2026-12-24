package com.xprox.sentinel.ui.screens.profiles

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSwitch
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors

enum class QuickAction(val label: String) {
    BLOCKED("BLOCKED"),
    DIRECT("DIRECT"),
    VPN("VPN")
}

internal fun QuickAction.color(colors: SentinelColors): Color = when (this) {
    QuickAction.BLOCKED -> colors.danger
    QuickAction.DIRECT -> colors.success
    QuickAction.VPN -> colors.primary
}

internal fun QuickAction.tone(): SentinelTone = when (this) {
    QuickAction.BLOCKED -> SentinelTone.Danger
    QuickAction.DIRECT -> SentinelTone.Success
    QuickAction.VPN -> SentinelTone.Primary
}

@Composable
internal fun RoutingPresetCard(
    title: String,
    description: String,
    badgeText: String,
    isChecked: Boolean,
    action: QuickAction,
    onCheckedChange: (Boolean) -> Unit,
    onActionSelect: (QuickAction) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val actionColor = action.color(c)
    var menuExpanded by remember { mutableStateOf(false) }

    SentinelCard(
        modifier = Modifier.fillMaxWidth(),
        isHighlighted = isChecked,
        highlightColor = actionColor,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                SentinelBadge(
                    text = badgeText.uppercase(),
                    tone = action.tone()
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = description,
                    fontSize = 11.sp,
                    color = c.textSecondary,
                    lineHeight = 15.sp
                )
            }

            SentinelSwitch(
                checked = isChecked,
                onCheckedChange = onCheckedChange,
                accentColor = actionColor
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Назначение:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = c.textMuted,
                fontFamily = FontFamily.Monospace
            )

            Box {
                Surface(
                    color = actionColor.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(shapes.sm),
                    border = BorderStroke(1.dp, actionColor.copy(alpha = 0.4f)),
                    modifier = Modifier.clickable { menuExpanded = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = action.label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = actionColor,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Select Action",
                            tint = actionColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(c.bgSurfaceElevated)
                ) {
                    QuickAction.entries.forEach { act ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = act.label,
                                    color = act.color(c),
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp
                                )
                            },
                            onClick = {
                                onActionSelect(act)
                                menuExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }
}
