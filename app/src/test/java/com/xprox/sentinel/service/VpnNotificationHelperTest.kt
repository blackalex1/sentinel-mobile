package com.xprox.sentinel.service

import com.xprox.sentinel.config.XrayConfigManager.ServerProfile
import org.junit.Assert.assertEquals
import org.junit.Test

class VpnNotificationHelperTest {

    private val oldSingleProfile = ServerProfile(
        id = "single-old",
        name = "OldServer",
        address = "old.example.com",
        port = 443,
        type = "VLESS"
    )

    private val hop1 = ServerProfile(
        id = "hop-1",
        name = "Germany",
        address = "de.example.com",
        port = 443,
        type = "VLESS"
    )

    private val hop2 = ServerProfile(
        id = "hop-2",
        name = "Poland",
        address = "pl.example.com",
        port = 443,
        type = "VLESS"
    )

    private val hop3 = ServerProfile(
        id = "hop-3",
        name = "Finland",
        address = "fi.example.com",
        port = 443,
        type = "VLESS"
    )

    @Test
    fun resolveEndpointDisplay_returnsSelectedProfile_whenChainInactiveOrTooShort() {
        val inactive = VpnNotificationHelper.resolveEndpointDisplay(
            selectedProfile = oldSingleProfile,
            isChainModeActive = false,
            chainProfiles = listOf(hop1, hop3)
        )
        assertEquals("OldServer", inactive.displayName)
        assertEquals("old.example.com", inactive.displayAddress)

        val singleHopChain = VpnNotificationHelper.resolveEndpointDisplay(
            selectedProfile = oldSingleProfile,
            isChainModeActive = true,
            chainProfiles = listOf(hop1)
        )
        assertEquals("OldServer", singleHopChain.displayName)
        assertEquals("old.example.com", singleHopChain.displayAddress)
    }

    @Test
    fun resolveEndpointDisplay_returnsTwoHopChain_overridingOldSelectedProfile() {
        val result = VpnNotificationHelper.resolveEndpointDisplay(
            selectedProfile = oldSingleProfile,
            isChainModeActive = true,
            chainProfiles = listOf(hop1, hop3)
        )
        assertEquals("Germany ➔ Finland", result.displayName)
        assertEquals("de.example.com -> fi.example.com", result.displayAddress)
    }

    @Test
    fun resolveEndpointDisplay_formatsThreeHopChainWithHopCount() {
        val result = VpnNotificationHelper.resolveEndpointDisplay(
            selectedProfile = oldSingleProfile,
            isChainModeActive = true,
            chainProfiles = listOf(hop1, hop2, hop3)
        )
        assertEquals("Germany ➔ … (3) ➔ Finland", result.displayName)
        assertEquals("de.example.com -> fi.example.com", result.displayAddress)
    }

    @Test
    fun resolveEndpointDisplay_fallsBackToAddresses_whenChainNodeNamesBlank() {
        val blankEntry = hop1.copy(name = " ")
        val blankExit = hop3.copy(name = "")

        val result = VpnNotificationHelper.resolveEndpointDisplay(
            selectedProfile = oldSingleProfile,
            isChainModeActive = true,
            chainProfiles = listOf(blankEntry, blankExit)
        )
        assertEquals("de.example.com ➔ fi.example.com", result.displayName)
        assertEquals("de.example.com -> fi.example.com", result.displayAddress)
    }
}
