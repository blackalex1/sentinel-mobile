package com.xprox.sentinel.config.persistence

import android.content.Context
import com.xprox.sentinel.config.model.RoutingTableRule
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Persistence helper for priority routing table rules (`sentinel_routing_priority_prefs`).
 */
object RoutingTablePrefs {
    private const val PREFS_NAME = "sentinel_routing_priority_prefs"
    private const val KEY_RULES_JSON = "table_rules_json"
    const val CUSTOM_RULES_ID = "custom_rules"

    fun resolvePresetId(rule: RoutingTableRule): String? = when {
        rule.id == CUSTOM_RULES_ID -> null
        rule.id == "1" || rule.name.contains("BitTorrent", ignoreCase = true) -> "bittorrent"
        rule.id == "2" || rule.name.contains("определения IP", ignoreCase = true) ||
            rule.name.contains("Определение IP", ignoreCase = true) ||
            rule.name.contains("IP Services", ignoreCase = true) ||
            rule.name.contains("IP Checkers", ignoreCase = true) -> "ip_checkers"
        rule.id == "3" || rule.name.contains("RU Sites", ignoreCase = true) ||
            rule.name.contains("России", ignoreCase = true) -> "ru"
        rule.id == "4" || rule.name.contains("Local", ignoreCase = true) ||
            rule.name.contains("Локальн", ignoreCase = true) -> "lan"
        else -> null
    }

    fun defaultCustomRule(isRu: Boolean): RoutingTableRule = RoutingTableRule(
        id = CUSTOM_RULES_ID,
        name = if (isRu) "Пользовательские правила" else "Custom Rules",
        conditions = "Custom",
        action = "CUSTOM",
        enabled = true
    )

    fun cleanRuleName(id: String, name: String, isRu: Boolean): String {
        if (id == CUSTOM_RULES_ID || name.contains("Пользовательские", ignoreCase = true) ||
            name.contains("Custom Rules", ignoreCase = true)
        ) {
            return if (isRu) "Пользовательские правила" else "Custom Rules"
        }
        if (id == "1" || name.contains("BitTorrent", ignoreCase = true)) {
            return if (isRu) "BitTorrent трафик" else "BitTorrent Traffic"
        }
        if (id == "2" || name.contains("определения IP", ignoreCase = true) ||
            name.contains("Определение IP", ignoreCase = true) ||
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

    fun load(context: Context, isRu: Boolean): List<RoutingTableRule> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultList = listOf(
            defaultCustomRule(isRu),
            RoutingTableRule(
                "1",
                if (isRu) "BitTorrent трафик" else "BitTorrent Traffic",
                "BitTorrent",
                QuickActionsPrefs.coreActionToTableAction(QuickActionsPrefs.getPresetAction(context, "bittorrent", "BLOCKED")),
                SentinelRoutingAndSecurityPrefs.loadBypassTorrents(context)
            ),
            RoutingTableRule(
                "2",
                if (isRu) "Определение IP" else "IP Checkers",
                "IP Checkers",
                QuickActionsPrefs.coreActionToTableAction(QuickActionsPrefs.getPresetAction(context, "ip_checkers", "DIRECT")),
                QuickActionsPrefs.isPresetEnabled(context, "ip_checkers")
            ),
            RoutingTableRule(
                "3",
                if (isRu) "Сайты России (RU)" else "RU Sites",
                "RU Sites",
                QuickActionsPrefs.coreActionToTableAction(QuickActionsPrefs.getPresetAction(context, "ru", "DIRECT")),
                SentinelRoutingAndSecurityPrefs.loadBypassRuSites(context)
            ),
            RoutingTableRule(
                "4",
                if (isRu) "Локальная сеть (LAN)" else "Local Private IPs",
                "Local IPs",
                QuickActionsPrefs.coreActionToTableAction(QuickActionsPrefs.getPresetAction(context, "lan", "DIRECT")),
                SentinelRoutingAndSecurityPrefs.loadBypassLan(context)
            )
        )
        val jsonStr = prefs.getString(KEY_RULES_JSON, null) ?: return defaultList
        return try {
            val arr = Json.parseToJsonElement(jsonStr).jsonArray
            val list = mutableListOf<RoutingTableRule>()
            for (i in arr.indices) {
                val obj = arr[i].jsonObject
                val id = obj["id"]?.jsonPrimitive?.content ?: "$i"
                val name = obj["name"]?.jsonPrimitive?.content ?: ""
                list.add(
                    RoutingTableRule(
                        id = id,
                        name = cleanRuleName(id, name, isRu),
                        conditions = obj["conditions"]?.jsonPrimitive?.content ?: "",
                        action = if (id == CUSTOM_RULES_ID) "CUSTOM" else (obj["action"]?.jsonPrimitive?.content ?: "DIRECT"),
                        enabled = obj["enabled"]?.jsonPrimitive?.booleanOrNull ?: true
                    )
                )
            }
            if (list.isEmpty()) {
                defaultList
            } else if (list.none { it.id == CUSTOM_RULES_ID }) {
                listOf(defaultCustomRule(isRu)) + list
            } else {
                list
            }
        } catch (_: Exception) {
            defaultList
        }
    }

    fun syncPresetState(context: Context, presetId: String, isRu: Boolean, enabled: Boolean? = null, action: String? = null) {
        val current = load(context, isRu)
        var changed = false
        val updated = current.map { rule ->
            if (resolvePresetId(rule) == presetId) {
                changed = true
                rule.copy(
                    enabled = enabled ?: rule.enabled,
                    action = action ?: rule.action
                )
            } else {
                rule
            }
        }
        if (changed) {
            save(context, updated, syncPresets = false)
        }
    }

    fun save(context: Context, rules: List<RoutingTableRule>, syncPresets: Boolean = true) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonArray = buildJsonArray {
            rules.forEach { rule ->
                val normalizedAction = if (rule.id == CUSTOM_RULES_ID) "CUSTOM" else rule.action
                add(
                    buildJsonObject {
                        put("id", rule.id)
                        put("name", rule.name)
                        put("conditions", rule.conditions)
                        put("action", normalizedAction)
                        put("enabled", rule.enabled)
                    }
                )

                if (syncPresets) {
                    val presetId = resolvePresetId(rule)
                    if (presetId != null) {
                        QuickActionsPrefs.syncPresetState(context, presetId, rule.enabled, normalizedAction)
                        when (presetId) {
                            "ru" -> SentinelRoutingAndSecurityPrefs.saveBypassRuSites(context, rule.enabled)
                            "bittorrent" -> SentinelRoutingAndSecurityPrefs.saveBypassTorrents(context, rule.enabled)
                            "lan" -> SentinelRoutingAndSecurityPrefs.saveBypassLan(context, rule.enabled)
                        }
                    }
                }
            }
        }
        prefs.edit().putString(KEY_RULES_JSON, jsonArray.toString()).apply()
        SentinelPrefsStore.notifyUpdate()
    }
}
