package com.xprox.sentinel.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class InstalledAppEntry(
    val appName: String,
    val packageName: String,
    val icon: ImageBitmap? = null,
    val isSystem: Boolean = false
)

/**
 * Single repository for querying launcher applications and converting icons cleanly.
 */
object InstalledAppsRepository {
    suspend fun getLauncherApps(context: Context, iconSizePx: Int = 96): List<InstalledAppEntry> =
        withContext(Dispatchers.IO) {
            getLauncherAppsSync(context, iconSizePx)
        }

    fun getLauncherAppsSync(context: Context, iconSizePx: Int = 96): List<InstalledAppEntry> {
        val appMap = mutableMapOf<String, InstalledAppEntry>()
        try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = pm.queryIntentActivities(mainIntent, 0)
            resolveInfos.forEach { resolveInfo ->
                val appInfo = resolveInfo.activityInfo.applicationInfo
                val label = try {
                    resolveInfo.loadLabel(pm).toString()
                } catch (_: Throwable) {
                    appInfo.packageName
                }
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val icon = try {
                    drawableToBitmap(appInfo.loadIcon(pm), targetSize = iconSizePx).asImageBitmap()
                } catch (_: Throwable) {
                    null
                }
                appMap[appInfo.packageName] = InstalledAppEntry(
                    appName = label,
                    packageName = appInfo.packageName,
                    icon = icon,
                    isSystem = isSystem
                )
            }
        } catch (_: Throwable) {
            // PackageManager query may be restricted in headless unit tests
        }
        return appMap.values.sortedBy { it.appName }
    }

    fun drawableToBitmap(drawable: Drawable, targetSize: Int = 96): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= targetSize && src.height <= targetSize) {
                return src
            }
            return Bitmap.createScaledBitmap(src, targetSize, targetSize, true)
        }
        val width = if (drawable.intrinsicWidth > 0) minOf(drawable.intrinsicWidth, targetSize) else targetSize
        val height = if (drawable.intrinsicHeight > 0) minOf(drawable.intrinsicHeight, targetSize) else targetSize
        val bitmap = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
