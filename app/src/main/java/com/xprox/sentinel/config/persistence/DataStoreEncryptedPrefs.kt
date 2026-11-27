package com.xprox.sentinel.config.persistence

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Synchronous [SharedPreferences] facade backed by Jetpack [DataStore] and [AndroidKeyStoreAead].
 *
 * Reads are served from an eagerly decrypted in-memory mirror, while writes are encrypted with
 * AES-256-GCM and serialized sequentially to the backing `.preferences_pb` file.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DataStoreEncryptedPrefs private constructor(
    private val dataStore: DataStore<Preferences>,
    private val aead: AndroidKeyStoreAead,
    private val dataStoreScope: CoroutineScope,
    private val writeScope: CoroutineScope,
) : SharedPreferences {

    private val lock = Any()
    private val cache = HashMap<String, Any>()
    private val listeners = CopyOnWriteArraySet<SharedPreferences.OnSharedPreferenceChangeListener>()

    init {
        val initial = runBlocking { dataStore.data.first() }
        for ((prefKey, rawValue) in initial.asMap()) {
            val encoded = rawValue as? String ?: continue
            val decrypted = aead.decryptOrNull(encoded) ?: continue
            decodeTypedValue(decrypted)?.let { cache[prefKey.name] = it }
        }
    }

    override fun getAll(): MutableMap<String, *> = synchronized(lock) { HashMap(cache) }

    override fun getString(key: String?, defValue: String?): String? = synchronized(lock) {
        if (key == null) return defValue
        (cache[key] as? String) ?: defValue
    }

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        synchronized(lock) {
            if (key == null) return defValues
            @Suppress("UNCHECKED_CAST")
            val stored = cache[key] as? Set<String>
            stored?.let { HashSet(it) } ?: defValues
        }

    override fun getInt(key: String?, defValue: Int): Int = synchronized(lock) {
        if (key == null) return defValue
        (cache[key] as? Int) ?: defValue
    }

    override fun getLong(key: String?, defValue: Long): Long = synchronized(lock) {
        if (key == null) return defValue
        (cache[key] as? Long) ?: defValue
    }

    override fun getFloat(key: String?, defValue: Float): Float = synchronized(lock) {
        if (key == null) return defValue
        (cache[key] as? Float) ?: defValue
    }

    override fun getBoolean(key: String?, defValue: Boolean): Boolean = synchronized(lock) {
        if (key == null) return defValue
        (cache[key] as? Boolean) ?: defValue
    }

    override fun contains(key: String?): Boolean = synchronized(lock) {
        key != null && cache.containsKey(key)
    }

    override fun edit(): SharedPreferences.Editor = EditorImpl()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener != null) listeners.add(listener)
    }

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?,
    ) {
        if (listener != null) listeners.remove(listener)
    }

    private fun awaitPendingWritesAndClose() {
        runBlocking {
            writeScope.coroutineContext[Job]?.children?.toList()?.forEach { it.join() }
            writeScope.cancel()
            dataStoreScope.coroutineContext[Job]?.cancelAndJoin()
        }
    }

    private inner class EditorImpl : SharedPreferences.Editor {
        private var cleared = false
        private val pending = LinkedHashMap<String, Any?>()

        override fun putString(key: String?, value: String?): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = value
        }

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?,
        ): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = values?.let { LinkedHashSet(it) }
        }

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = value
        }

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = value
        }

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = value
        }

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = value
        }

        override fun remove(key: String?): SharedPreferences.Editor = applyEdit {
            if (key != null) pending[key] = null
        }

        override fun clear(): SharedPreferences.Editor = applyEdit {
            cleared = true
        }

        override fun commit(): Boolean {
            val (changedKeys, writeDeferred) = stageAndEnqueueWrite()
            val succeeded = runBlocking { writeDeferred.await() }
            notifyListeners(changedKeys)
            return succeeded
        }

        override fun apply() {
            val (changedKeys, _) = stageAndEnqueueWrite()
            notifyListeners(changedKeys)
        }

        private inline fun applyEdit(block: () -> Unit): SharedPreferences.Editor {
            block()
            return this
        }

        private fun stageAndEnqueueWrite(): Pair<List<String>, CompletableDeferred<Boolean>> {
            val changedKeys = LinkedHashSet<String>()
            val encryptedDelta = LinkedHashMap<String, String?>()
            val writeCleared = cleared
            val writeDeferred = CompletableDeferred<Boolean>()
            synchronized(lock) {
                if (writeCleared) {
                    changedKeys.addAll(cache.keys)
                    cache.clear()
                }
                for ((key, value) in pending) {
                    if (value == null) {
                        if (cache.remove(key) != null || writeCleared) {
                            changedKeys.add(key)
                        }
                        encryptedDelta[key] = null
                    } else {
                        val previous = cache.put(key, value)
                        if (previous != value) {
                            changedKeys.add(key)
                        }
                        encryptedDelta[key] = aead.encrypt(encodeTypedValue(value))
                    }
                }
                writeScope.launch {
                    writeDeferred.complete(persistDelta(writeCleared, encryptedDelta))
                }
            }
            return changedKeys.toList() to writeDeferred
        }
    }

    private suspend fun persistDelta(
        cleared: Boolean,
        encryptedDelta: Map<String, String?>,
    ): Boolean {
        if (!cleared && encryptedDelta.isEmpty()) return true
        return try {
            dataStore.edit { prefs ->
                if (cleared) {
                    prefs.clear()
                }
                for ((key, encrypted) in encryptedDelta) {
                    val prefKey = stringPreferencesKey(key)
                    if (encrypted == null) {
                        prefs.remove(prefKey)
                    } else {
                        prefs[prefKey] = encrypted
                    }
                }
            }
            true
        } catch (err: IOException) {
            if (AndroidKeyStoreAead.isAndroidRuntime()) {
                Log.w(TAG, "Failed to persist encrypted DataStore preferences", err)
            }
            false
        }
    }

    private fun notifyListeners(changedKeys: List<String>) {
        if (changedKeys.isEmpty() || listeners.isEmpty()) return
        for (key in changedKeys) {
            for (listener in listeners) {
                listener.onSharedPreferenceChanged(this, key)
            }
        }
    }

    companion object {
        private const val TAG = "DataStoreEncryptedPrefs"
        private const val DEFAULT_STORE_NAME = "xprox_sentinel_prefs"
        private const val TYPE_STRING = "s"
        private const val TYPE_BOOLEAN = "b"
        private const val TYPE_INT = "i"
        private const val TYPE_LONG = "l"
        private const val TYPE_FLOAT = "f"
        private const val TYPE_STRING_SET = "ss"

        private val instances = ConcurrentHashMap<String, DataStoreEncryptedPrefs>()

        /** Returns the process-wide encrypted [SharedPreferences] instance for [context]. */
        fun getInstance(
            context: Context,
            name: String = DEFAULT_STORE_NAME,
            aead: AndroidKeyStoreAead = AndroidKeyStoreAead.default(),
        ): SharedPreferences {
            val file = File(File(context.applicationContext.filesDir, "datastore"), "$name.preferences_pb")
            return createForFile(file, aead)
        }

        /** Opens or reuses an encrypted store backed by [file]. Intended for tests as well as prod. */
        internal fun createForFile(
            file: File,
            aead: AndroidKeyStoreAead = AndroidKeyStoreAead.default(),
        ): DataStoreEncryptedPrefs {
            val canonicalPath = file.canonicalPath
            return instances.computeIfAbsent(canonicalPath) {
                file.parentFile?.mkdirs()
                val singleThreadDispatcher = Dispatchers.IO.limitedParallelism(1)
                val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                val writeScope = CoroutineScope(SupervisorJob() + singleThreadDispatcher)
                val dataStore = PreferenceDataStoreFactory.create(
                    scope = dataStoreScope,
                    produceFile = { file },
                )
                DataStoreEncryptedPrefs(dataStore, aead, dataStoreScope, writeScope)
            }
        }

        /** Flushes pending writes and drops all cached instances for test isolation. */
        internal fun closeAndResetForTesting() {
            val current = instances.values.toList()
            instances.clear()
            current.forEach { it.awaitPendingWritesAndClose() }
        }

        private fun encodeTypedValue(value: Any): String {
            val (typeTag, payload) = when (value) {
                is String -> TYPE_STRING to JsonPrimitive(value)
                is Boolean -> TYPE_BOOLEAN to JsonPrimitive(value)
                is Int -> TYPE_INT to JsonPrimitive(value)
                is Long -> TYPE_LONG to JsonPrimitive(value)
                is Float -> TYPE_FLOAT to JsonPrimitive(value.toBits())
                is Set<*> -> {
                    val items = value.filterIsInstance<String>().map { JsonPrimitive(it) }
                    TYPE_STRING_SET to JsonArray(items)
                }
                else -> error("Unsupported preference value type: ${value::class.java.name}")
            }
            return JsonObject(mapOf("t" to JsonPrimitive(typeTag), "v" to payload)).toString()
        }

        private fun decodeTypedValue(raw: String): Any? {
            val obj = try {
                Json.parseToJsonElement(raw).jsonObject
            } catch (_: Exception) {
                return null
            }
            val typeTag = obj["t"]?.jsonPrimitive?.contentOrNull ?: return null
            val payload: JsonElement = obj["v"] ?: return null
            return when (typeTag) {
                TYPE_STRING -> payload.jsonPrimitive.contentOrNull
                TYPE_BOOLEAN -> payload.jsonPrimitive.booleanOrNull
                TYPE_INT -> payload.jsonPrimitive.intOrNull
                TYPE_LONG -> payload.jsonPrimitive.longOrNull
                TYPE_FLOAT -> payload.jsonPrimitive.intOrNull?.let { Float.fromBits(it) }
                TYPE_STRING_SET -> payload.jsonArray
                    .mapNotNull { it.jsonPrimitive.contentOrNull }
                    .toSet()
                else -> null
            }
        }
    }
}
