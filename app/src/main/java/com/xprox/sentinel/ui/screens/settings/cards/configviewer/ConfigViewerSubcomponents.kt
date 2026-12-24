package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors

enum class ConfigHopTab {
    HOP_1_ENTRY,
    HOP_2_MAIN
}

private val JSON_TOKEN_REGEX = Regex(
    """("(?:[^"\\]|\\.)*")\s*(:?)|(-?\d+(?:\.\d+)?(?:[eE][+-]?\d+)?)|(\btrue\b|\bfalse\b|\bnull\b)|([{}\[\],])"""
)

/**
 * High-performance line-by-line syntax highlighter for JSON with instant query matching.
 */
internal fun highlightJsonLine(line: String, query: String, colors: SentinelColors): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        val trimmed = line.trimStart()
        val indentLen = line.length - trimmed.length
        if (indentLen > 0) {
            append(line.substring(0, indentLen))
            cursor = indentLen
        }

        val rest = line.substring(cursor)
        var lastMatchEnd = 0

        for (match in JSON_TOKEN_REGEX.findAll(rest)) {
            if (match.range.first > lastMatchEnd) {
                append(rest.substring(lastMatchEnd, match.range.first))
            }

            val stringToken = match.groups[1]?.value
            val colonToken = match.groups[2]?.value
            val numberToken = match.groups[3]?.value
            val boolToken = match.groups[4]?.value
            val syntaxToken = match.groups[5]?.value

            when {
                stringToken != null && colonToken == ":" -> {
                    pushStyle(SpanStyle(color = colors.secondary, fontWeight = FontWeight.Bold))
                    append(stringToken)
                    pop()
                    pushStyle(SpanStyle(color = colors.textSecondary))
                    append(":")
                    pop()
                }
                stringToken != null -> {
                    pushStyle(SpanStyle(color = colors.success))
                    append(stringToken)
                    pop()
                }
                numberToken != null -> {
                    pushStyle(SpanStyle(color = colors.warning))
                    append(numberToken)
                    pop()
                }
                boolToken != null -> {
                    pushStyle(
                        SpanStyle(
                            color = if (boolToken == "true") colors.success else colors.danger,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    append(boolToken)
                    pop()
                }
                syntaxToken != null -> {
                    pushStyle(SpanStyle(color = colors.textSecondary))
                    append(syntaxToken)
                    pop()
                }
            }

            lastMatchEnd = match.range.last + 1
        }

        if (lastMatchEnd < rest.length) {
            append(rest.substring(lastMatchEnd))
        }

        if (query.isNotEmpty()) {
            val fullString = toAnnotatedString().text
            var startIndex = 0
            while (startIndex < fullString.length) {
                val foundIndex = fullString.indexOf(query, startIndex, ignoreCase = true)
                if (foundIndex < 0) break
                addStyle(
                    style = SpanStyle(
                        background = colors.warning.copy(alpha = 0.45f),
                        color = colors.textPrimary
                    ),
                    start = foundIndex,
                    end = foundIndex + query.length
                )
                startIndex = foundIndex + query.length
            }
        }
    }
}

@Composable
internal fun StatusBadgePill(
    text: String,
    textColor: Color,
    borderColor: Color
) {
    val c = SentinelTheme.colors
    Surface(
        color = c.bgSurfaceElevated,
        shape = RoundedCornerShape(SentinelTheme.shapes.xs),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = textColor,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
internal fun HopSelectorTab(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: ImageVector,
    unselectedIconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors
    val shape = RoundedCornerShape(SentinelTheme.shapes.sm)

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) c.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) c.onPrimary else unselectedIconTint,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) c.onPrimary else c.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = subtitle,
                fontSize = 8.5.sp,
                color = if (selected) c.onPrimary.copy(alpha = 0.85f) else c.textDim,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun CascadeExportChip(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    labelColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = accentColor.copy(alpha = 0.18f),
        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
        border = BorderStroke(1.dp, accentColor),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = labelColor,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
