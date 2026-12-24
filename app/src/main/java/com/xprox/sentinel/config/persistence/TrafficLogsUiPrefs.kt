package com.xprox.sentinel.config.persistence

import android.content.Context

/**
 * Persistence helpers for UI filter selections on [com.xprox.sentinel.ui.screens.TrafficLogsScreen].
 */
object TrafficLogsUiPrefs {
    private const val PREFS_NAME = "sentinel_ui_prefs"
    private const val KEY_FILTER_SENSITIVE = "filter_sensitive_only"
    private const val KEY_SELECTED_APP_PKG = "selected_app_pkg"
    private const val KEY_SELECTED_APP_NAME = "selected_app_name"

    fun loadFilterSensitiveOnly(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_FILTER_SENSITIVE, false)

    fun saveFilterSensitiveOnly(context: Context, enabled: Boolean) {
        SentinelPrefsStore.getEncryptedPrefs(context).edit()
            .putBoolean(KEY_FILTER_SENSITIVE, enabled)
            .apply()
    }

    fun loadSelectedAppPackage(context: Context): String =
        SentinelPrefsStore.getEncryptedPrefs(context).getString(KEY_SELECTED_APP_PKG, "all") ?: "all"

    fun loadSelectedAppName(context: Context): String =
        SentinelPrefsStore.getEncryptedPrefs(context).getString(KEY_SELECTED_APP_NAME, "") ?: ""

    fun saveSelectedApp(context: Context, packageName: String, appName: String) {
        SentinelPrefsStore.getEncryptedPrefs(context).edit()
            .putString(KEY_SELECTED_APP_PKG, packageName)
            .putString(KEY_SELECTED_APP_NAME, appName)
            .apply()
    }

    fun resetFilters(context: Context, defaultAllAppsText: String) {
        SentinelPrefsStore.getEncryptedPrefs(context).edit()
            .putString(KEY_SELECTED_APP_PKG, "all")
            .putString(KEY_SELECTED_APP_NAME, defaultAllAppsText)
            .putBoolean(KEY_FILTER_SENSITIVE, false)
            .apply()
    }
}
