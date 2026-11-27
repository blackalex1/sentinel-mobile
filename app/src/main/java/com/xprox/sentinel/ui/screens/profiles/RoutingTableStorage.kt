package com.xprox.sentinel.ui.screens.profiles

import android.content.Context
import android.content.Intent
import com.xprox.sentinel.service.VpnManagerService

data class RoutingTableRule(
    val id: String,
    val name: String,
    val conditions: String,
    var action: String, // BLOCKED, DIRECT, VPN
    var enabled: Boolean
)

internal fun getCleanRoutingRuleName(id: String, name: String, isRu: Boolean): String {
    if (id == "1" || name.contains("BitTorrent", ignoreCase = true)) {
        return if (isRu) "BitTorrent трафик" else "BitTorrent Traffic"
    }
    if (id == "2" || name.contains("определения IP", ignoreCase = true) ||
        name.contains("IP Services", ignoreCase = true) || name.contains("IP Checkers", ignoreCase = true)
    ) {
        return if (isRu) "Определение IP" else "IP Checkers"
    }
    if (id == "3" || name.contains("RU Sites", ignoreCase = true) || name.contains("России", ignoreCase = true)) {
        return if (isRu) "Сайты России (RU)" else "RU Sites"
    }
    if (id == "4" || name.contains("Local", ignoreCase = true) || name.contains("Локальн", ignoreCase = true)) {
        return if (isRu) "Локальная сеть (LAN)" else "Local Private IPs"
    }
    return name
}

internal fun loadSavedRoutingTableRules(context: Context, isRu: Boolean): List<RoutingTableRule> {
    val prefs = context.getSharedPreferences("sentinel_routing_priority_prefs", Context.MODE_PRIVATE)
    val defaultList = listOf(
        RoutingTableRule("1", if (isRu) "BitTorrent трафик" else "BitTorrent Traffic", "BitTorrent", "BLOCKED", true),
        RoutingTableRule("2", if (isRu) "Определение IP" else "IP Checkers", "IP Checkers", "DIRECT", true),
        RoutingTableRule("3", if (isRu) "Сайты России (RU)" else "RU Sites", "RU Sites", "DIRECT", true),
        RoutingTableRule("4", if (isRu) "Локальная сеть (LAN)" else "Local Private IPs", "Local IPs", "DIRECT", true)
    )
    val jsonStr = prefs.getString("table_rules_json", null) ?: return defaultList
    return try {
        val arr = org.json.JSONArray(jsonStr)
        val list = mutableListOf<RoutingTableRule>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.optString("id", "$i")
            val name = obj.optString("name", "")
            list.add(
                RoutingTableRule(
                    id = id,
                    name = getCleanRoutingRuleName(id, name, isRu),
                    conditions = obj.optString("conditions", ""),
                    action = obj.optString("action", "DIRECT"),
                    enabled = obj.optBoolean("enabled", true)
                )
            )
        }
        list.ifEmpty { defaultList }
    } catch (_: Exception) {
        defaultList
    }
}

internal fun persistRoutingTableRules(context: Context, rules: List<RoutingTableRule>) {
    val prefs = context.getSharedPreferences("sentinel_routing_priority_prefs", Context.MODE_PRIVATE)
    val jsonArray = org.json.JSONArray()
    rules.forEach { rule ->
        val obj = org.json.JSONObject().apply {
            put("id", rule.id)
            put("name", rule.name)
            put("conditions", rule.conditions)
            put("action", rule.action)
            put("enabled", rule.enabled)
        }
        jsonArray.put(obj)

        if (rule.id == "2" || rule.name.contains("определения IP", ignoreCase = true) ||
            rule.name.contains("IP Services", ignoreCase = true)
        ) {
            context.getSharedPreferences("sentinel_quick_actions_prefs", Context.MODE_PRIVATE)
                .edit()
                .putBoolean("enabled_ip_service", rule.enabled)
                .putString("action_ip_service", rule.action)
                .apply()
        }
    }
    prefs.edit().putString("table_rules_json", jsonArray.toString()).apply()
    val intent = Intent(context, VpnManagerService::class.java).apply {
        action = VpnManagerService.ACTION_RELOAD_CONFIG
    }
    context.startService(intent)
}
