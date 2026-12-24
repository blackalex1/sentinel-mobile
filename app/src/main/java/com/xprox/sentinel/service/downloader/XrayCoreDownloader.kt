package com.xprox.sentinel.service.downloader

import android.content.Context
import android.util.Log
import com.xprox.sentinel.core.BundledXrayInfo
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.service.xray.XrayProcessManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToLong

object XrayCoreDownloader {
    private const val TAG = "XrayCoreDownloader"

    /** Returns the compile-time verified Xray-core version bundled in APK `jniLibs`. */
    fun getBundledVersion(): String = BundledXrayInfo.VERSION

    fun getInstalledVersion(@Suppress("UNUSED_PARAMETER") context: Context): String = BundledXrayInfo.VERSION

    data class DatabaseStatus(
        val geoipExists: Boolean,
        val geoipSizeFormatted: String,
        val geositeExists: Boolean,
        val geositeSizeFormatted: String,
        val isComplete: Boolean
    )

    fun getDatabaseStatus(context: Context): DatabaseStatus {
        XrayProcessManager.ensureGeoDatabasesPresent(context)
        val binDir = File(context.filesDir, "bin")
        val status = SentinelCore.getGeoFilesStatus(binDir.absolutePath)
        if (status != null) {
            val geoipBytes = (status.geoip.sizeKb * 1024.0).roundToLong()
            val geositeBytes = (status.geosite.sizeKb * 1024.0).roundToLong()
            return DatabaseStatus(
                geoipExists = status.geoip.exists,
                geoipSizeFormatted = if (status.geoip.exists) SentinelCore.formatByteSize(geoipBytes) else "Нет",
                geositeExists = status.geosite.exists,
                geositeSizeFormatted = if (status.geosite.exists) SentinelCore.formatByteSize(geositeBytes) else "Нет",
                isComplete = status.geoip.exists && status.geosite.exists
            )
        }
        return DatabaseStatus(
            geoipExists = false,
            geoipSizeFormatted = "Нет",
            geositeExists = false,
            geositeSizeFormatted = "Нет",
            isComplete = false
        )
    }

    suspend fun downloadDatabasesOnly(
        context: Context,
        onProgress: (Float) -> Unit
    ): Boolean = withContext(Dispatchers.IO) {
        val binDir = File(context.filesDir, "bin")
        if (!binDir.exists()) binDir.mkdirs()

        val geoIpUrl = "https://github.com/v2fly/geoip/releases/latest/download/geoip.dat"
        val geoSiteUrl = "https://github.com/v2fly/domain-list-community/releases/latest/download/dlc.dat"

        try {
            onProgress(0.15f)
            val result = SentinelCore.downloadGeoFiles(
                binDir = binDir.absolutePath,
                geoipUrl = geoIpUrl,
                geositeUrl = geoSiteUrl
            )
            val geoIpFile = File(binDir, "geoip.dat")
            val geoSiteFile = File(binDir, "geosite.dat")
            if (geoIpFile.exists()) geoIpFile.setReadable(true, true)
            if (geoSiteFile.exists()) geoSiteFile.setReadable(true, true)

            if (result.success) {
                onProgress(1.0f)
                Log.i(TAG, "Geo databases updated via Sentinel-Core.")
                return@withContext true
            }
            Log.e(TAG, "Sentinel-Core downloadGeoFiles errors: ${result.errors}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to download and install community databases", e)
        }
        return@withContext false
    }
}
