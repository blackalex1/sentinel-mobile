package com.xprox.sentinel.service.xray
import android.content.Context
import com.xprox.sentinel.service.vpn.VpnProcessSupervisor
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.FileDescriptor

class XrayProcessManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun bindTunStdinFd_rejectsNullAndInvalidDescriptors() {
        assertFalse(XrayProcessManager.bindTunStdinFd(null))
        assertFalse(XrayProcessManager.bindTunStdinFd(FileDescriptor()))
    }

    @Test
    fun startProcess_abortsWhenTunFdZeroGivenInvalidFileDescriptor() {
        val context = mock(Context::class.java)
        val configFile = tempFolder.newFile("secure_xray_config.json")
        configFile.writeText("{}")

        val started = XrayProcessManager.startProcess(
            context = context,
            configFilePath = configFile.absolutePath,
            tunFd = 0,
            tunFileDescriptor = FileDescriptor()
        )

        assertFalse("startProcess must abort rather than launch core with invalid FD 0", started)
    }

    @Test
    fun supervisorStartOrRestartCoreProcess_validatesPreconditions() {
        val context = mock(Context::class.java)
        val missingConfig = tempFolder.root.resolve("missing.json")

        assertFalse(
            VpnProcessSupervisor.startOrRestartCoreProcess(
                context = context,
                configFile = missingConfig,
                activeRawFd = 0,
                tunFileDescriptor = FileDescriptor()
            )
        )
        assertFalse(
            VpnProcessSupervisor.startOrRestartCoreProcess(
                context = context,
                configFile = missingConfig,
                activeRawFd = -1
            )
        )
    }

    @Test
    fun clearXrayLogs_doesNotReplayOldLinesOnResubscription() = runBlocking {
        val filesDir = tempFolder.newFolder("files")
        val context = mock(Context::class.java)
        `when`(context.filesDir).thenReturn(filesDir)

        val logFile = XrayProcessMonitor.resetAndGetLogFile(context)
        repeat(80) { i ->
            XrayProcessManager.emitProcessBanner(logFile, "[MainCore] historical line $i")
        }
        assertEquals(80, XrayProcessManager.getXrayLogs(context).size)

        XrayProcessManager.clearXrayLogs(context)
        assertEquals(0, XrayProcessManager.getXrayLogs(context).size)

        val collected = mutableListOf<String>()
        val job = launch {
            XrayProcessManager.xrayLogFlow.collect { collected.add(it) }
        }
        kotlinx.coroutines.yield()

        assertEquals("New tab subscriber must receive 0 cleared lines", 0, collected.size)

        XrayProcessManager.emitProcessBanner(logFile, "[MainCore] fresh line after clear")
        repeat(10) {
            if (collected.isEmpty()) kotlinx.coroutines.delay(10)
        }
        assertEquals(listOf("[MainCore] fresh line after clear"), collected)
        job.cancel()
    }
}
