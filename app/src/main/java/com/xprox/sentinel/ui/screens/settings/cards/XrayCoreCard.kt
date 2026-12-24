package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.GeoInspectReport
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.downloader.XrayCoreDownloader
import com.xprox.sentinel.service.vpn.VpnServiceController
import com.xprox.sentinel.service.xray.XrayProcessManager
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.screens.settings.cards.coredownloader.DownloadProgressBar
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun XrayCoreCard(
    context: Context,
    isVpnActive: Boolean
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val coroutineScope = rememberCoroutineScope()

    var isXrayInstalled by remember { mutableStateOf(XrayProcessManager.isInstalled(context)) }
    val installedVersion = remember { XrayCoreDownloader.getBundledVersion() }
    var dbStatus by remember(isXrayInstalled) { mutableStateOf(XrayCoreDownloader.getDatabaseStatus(context)) }
    var geoReport by remember { mutableStateOf<GeoInspectReport?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var isDownloadingDbs by remember { mutableStateOf(false) }
    var downloadStatusText by remember { mutableStateOf(LanguageManager.getString("core_status_updating_dbs")) }

    LaunchedEffect(dbStatus.isComplete) {
        if (dbStatus.isComplete) {
            geoReport = withContext(Dispatchers.IO) {
                val binDir = File(context.filesDir, "bin")
                SentinelCore.inspectGeoFiles(
                    geositePath = File(binDir, "geosite.dat").absolutePath,
                    geoipPath = File(binDir, "geoip.dat").absolutePath
                )
            }
        } else {
            geoReport = null
        }
    }

    val triggerUpdateDatabases: () -> Unit = {
        isDownloadingDbs = true
        downloadStatusText = LanguageManager.getString("core_status_updating_dbs")
        coroutineScope.launch {
            if (isVpnActive) {
                VpnServiceController.stopVpn(context)
                delay(1000)
            }

            val success = XrayCoreDownloader.downloadDatabasesOnly(context) { progress ->
                downloadProgress = progress
            }
            isDownloadingDbs = false
            dbStatus = XrayCoreDownloader.getDatabaseStatus(context)
            isXrayInstalled = XrayProcessManager.isInstalled(context)
            if (success) {
                Toast.makeText(context, "GeoIP/GeoSite databases successfully updated!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Database update failed. Check internet connection.", Toast.LENGTH_LONG).show()
            }
        }
    }

    SentinelCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isXrayInstalled) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = "Routing Engines & Geo Status",
                    tint = if (isXrayInstalled) c.success else c.danger,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = if (isXrayInstalled) string("core_installed") else string("core_not_installed"),
                        fontSize = 13.5.sp,
                        color = c.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Xray $installedVersion • Sentinel-Core v${SentinelCore.getEngineVersion()}",
                        fontSize = 11.sp,
                        color = c.textSecondary,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            color = c.bgSurfaceElevated,
            shape = RoundedCornerShape(shapes.sm),
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = "БАЗЫ МАРШРУТИЗАЦИИ GEOIP / GEOSITE",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.secondary,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "• geoip.dat: ${dbStatus.geoipSizeFormatted}",
                        fontSize = 10.5.sp,
                        color = if (dbStatus.geoipExists) c.textPrimary else c.danger,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "• geosite.dat: ${dbStatus.geositeSizeFormatted}",
                        fontSize = 10.5.sp,
                        color = if (dbStatus.geositeExists) c.textPrimary else c.danger,
                        fontFamily = FontFamily.Monospace
                    )
                }
                geoReport?.takeIf { it.success }?.let { report ->
                    if (report.geoipCountries.isNotEmpty() || report.geositeCategories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "GeoIP: ${report.geoipCountries.size} стран  •  GeoSite: ${report.geositeCategories.size} категорий",
                            fontSize = 10.sp,
                            color = c.textMuted,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (isDownloadingDbs) {
            DownloadProgressBar(
                downloadStatusText = downloadStatusText,
                downloadProgress = downloadProgress
            )
        } else {
            SentinelButton(
                text = if (isXrayInstalled) string("core_update_dbs") else string("core_restore_dbs"),
                onClick = triggerUpdateDatabases,
                variant = if (isXrayInstalled) SentinelButtonVariant.Secondary else SentinelButtonVariant.Primary,
                size = SentinelButtonSize.Medium,
                leadingIcon = Icons.Default.Refresh,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
