package com.xprox.sentinel.crypto

import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EcdhKeyPairData(
    val publicKeySpkiBase64: String,
    val privateKey: PrivateKey
)

data class EcdhDerivedKeys(
    val aesKey: ByteArray,
    val sasCode: String
)

object SentinelCrypto {
    private const val AES_GCM_ALGORITHM = "AES/GCM/NoPadding"
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val ECDH_KEY_LABEL = "SentinelHotspotECDH_v2:"
    private const val ECDH_SAS_LABEL = "SentinelHotspotSAS_v2:"

    private val secureRandom = SecureRandom()

    /**
     * Generates a cryptographically secure 256-bit (32 bytes) master key.
     */
    fun generate256BitKey(): ByteArray {
        val key = ByteArray(32)
        secureRandom.nextBytes(key)
        return key
    }

    /**
     * Generates a 256-bit key formatted as Base64 string.
     */
    fun generateKeyBase64(): String {
        return Base64.getEncoder().encodeToString(generate256BitKey())
    }

    /**
     * Generates a cryptographically secure device token (URL-safe Base64 without padding).
     */
    fun generateDeviceToken(): String {
        val tokenBytes = ByteArray(32)
        secureRandom.nextBytes(tokenBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes)
    }

    /**
     * Generates a random nonce string for request signatures.
     */
    fun generateNonce(): String {
        val nonceBytes = ByteArray(16)
        secureRandom.nextBytes(nonceBytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes)
    }

    /**
     * Generates an ephemeral ECDH NIST P-256 keypair with X.509 SubjectPublicKeyInfo Base64 encoding.
     */
    fun generateEcdhP256KeyPair(): EcdhKeyPairData {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec("secp256r1"), secureRandom)
        val pair = kpg.generateKeyPair()
        val pubB64 = Base64.getEncoder().encodeToString(pair.public.encoded)
        return EcdhKeyPairData(publicKeySpkiBase64 = pubB64, privateKey = pair.private)
    }

    /**
     * Computes ECDH P-256 shared secret and derives a 256-bit AES key plus a 6-digit SAS code
     * bound to both public keys to prevent MITM substitution.
     */
    fun deriveEcdhSessionKeys(
        privateKey: PrivateKey,
        peerPublicKeySpkiBase64: String,
        clientPublicKeyBase64: String,
        serverPublicKeyBase64: String
    ): EcdhDerivedKeys {
        val peerBytes = Base64.getDecoder().decode(peerPublicKeySpkiBase64.trim())
        val peerKey = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(peerBytes))
        require(peerKey is ECPublicKey && peerKey.params.curve.field.fieldSize == 256) {
            "Peer ECDH public key must use NIST P-256"
        }

        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(privateKey)
        agreement.doPhase(peerKey, true)
        val rawSecret = normalizeP256Secret(agreement.generateSecret())

        val transcriptSuffix = ":${clientPublicKeyBase64.trim()}:${serverPublicKeyBase64.trim()}"
            .toByteArray(StandardCharsets.UTF_8)

        val aesDigest = MessageDigest.getInstance("SHA-256").apply {
            update(ECDH_KEY_LABEL.toByteArray(StandardCharsets.UTF_8))
            update(rawSecret)
            update(transcriptSuffix)
        }.digest()

        val sasDigest = MessageDigest.getInstance("SHA-256").apply {
            update(ECDH_SAS_LABEL.toByteArray(StandardCharsets.UTF_8))
            update(rawSecret)
            update(transcriptSuffix)
        }.digest()

        val sasInt = ((sasDigest[0].toLong() and 0xFFL) shl 24) or
            ((sasDigest[1].toLong() and 0xFFL) shl 16) or
            ((sasDigest[2].toLong() and 0xFFL) shl 8) or
            (sasDigest[3].toLong() and 0xFFL)
        val sasCode = String.format(Locale.US, "%06d", sasInt % 1_000_000L)

        return EcdhDerivedKeys(aesKey = aesDigest, sasCode = sasCode)
    }

    private fun normalizeP256Secret(secret: ByteArray): ByteArray {
        if (secret.size == 32) return secret
        val out = ByteArray(32)
        if (secret.size > 32) {
            System.arraycopy(secret, secret.size - 32, out, 0, 32)
        } else {
            System.arraycopy(secret, 0, out, 32 - secret.size, secret.size)
        }
        return out
    }

    /**
     * Encrypts plaintext string using AES-256-GCM.
     * Output format: Base64([12-byte IV] + [Ciphertext + 16-byte GCM Tag])
     */
    fun encrypt(plaintext: String, key: ByteArray): String {
        val iv = ByteArray(GCM_IV_LENGTH).apply {
            secureRandom.nextBytes(this)
        }

        // nosemgrep: kotlin.lang.security.gcm-detection.gcm-detection
        // nosemgrep: gcm-detection
        val cipher = Cipher.getInstance(AES_GCM_ALGORITHM)
        val keySpec = SecretKeySpec(key, "AES")
        // nosemgrep: kotlin.lang.security.gcm-detection.gcm-detection
        // nosemgrep: gcm-detection
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)

        cipher.init(Cipher.ENCRYPT_MODE, keySpec, gcmSpec)
        val ciphertextWithTag = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))

        val combined = ByteArray(iv.size + ciphertextWithTag.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertextWithTag, 0, combined, iv.size, ciphertextWithTag.size)

        return Base64.getEncoder().encodeToString(combined)
    }

    /**
     * Decrypts Base64 payload containing [12-byte IV] + [Ciphertext + 16-byte GCM Tag] using AES-256-GCM.
     */
    fun decrypt(base64Payload: String, key: ByteArray): String {
        val combined = Base64.getDecoder().decode(base64Payload.trim())
        if (combined.size < GCM_IV_LENGTH + 16) {
            throw IllegalArgumentException("Invalid ciphertext payload: length too short")
        }

        val iv = ByteArray(GCM_IV_LENGTH)
        System.arraycopy(combined, 0, iv, 0, GCM_IV_LENGTH)

        val ciphertextWithTagLength = combined.size - GCM_IV_LENGTH
        val ciphertextWithTag = ByteArray(ciphertextWithTagLength)
        System.arraycopy(combined, GCM_IV_LENGTH, ciphertextWithTag, 0, ciphertextWithTagLength)

        // nosemgrep: kotlin.lang.security.gcm-detection.gcm-detection
        // nosemgrep: gcm-detection
        val cipher = Cipher.getInstance(AES_GCM_ALGORITHM)
        val keySpec = SecretKeySpec(key, "AES")
        // nosemgrep: kotlin.lang.security.gcm-detection.gcm-detection
        // nosemgrep: gcm-detection
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)

        cipher.init(Cipher.DECRYPT_MODE, keySpec, gcmSpec)
        val decryptedBytes = cipher.doFinal(ciphertextWithTag)

        return String(decryptedBytes, StandardCharsets.UTF_8)
    }
}
