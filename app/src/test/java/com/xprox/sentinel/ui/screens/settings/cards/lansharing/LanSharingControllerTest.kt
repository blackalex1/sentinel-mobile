package com.xprox.sentinel.ui.screens.settings.cards.lansharing

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LanSharingControllerTest {

    @Before
    fun setUp() {
        LanSharingController.clearPendingHotspotActivation()
    }

    @After
    fun tearDown() {
        LanSharingController.clearPendingHotspotActivation()
    }

    @Test
    fun toggleOnWhileHotspotOff_redirectsToSettingsAndMarksPending() {
        val outcome = LanSharingController.handleMainToggle(
            checked = true,
            isHotspotCurrentlyActive = { false },
            nowMs = 1_000L
        )

        assertEquals(HotspotToggleOutcome.RedirectToSettings, outcome)
        assertTrue(LanSharingController.hasPendingHotspotActivation(nowMs = 1_500L))
    }

    @Test
    fun toggleOnWhileHotspotOn_enablesImmediatelyWithoutPendingRedirect() {
        LanSharingController.markPendingHotspotActivation(nowMs = 500L)

        val outcome = LanSharingController.handleMainToggle(
            checked = true,
            isHotspotCurrentlyActive = { true },
            nowMs = 1_000L
        )

        assertEquals(HotspotToggleOutcome.Enabled, outcome)
        assertFalse(LanSharingController.hasPendingHotspotActivation(nowMs = 1_000L))
    }

    @Test
    fun toggleOff_clearsPendingAndDisables() {
        LanSharingController.markPendingHotspotActivation(nowMs = 500L)

        val outcome = LanSharingController.handleMainToggle(
            checked = false,
            isHotspotCurrentlyActive = { false },
            nowMs = 1_000L
        )

        assertEquals(HotspotToggleOutcome.Disabled, outcome)
        assertFalse(LanSharingController.hasPendingHotspotActivation(nowMs = 1_000L))
    }

    @Test
    fun pendingActivation_expiresAfterTtl() {
        LanSharingController.markPendingHotspotActivation(nowMs = 1_000L)
        assertTrue(LanSharingController.hasPendingHotspotActivation(nowMs = 60_000L))
        assertFalse(LanSharingController.hasPendingHotspotActivation(nowMs = 400_000L))
    }
}
