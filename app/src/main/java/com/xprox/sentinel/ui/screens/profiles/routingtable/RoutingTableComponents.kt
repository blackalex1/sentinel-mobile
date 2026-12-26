package com.xprox.sentinel.ui.screens.profiles.routingtable

import androidx.compose.foundation.Canvas
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.Tune
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.xprox.sentinel.config.model.RoutingTableRule
import com.xprox.sentinel.config.persistence.RoutingTablePrefs
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors

@Composable
internal fun DragGripDots(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val radius = (size.minDimension * 0.13f).coerceAtLeast(1.5f)
        val colX1 = size.width * 0.28f
        val colX2 = size.width * 0.72f
        val rowY = floatArrayOf(size.height * 0.22f, size.height * 0.50f, size.height * 0.78f)
        for (y in rowY) {
            drawCircle(color = color, radius = radius, center = Offset(colX1, y))
            drawCircle(color = color, radius = radius, center = Offset(colX2, y))
        }
    }
}

internal fun ruleActionColor(action: String, c: SentinelColors): Color = when (action) {
    "BLOCKED" -> c.danger
    "DIRECT" -> c.success
    "CUSTOM" -> c.secondary
    else -> c.primary
}

internal fun resolveRuleIcon(rule: RoutingTableRule): ImageVector = when {
    rule.id == RoutingTablePrefs.CUSTOM_RULES_ID -> Icons.Default.Tune
    rule.id == "1" || rule.name.contains("BitTorrent", ignoreCase = true) -> Icons.Default.Download
    rule.id == "2" || rule.name.contains("IP", ignoreCase = true) -> Icons.Default.Dns
    rule.id == "3" || rule.name.contains("RU", ignoreCase = true) || rule.name.contains("Росси", ignoreCase = true) -> Icons.Default.Public
    rule.id == "4" || rule.name.contains("LAN", ignoreCase = true) || rule.name.contains("Local", ignoreCase = true) || rule.name.contains("Локальн", ignoreCase = true) -> Icons.Default.Router
    else -> Icons.Default.Tune
}

internal fun resolveMatcherLabel(rule: RoutingTableRule, isRu: Boolean): String = when {
    rule.id == RoutingTablePrefs.CUSTOM_RULES_ID ->
        if (isRu) "свои домены и IP (блок снизу)" else "custom domains & IPs (below)"
    rule.id == "1" || rule.conditions.equals("BitTorrent", ignoreCase = true) -> "protocol: bittorrent"
    rule.id == "2" || rule.conditions.equals("IP Checkers", ignoreCase = true) ->
        if (isRu) "чекеры IP-адреса" else "ip-checker domains"
    rule.id == "3" || rule.conditions.equals("RU Sites", ignoreCase = true) -> "geosite:ru · .ru / .рф"
    rule.id == "4" || rule.conditions.equals("Local IPs", ignoreCase = true) -> "geoip:private · RFC1918"
    else -> rule.conditions
}
