package com.xprox.sentinel.config.persistence

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.crypto.tink.Aead
import com.google.crypto.tink.DeterministicAead
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.daead.DeterministicAeadConfig
import com.google.crypto.tink.integration.android.AndroidKeystoreKmsClient
import com.google.crypto.tink.integration.android.SharedPrefKeysetReader
import com.google.crypto.tink.subtle.Base64
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.GeneralSecurityException

/**
 * Temporary one-time migrator from legacy `EncryptedSharedPreferences` (`xprox_prefs.xml`)
 * into [DataStoreEncryptedPrefs] using Tink keysets stored alongside the legacy file.
 *
 * TODO: Remove this class and the `tink-android` dependency once users have migrated.
 */
internal object LegacyEncryptedPrefsMigrator {

    private const val TAG = "LegacyPrefsMigrator"
    private const val KEY_KEYSET_ALIAS = "__androidx_security_crypto_encrypted_prefs_key_keyset__"
    private const val VALUE_KEYSET_ALIAS = "__androidx_security_crypto_encrypted_prefs_value_keyset__"
    private const val MASTER_KEY_URI = "android-keystore://_androidx_security_master_key_"
    private const val NULL_MARKER = "__NULL__"
    internal const val KEY_MIGRATED = "_sentinel_legacy_prefs_migrated_v1"

    private const val TYPE_STRING = 0
    private const val TYPE_STRING_SET = 1
    private const val TYPE_INT = 2
    private const val TYPE_LONG = 3
    private const val TYPE_FLOAT = 4
    private const val TYPE_BOOLEAN = 5

    /**
     * Migrates legacy entries from [prefsName] into [targetPrefs] if present and not yet migrated.
     */
    fun migrateIfNeeded(
        context: Context,
        targetPrefs: SharedPreferences,
        prefsName: String,
    ): Boolean {
        val appContext = context.applicationContext
        val legacyPrefs = appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        return migrate(
            legacyPrefs = legacyPrefs,
            targetPrefs = targetPrefs,
            prefsName = prefsName,
            deleteLegacyFile = { appContext.deleteSharedPreferences(prefsName) },
            tinkProvider = { openTinkPrimitives(appContext, prefsName) },
        )
    }

    internal fun migrate(
        legacyPrefs: SharedPreferences,
        targetPrefs: SharedPreferences,
        prefsName: String,
        deleteLegacyFile: () -> Unit,
        tinkProvider: () -> Pair<DeterministicAead, Aead>,
    ): Boolean {
        if (targetPrefs.getBoolean(KEY_MIGRATED, false)) return false
        val legacyEntries = legacyPrefs.all
        if (legacyEntries.isEmpty()) return false

        val hasEncryptedKeysets = legacyEntries[KEY_KEYSET_ALIAS] is String &&
            legacyEntries[VALUE_KEYSET_ALIAS] is String

        val decoded = if (hasEncryptedKeysets) {
            try {
                val (daead, aead) = tinkProvider()
                decryptLegacyEntries(legacyEntries, prefsName, daead, aead)
            } catch (err: Exception) {
                logWarning("Failed to open legacy Tink keysets; keeping legacy prefs intact", err)
                return false
            }
        } else {
            extractPlaintextEntries(legacyEntries)
        }

        val editor = targetPrefs.edit()
        for ((key, value) in decoded) {
            writeTypedValue(editor, key, value)
        }
        editor.putBoolean(KEY_MIGRATED, true)
        if (!editor.commit()) return false

        legacyPrefs.edit().clear().commit()
        runCatching { deleteLegacyFile() }
        return true
    }

    internal fun decryptLegacyEntries(
        entries: Map<String, *>,
        prefsName: String,
        daead: DeterministicAead,
        aead: Aead,
    ): Map<String, Any> {
        val result = LinkedHashMap<String, Any>()
        val fileNameBytes = prefsName.toByteArray(StandardCharsets.UTF_8)
        for ((encryptedKey, rawValue) in entries) {
            if (isReservedKey(encryptedKey) || rawValue !is String) continue
            try {
                val keyBytes = daead.decryptDeterministically(
                    Base64.decode(encryptedKey, Base64.DEFAULT),
                    fileNameBytes,
                )
                val clearKey = String(keyBytes, StandardCharsets.UTF_8)
                if (clearKey == NULL_MARKER) continue

                val valueBytes = aead.decrypt(
                    Base64.decode(rawValue, Base64.DEFAULT),
                    encryptedKey.toByteArray(StandardCharsets.UTF_8),
                )
                decodeLegacyBinaryValue(valueBytes)?.let { result[clearKey] = it }
            } catch (err: GeneralSecurityException) {
                logWarning("Skipping undecryptable legacy preference entry", err)
            } catch (err: IllegalArgumentException) {
                logWarning("Skipping malformed legacy preference entry", err)
            }
        }
        return result
    }

    private fun extractPlaintextEntries(entries: Map<String, *>): Map<String, Any> {
        val result = LinkedHashMap<String, Any>()
        for ((key, value) in entries) {
            if (!isReservedKey(key) && value != null) {
                result[key] = value
            }
        }
        return result
    }

    private fun openTinkPrimitives(context: Context, prefsName: String): Pair<DeterministicAead, Aead> {
        DeterministicAeadConfig.register()
        AeadConfig.register()
        val masterAead = AndroidKeystoreKmsClient().getAead(MASTER_KEY_URI)
        val keyHandle = KeysetHandle.read(
            SharedPrefKeysetReader(context, KEY_KEYSET_ALIAS, prefsName),
            masterAead,
        )
        val valueHandle = KeysetHandle.read(
            SharedPrefKeysetReader(context, VALUE_KEYSET_ALIAS, prefsName),
            masterAead,
        )
        return keyHandle.getPrimitive(DeterministicAead::class.java) to
            valueHandle.getPrimitive(Aead::class.java)
    }

    private fun decodeLegacyBinaryValue(raw: ByteArray): Any? {
        if (raw.size < Int.SIZE_BYTES) return null
        val buffer = ByteBuffer.wrap(raw)
        return when (buffer.getInt()) {
            TYPE_STRING -> readLengthPrefixedString(buffer)?.takeUnless { it == NULL_MARKER }
            TYPE_INT -> if (buffer.remaining() >= Int.SIZE_BYTES) buffer.getInt() else null
            TYPE_LONG -> if (buffer.remaining() >= Long.SIZE_BYTES) buffer.getLong() else null
            TYPE_FLOAT -> if (buffer.remaining() >= Float.SIZE_BYTES) buffer.getFloat() else null
            TYPE_BOOLEAN -> if (buffer.hasRemaining()) buffer.get() != 0.toByte() else null
            TYPE_STRING_SET -> readStringSet(buffer)
            else -> null
        }
    }

    private fun readLengthPrefixedString(buffer: ByteBuffer): String? {
        if (buffer.remaining() < Int.SIZE_BYTES) return null
        val length = buffer.getInt().coerceAtLeast(0).coerceAtMost(buffer.remaining())
        val bytes = ByteArray(length)
        buffer.get(bytes)
        return String(bytes, StandardCharsets.UTF_8)
    }

    private fun readStringSet(buffer: ByteBuffer): Set<String>? {
        val values = LinkedHashSet<String>()
        while (buffer.hasRemaining()) {
            val item = readLengthPrefixedString(buffer) ?: break
            values.add(item)
        }
        return if (values.size == 1 && values.first() == NULL_MARKER) null else values
    }

    private fun writeTypedValue(editor: SharedPreferences.Editor, key: String, value: Any) {
        when (value) {
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toMutableSet())
        }
    }

    private fun isReservedKey(key: String): Boolean =
        key == KEY_KEYSET_ALIAS || key == VALUE_KEYSET_ALIAS

    private fun logWarning(message: String, err: Exception) {
        if (AndroidKeyStoreAead.isAndroidRuntime()) {
            Log.w(TAG, message, err)
        }
    }
}
