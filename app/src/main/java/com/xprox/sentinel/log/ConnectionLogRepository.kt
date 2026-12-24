package com.xprox.sentinel.log

import android.content.Context
import android.util.Log
import com.xprox.sentinel.core.SentinelCore
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * Disk storage and session history repository for persisted connection audit logs.
 */
internal object ConnectionLogRepository {
    private const val TAG = "ConnectionLogRepository"
    private const val LOG_FILE_NAME = "x_prox_sensitive_connections.log"

    private val logExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "sentinel-log-writer").apply {
            priority = Thread.MIN_PRIORITY
        }
    }

    fun writeLogAsyncOrSync(
        context: Context,
        timestamp: String,
        appName: String,
        packageName: String,
        destination: String,
        port: Int,
        service: String
    ) {
        val appContext = try { context.applicationContext ?: context } catch (_: Throwable) { context }
        val isUnitTest = try {
            !(System.getProperty("java.vm.name") ?: "").contains("Dalvik", ignoreCase = true)
        } catch (_: Exception) {
            false
        }

        val task = {
            writeLogInternal(appContext, timestamp, appName, packageName, destination, port, service)
        }
        if (isUnitTest) task() else logExecutor.execute(task)
    }

    @Synchronized
    private fun writeLogInternal(
        context: Context,
        timestamp: String,
        appName: String,
        packageName: String,
        destination: String,
        port: Int,
        service: String
    ) {
        try {
            val directory = context.filesDir ?: return
            val logFile = File(directory, LOG_FILE_NAME)
            val logLine = "[$timestamp] [ALERT: $service (Port $port)] App: $appName ($packageName) -> Dest: $destination\n"
            FileOutputStream(logFile, true).use { stream ->
                stream.write(logLine.toByteArray(Charsets.UTF_8))
            }
            Log.d(TAG, "Sensitive Connection Logged: $logLine")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write sensitive connection to log file", e)
        }
    }

    fun readLogs(context: Context, sessionIndex: Int = 0): List<String> {
        return try {
            val directory = context.filesDir
            val filename = if (sessionIndex == 0) LOG_FILE_NAME else "$LOG_FILE_NAME.$sessionIndex"
            val logFile = File(directory, filename)
            if (logFile.exists()) logFile.readLines(Charsets.UTF_8) else emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read logs for session $sessionIndex", e)
            emptyList()
        }
    }

    fun getSessionHistory(context: Context): List<LogManager.SessionInfo> {
        val directory = context.filesDir
        val list = mutableListOf<LogManager.SessionInfo>()

        val activeFile = File(directory, LOG_FILE_NAME)
        val activeLines = runCatching {
            if (activeFile.exists()) activeFile.readLines(Charsets.UTF_8).size else 0
        }.getOrDefault(0)
        list.add(
            LogManager.SessionInfo(
                index = 0,
                name = "Активная сессия",
                exists = activeFile.exists(),
                sizeBytes = if (activeFile.exists()) activeFile.length() else 0L,
                logCount = activeLines
            )
        )

        for (i in 1..5) {
            val histFile = File(directory, "$LOG_FILE_NAME.$i")
            val histLines = runCatching {
                if (histFile.exists()) histFile.readLines(Charsets.UTF_8).size else 0
            }.getOrDefault(0)
            list.add(
                LogManager.SessionInfo(
                    index = i,
                    name = "Предыдущая сессия $i",
                    exists = histFile.exists(),
                    sizeBytes = if (histFile.exists()) histFile.length() else 0L,
                    logCount = histLines
                )
            )
        }
        return list
    }

    @Synchronized
    fun clearDiskLogs(context: Context): Boolean {
        return try {
            val directory = context.filesDir
            val activeLog = File(directory, LOG_FILE_NAME)
            if (activeLog.exists()) activeLog.delete()
            for (i in 1..5) {
                val histFile = File(directory, "$LOG_FILE_NAME.$i")
                if (histFile.exists()) histFile.delete()
            }
            SentinelCore.clearLogs()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear logs", e)
            false
        }
    }

    fun getLogFilePath(context: Context): String = File(context.filesDir, LOG_FILE_NAME).absolutePath
}
