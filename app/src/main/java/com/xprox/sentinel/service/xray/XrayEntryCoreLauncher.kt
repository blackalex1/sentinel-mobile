package com.xprox.sentinel.service.xray
import com.xprox.sentinel.service.vpn.ProtectServer
import android.content.Context
import android.util.Log
import java.io.File

/**
 * Stage 1 multi-hop launcher responsible for starting and health-probing EntryCore.
 */
internal object XrayEntryCoreLauncher {
    private const val TAG = "XrayProcessManager"

    /**
     * Launches EntryCore and blocks until its local SOCKS5 gateway passes an outbound health probe.
     * Never holds the [XrayProcessManager] lock across the network probe so teardown can abort early.
     */
    fun startAndVerify(
        context: Context,
        entryConfigFilePath: String,
        readinessTimeoutMs: Long = 15_000L,
        nextHop: EntryGatewayProber.NextHopTarget? = null,
        onVerifyProgress: ((attempt: Int, targetHost: String, elapsedMs: Long) -> Unit)? = null
    ): Boolean {
        XrayProcessManager.updateLastEntryFailureReason(null)
        val binDir = File(context.filesDir, "bin")
        val xrayFile = XrayProcessManager.resolveXrayExecutable(context)
        if (xrayFile == null || !xrayFile.isFile || !xrayFile.canExecute()) {
            XrayProcessManager.updateLastEntryFailureReason("Bundled libxray.so binary missing")
            Log.e(TAG, "Bundled libxray.so binary not found. Cannot start EntryCore.")
            return false
        }
        if (!XrayProcessManager.ensureGeoDatabasesPresent(context)) {
            XrayProcessManager.updateLastEntryFailureReason("GeoIP/GeoSite databases missing")
            Log.e(TAG, "GeoIP/GeoSite databases missing. Cannot start EntryCore.")
            return false
        }

        val entryConfigFile = File(entryConfigFilePath)
        val endpoint = try {
            EntryGatewayProber.parseEntrySocksEndpoint(entryConfigFile.readText(Charsets.UTF_8))
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse EntryCore SOCKS endpoint for probing: ${e.message}")
            null
        }

        val protectPath = File(context.filesDir, ProtectServer.PROTECT_SOCKET_NAME).absolutePath
        val logFile: File
        val entryProc: Process

        synchronized(XrayProcessManager) {
            val startTime = XrayProcessManager.resetStateForEntryStart()
            logFile = XrayProcessMonitor.resetAndGetLogFile(context)

            XrayProcessManager.emitProcessBanner(
                logFile,
                "[MultiHop] Stage 1: Launching EntryCore gateway (DIRECT bypass, excluded from TUN)..."
            )
            val entryBuilder = ProcessBuilder(xrayFile.absolutePath, "-config", entryConfigFilePath)
                .directory(binDir)
                .redirectErrorStream(true)
            XrayProcessMonitor.injectCommonEnv(entryBuilder, binDir.absolutePath, protectPath)

            entryProc = try {
                entryBuilder.start()
            } catch (e: Exception) {
                XrayProcessManager.updateLastEntryFailureReason("Failed to start EntryCore: ${e.message}")
                Log.e(TAG, "Failed to launch EntryCore process", e)
                return false
            }
            XrayProcessManager.registerEntryProcess(context, entryProc, startTime, logFile)
        }

        if (endpoint == null) {
            Thread.sleep(250)
            val alive = XrayProcessManager.isEntryInstanceAlive(entryProc)
            if (!alive) {
                XrayProcessManager.updateLastEntryFailureReason("EntryCore exited immediately")
            }
            return alive
        }

        val probeResult = EntryGatewayProber.waitUntilReady(
            endpoint = endpoint,
            totalTimeoutMs = readinessTimeoutMs,
            isProcessAlive = { XrayProcessManager.isEntryInstanceAlive(entryProc) },
            onAttemptLog = { msg -> XrayProcessManager.emitProcessBanner(logFile, "[MultiHop] $msg") },
            onProgress = { attempt, targetHost, elapsedMs ->
                onVerifyProgress?.invoke(attempt, targetHost, elapsedMs)
            },
            nextHop = nextHop
        )

        if (!probeResult.ready) {
            XrayProcessManager.updateLastEntryFailureReason(probeResult.detail)
            XrayProcessManager.emitProcessBanner(
                logFile,
                "[MultiHop] Stage 1 FAILED after ${probeResult.attempts} probes (${probeResult.elapsedMs}ms): ${probeResult.detail}"
            )
            XrayProcessManager.clearEntryProcessIfMatches(entryProc)
            try {
                entryProc.destroyForcibly()
            } catch (_: Exception) {
            }
            return false
        }

        XrayProcessManager.updateLastEntryFailureReason(null)
        XrayProcessManager.emitProcessBanner(
            logFile,
            "[MultiHop] Stage 1 READY (${probeResult.detail}) in ${probeResult.elapsedMs}ms (attempts: ${probeResult.attempts}). Launching Stage 2..."
        )
        return true
    }
}
