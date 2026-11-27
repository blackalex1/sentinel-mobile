package com.xprox.sentinel.config.persistence

import android.content.Context
import android.content.SharedPreferences
import com.xprox.sentinel.config.XrayConfigManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

/**
 * Shared DataStore-backed encrypted preferences cache, reactive update flows, and common helpers
 * used across both `store` and `foss` persistence facades.
 */
internal object SentinelPrefsStore {
    private const val PREFS_NAME = "xprox_prefs"

    private val _updatesFlow = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
    val updatesFlow: SharedFlow<Unit> = _updatesFlow.asSharedFlow()

    private val _activeHotspotSessionClient = MutableStateFlow<String?>(null)
    val activeHotspotSessionClient: StateFlow<String?> = _activeHotspotSessionClient.asStateFlow()

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    fun setHotspotActiveSession(clientName: String?) {
        _activeHotspotSessionClient.value = clientName
    }

    fun notifyUpdate() {
        _updatesFlow.tryEmit(Unit)
    }

    fun getEncryptedPrefs(context: Context): SharedPreferences {
        cachedPrefs?.let { return it }
        return synchronized(this) {
            cachedPrefs ?: run {
                val prefs = if (!AndroidKeyStoreAead.isAndroidRuntime()) {
                    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                } else {
                    DataStoreEncryptedPrefs.getInstance(context, PREFS_NAME).also { dsPrefs ->
                        LegacyEncryptedPrefsMigrator.migrateIfNeeded(context, dsPrefs, PREFS_NAME)
                    }
                }
                cachedPrefs = prefs
                prefs
            }
        }
    }

    fun resetCacheForTesting() {
        cachedPrefs = null
        DataStoreEncryptedPrefs.closeAndResetForTesting()
    }

    fun saveStringList(context: Context, key: String, list: List<String>) {
        val prefs = getEncryptedPrefs(context)
        val jsonArray = JsonArray(list.map { JsonPrimitive(it) })
        prefs.edit().putString(key, jsonArray.toString()).apply()
    }

    fun loadStringList(context: Context, key: String, defaultList: List<String>): List<String> {
        val prefs = getEncryptedPrefs(context)
        val jsonStr = prefs.getString(key, null) ?: return defaultList
        return try {
            val element = Json.parseToJsonElement(jsonStr)
            if (element !is JsonArray) return defaultList
            element.mapNotNull { (it as? JsonPrimitive)?.content }
        } catch (_: Exception) {
            defaultList
        }
    }

    fun resolveActiveProfileFromList(
        profiles: List<XrayConfigManager.ServerProfile>,
        activeId: String?
    ): XrayConfigManager.ServerProfile? {
        if (profiles.isEmpty()) return null
        profiles.firstOrNull { it.id == activeId }?.let { return it }
        profiles.firstOrNull { it.type.uppercase() != "DIRECT" }?.let { return it }
        return profiles.first()
    }
}
