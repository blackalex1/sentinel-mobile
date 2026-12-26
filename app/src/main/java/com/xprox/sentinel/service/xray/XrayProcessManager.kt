package com.xprox.sentinel.service.xray
import com.xprox.sentinel.service.vpn.ProtectServer
import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.io.FileDescriptor
import java.util.concurrent.TimeUnit

/**
 * Manages the lifecycle of native Xray-core main and multi-hop entry subprocesses.
 */
object XrayProcessManager {
    private const val TAG = "XrayProcessManager"
    private const val NATIVE_XRAY_LIB_NAME = "libxray.so"
    private const val MAX_CONSECUTIVE_RESTARTS = 3

    @Volatile
    private var xrayProcess: Process? = null

    @Volatile
    private var entryProcess: Process? = null

    @Volatile
    var lastStartTime: Long = 0L
        private set

    @Volatile
    var consecutiveFailures: Int = 0
        private set

    @Volatile
    var entryConsecutiveFailures: Int = 0
        private set

    @Volatile
    var mainConsecutiveFailures: Int = 0
        private set

    @Volatile
    var lastPortBindFailed: Boolean = false
        private set

    @Volatile
    var lastEntryFailureReason: String? = null
        private set

    // Do not replay old lines across tab re-subscriptions: initial history comes from xray.log,
    // otherwise clearing logs on disk still resurrects cached SharedFlow lines when reopening the tab.
    private val _xrayLogFlow = MutableSharedFlow<String>(
        replay = 0,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val xrayLogFlow: SharedFlow<String> = _xrayLogFlow.asSharedFlow()

    /**
     * Checks if any native Xray core subprocess is currently active and alive.
     */
    fun isProcessRunning(): Boolean {
        return (xrayProcess?.isAlive == true) || (entryProcess?.isAlive == true)
    }

    fun isMainProcessRunning(): Boolean = xrayProcess?.isAlive == true
    fun isEntryProcessRunning(): Boolean = entryProcess?.isAlive == true

    internal fun isEntryInstanceAlive(proc: Process): Boolean {
        return entryProcess === proc && proc.isAlive
    }

    internal fun updateLastEntryFailureReason(reason: String?) {
        lastEntryFailureReason = reason
    }

    internal fun clearEntryProcessIfMatches(proc: Process) {
        synchronized(this) {
            if (entryProcess === proc) {
                entryProcess = null
            }
        }
    }

    internal fun resetFailureCounters() {
        synchronized(this) {
            entryConsecutiveFailures = 0
            mainConsecutiveFailures = 0
            consecutiveFailures = 0
        }
    }

    internal fun resetStateForEntryStart(): Long {
        killExistingXrayProcessesSync()
        lastPortBindFailed = false
        val startTime = System.currentTimeMillis()
        lastStartTime = startTime
        return startTime
    }

    internal fun registerEntryProcess(
        context: Context,
        entryProc: Process,
        startTime: Long,
        logFile: File
    ) {
        entryProcess = entryProc
        attachMonitor(
            context = context,
            proc = entryProc,
            startTime = startTime,
            logFile = logFile,
            logTag = "XrayEntryProcess",
            linePrefix = "[EntryCore]",
            isEntryCore = true,
            parseAudit = false
        )
    }

    internal fun emitProcessBanner(logFile: File, message: String) {
        Log.i(TAG, message)
        XrayProcessMonitor.appendLogLine(logFile, message)
        _xrayLogFlow.tryEmit(message)
    }

    /**
     * Terminate any lingering native xray binary subprocesses under our app's UID SYNCHRONOUSLY
     * before a new process is created, preventing race conditions.
     */
    fun killExistingXrayProcessesSync() {
        val pMain = xrayProcess
        val pEntry = entryProcess
        xrayProcess = null
        entryProcess = null

        XrayProcessMonitor.killProcessSafely(pMain)
        XrayProcessMonitor.killProcessSafely(pEntry)
        XrayProcessMonitor.pkillLingeringXray()
    }

    /**
     * Resolves the verified APK-bundled Xray executable in [android.content.pm.ApplicationInfo.nativeLibraryDir].
     * Executing binaries from writable app data directories is blocked by SELinux on targetSdk >= 29.
     */
    internal fun resolveXrayExecutable(context: Context): File? {
        val nativeDir = try {
            context.applicationInfo?.nativeLibraryDir
        } catch (_: Throwable) {
            null
        } ?: return null
        if (nativeDir.isBlank()) return null
        return File(nativeDir, NATIVE_XRAY_LIB_NAME)
    }

    /**
     * Ensures `geoip.dat` and `geosite.dat` exist under `filesDir/bin`, seeding initial copies from
     * APK `assets/bin/` when missing while preserving newer user-updated `.dat` databases.
     */
    fun ensureGeoDatabasesPresent(context: Context): Boolean {
        val binDir = try {
            File(context.filesDir, "bin")
        } catch (_: Throwable) {
            return false
        }
        if (!binDir.exists() && !binDir.mkdirs()) return false

        // Remove any legacy executable left in writable filesDir from pre-SDK-29 installs.
        File(binDir, "xray").takeIf { it.exists() }?.delete()

        val required = listOf("geoip.dat", "geosite.dat")
        var allPresent = true
        for (name in required) {
            val dest = File(binDir, name)
            if (dest.isFile && dest.length() > 0L) continue
            val seeded = try {
                val assetManager: android.content.res.AssetManager? = context.assets
                if (assetManager != null) {
                    val tmp = File(binDir, ".$name.tmp")
                    assetManager.open("bin/$name").use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output) }
                    }
                    tmp.setReadable(true, true)
                    if (dest.exists()) dest.delete()
                    tmp.renameTo(dest)
                } else {
                    false
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not extract bundled asset bin/$name: ${e.message}")
                false
            }
            if (!seeded || !dest.isFile || dest.length() <= 0L) {
                allPresent = false
            }
        }
        return allPresent
    }

    /**
     * Safe execution checker. Verifies the APK-bundled `libxray.so` binary and required GeoIP/GeoSite databases.
     */
    fun isInstalled(context: Context): Boolean {
        val xrayFile = resolveXrayExecutable(context) ?: return false
        val dbsReady = ensureGeoDatabasesPresent(context)
        return xrayFile.isFile && xrayFile.canExecute() && dbsReady
    }

    /**
     * Stage 1 of Multi-Hop startup: launches [EntryCore] and blocks until its local SOCKS5 gateway
     * completes a real outbound HTTP health check.
     */
    fun startAndVerifyEntryProcess(
        context: Context,
        entryConfigFilePath: String,
        readinessTimeoutMs: Long = 15_000L,
        nextHop: EntryGatewayProber.NextHopTarget? = null,
        onVerifyProgress: ((attempt: Int, targetHost: String, elapsedMs: Long) -> Unit)? = null
    ): Boolean {
        return XrayEntryCoreLauncher.startAndVerify(
            context = context,
            entryConfigFilePath = entryConfigFilePath,
            readinessTimeoutMs = readinessTimeoutMs,
            nextHop = nextHop,
            onVerifyProgress = onVerifyProgress
        )
    }

    /**
     * Stage 2 (or standalone MainCore) launch. When [keepEntryProcess] is true, attaches MainCore
     * to the already-verified EntryCore without terminating it or wiping [xray.log].
     */
    fun startMainProcess(
        context: Context,
        configFilePath: String,
        tunFd: Int? = null,
        tunFileDescriptor: FileDescriptor? = null,
        keepEntryProcess: Boolean = false
    ): Boolean {
        if (tunFd == 0 && tunFileDescriptor != null && !bindTunStdinFd(tunFileDescriptor)) {
            Log.e(TAG, "Aborting Xray core start: failed to bind active TUN descriptor to FD 0")
            return false
        }

        val xrayFile = resolveXrayExecutable(context)
        if (xrayFile == null || !xrayFile.isFile || !xrayFile.canExecute()) {
            Log.e(TAG, "Bundled libxray.so binary not found or not executable in nativeLibraryDir.")
            return false
        }
        val binDir = File(context.filesDir, "bin")
        if (!ensureGeoDatabasesPresent(context)) {
            Log.e(TAG, "GeoIP/GeoSite databases missing in filesDir/bin.")
            return false
        }

        val protectPath = File(context.filesDir, ProtectServer.PROTECT_SOCKET_NAME).absolutePath

        synchronized(this) {
            if (keepEntryProcess) {
                if (entryProcess?.isAlive != true) {
                    Log.e(TAG, "Aborting MainCore launch: verified EntryCore is no longer alive")
                    return false
                }
                val oldMain = xrayProcess
                xrayProcess = null
                XrayProcessMonitor.killProcessSafely(oldMain)
            } else {
                killExistingXrayProcessesSync()
            }

            lastPortBindFailed = false
            val startTime = System.currentTimeMillis()
            lastStartTime = startTime
            val logFile = if (keepEntryProcess) {
                XrayProcessMonitor.getOrCreateLogFile(context)
            } else {
                XrayProcessMonitor.resetAndGetLogFile(context)
            }

            return try {
                Log.i(TAG, "Launching native Xray Main process with config: $configFilePath")
                val builder = ProcessBuilder(xrayFile.absolutePath, "-config", configFilePath)
                    .directory(binDir)
                    .redirectErrorStream(true)

                XrayProcessMonitor.injectCommonEnv(builder, binDir.absolutePath, protectPath)

                if (tunFd != null) {
                    Log.i(TAG, "Passing inherited TUN FD $tunFd to native child process")
                    builder.environment()["xray.tun.fd"] = tunFd.toString()
                    builder.environment()["XRAY_TUN_FD"] = tunFd.toString()
                    if (tunFd == 0) {
                        builder.redirectInput(ProcessBuilder.Redirect.INHERIT)
                    }
                }

                val proc = builder.start()
                xrayProcess = proc

                attachMonitor(
                    context = context,
                    proc = proc,
                    startTime = startTime,
                    logFile = logFile,
                    logTag = "XrayCoreProcess",
                    linePrefix = "[MainCore]",
                    isEntryCore = false,
                    parseAudit = true
                )

                Log.i(TAG, "Xray-core native subprocesses successfully executed")
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to launch Xray-core subprocesses", e)
                false
            }
        }
    }

    /**
     * Launches Xray-core subprocesses. In multi-hop mode ([entryConfigFilePath] non-null), runs
     * Stage 1 ([startAndVerifyEntryProcess]) before starting MainCore.
     */
    fun startProcess(
        context: Context,
        configFilePath: String,
        tunFd: Int? = null,
        entryConfigFilePath: String? = null,
        tunFileDescriptor: FileDescriptor? = null,
        nextHop: EntryGatewayProber.NextHopTarget? = null,
        onVerifyProgress: ((attempt: Int, targetHost: String, elapsedMs: Long) -> Unit)? = null,
        onStage2Starting: (() -> Unit)? = null
    ): Boolean {
        if (tunFd == 0 && tunFileDescriptor != null && !bindTunStdinFd(tunFileDescriptor)) {
            Log.e(TAG, "Aborting Xray core start: failed to bind active TUN descriptor to FD 0")
            return false
        }

        if (!entryConfigFilePath.isNullOrEmpty()) {
            if (!startAndVerifyEntryProcess(
                    context = context,
                    entryConfigFilePath = entryConfigFilePath,
                    nextHop = nextHop,
                    onVerifyProgress = onVerifyProgress
                )
            ) {
                return false
            }
            onStage2Starting?.invoke()
            return startMainProcess(
                context = context,
                configFilePath = configFilePath,
                tunFd = tunFd,
                tunFileDescriptor = tunFileDescriptor,
                keepEntryProcess = true
            )
        }

        onStage2Starting?.invoke()
        return startMainProcess(
            context = context,
            configFilePath = configFilePath,
            tunFd = tunFd,
            tunFileDescriptor = tunFileDescriptor,
            keepEntryProcess = false
        )
    }

    private fun attachMonitor(
        context: Context,
        proc: Process,
        startTime: Long,
        logFile: File,
        logTag: String,
        linePrefix: String,
        isEntryCore: Boolean,
        parseAudit: Boolean
    ) {
        XrayProcessMonitor.attachStreamMonitor(
            context = context,
            proc = proc,
            startTime = startTime,
            logFile = logFile,
            logTag = logTag,
            linePrefix = linePrefix,
            parseAudit = parseAudit,
            onPortBindFailed = { lastPortBindFailed = true },
            onEmitLog = { _xrayLogFlow.tryEmit(it) },
            onProcessExited = { runDuration ->
                handleUnexpectedProcessExit(context, proc, isEntryCore, runDuration)
            }
        )
    }

    private fun handleUnexpectedProcessExit(
        context: Context,
        proc: Process,
        isEntryCore: Boolean,
        runDuration: Long
    ) {
        synchronized(XrayProcessManager) {
            val isActiveInstance = if (isEntryCore) {
                entryProcess != null && entryProcess === proc
            } else {
                xrayProcess != null && xrayProcess === proc
            }
            if (!isActiveInstance) return@synchronized

            if (isEntryCore) {
                entryProcess = null
            } else {
                xrayProcess = null
            }

            val role = if (isEntryCore) "EntryCore" else "MainCore"
            val roleFailures = if (isEntryCore) {
                entryConsecutiveFailures = if (runDuration > 5000L) 0 else entryConsecutiveFailures + 1
                entryConsecutiveFailures
            } else {
                mainConsecutiveFailures = if (runDuration > 5000L) 0 else mainConsecutiveFailures + 1
                mainConsecutiveFailures
            }
            consecutiveFailures = maxOf(entryConsecutiveFailures, mainConsecutiveFailures)

            if (roleFailures > MAX_CONSECUTIVE_RESTARTS) {
                Log.e(TAG, "$role process failed $roleFailures times consecutively (<5s runtime). Halting restart loop!")
                return@synchronized
            }

            val backoffDelay = (roleFailures * 1000L).coerceAtLeast(300L)
            Log.w(TAG, "$role process terminated unexpectedly! Consecutive failures: $roleFailures. Scheduling restart in ${backoffDelay}ms.")
            XrayProcessMonitor.scheduleRestartBroadcast(
                context = context,
                isEntryCore = isEntryCore,
                portBindFailed = lastPortBindFailed,
                backoffDelayMs = backoffDelay
            )
        }
    }

    /**
     * Binds the active TUN [FileDescriptor] to parent STDIN (FD 0) so the child core inherits it.
     */
    fun bindTunStdinFd(tunDescriptor: FileDescriptor?): Boolean {
        if (tunDescriptor == null || !tunDescriptor.valid()) {
            Log.w(TAG, "Cannot bind TUN FD to STDIN (FD 0): descriptor is null or invalid")
            return false
        }
        return try {
            android.system.Os.dup2(tunDescriptor, 0)
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to dup2 TUN FD to STDIN (FD 0)", e)
            false
        }
    }

    /**
     * Synchronously restores parent STDIN (FD 0) to /dev/null when tearing down the TUN interface.
     */
    fun restoreStdinToDevNull() {
        try {
            val devNull = android.system.Os.open("/dev/null", android.system.OsConstants.O_RDONLY, 0)
            android.system.Os.dup2(devNull, 0)
            android.system.Os.close(devNull)
            Log.i(TAG, "Successfully redirected parent stdin (FD 0) back to /dev/null to release TUN FD reference")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to redirect parent stdin back to /dev/null", e)
        }
    }

    /**
     * Terminate all running Xray subprocesses asynchronously off the main UI thread.
     */
    fun stopProcess() {
        resetFailureCounters()
        val (pMain, pEntry) = synchronized(this) {
            val procM = xrayProcess
            val procE = entryProcess
            xrayProcess = null
            entryProcess = null
            Pair(procM, procE)
        }

        if (pMain == null && pEntry == null) return

        pMain?.destroyForcibly()
        pEntry?.destroyForcibly()

        Thread {
            try {
                Log.i(TAG, "Waiting for terminated Xray native subprocess instances asynchronously")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    pMain?.waitFor(300, TimeUnit.MILLISECONDS)
                    pEntry?.waitFor(300, TimeUnit.MILLISECONDS)
                } else {
                    pMain?.waitFor()
                    pEntry?.waitFor()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error waiting for process to terminate", e)
            }
        }.start()
    }

    fun getXrayLogs(context: Context): List<String> = XrayProcessMonitor.readLogs(context)

    fun clearXrayLogs(context: Context) = XrayProcessMonitor.clearLogs(context)
}
