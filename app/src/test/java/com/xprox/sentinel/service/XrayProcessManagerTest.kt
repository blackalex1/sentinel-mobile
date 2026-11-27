package com.xprox.sentinel.service

import android.content.Context
import com.xprox.sentinel.service.vpn.VpnProcessSupervisor
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.Mockito.mock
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
}
