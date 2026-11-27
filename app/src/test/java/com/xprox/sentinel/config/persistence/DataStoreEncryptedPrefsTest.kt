package com.xprox.sentinel.config.persistence

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.KeyGenerator

class DataStoreEncryptedPrefsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @After
    fun tearDown() {
        DataStoreEncryptedPrefs.closeAndResetForTesting()
    }

    @Test
    fun aeadRoundTripGeneratesFreshIvPerEncryption() {
        val key = generateAesKey()
        val aead = AndroidKeyStoreAead { key }
        val first = aead.encrypt("sample_token_value")
        val second = aead.encrypt("sample_token_value")

        assertTrue(first.startsWith("v1:"))
        assertTrue(second.startsWith("v1:"))
        assertNotEquals(first, second)
        assertFalse(first.contains("sample_token_value"))
        assertEquals("sample_token_value", aead.decryptOrNull(first))
        assertEquals("sample_token_value", aead.decryptOrNull(second))
    }

    @Test
    fun aeadRejectsTamperedMalformedAndWrongKeyPayloads() {
        val keyA = generateAesKey()
        val keyB = generateAesKey()
        val aeadA = AndroidKeyStoreAead { keyA }
        val aeadB = AndroidKeyStoreAead { keyB }

        val encrypted = aeadA.encrypt("secret_payload")
        assertNull(aeadB.decryptOrNull(encrypted))
        assertNull(aeadA.decryptOrNull("plain_unprefixed"))
        assertNull(aeadA.decryptOrNull("v1:not!valid!base64"))

        val rawBytes = Base64.getDecoder().decode(encrypted.removePrefix("v1:"))
        rawBytes[rawBytes.lastIndex] = (rawBytes.last().toInt() xor 0xFF).toByte()
        val tampered = "v1:" + Base64.getEncoder().encodeToString(rawBytes)
        assertNull(aeadA.decryptOrNull(tampered))
    }

    @Test
    fun encryptedPrefsPersistsAllSupportedTypesAcrossReloadAndEncryptsOnDisk() {
        val storeFile = File(tempFolder.root, "sentinel_prefs.preferences_pb")
        val key = generateAesKey()
        val aead = AndroidKeyStoreAead { key }

        val prefs = DataStoreEncryptedPrefs.createForFile(storeFile, aead)
        val changedKeys = mutableListOf<String?>()
        prefs.registerOnSharedPreferenceChangeListener { _, changed -> changedKeys.add(changed) }

        val committed = prefs.edit()
            .putString("token_key", "sample_token_value")
            .putBoolean("flag_key", true)
            .putInt("port_key", 10808)
            .putLong("epoch_key", 1_700_000_000_000L)
            .putFloat("ratio_key", 1.5f)
            .putStringSet("tags_key", mutableSetOf("alpha", "beta"))
            .commit()

        assertTrue(committed)
        assertEquals(
            setOf("token_key", "flag_key", "port_key", "epoch_key", "ratio_key", "tags_key"),
            changedKeys.toSet(),
        )

        val diskText = String(storeFile.readBytes(), StandardCharsets.ISO_8859_1)
        assertFalse(diskText.contains("sample_token_value"))
        assertFalse(diskText.contains("alpha"))

        DataStoreEncryptedPrefs.closeAndResetForTesting()

        val reloaded = DataStoreEncryptedPrefs.createForFile(storeFile, aead)
        assertEquals("sample_token_value", reloaded.getString("token_key", null))
        assertTrue(reloaded.getBoolean("flag_key", false))
        assertEquals(10808, reloaded.getInt("port_key", 0))
        assertEquals(1_700_000_000_000L, reloaded.getLong("epoch_key", 0L))
        assertEquals(1.5f, reloaded.getFloat("ratio_key", 0f), 0.0001f)
        assertEquals(setOf("alpha", "beta"), reloaded.getStringSet("tags_key", null))
    }

    @Test
    fun clearAndApplyWithSubsequentPutKeepsNewValueAndRemovesOldKeys() {
        val storeFile = File(tempFolder.root, "sentinel_clear_test.preferences_pb")
        val key = generateAesKey()
        val aead = AndroidKeyStoreAead { key }
        val prefs = DataStoreEncryptedPrefs.createForFile(storeFile, aead)

        prefs.edit().putString("old_key", "old_val").putInt("drop_me", 42).commit()
        prefs.edit().clear().putString("new_key", "new_val").apply()

        assertFalse(prefs.contains("old_key"))
        assertFalse(prefs.contains("drop_me"))
        assertEquals("new_val", prefs.getString("new_key", null))

        DataStoreEncryptedPrefs.closeAndResetForTesting()
        val reloaded = DataStoreEncryptedPrefs.createForFile(storeFile, aead)
        assertNull(reloaded.getString("old_key", null))
        assertEquals(-1, reloaded.getInt("drop_me", -1))
        assertEquals("new_val", reloaded.getString("new_key", null))
    }

    private fun generateAesKey() = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
}
