package com.xprox.sentinel.service.vpn

import android.content.Context
import android.util.Log
import com.xprox.sentinel.service.xray.XrayProcessManager
import java.io.File

object VpnProcessSupervisor {

    private const val TAG = "VpnProcessSupervisor"

    /**
     * Starts or restarts the native Xray core on the active TUN descriptor without asynchronously
     * mutating parent STDIN (FD 0).
     */
    fun startOrRestartCoreProcess(
        context: Context,
        configFile: File,
        activeRawFd: Int,
        entryConfigFile: File? = null,
        tunFileDescriptor: java.io.FileDescriptor? = null,
        keepAliveEntry: Boolean = false,
        nextHop: com.xprox.sentinel.service.xray.EntryGatewayProber.NextHopTarget? = null
    ): Boolean {
        if (!XrayProcessManager.isInstalled(context)) {
            Log.e(TAG, "Xray binary is not installed")
            return false
        }
        if (activeRawFd == -1) {
            Log.e(TAG, "Invalid TUN raw file descriptor")
            return false
        }
        if (!configFile.exists()) {
            Log.e(TAG, "Config file does not exist at ${configFile.absolutePath}")
            return false
        }

        try {
            // Do not call stopProcess() here: its async cleanup races with reload, while
            // startProcess() synchronously kills existing processes under XrayProcessManager's lock.
            val started = if (keepAliveEntry && XrayProcessManager.isEntryProcessRunning()) {
                Log.i(TAG, "Restarting MainCore only while keeping healthy DIRECT EntryCore alive")
                XrayProcessManager.startMainProcess(
                    context = context,
                    configFilePath = configFile.absolutePath,
                    tunFd = activeRawFd,
                    tunFileDescriptor = tunFileDescriptor,
                    keepEntryProcess = true
                )
            } else {
                XrayProcessManager.startProcess(
                    context = context,
                    configFilePath = configFile.absolutePath,
                    tunFd = activeRawFd,
                    entryConfigFilePath = entryConfigFile?.absolutePath,
                    tunFileDescriptor = tunFileDescriptor,
                    nextHop = nextHop
                )
            }
            if (started) {
                Log.i(TAG, "Native process started successfully with config: ${configFile.name} (entry: ${entryConfigFile?.name})")
            } else {
                Log.w(TAG, "Native process did not start cleanly for config: ${configFile.name}")
            }
            return started
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start native process", e)
            return false
        }
    }

    fun stopCoreProcess() {
        try {
            XrayProcessManager.stopProcess()
            Log.i(TAG, "Native core process stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping core process", e)
        }
    }
}
