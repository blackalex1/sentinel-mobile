package com.xprox.sentinel.config.persistence

import android.content.Context
import android.util.Base64
import android.util.Log
import com.xprox.sentinel.config.XrayConfigManager
import org.json.JSONArray
import org.json.JSONObject

internal object SentinelLanAndProxyPrefs {
    private const val TAG = "XrayProfilePersistence"

    private const val KEY_LAN_SHARING = "xprox_lan_sharing_enabled"
    private const val KEY_LAN_SHARING_AUTH = "xprox_lan_sharing_auth_enabled"
    private const val KEY_LAN_SHARING_HTTP = "xprox_lan_sharing_http_enabled"
    private const val KEY_LAN_SHARING_SOCKS = "xprox_lan_sharing_socks_enabled"
    private const val KEY_LAN_SHARING_RANDOMIZE = "xprox_lan_sharing_randomize"
    private const val KEY_LAN_SHARING_USERNAME = "xprox_lan_sharing_username"
    private const val KEY_LAN_SHARING_PASSWORD = "xprox_lan_sharing_password"
    private const val KEY_LAN_SHARING_HTTP_PORT = "xprox_lan_sharing_http_port"
    private const val KEY_LAN_SHARING_SOCKS_PORT = "xprox_lan_sharing_socks_port"

    private const val KEY_LOCAL_PROXY_RANDOMIZE = "xprox_local_proxy_randomize"
    private const val KEY_LOCAL_PROXY_USERNAME = "xprox_local_proxy_username"
    private const val KEY_LOCAL_PROXY_PASSWORD = "xprox_local_proxy_password"
    private const val KEY_LOCAL_PROXY_PORT = "xprox_local_proxy_port"

    private const val KEY_PAIRED_DEVICES = "xprox_hotspot_paired_devices"
    private const val KEY_INITIAL_PROXY_SYNC_DONE = "xprox_initial_proxy_sync_done"

    private const val KEY_CHAIN_ENABLED = "xray_chain_enabled"
    private const val KEY_CHAIN_PROFILE_IDS = "xray_chain_profile_ids"

    fun saveLanSharing(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_LAN_SHARING, enabled).apply()

    fun loadLanSharing(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_LAN_SHARING, false)

    fun saveLanSharingAuth(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_LAN_SHARING_AUTH, enabled).apply()

    fun loadLanSharingAuth(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_LAN_SHARING_AUTH, false)

    fun saveLanSharingHttp(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_LAN_SHARING_HTTP, enabled).apply()

    fun loadLanSharingHttp(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_LAN_SHARING_HTTP, true)

    fun saveLanSharingSocks(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_LAN_SHARING_SOCKS, enabled).apply()

    fun loadLanSharingSocks(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_LAN_SHARING_SOCKS, true)

    fun saveLanSharingRandomize(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_LAN_SHARING_RANDOMIZE, enabled).apply()

    fun loadLanSharingRandomize(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_LAN_SHARING_RANDOMIZE, false)

    fun saveLanSharingUsername(context: Context, value: String) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putString(KEY_LAN_SHARING_USERNAME, value).apply()

    fun loadLanSharingUsername(context: Context): String {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        var value = prefs.getString(KEY_LAN_SHARING_USERNAME, null)
        if (value.isNullOrEmpty() || value == "sentinel_ap") {
            val newCreds = XrayConfigManager.generateSecureCredentials()
            saveLanSharingUsername(context, newCreds.username)
            saveLanSharingPassword(context, newCreds.token)
            value = newCreds.username
        }
        return value
    }

    fun saveLanSharingPassword(context: Context, value: String) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putString(KEY_LAN_SHARING_PASSWORD, value).apply()

    fun loadLanSharingPassword(context: Context): String {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val value = prefs.getString(KEY_LAN_SHARING_PASSWORD, null)
        if (value.isNullOrEmpty() || value == "sentinel_pass") {
            loadLanSharingUsername(context)
            return prefs.getString(KEY_LAN_SHARING_PASSWORD, "") ?: ""
        }
        return value
    }

    fun saveLanSharingHttpPort(context: Context, value: Int) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putInt(KEY_LAN_SHARING_HTTP_PORT, value).apply()

    fun loadLanSharingHttpPort(context: Context): Int {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        var value = prefs.getInt(KEY_LAN_SHARING_HTTP_PORT, 0)
        if (value == 0 || value == 10809) {
            value = XrayConfigManager.findRandomOpenPort()
            saveLanSharingHttpPort(context, value)
        }
        return value
    }

    fun saveLanSharingSocksPort(context: Context, value: Int) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putInt(KEY_LAN_SHARING_SOCKS_PORT, value).apply()

    fun loadLanSharingSocksPort(context: Context): Int {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        var value = prefs.getInt(KEY_LAN_SHARING_SOCKS_PORT, 0)
        if (value == 0 || value == 10808) {
            val httpPort = loadLanSharingHttpPort(context)
            value = XrayConfigManager.findRandomOpenPort(setOf(httpPort))
            saveLanSharingSocksPort(context, value)
        }
        return value
    }

    fun saveLocalProxyRandomize(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_LOCAL_PROXY_RANDOMIZE, enabled).apply()

    fun loadLocalProxyRandomize(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_LOCAL_PROXY_RANDOMIZE, true)

    fun saveLocalProxyUsername(context: Context, value: String) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putString(KEY_LOCAL_PROXY_USERNAME, value).apply()

    fun loadLocalProxyUsername(context: Context): String {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        var value = prefs.getString(KEY_LOCAL_PROXY_USERNAME, null)
        if (value.isNullOrEmpty()) {
            val newCreds = XrayConfigManager.generateSecureCredentials()
            saveLocalProxyUsername(context, newCreds.username)
            saveLocalProxyPassword(context, newCreds.token)
            value = newCreds.username
        }
        return value
    }

    fun saveLocalProxyPassword(context: Context, value: String) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putString(KEY_LOCAL_PROXY_PASSWORD, value).apply()

    fun loadLocalProxyPassword(context: Context): String {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val value = prefs.getString(KEY_LOCAL_PROXY_PASSWORD, null)
        if (value.isNullOrEmpty()) {
            loadLocalProxyUsername(context)
            return prefs.getString(KEY_LOCAL_PROXY_PASSWORD, "") ?: ""
        }
        return value
    }

    fun saveLocalProxyPort(context: Context, value: Int) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putInt(KEY_LOCAL_PROXY_PORT, value).apply()

    fun loadLocalProxyPort(context: Context): Int {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        var value = prefs.getInt(KEY_LOCAL_PROXY_PORT, 0)
        if (value == 0) {
            value = XrayConfigManager.findRandomOpenPort()
            saveLocalProxyPort(context, value)
        }
        return value
    }

    fun saveInitialProxySyncDone(context: Context, done: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_INITIAL_PROXY_SYNC_DONE, done).apply()

    fun isInitialProxySyncDone(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_INITIAL_PROXY_SYNC_DONE, false)

    fun savePairedDevice(context: Context, token: String, masterKeyBase64: String, clientName: String) {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val existingJson = prefs.getString(KEY_PAIRED_DEVICES, null)
        val array = if (!existingJson.isNullOrEmpty()) {
            try { JSONArray(existingJson) } catch (_: Exception) { JSONArray() }
        } else {
            JSONArray()
        }

        val newArray = JSONArray()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            if (obj.optString("token") != token) newArray.put(obj)
        }
        newArray.put(JSONObject().apply {
            put("token", token)
            put("key", masterKeyBase64)
            put("clientName", clientName)
            put("pairedAt", System.currentTimeMillis())
        })
        prefs.edit().putString(KEY_PAIRED_DEVICES, newArray.toString()).apply()
        SentinelPrefsStore.notifyUpdate()
    }

    fun getPairedDeviceKey(context: Context, token: String): ByteArray? {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val existingJson = prefs.getString(KEY_PAIRED_DEVICES, null) ?: return null
        return try {
            val array = JSONArray(existingJson)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("token") == token) {
                    val keyBase64 = obj.optString("key")
                    if (keyBase64.isNotEmpty()) return Base64.decode(keyBase64, Base64.NO_WRAP)
                }
            }
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error loading paired device key", e)
            null
        }
    }

    fun removePairedDevice(context: Context, token: String) {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val existingJson = prefs.getString(KEY_PAIRED_DEVICES, null) ?: return
        try {
            val array = JSONArray(existingJson)
            val newArray = JSONArray()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                if (obj.optString("token") != token) newArray.put(obj)
            }
            prefs.edit().putString(KEY_PAIRED_DEVICES, newArray.toString()).apply()
            SentinelPrefsStore.notifyUpdate()
        } catch (e: Exception) {
            Log.e(TAG, "Error removing paired device", e)
        }
    }

    fun loadChainEnabled(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_CHAIN_ENABLED, false)

    fun saveChainEnabled(context: Context, enabled: Boolean) {
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_CHAIN_ENABLED, enabled).apply()
        SentinelPrefsStore.notifyUpdate()
    }

    fun loadChainProfileIds(context: Context): List<String> {
        val jsonStr = SentinelPrefsStore.getEncryptedPrefs(context).getString(KEY_CHAIN_PROFILE_IDS, null)
            ?: return emptyList()
        return try {
            val array = JSONArray(jsonStr)
            (0 until array.length()).mapNotNull { array.optString(it, "").takeIf { id -> id.isNotEmpty() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveChainProfileIds(context: Context, ids: List<String>) {
        val array = JSONArray()
        ids.forEach { array.put(it) }
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putString(KEY_CHAIN_PROFILE_IDS, array.toString()).apply()
        SentinelPrefsStore.notifyUpdate()
    }

    fun resolveChainProfiles(
        context: Context,
        loadProfilesFn: (Context) -> List<XrayConfigManager.ServerProfile>
    ): List<XrayConfigManager.ServerProfile> {
        val ids = loadChainProfileIds(context)
        if (ids.size < 2) return emptyList()
        val profileMap = loadProfilesFn(context).associateBy { it.id }
        val resolved = ids.mapNotNull { profileMap[it] }
        return if (resolved.size >= 2) resolved else emptyList()
    }
}
