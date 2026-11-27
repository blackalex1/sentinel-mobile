package com.xprox.sentinel.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.xprox.sentinel.log.LogManager

data class VisualLogEntry(
    val line: String,
    val isSensitive: Boolean,
    val appName: String,
    val packageName: String,
    val port: Int? = null
)

data class AppSelectorItem(
    val appName: String,
    val packageName: String,
    val icon: ImageBitmap? = null,
    val isSystem: Boolean = false
)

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

internal fun formatLiveVisualLogEntry(
    entry: LogManager.LogEntry,
    activePortsSet: Set<Int>
): VisualLogEntry {
    val isEntrySensitive = activePortsSet.contains(entry.port)
    val formattedLine = if (isEntrySensitive) {
        "[${entry.timestamp}] [ALERT: ${entry.service} (Port ${entry.port})] App: ${entry.appName} (${entry.packageName}) -> Dest: ${entry.destination}"
    } else {
        "[${entry.timestamp}] [INFO: Port ${entry.port}] App: ${entry.appName} (${entry.packageName}) -> Dest: ${entry.destination}"
    }
    return VisualLogEntry(
        line = formattedLine,
        isSensitive = isEntrySensitive,
        appName = entry.appName,
        packageName = entry.packageName,
        port = entry.port
    )
}

internal fun loadInstalledAppSelectorItems(context: Context): List<AppSelectorItem> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val resolveInfos = pm.queryIntentActivities(launcherIntent, 0)
    val appMap = mutableMapOf<String, AppSelectorItem>()

    resolveInfos.forEach { resolveInfo ->
        val appInfo = resolveInfo.activityInfo.applicationInfo
        val label = resolveInfo.loadLabel(pm).toString()
        val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        val icon = try {
            drawableToBitmap(appInfo.loadIcon(pm)).asImageBitmap()
        } catch (_: Exception) {
            null
        }
        appMap[appInfo.packageName] = AppSelectorItem(
            appName = label,
            packageName = appInfo.packageName,
            icon = icon,
            isSystem = isSys
        )
    }
    return appMap.values.sortedBy { it.appName }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val bitmap = if (drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) {
        Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
    } else {
        Bitmap.createBitmap(drawable.intrinsicWidth, drawable.intrinsicHeight, Bitmap.Config.ARGB_8888)
    }
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}
