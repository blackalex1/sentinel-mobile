package com.xprox.sentinel.config.persistence

import android.content.Context
import org.json.JSONObject

/**
 * SharedPreferences store for Sentinel security auditing settings, threshold, and custom monitored ports.
 */
object SecurityAuditPrefs {
    internal const val PREFS_NAME = "x_prox_sensitive_ports_prefs"
    internal const val KEY_ACTIVE_PORTS = "active_sensitive_ports"
    internal const val KEY_CUSTOM_PORTS = "custom_sensitive_ports"
    internal const val KEY_SHIELD_MODE = "security_shield_mode"
    internal const val KEY_BLOCK_THRESHOLD = "security_block_threshold"
    internal const val KEY_AUTO_PCAP = "security_auto_pcap"
    internal const val KEY_SAVE_ALL_LOGS = "save_all_logs_to_disk"

    val DEFAULT_ACTIVE_PORTS: Set<Int> = emptySet()

    fun loadShieldMode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_SHIELD_MODE, "threshold_block") ?: "threshold_block"
    }

    fun saveShieldMode(context: Context, mode: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SHIELD_MODE, mode).apply()
    }

    fun loadBlockThreshold(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_BLOCK_THRESHOLD, 3)
    }

    fun saveBlockThreshold(context: Context, threshold: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_BLOCK_THRESHOLD, threshold).apply()
    }

    fun loadAutoPcap(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_AUTO_PCAP, true)
    }

    fun saveAutoPcap(context: Context, auto: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_AUTO_PCAP, auto).apply()
    }

    fun loadCustomPorts(context: Context): Map<Int, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_CUSTOM_PORTS, null) ?: return emptyMap()
        val map = mutableMapOf<Int, String>()
        try {
            val json = JSONObject(jsonStr)
            json.keys().forEach { key ->
                key.toIntOrNull()?.let { port ->
                    map[port] = json.optString(key, "Custom Port $port")
                }
            }
        } catch (_: Exception) {}
        return map
    }

    fun saveCustomPorts(context: Context, customPorts: Map<Int, String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val json = JSONObject()
        customPorts.forEach { (p, name) -> json.put(p.toString(), name) }
        prefs.edit().putString(KEY_CUSTOM_PORTS, json.toString()).apply()
    }

    fun loadActivePorts(context: Context): Set<Int> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getStringSet(KEY_ACTIVE_PORTS, null) ?: return DEFAULT_ACTIVE_PORTS
        return saved.mapNotNull { it.toIntOrNull() }.toSet()
    }

    fun saveActivePorts(context: Context, ports: Set<Int>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_ACTIVE_PORTS, ports.map { it.toString() }.toSet()).apply()
    }

    fun isSaveAllLogsEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SAVE_ALL_LOGS, false)
    }

    fun setSaveAllLogsEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SAVE_ALL_LOGS, enabled).apply()
    }

    fun loadXrayLogLevel(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString("xray_log_level", "info") ?: "info"
    }

    fun saveXrayLogLevel(context: Context, level: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("xray_log_level", level).apply()
    }
}
