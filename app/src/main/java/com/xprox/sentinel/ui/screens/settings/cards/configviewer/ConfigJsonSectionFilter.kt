package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Represents a section filter chip displayed above the JSON code viewer.
 */
internal data class ConfigSectionChip(
    val label: String,
    val key: String?
)

/**
 * Isolates specific Xray configuration blocks (such as inbounds, outbounds, dialerProxy, routing,
 * rules, balancers, observatory, dns, etc.) so selecting a chip displays only that block.
 */
internal object ConfigJsonSectionFilter {
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val prettyJson = Json {
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    private val curatedHop1Order = listOf(
        "inbounds" to "inbounds",
        "outbounds" to "outbounds",
        "balancers" to "balancers",
        "observatory" to "observatory",
        "routing" to "routing",
        "rules" to "rules",
        "dns" to "dns"
    )

    private val curatedHop2Order = listOf(
        "dialerProxy" to "dialerProxy",
        "inbounds" to "inbounds",
        "outbounds" to "outbounds",
        "routing" to "routing",
        "rules" to "rules",
        "dns" to "dns"
    )

    private val handledTopLevelKeys = setOf(
        "inbounds", "outbounds", "routing", "dns", "balancers", "observatory", "burstObservatory"
    )

    fun buildSectionChips(
        effectiveHop: ConfigHopTab,
        rawJson: String,
        isRu: Boolean
    ): List<ConfigSectionChip> {
        val result = mutableListOf(
            ConfigSectionChip(label = if (isRu) "Все" else "All", key = null)
        )
        val curated = if (effectiveHop == ConfigHopTab.HOP_1_ENTRY) {
            curatedHop1Order
        } else {
            curatedHop2Order
        }
        curated.forEach { (label, key) ->
            result.add(ConfigSectionChip(label = "#$label", key = key))
        }

        val root = parseRootObjectOrNull(rawJson)
        if (root != null) {
            root.keys
                .filter { it !in handledTopLevelKeys }
                .forEach { extraKey ->
                    result.add(ConfigSectionChip(label = "#$extraKey", key = extraKey))
                }
        }
        return result
    }

    /**
     * Extracts only the requested section [sectionKey] from [rawJson], returning `null` if the
     * section is not present in the configuration. Returns [rawJson] unchanged when [sectionKey] is `null`.
     */
    fun extractSection(rawJson: String, sectionKey: String?): String? {
        if (sectionKey == null || rawJson.isBlank()) return rawJson
        val root = parseRootObjectOrNull(rawJson) ?: return null

        val extractedObject: JsonObject? = when (sectionKey) {
            "dialerProxy" -> extractDialerProxyBlock(root)
            "rules" -> extractRoutingSubBlock(root, "rules")
            "balancers" -> extractRoutingSubBlock(root, "balancers")
            "observatory" -> extractObservatoryBlock(root)
            else -> root[sectionKey]?.let { value ->
                buildJsonObject { put(sectionKey, value) }
            }
        }

        return extractedObject?.let { obj ->
            prettyJson.encodeToString(JsonObject.serializer(), obj)
        }
    }

    private fun parseRootObjectOrNull(rawJson: String): JsonObject? {
        return try {
            prettyJson.parseToJsonElement(rawJson).jsonObject
        } catch (_: Exception) {
            null
        }
    }

    private fun extractRoutingSubBlock(root: JsonObject, subKey: String): JsonObject? {
        val routingObj = root["routing"] as? JsonObject
        val target = routingObj?.get(subKey) ?: root[subKey] ?: return null
        return buildJsonObject { put(subKey, target) }
    }

    private fun extractObservatoryBlock(root: JsonObject): JsonObject? {
        return when {
            root.containsKey("burstObservatory") -> buildJsonObject {
                put("burstObservatory", root.getValue("burstObservatory"))
            }
            root.containsKey("observatory") -> buildJsonObject {
                put("observatory", root.getValue("observatory"))
            }
            else -> null
        }
    }

    private fun extractDialerProxyBlock(root: JsonObject): JsonObject? {
        val outboundsArray = root["outbounds"] as? JsonArray
        val matchingOutbounds = outboundsArray
            ?.filter { containsJsonKey(it, "dialerProxy") }
            .orEmpty()

        if (matchingOutbounds.isNotEmpty()) {
            return buildJsonObject {
                put(
                    "outbounds",
                    buildJsonArray {
                        matchingOutbounds.forEach { add(it) }
                    }
                )
            }
        }

        val fallbackEntries = root.entries.filter { (_, value) -> containsJsonKey(value, "dialerProxy") }
        if (fallbackEntries.isEmpty()) return null
        return buildJsonObject {
            fallbackEntries.forEach { (k, v) -> put(k, v) }
        }
    }

    private fun containsJsonKey(element: JsonElement, key: String): Boolean {
        return when (element) {
            is JsonObject -> element.containsKey(key) || element.values.any { containsJsonKey(it, key) }
            is JsonArray -> element.any { containsJsonKey(it, key) }
            else -> false
        }
    }
}
