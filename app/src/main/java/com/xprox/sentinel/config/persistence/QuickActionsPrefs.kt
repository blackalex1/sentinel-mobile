package com.xprox.sentinel.config.persistence

import android.content.Context
import android.content.SharedPreferences

/**
 * Persistence helper for quick routing preset toggles and targets (`sentinel_quick_actions_prefs`).
 */
object QuickActionsPrefs {
    private const val PREFS_NAME = "sentinel_quick_actions_prefs"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isPresetEnabled(context: Context, presetId: String): Boolean {
        return prefs(context).getBoolean("enabled_$presetId", presetId == "ip_checkers")
    }

    fun setPresetEnabled(context: Context, keySuffix: String, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled_$keySuffix", enabled).apply()
    }

    fun getPresetAction(context: Context, presetId: String, defaultTarget: String): String {
        val actionKey = actionKeyFor(presetId)
        return prefs(context).getString(actionKey, defaultTarget)?.lowercase()
            ?: defaultTarget.lowercase()
    }

    fun setPresetAction(context: Context, keySuffix: String, action: String) {
        prefs(context).edit().putString(actionKeyFor(keySuffix), action).apply()
    }

    fun syncPresetState(context: Context, presetId: String, enabled: Boolean, tableAction: String) {
        prefs(context).edit()
            .putBoolean("enabled_$presetId", enabled)
            .putString(actionKeyFor(presetId), tableAction)
            .apply()
    }

    fun syncIpServiceAction(context: Context, enabled: Boolean, action: String) {
        syncPresetState(context, "ip_checkers", enabled, action)
    }

    fun actionKeyFor(presetId: String): String =
        if (presetId == "bittorrent") "action_bt" else "action_$presetId"

    fun tableActionToCoreAction(tableAction: String): String = when (tableAction.uppercase()) {
        "BLOCKED", "BLOCK" -> "block"
        "VPN", "PROXY" -> "proxy"
        else -> "direct"
    }

    fun coreActionToTableAction(coreAction: String): String = when (coreAction.lowercase()) {
        "block", "blocked" -> "BLOCKED"
        "proxy", "vpn" -> "VPN"
        else -> "DIRECT"
    }
}
