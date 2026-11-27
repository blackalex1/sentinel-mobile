package com.xprox.sentinel.config.persistence

import android.content.SharedPreferences
import com.google.crypto.tink.Aead
import com.google.crypto.tink.DeterministicAead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.daead.DeterministicAeadConfig
import com.google.crypto.tink.subtle.Base64
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException

class LegacyEncryptedPrefsMigratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @After
    fun tearDown() {
        DataStoreEncryptedPrefs.closeAndResetForTesting()
    }

    @Test
    fun migratesLegacyEncryptedSharedPreferencesAndDeletesLegacyStore() {
        DeterministicAeadConfig.register()
        AeadConfig.register()

        val daead = KeysetHandle.generateNew(KeyTemplates.get("AES256_SIV"))
            .getPrimitive(DeterministicAead::class.java)
        val aead = KeysetHandle.generateNew(KeyTemplates.get("AES256_GCM"))
            .getPrimitive(Aead::class.java)

        val legacyPrefs = InMemorySharedPrefs()
        val prefsName = "xprox_prefs"
        legacyPrefs.edit()
            .putString("__androidx_security_crypto_encrypted_prefs_key_keyset__", "serialized_keyset")
            .putString("__androidx_security_crypto_encrypted_prefs_value_keyset__", "serialized_valset")
            .putLegacyEncrypted(daead, aead, prefsName, "xray_profiles_list", """[{"id":"p1","name":"Node A"}]""")
            .putLegacyEncrypted(daead, aead, prefsName, "selected_profile_id", "p1")
            .putLegacyEncrypted(daead, aead, prefsName, "lan_sharing", true)
            .putLegacyEncrypted(daead, aead, prefsName, "socks_port", 10808)
            .putLegacyEncrypted(daead, aead, prefsName, "last_sync", 1_700_000_000_000L)
            .putLegacyEncrypted(daead, aead, prefsName, "speed_ratio", 2.25f)
            .putLegacyEncryptedSet(daead, aead, prefsName, "routes", setOf("direct", "proxy"))
            .commit()

        val dsFile = File(tempFolder.root, "migrated.preferences_pb")
        val aeadStore = AndroidKeyStoreAead {
            javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        }
        val targetPrefs = DataStoreEncryptedPrefs.createForFile(dsFile, aeadStore)

        var deleteCalled = false
        val migrated = LegacyEncryptedPrefsMigrator.migrate(
            legacyPrefs = legacyPrefs,
            targetPrefs = targetPrefs,
            prefsName = prefsName,
            deleteLegacyFile = { deleteCalled = true },
            tinkProvider = { daead to aead },
        )

        assertTrue(migrated)
        assertTrue(deleteCalled)
        assertTrue(legacyPrefs.all.isEmpty())
        assertEquals("""[{"id":"p1","name":"Node A"}]""", targetPrefs.getString("xray_profiles_list", null))
        assertEquals("p1", targetPrefs.getString("selected_profile_id", null))
        assertTrue(targetPrefs.getBoolean("lan_sharing", false))
        assertEquals(10808, targetPrefs.getInt("socks_port", 0))
        assertEquals(1_700_000_000_000L, targetPrefs.getLong("last_sync", 0L))
        assertEquals(2.25f, targetPrefs.getFloat("speed_ratio", 0f), 0.0001f)
        assertEquals(setOf("direct", "proxy"), targetPrefs.getStringSet("routes", null))

        // Running migration again is a safe no-op
        assertFalse(
            LegacyEncryptedPrefsMigrator.migrate(
                legacyPrefs = legacyPrefs,
                targetPrefs = targetPrefs,
                prefsName = prefsName,
                deleteLegacyFile = { error("Should not delete again") },
                tinkProvider = { error("Should not invoke Tink again") },
            ),
        )
    }

    @Test
    fun migratesPlaintextFallbackAndPreservesLegacyStoreOnTinkError() {
        val dsFile = File(tempFolder.root, "fallback.preferences_pb")
        val key = javax.crypto.KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val targetPrefs = DataStoreEncryptedPrefs.createForFile(dsFile, AndroidKeyStoreAead { key })

        val lockedPrefs = InMemorySharedPrefs().apply {
            edit()
                .putString("__androidx_security_crypto_encrypted_prefs_key_keyset__", "k")
                .putString("__androidx_security_crypto_encrypted_prefs_value_keyset__", "v")
                .putString("cipher_key", "cipher_val")
                .commit()
        }
        var deletedOnFailure = false
        val failed = LegacyEncryptedPrefsMigrator.migrate(
            legacyPrefs = lockedPrefs,
            targetPrefs = targetPrefs,
            prefsName = "xprox_prefs",
            deleteLegacyFile = { deletedOnFailure = true },
            tinkProvider = { throw GeneralSecurityException("KeyStore locked") },
        )
        assertFalse(failed)
        assertFalse(deletedOnFailure)
        assertFalse(lockedPrefs.all.isEmpty())

        val plaintextLegacy = InMemorySharedPrefs().apply {
            edit().putString("selected_profile_id", "fallback_p1").putBoolean("lan_sharing", true).commit()
        }
        var deletedPlaintext = false
        val migratedPlaintext = LegacyEncryptedPrefsMigrator.migrate(
            legacyPrefs = plaintextLegacy,
            targetPrefs = targetPrefs,
            prefsName = "xprox_prefs",
            deleteLegacyFile = { deletedPlaintext = true },
            tinkProvider = { error("Not needed for plaintext fallback") },
        )
        assertTrue(migratedPlaintext)
        assertTrue(deletedPlaintext)
        assertEquals("fallback_p1", targetPrefs.getString("selected_profile_id", null))
        assertTrue(targetPrefs.getBoolean("lan_sharing", false))
    }

    private fun SharedPreferences.Editor.putLegacyEncrypted(
        daead: DeterministicAead,
        aead: Aead,
        prefsName: String,
        key: String,
        value: Any,
    ): SharedPreferences.Editor {
        val buffer = when (value) {
            is String -> {
                val utf8 = value.toByteArray(StandardCharsets.UTF_8)
                ByteBuffer.allocate(8 + utf8.size).putInt(0).putInt(utf8.size).put(utf8)
            }
            is Int -> ByteBuffer.allocate(8).putInt(2).putInt(value)
            is Long -> ByteBuffer.allocate(12).putInt(3).putLong(value)
            is Float -> ByteBuffer.allocate(8).putInt(4).putFloat(value)
            is Boolean -> ByteBuffer.allocate(5).putInt(5).put(if (value) 1.toByte() else 0.toByte())
            else -> error("Unsupported test type")
        }
        return writeEncryptedEnvelope(daead, aead, prefsName, key, buffer.array())
    }

    private fun SharedPreferences.Editor.putLegacyEncryptedSet(
        daead: DeterministicAead,
        aead: Aead,
        prefsName: String,
        key: String,
        values: Set<String>,
    ): SharedPreferences.Editor {
        val encodedItems = values.map { it.toByteArray(StandardCharsets.UTF_8) }
        val totalSize = 4 + encodedItems.sumOf { 4 + it.size }
        val buffer = ByteBuffer.allocate(totalSize).putInt(1)
        for (item in encodedItems) {
            buffer.putInt(item.size).put(item)
        }
        return writeEncryptedEnvelope(daead, aead, prefsName, key, buffer.array())
    }

    private fun SharedPreferences.Editor.writeEncryptedEnvelope(
        daead: DeterministicAead,
        aead: Aead,
        prefsName: String,
        clearKey: String,
        plainPayload: ByteArray,
    ): SharedPreferences.Editor {
        val encryptedKeyBytes = daead.encryptDeterministically(
            clearKey.toByteArray(StandardCharsets.UTF_8),
            prefsName.toByteArray(StandardCharsets.UTF_8),
        )
        val encryptedKey = Base64.encode(encryptedKeyBytes)
        val cipherBytes = aead.encrypt(plainPayload, encryptedKey.toByteArray(StandardCharsets.UTF_8))
        return putString(encryptedKey, Base64.encode(cipherBytes))
    }

    private class InMemorySharedPrefs : SharedPreferences {
        private val map = LinkedHashMap<String, Any>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(map)
        override fun getString(key: String?, defValue: String?) = (map[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?) =
            @Suppress("UNCHECKED_CAST") ((map[key] as? Set<String>)?.toMutableSet() ?: defValues)
        override fun getInt(key: String?, defValue: Int) = (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long) = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float) = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean) = (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?) = map.containsKey(key)
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private var clearAll = false
            private val pending = LinkedHashMap<String, Any?>()
            override fun putString(k: String?, v: String?) = apply { if (k != null) pending[k] = v }
            override fun putStringSet(k: String?, v: MutableSet<String>?) = apply { if (k != null) pending[k] = v?.toSet() }
            override fun putInt(k: String?, v: Int) = apply { if (k != null) pending[k] = v }
            override fun putLong(k: String?, v: Long) = apply { if (k != null) pending[k] = v }
            override fun putFloat(k: String?, v: Float) = apply { if (k != null) pending[k] = v }
            override fun putBoolean(k: String?, v: Boolean) = apply { if (k != null) pending[k] = v }
            override fun remove(k: String?) = apply { if (k != null) pending[k] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean {
                if (clearAll) map.clear()
                pending.forEach { (k, v) -> if (v == null) map.remove(k) else map[k] = v }
                return true
            }
            override fun apply() { commit() }
        }
    }
}
