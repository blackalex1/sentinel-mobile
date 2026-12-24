package com.xprox.sentinel.service.vpn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VpnConnectionStatusTest {

    @Test
    fun `VpnPhase isConnecting matches transitional phases only`() {
        assertFalse(VpnPhase.DISCONNECTED.isConnecting)
        assertTrue(VpnPhase.PREPARING.isConnecting)
        assertTrue(VpnPhase.VERIFYING_ENTRY.isConnecting)
        assertTrue(VpnPhase.STARTING_EXIT.isConnecting)
        assertFalse(VpnPhase.CONNECTED.isConnecting)
        assertFalse(VpnPhase.ERROR.isConnecting)
    }

    @Test
    fun `formatStageDetail formats Stage 1 DIRECT probe progress and Stage 2 exit transition`() {
        val stage1 = VpnConnectionStatus(
            phase = VpnPhase.VERIFYING_ENTRY,
            isMultiHop = true,
            stageNumber = 1,
            totalStages = 2,
            probeAttempt = 2,
            elapsedMs = 1500L,
            targetHost = "cp.cloudflare.com"
        )
        val ruStage1 = stage1.formatStageDetail(isRu = true)
        assertTrue(ruStage1.contains("DIRECT"))
        assertTrue(ruStage1.contains("#2"))
        assertTrue(ruStage1.contains("cp.cloudflare.com"))
        assertTrue(ruStage1.contains("1.5"))

        val stage2 = stage1.copy(phase = VpnPhase.STARTING_EXIT, stageNumber = 2)
        val enStage2 = stage2.formatStageDetail(isRu = false)
        assertTrue(enStage2.contains("Entry verified", ignoreCase = true))

        val error = stage1.copy(phase = VpnPhase.ERROR, errorMessage = "SOCKS5 timeout")
        assertEquals("SOCKS5 timeout", error.formatStageDetail(isRu = true))
    }
}
