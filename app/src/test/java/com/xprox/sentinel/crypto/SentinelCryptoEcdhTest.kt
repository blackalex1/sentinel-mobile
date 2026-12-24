package com.xprox.sentinel.crypto

import com.xprox.sentinel.service.updater.AppUpdateManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SentinelCryptoEcdhTest {

    @Test
    fun testEcdhP256KeyAgreementAndSasDerivationSymmetric() {
        val clientPair = SentinelCrypto.generateEcdhP256KeyPair()
        val serverPair = SentinelCrypto.generateEcdhP256KeyPair()

        val clientDerived = SentinelCrypto.deriveEcdhSessionKeys(
            privateKey = clientPair.privateKey,
            peerPublicKeySpkiBase64 = serverPair.publicKeySpkiBase64,
            clientPublicKeyBase64 = clientPair.publicKeySpkiBase64,
            serverPublicKeyBase64 = serverPair.publicKeySpkiBase64
        )
        val serverDerived = SentinelCrypto.deriveEcdhSessionKeys(
            privateKey = serverPair.privateKey,
            peerPublicKeySpkiBase64 = clientPair.publicKeySpkiBase64,
            clientPublicKeyBase64 = clientPair.publicKeySpkiBase64,
            serverPublicKeyBase64 = serverPair.publicKeySpkiBase64
        )

        assertEquals(32, clientDerived.aesKey.size)
        assertArrayEquals(clientDerived.aesKey, serverDerived.aesKey)
        assertEquals(6, clientDerived.sasCode.length)
        assertTrue(clientDerived.sasCode.all { it.isDigit() })
        assertEquals(clientDerived.sasCode, serverDerived.sasCode)

        val encrypted = SentinelCrypto.encrypt("{\"sasCode\":\"${clientDerived.sasCode}\"}", clientDerived.aesKey)
        val decrypted = SentinelCrypto.decrypt(encrypted, serverDerived.aesKey)
        assertEquals("{\"sasCode\":\"${serverDerived.sasCode}\"}", decrypted)

        // MITM / different keypair produces a distinct shared key
        val mitmPair = SentinelCrypto.generateEcdhP256KeyPair()
        val mitmDerived = SentinelCrypto.deriveEcdhSessionKeys(
            privateKey = mitmPair.privateKey,
            peerPublicKeySpkiBase64 = serverPair.publicKeySpkiBase64,
            clientPublicKeyBase64 = mitmPair.publicKeySpkiBase64,
            serverPublicKeyBase64 = serverPair.publicKeySpkiBase64
        )
        assertNotEquals(
            clientDerived.aesKey.joinToString(""),
            mitmDerived.aesKey.joinToString("")
        )
    }

    @Test
    fun testApkSigningCertMatcher() {
        assertTrue(AppUpdateManager.signingCertsMatch(setOf("abc123"), setOf("abc123")))
        assertFalse(AppUpdateManager.signingCertsMatch(emptySet(), setOf("abc123")))
        assertFalse(AppUpdateManager.signingCertsMatch(setOf("abc123"), emptySet()))
        assertFalse(AppUpdateManager.signingCertsMatch(setOf("abc123"), setOf("def456")))
    }
}
