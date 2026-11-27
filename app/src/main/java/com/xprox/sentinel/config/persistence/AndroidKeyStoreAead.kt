package com.xprox.sentinel.config.persistence

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Authenticated encryption (AES-256-GCM) backed by [ANDROID_KEYSTORE].
 *
 * Each encryption delegates IV generation to the JCA [Cipher] provider so randomized
 * encryption enforced by `AndroidKeyStore` works without caller-supplied IVs.
 */
internal class AndroidKeyStoreAead internal constructor(
    private val keyProvider: () -> SecretKey,
) {
    /** Encrypts [plaintext] into an envelope prefixed with [ENVELOPE_PREFIX]. */
    fun encrypt(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider())
        val iv = cipher.iv
        require(iv.size == GCM_IV_BYTES) { "Unexpected GCM IV length: ${iv.size}" }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        val payload = ByteBuffer.allocate(iv.size + ciphertext.size)
            .put(iv)
            .put(ciphertext)
            .array()
        return ENVELOPE_PREFIX + Base64.getEncoder().encodeToString(payload)
    }

    /** Decrypts an [encoded] envelope, returning `null` if malformed or unauthenticated. */
    fun decryptOrNull(encoded: String): String? {
        if (!encoded.startsWith(ENVELOPE_PREFIX)) return null
        val payload = try {
            Base64.getDecoder().decode(encoded.substring(ENVELOPE_PREFIX.length))
        } catch (_: IllegalArgumentException) {
            return null
        }
        if (payload.size <= GCM_IV_BYTES) return null
        val iv = payload.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = payload.copyOfRange(GCM_IV_BYTES, payload.size)
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (_: GeneralSecurityException) {
            null
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val DEFAULT_KEY_ALIAS = "xprox_sentinel_prefs_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_SIZE_BITS = 256
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
        private const val ENVELOPE_PREFIX = "v1:"

        private val keyLock = Any()

        @Volatile
        private var jvmTestKey: SecretKey? = null

        /** Returns true when executing on Android ART/Dalvik where AndroidKeyStore is present. */
        internal fun isAndroidRuntime(): Boolean {
            val vmName = System.getProperty("java.vm.name") ?: ""
            return vmName.contains("Dalvik", ignoreCase = true)
        }

        /** Builds an AEAD instance bound to [keyAlias] inside AndroidKeyStore. */
        fun default(keyAlias: String = DEFAULT_KEY_ALIAS): AndroidKeyStoreAead {
            return AndroidKeyStoreAead {
                if (isAndroidRuntime()) {
                    getOrCreateAndroidKey(keyAlias)
                } else {
                    getOrCreateJvmTestKey()
                }
            }
        }

        private fun getOrCreateAndroidKey(alias: String): SecretKey {
            synchronized(keyLock) {
                val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                val existing = keyStore.getKey(alias, null) as? SecretKey
                if (existing != null) return existing
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
                val spec = KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(KEY_SIZE_BITS)
                    .build()
                generator.init(spec)
                return generator.generateKey()
            }
        }

        private fun getOrCreateJvmTestKey(): SecretKey {
            jvmTestKey?.let { return it }
            synchronized(keyLock) {
                jvmTestKey?.let { return it }
                val generator = KeyGenerator.getInstance("AES")
                generator.init(KEY_SIZE_BITS)
                return generator.generateKey().also { jvmTestKey = it }
            }
        }
    }
}
