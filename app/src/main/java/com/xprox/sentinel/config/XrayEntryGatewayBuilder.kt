package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.config.model.LocalProxyCredentials

import android.content.Context
import android.util.Log
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.ClientInboundSpec
import com.xprox.sentinel.core.models.ConfigSpec
import com.xprox.sentinel.core.models.RoutingSpec
import com.xprox.sentinel.core.toCoreProfile
import com.xprox.sentinel.service.downloader.XrayCoreDownloader
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File

internal object XrayEntryGatewayBuilder {
    private const val TAG = "XrayConfigManager"

    fun getEntryConfigFile(context: Context): File =
        File(context.filesDir, "entry_xray_config.json")

    fun deleteEntryConfigIfExists(context: Context) {
        val file = getEntryConfigFile(context)
        if (file.exists()) {
            try {
                file.delete()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete stale entry gateway config: ${e.message}")
            }
        }
    }

    fun buildEntryGatewaySpec(
        profile: ServerProfile,
        entryCreds: LocalProxyCredentials,
        logLevel: String = "warning",
        coreVersion: String? = null
    ): ConfigSpec {
        val clientInbound = ClientInboundSpec(
            mode = "system_proxy",
            socksPort = entryCreds.port,
            listenAddress = XrayNetworkUtils.getLoopbackAddress(),
            authEnabled = true,
            authUsername = entryCreds.username,
            authPassword = entryCreds.token
        )
        val hasRawConfig = profile.fullJsonConfig.isNotEmpty()
        return ConfigSpec(
            targetCore = "xray",
            coreVersion = coreVersion,
            serverNode = if (!hasRawConfig) profile.toCoreProfile() else null,
            clientInbound = clientInbound,
            routing = if (!hasRawConfig) {
                RoutingSpec(
                    defaultAction = "proxy",
                    rules = emptyList(),
                    autoDetectInterface = true,
                    overrideDns = false
                )
            } else {
                null
            },
            logLevel = logLevel,
            rawJsonConfig = if (hasRawConfig) profile.fullJsonConfig else null
        )
    }

    fun ensureEntryGatewaySocksForwarding(configJson: String): String {
        return try {
            val root = Json.parseToJsonElement(configJson).jsonObject
            val routingObj = root["routing"] as? JsonObject ?: return configJson

            val balancerTag = (routingObj["balancers"] as? JsonArray)
                ?.firstOrNull()
                ?.let { (it as? JsonObject)?.get("tag")?.jsonPrimitive?.content }
                ?.takeIf { it.isNotBlank() }

            val proxyOutboundTag = (root["outbounds"] as? JsonArray)
                ?.mapNotNull { it as? JsonObject }
                ?.firstOrNull { ob ->
                    val protocol = (ob["protocol"] as? JsonPrimitive)?.content?.lowercase() ?: ""
                    val tag = (ob["tag"] as? JsonPrimitive)?.content?.lowercase() ?: ""
                    protocol !in setOf("freedom", "blackhole", "dns", "") &&
                        tag !in setOf("direct", "block", "blocked", "dns-out", "api")
                }
                ?.let { (it["tag"] as? JsonPrimitive)?.content }
                ?.takeIf { it.isNotBlank() }

            if (balancerTag == null && proxyOutboundTag == null) return configJson

            val forwardRule = buildJsonObject {
                put("type", "field")
                put("inboundTag", buildJsonArray { add(JsonPrimitive("socks-in")) })
                if (balancerTag != null) {
                    put("balancerTag", balancerTag)
                } else {
                    put("outboundTag", proxyOutboundTag!!)
                }
            }

            val existingRules = (routingObj["rules"] as? JsonArray)?.toList() ?: emptyList()
            val updatedRules = buildJsonArray {
                add(forwardRule)
                existingRules.forEach { add(it) }
            }

            val updatedRouting = JsonObject(routingObj.toMutableMap().apply { put("rules", updatedRules) })
            val updatedRoot = JsonObject(root.toMutableMap().apply { put("routing", updatedRouting) })
            updatedRoot.toString()
        } catch (e: Exception) {
            Log.w(TAG, "Could not normalize raw entry gateway routing JSON: ${e.message}")
            configJson
        }
    }

    fun hardenEntryGatewayConfig(configJson: String): String {
        return try {
            val root = Json.parseToJsonElement(configJson).jsonObject
            val existingInbounds = (root["inbounds"] as? JsonArray)?.toList() ?: emptyList()
            val sanitizedInbounds = buildJsonArray {
                existingInbounds.forEach { elem ->
                    val obj = elem as? JsonObject
                    val proto = (obj?.get("protocol") as? JsonPrimitive)?.content?.lowercase()
                    val tag = (obj?.get("tag") as? JsonPrimitive)?.content?.lowercase()
                    if (proto != "tun" && tag != "tun-in") add(elem)
                }
            }

            val existingOutbounds = (root["outbounds"] as? JsonArray)?.toList() ?: emptyList()
            val hasDirectFreedom = existingOutbounds.any { elem ->
                val obj = elem as? JsonObject ?: return@any false
                val proto = (obj["protocol"] as? JsonPrimitive)?.content?.lowercase()
                val tag = (obj["tag"] as? JsonPrimitive)?.content?.lowercase()
                proto == "freedom" || tag == "direct"
            }
            val sanitizedOutbounds = buildJsonArray {
                existingOutbounds.forEach { add(it) }
                if (!hasDirectFreedom) {
                    add(buildJsonObject {
                        put("protocol", "freedom")
                        put("tag", "direct")
                    })
                }
            }

            val updatedRoot = JsonObject(root.toMutableMap().apply {
                put("inbounds", sanitizedInbounds)
                put("outbounds", sanitizedOutbounds)
            })
            updatedRoot.toString()
        } catch (e: Exception) {
            Log.w(TAG, "Could not harden entry gateway JSON: ${e.message}")
            configJson
        }
    }

    fun compileEntryGatewayConfig(
        context: Context,
        profile: ServerProfile,
        entryCreds: LocalProxyCredentials
    ): File {
        val configFile = getEntryConfigFile(context)
        val coreVersion = XrayCoreDownloader.getInstalledVersion(context).takeIf { it != "Not Installed" }
        val spec = buildEntryGatewaySpec(profile, entryCreds, coreVersion = coreVersion)
        val buildResult = SentinelCore.buildConfig(spec)
        if (buildResult.configJson.isNotEmpty()) {
            val routedJson = if (profile.fullJsonConfig.isNotEmpty()) {
                ensureEntryGatewaySocksForwarding(buildResult.configJson)
            } else {
                buildResult.configJson
            }
            configFile.writeText(hardenEntryGatewayConfig(routedJson), Charsets.UTF_8)
            Log.i(TAG, "Successfully compiled entry gateway config via Sentinel-Core (${buildResult.targetCore})")
            return configFile
        }
        throw IllegalStateException("Sentinel-Core failed to compile entry gateway config: ${buildResult.error}")
    }

    fun buildPreviewEntryGatewayJson(
        context: Context,
        profile: ServerProfile? = null,
        entryCreds: LocalProxyCredentials? = null
    ): Pair<String, String?> {
        return try {
            val targetProfile = profile
                ?: XrayProfilePersistence.resolveChainProfiles(context).firstOrNull()
                ?: XrayProfilePersistence.resolveActiveProfile(context)
                ?: ServerProfile(
                    name = "Direct",
                    address = XrayNetworkUtils.getLoopbackAddress(),
                    port = XrayNetworkUtils.findRandomOpenPort(),
                    type = "DIRECT"
                )

            val effectiveCreds = entryCreds ?: XrayNetworkUtils.generateSecureCredentials()
            val coreVersion = XrayCoreDownloader.getInstalledVersion(context).takeIf { it != "Not Installed" }
            val spec = buildEntryGatewaySpec(targetProfile, effectiveCreds, coreVersion = coreVersion)
            val buildResult = SentinelCore.buildConfig(spec)
            if (buildResult.configJson.isNotEmpty()) {
                val routedJson = if (targetProfile.fullJsonConfig.isNotEmpty()) {
                    ensureEntryGatewaySocksForwarding(buildResult.configJson)
                } else {
                    buildResult.configJson
                }
                Pair(hardenEntryGatewayConfig(routedJson), null)
            } else {
                Pair("", buildResult.error ?: "Sentinel-Core entry gateway preview error")
            }
        } catch (e: Exception) {
            Pair("", e.message ?: "Failed to generate entry gateway preview")
        }
    }
}
