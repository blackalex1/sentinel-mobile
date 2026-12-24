package com.xprox.sentinel.service.xray
import com.xprox.sentinel.service.threats.ConnectionAuditParser
import com.xprox.sentinel.service.vpn.VpnServiceController
import android.content.Context
import android.util.Log
import java.io.File
import java.io.IOException

/**
 * Low-level helpers for Xray subprocess environment setup, stdio monitoring, and log persistence.
 */
internal object XrayProcessMonitor {
    private const val TAG = "XrayProcessManager"
    private val logFileLock = Any()

    fun resetAndGetLogFile(context: Context): File {
        val logFile = File(context.filesDir, "xray.log")
        synchronized(logFileLock) {
            try {
                if (logFile.exists()) {
                    logFile.delete()
                }
                logFile.createNewFile()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to reset xray.log", e)
            }
        }
        return logFile
    }

    fun getOrCreateLogFile(context: Context): File {
        val logFile = File(context.filesDir, "xray.log")
        synchronized(logFileLock) {
            if (!logFile.exists()) {
                logFile.createNewFile()
            }
        }
        return logFile
    }

    fun appendLogLine(logFile: File, line: String) {
        synchronized(logFileLock) {
            try {
                logFile.appendText("$line\n")
            } catch (_: Exception) {
            }
        }
    }

    fun injectCommonEnv(builder: ProcessBuilder, binPath: String, protectPath: String) {
        builder.environment()["assets"] = binPath
        builder.environment()["xray.location.asset"] = binPath
        builder.environment()["v2ray.protect.path"] = protectPath
        builder.environment()["xray.protect.path"] = protectPath
        builder.environment()["V2RAY_PROTECT_PATH"] = protectPath
        builder.environment()["XRAY_PROTECT_PATH"] = protectPath
    }

    fun killProcessSafely(process: Process?) {
        process ?: return
        try {
            process.destroyForcibly()
            process.waitFor()
        } catch (_: Exception) {
        }
    }

    fun pkillLingeringXray() {
        try {
            Runtime.getRuntime().exec(arrayOf("pkill", "-9", "libxray.so")).waitFor()
            Log.i(TAG, "Executed pkill -9 libxray.so synchronously before starting core")
        } catch (_: Exception) {
            // Ignore if unexecutable
        }
    }

    /**
     * Streams subprocess stdout/stderr to [logFile], forwards telemetry, and invokes [onProcessExited]
     * when the native process terminates.
     */
    fun attachStreamMonitor(
        context: Context,
        proc: Process,
        startTime: Long,
        logFile: File,
        logTag: String,
        linePrefix: String,
        parseAudit: Boolean,
        onPortBindFailed: () -> Unit,
        onEmitLog: (String) -> Unit,
        onProcessExited: (runDurationMs: Long) -> Unit
    ) {
        Thread {
            try {
                val reader = proc.inputStream.bufferedReader()
                reader.forEachLine { line ->
                    val tagged = "$linePrefix $line"
                    Log.d(logTag, tagged)
                    if (line.contains("bind: address already in use") || line.contains("failed to listen TCP")) {
                        Log.w(TAG, "Detected Xray port binding failure in $linePrefix log output: $line")
                        onPortBindFailed()
                    }
                    if (parseAudit) {
                        ConnectionAuditParser.parseAndLog(context, line)
                    }
                    appendLogLine(logFile, tagged)
                    onEmitLog(tagged)
                }

                val exitVal = proc.waitFor()
                val runDuration = System.currentTimeMillis() - startTime
                Log.i(TAG, "$linePrefix Xray process exited with code $exitVal (duration: ${runDuration}ms)")
                onProcessExited(runDuration)
            } catch (e: Exception) {
                if (e is IOException) {
                    Log.i(TAG, "$linePrefix process input stream closed (expected during shutdown/restart)")
                } else {
                    Log.e(TAG, "Error in $linePrefix process monitor thread", e)
                }
            }
        }.start()
    }

    fun scheduleRestartBroadcast(
        context: Context,
        isEntryCore: Boolean,
        portBindFailed: Boolean,
        backoffDelayMs: Long
    ) {
        Thread {
            try {
                if (backoffDelayMs > 0L) {
                    Thread.sleep(backoffDelayMs)
                }
                VpnServiceController.restartProcess(context, isEntryCore, portBindFailed)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to restart Xray process via VpnServiceController", e)
            }
        }.start()
    }

    fun readLogs(context: Context): List<String> {
        val logFile = File(context.filesDir, "xray.log")
        synchronized(logFileLock) {
            return if (logFile.exists()) {
                try {
                    logFile.readLines(Charsets.UTF_8).filter { it.isNotEmpty() }
                } catch (_: Exception) {
                    emptyList()
                }
            } else {
                emptyList()
            }
        }
    }

    fun clearLogs(context: Context) {
        val logFile = File(context.filesDir, "xray.log")
        synchronized(logFileLock) {
            if (logFile.exists()) {
                try {
                    logFile.writeText("")
                } catch (_: Exception) {
                }
            }
        }
    }
}
