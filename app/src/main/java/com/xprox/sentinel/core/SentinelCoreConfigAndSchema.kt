package com.xprox.sentinel.core

import android.util.Log
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.core.models.BuildResult
import com.xprox.sentinel.core.models.ConfigSpec
import com.xprox.sentinel.core.models.ConfigurationSchema
import com.xprox.sentinel.core.models.CoreConfigSummary
import com.xprox.sentinel.core.models.CoreRoutingRuleRow
import com.xprox.sentinel.core.models.CoreServerProfile
import com.xprox.sentinel.core.models.GeoInspectReport
import com.xprox.sentinel.core.models.PickFreePortRequest
import com.xprox.sentinel.core.models.PickFreePortResponse
import com.xprox.sentinel.core.models.PortShieldCatalogItem
import com.xprox.sentinel.core.models.RoutingPreset
import com.xprox.sentinel.core.models.SentinelJson
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Internal FFI wrapper grouping configuration parsing, generation, presets,
 * schema lookup, geo inspection, port selection, and routing rule optimization.
 */
internal object SentinelCoreConfigAndSchema {
    private const val TAG = "SentinelCoreConfig"

    fun parseUri(rawUri: String): ServerProfile? {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty()) return null

        val jsonStr = SentinelNativeRuntime.callNative { it.SentinelParseURI(trimmed) }
        if (jsonStr.isNullOrEmpty()) return null

        return try {
            if (jsonStr.contains("\"error\"") && !jsonStr.contains("\"protocol\"")) {
                Log.d(TAG, "Sentinel-Core URI parse skip: $jsonStr")
                return null
            }
            val coreProfile = SentinelJson.decodeFromString<CoreServerProfile>(jsonStr)
            if (coreProfile.address.isEmpty()) {
                Log.e(TAG, "Sentinel-Core returned empty server address: $jsonStr")
                return null
            }
            coreProfile.toAppProfile()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deserialize parsed URI JSON from Sentinel-Core: $jsonStr", e)
            null
        }
    }

    fun generateUri(profile: ServerProfile): String {
        val profileJson = SentinelJson.encodeToString(CoreServerProfile.serializer(), profile.toCoreProfile())
        val respJson = SentinelNativeRuntime.callNative { it.SentinelGenerateURI(profileJson) } ?: return ""

        return try {
            val map = SentinelJson.decodeFromString<Map<String, String>>(respJson)
            map["uri"] ?: ""
        } catch (e: Exception) {
            Log.e(TAG, "Failed to deserialize generated URI JSON: $respJson", e)
            ""
        }
    }

    fun buildConfig(spec: ConfigSpec): BuildResult {
        val specJson = SentinelJson.encodeToString(ConfigSpec.serializer(), spec)
        val respJson = SentinelNativeRuntime.callNative { it.SentinelBuildConfig(specJson) }
            ?: return BuildResult(error = "Sentinel-Core native library unavailable")

        return try {
            SentinelJson.decodeFromString(BuildResult.serializer(), respJson)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode BuildResult from Sentinel-Core: $respJson", e)
            BuildResult(error = e.message ?: "Failed to parse build result")
        }
    }

    fun listPresets(): List<RoutingPreset> {
        val respJson = SentinelNativeRuntime.callNative { it.SentinelListPresets() }
        if (!respJson.isNullOrEmpty()) {
            try {
                val list = SentinelJson.decodeFromString<List<RoutingPreset>>(respJson)
                if (list.isNotEmpty()) {
                    return list.map { p -> if (p.id == "ip_checkers") p.copy(ips = null) else p }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode presets from Sentinel-Core: $respJson", e)
            }
        }
        return emptyList()
    }

    fun getPreset(presetId: String): RoutingPreset? {
        val respJson = SentinelNativeRuntime.callNative { it.SentinelGetPreset(presetId) }
        if (!respJson.isNullOrEmpty()) {
            try {
                val preset = SentinelJson.decodeFromString<RoutingPreset>(respJson)
                return if (preset.id == "ip_checkers") preset.copy(ips = null) else preset
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode preset $presetId from Sentinel-Core: $respJson", e)
            }
        }
        return null
    }

    fun getConfigurationSchema(lang: String): ConfigurationSchema? {
        val normLang = if (lang.equals("en", ignoreCase = true)) "en" else "ru"
        SentinelNativeRuntime.schemaCache[normLang]?.let { return it }

        val respJson = SentinelNativeRuntime.callNative { it.SentinelGetConfigurationSchema(normLang) }
        if (!respJson.isNullOrEmpty()) {
            try {
                val decoded = SentinelJson.decodeFromString<ConfigurationSchema>(respJson)
                SentinelNativeRuntime.schemaCache[normLang] = decoded
                return decoded
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode ConfigurationSchema for $normLang", e)
            }
        }
        return null
    }

    fun detectBestEngine(protocol: String, explicitCore: String = ""): String {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelDetectBestEngine(protocol, explicitCore)
        } ?: return ""
        return try {
            val obj = SentinelJson.parseToJsonElement(respJson) as? JsonObject
            (obj?.get("engine") as? JsonPrimitive)?.content.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    fun parseSubscription(rawContent: String): List<ServerProfile> {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) return emptyList()
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelParseSubscription(trimmed)
        } ?: return emptyList()
        if (!respJson.trimStart().startsWith("[")) return emptyList()
        return try {
            SentinelJson.decodeFromString(
                ListSerializer(CoreServerProfile.serializer()),
                respJson
            ).map { it.toAppProfile() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun summarizeCoreConfig(
        core: String,
        configJson: String,
        clientsJson: String = ""
    ): CoreConfigSummary? {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelSummarizeCoreConfig(core, configJson, clientsJson)
        } ?: return null
        return try {
            val summary = SentinelJson.decodeFromString(CoreConfigSummary.serializer(), respJson)
            if (summary.success == false && !summary.error.isNullOrBlank()) null else summary
        } catch (_: Exception) {
            null
        }
    }

    fun inspectGeoFiles(geositePath: String, geoipPath: String): GeoInspectReport? {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelInspectGeoFiles(geositePath, geoipPath)
        } ?: return null
        return try {
            SentinelJson.decodeFromString(GeoInspectReport.serializer(), respJson)
        } catch (_: Exception) {
            null
        }
    }

    fun getPortShieldCatalog(lang: String = "ru"): List<PortShieldCatalogItem> {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelGetPortShieldCatalog(lang)
        } ?: return emptyList()
        if (!respJson.trimStart().startsWith("[")) return emptyList()
        return try {
            SentinelJson.decodeFromString(
                ListSerializer(PortShieldCatalogItem.serializer()),
                respJson
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun optimizeRules(rules: List<CoreRoutingRuleRow>): List<CoreRoutingRuleRow> {
        if (rules.isEmpty()) return emptyList()
        val reqJson = SentinelJson.encodeToString(
            ListSerializer(CoreRoutingRuleRow.serializer()),
            rules
        )
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelOptimizeRules(reqJson)
        } ?: return rules
        if (!respJson.trimStart().startsWith("[")) return rules
        return try {
            SentinelJson.decodeFromString(
                ListSerializer(CoreRoutingRuleRow.serializer()),
                respJson
            )
        } catch (_: Exception) {
            rules
        }
    }

    fun pickFreePort(excludePorts: Set<Int> = emptySet()): Int {
        val reqJson = SentinelJson.encodeToString(
            PickFreePortRequest.serializer(),
            PickFreePortRequest(excludePorts = excludePorts.toList())
        )
        val respJson = SentinelNativeRuntime.callNative { it.SentinelPickFreePort(reqJson) }
            ?: throw IllegalStateException("Sentinel-Core native runtime unavailable for pickFreePort")
        val decoded = try {
            SentinelJson.decodeFromString(PickFreePortResponse.serializer(), respJson)
        } catch (e: Exception) {
            throw IllegalStateException("Failed to decode SentinelPickFreePort response: $respJson", e)
        }
        if (!decoded.success || decoded.port <= 0) {
            throw IllegalStateException(decoded.error ?: "Sentinel-Core failed to allocate a free port")
        }
        return decoded.port
    }
}
