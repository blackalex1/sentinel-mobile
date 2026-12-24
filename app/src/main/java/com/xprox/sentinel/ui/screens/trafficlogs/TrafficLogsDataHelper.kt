package com.xprox.sentinel.ui.screens.trafficlogs

import android.content.Context
import com.xprox.sentinel.core.models.AndroidLogEntry
import com.xprox.sentinel.data.InstalledAppEntry
import com.xprox.sentinel.data.InstalledAppsRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VisualLogEntry(
    val line: String,
    val isSensitive: Boolean,
    val appName: String,
    val packageName: String,
    val port: Int? = null
)

typealias AppSelectorItem = InstalledAppEntry

internal fun parseHistoricalVisualLogs(
    loadedLines: List<String>,
    activePortsSet: Set<Int>
): List<VisualLogEntry> {
    return loadedLines.reversed().map { line ->
        val isSensitive = activePortsSet.any { port -> line.contains("Port $port") || line.contains(":$port") }
        var appName = "System"
        var packageName = "android"
        if (line.contains("App: ")) {
            val afterApp = line.substringAfter("App: ")
            appName = afterApp.substringBefore(" (")
            packageName = afterApp.substringAfter("(").substringBefore(")")
        }
        VisualLogEntry(line = line, isSensitive = isSensitive, appName = appName, packageName = packageName)
    }
}

internal fun formatCoreVisualLogEntry(
    entry: AndroidLogEntry,
    activePortsSet: Set<Int>
): VisualLogEntry {
    val isBlocked = entry.action.equals("block", ignoreCase = true) ||
        entry.threatType.equals("THREAT", ignoreCase = true)
    val isEntrySensitive = isBlocked || activePortsSet.contains(entry.destinationPort)
    val timeStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        .format(Date(if (entry.timestamp > 0L) entry.timestamp else System.currentTimeMillis()))
    val service = entry.serviceName?.takeIf { it.isNotBlank() } ?: "Unknown Service"
    val destination = "${entry.destinationIp}:${entry.destinationPort}"
    val formattedLine = if (isEntrySensitive) {
        "[$timeStr] [ALERT: $service (Port ${entry.destinationPort})] App: ${entry.appName} (${entry.packageName}) -> Dest: $destination"
    } else {
        "[$timeStr] [INFO: Port ${entry.destinationPort}] App: ${entry.appName} (${entry.packageName}) -> Dest: $destination"
    }
    return VisualLogEntry(
        line = formattedLine,
        isSensitive = isEntrySensitive,
        appName = entry.appName,
        packageName = entry.packageName,
        port = entry.destinationPort
    )
}

internal fun loadInstalledAppSelectorItems(context: Context): List<AppSelectorItem> =
    InstalledAppsRepository.getLauncherAppsSync(context)
