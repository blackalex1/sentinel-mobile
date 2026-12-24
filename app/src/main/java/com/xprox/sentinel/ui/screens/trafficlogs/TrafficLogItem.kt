package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemes
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors

private val XRAY_LINE_REGEX = Regex("""^(\d{4}/\d{2}/\d{2}\s+\d{2}:\d{2}:\d{2}(?:\.\d+)?)\s+\[([^\]]+)\](?:\s+\[([^\]]+)\])?\s*(.*)$""")
private val XRAY_PROTO_REGEX = Regex("""^(proxy/[a-z0-9_-]+:|transport/[a-z0-9_/]+:|app/[a-z0-9_-]+:)""")
private val TIMESTAMP_REGEX = Regex("""^\[([^\]]+)\]""")
private val TAG_REGEX = Regex("""^\[([^\]]+)\]""")
private val PORT_NUMBER_REGEX = Regex("""Port\s+(\d+)""")
private val ALERT_TAG_REGEX = Regex("""\[ALERT:[^\]]+Port\s+\d+\)\]""")

@Composable
fun TrafficLogItem(
    logLine: VisualLogEntry,
    activePorts: Set<Int>
) {
    val c = SentinelTheme.colors
    val isLineSensitive = remember(logLine.port, activePorts) {
        logLine.port != null && activePorts.contains(logLine.port)
    }
    val highlightedText = remember(logLine.line, activePorts, isLineSensitive, c) {
        val displayLine = formatLogLineDynamically(logLine.line, activePorts)
        renderHighlightedLog(displayLine, isLineSensitive, c)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (isLineSensitive) Icons.Default.Warning else Icons.Default.CheckCircle,
                contentDescription = if (isLineSensitive) "Alert" else "Info",
                tint = if (isLineSensitive) c.danger else c.success,
                modifier = Modifier
                    .size(13.dp)
                    .padding(top = 2.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = highlightedText,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                lineHeight = 15.sp
            )
        }
        HorizontalDivider(color = c.border, thickness = 0.5.dp)
    }
}

@Composable
fun XrayLogItem(line: String) {
    val c = SentinelTheme.colors
    val highlightedText = remember(line, c) { renderHighlightedXrayLog(line, c) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = highlightedText,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                lineHeight = 15.sp
            )
        }
        HorizontalDivider(color = c.border.copy(alpha = 0.7f), thickness = 0.5.dp)
    }
}

fun renderHighlightedXrayLog(
    line: String,
    colors: SentinelColors = SentinelThemes.CyberpunkDark.colors
): AnnotatedString {
    return buildAnnotatedString {
        try {
            val match = XRAY_LINE_REGEX.find(line)

            if (match != null) {
                val timestamp = match.groupValues[1]
                val level = match.groupValues[2]
                val connId = match.groupValues[3]
                val rest = match.groupValues[4]

                withStyle(SpanStyle(color = colors.textMuted)) {
                    append(timestamp)
                    append(" ")
                }

                val levelColor = when (level.lowercase()) {
                    "info" -> colors.secondary
                    "warning", "warn" -> colors.warning
                    "error", "fatal" -> colors.danger
                    else -> colors.primary
                }
                withStyle(SpanStyle(color = levelColor, fontWeight = FontWeight.Bold)) {
                    append("[")
                    append(level)
                    append("] ")
                }

                if (connId.isNotEmpty()) {
                    withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) {
                        append("[")
                        append(connId)
                        append("] ")
                    }
                }

                formatXrayBody(rest, colors)
            } else {
                formatXrayBody(line, colors)
            }
        } catch (_: Exception) {
            append(line)
        }
    }
}

private fun AnnotatedString.Builder.formatXrayBody(text: String, colors: SentinelColors) {
    var remaining = text

    val protoMatch = XRAY_PROTO_REGEX.find(remaining)
    if (protoMatch != null) {
        val proto = protoMatch.groupValues[1]
        withStyle(SpanStyle(color = colors.success, fontWeight = FontWeight.Bold)) {
            append(proto)
            append(" ")
        }
        remaining = remaining.substring(proto.length).trimStart()
    }

    val keywords = listOf(
        "connection opened to", "accepted", "taking detour", "dialing TCP to",
        "TCP Connect request to", "closed", "direct", "proxy", "block"
    )

    var cursor = 0
    while (cursor < remaining.length) {
        var foundMatch = false
        for (kw in keywords) {
            if (remaining.startsWith(kw, ignoreCase = true, startIndex = cursor)) {
                val kwColor = when (kw.lowercase()) {
                    "connection opened to", "accepted", "dialing tcp to" -> colors.secondary
                    "taking detour", "proxy" -> colors.primary
                    "direct" -> colors.success
                    "block", "closed" -> colors.danger
                    else -> colors.textPrimary
                }
                withStyle(SpanStyle(color = kwColor, fontWeight = FontWeight.Bold)) {
                    append(remaining.substring(cursor, cursor + kw.length))
                }
                cursor += kw.length
                foundMatch = true
                break
            }
        }

        if (!foundMatch) {
            val char = remaining[cursor]
            if (char == 't' && remaining.startsWith("tcp:", cursor)) {
                withStyle(SpanStyle(color = colors.success)) {
                    append("tcp:")
                }
                cursor += 4
            } else {
                append(char)
                cursor++
            }
        }
    }
}

fun renderHighlightedLog(
    line: String,
    isSensitive: Boolean,
    colors: SentinelColors = SentinelThemes.CyberpunkDark.colors
): AnnotatedString {
    return buildAnnotatedString {
        try {
            val timestampMatch = TIMESTAMP_REGEX.find(line)
            var currentIdx = 0

            if (timestampMatch != null) {
                val ts = timestampMatch.groupValues[1]
                withStyle(SpanStyle(color = colors.textMuted)) {
                    append("[")
                    append(ts)
                    append("] ")
                }
                currentIdx = timestampMatch.range.last + 2
            }

            val tagMatch = TAG_REGEX.find(line, currentIdx)
            if (tagMatch != null) {
                val tagContent = tagMatch.groupValues[1]
                val color = if (isSensitive) colors.danger else colors.secondary
                withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
                    append("[")
                    append(tagContent)
                    append("] ")
                }
                currentIdx = tagMatch.range.last + 2
            }

            val remaining = line.substring(currentIdx)
            val appLabelIdx = remaining.indexOf("App:")
            val destLabelIdx = remaining.indexOf("Dest:")
            val arrowIdx = remaining.indexOf("->")

            if (appLabelIdx != -1 && destLabelIdx != -1 && arrowIdx != -1) {
                withStyle(SpanStyle(color = colors.textMuted)) {
                    append("App: ")
                }

                val appSection = remaining.substring(appLabelIdx + 4, arrowIdx).trim()
                val pkgStartIdx = appSection.indexOf("(")
                val pkgEndIdx = appSection.indexOf(")")
                if (pkgStartIdx != -1 && pkgEndIdx != -1) {
                    val appName = appSection.substring(0, pkgStartIdx).trim()
                    val pkg = appSection.substring(pkgStartIdx, pkgEndIdx + 1)

                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) {
                        append(appName)
                    }
                    append(" ")
                    withStyle(SpanStyle(color = colors.textMuted)) {
                        append(pkg)
                    }
                } else {
                    withStyle(SpanStyle(color = colors.textPrimary, fontWeight = FontWeight.Bold)) {
                        append(appSection)
                    }
                }

                withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.Bold)) {
                    append(" -> ")
                }

                withStyle(SpanStyle(color = colors.textMuted)) {
                    append("Dest: ")
                }
                val destContent = remaining.substring(destLabelIdx + 5).trim()
                withStyle(SpanStyle(color = colors.textPrimary)) {
                    append(destContent)
                }
            } else {
                withStyle(SpanStyle(color = colors.textPrimary)) {
                    append(remaining)
                }
            }
        } catch (_: Exception) {
            append(line)
        }
    }
}

fun formatLogLineDynamically(line: String, activePorts: Set<Int>): String {
    val portMatch = PORT_NUMBER_REGEX.find(line)
    val port = portMatch?.groupValues?.get(1)?.toIntOrNull() ?: return line
    val isCurrentlySensitive = activePorts.contains(port)

    val hasAlert = line.contains("[ALERT:")
    val hasInfo = line.contains("[INFO:")

    if (isCurrentlySensitive && hasInfo) {
        return line.replace("[INFO: Port $port]", "[ALERT: Port $port]")
    } else if (!isCurrentlySensitive && hasAlert) {
        return line.replace(ALERT_TAG_REGEX, "[INFO: Port $port]")
    }

    return line
}
