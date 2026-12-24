package com.xprox.sentinel.core

import com.xprox.sentinel.core.models.CoreGeoDownloadResult
import com.xprox.sentinel.core.models.CoreGeoFilesStatus
import com.xprox.sentinel.core.models.CoreReleaseCheckResult
import com.xprox.sentinel.core.models.CoreVersionCompareResult
import com.xprox.sentinel.core.models.DownloadArtifactRequest
import com.xprox.sentinel.core.models.DownloadArtifactResult
import com.xprox.sentinel.core.models.DownloadProgressSnapshot
import com.xprox.sentinel.core.models.RoutingRuleValidationRequest
import com.xprox.sentinel.core.models.RoutingRuleValidationResult
import com.xprox.sentinel.core.models.SentinelJson
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal object SentinelCoreArtifacts {
    fun checkReleaseUpdate(
        target: String,
        channel: String = "stable",
        currentVersion: String = "",
        loadedVersion: String = "",
        isInstalled: Boolean = true,
        force: Boolean = false,
        proxyUrl: String = ""
    ): CoreReleaseCheckResult {
        val reqJson = buildJsonObject {
            put("target", target)
            put("channel", channel)
            put("currentVersion", currentVersion)
            put("loadedVersion", loadedVersion)
            put("isInstalled", isInstalled)
            if (force) put("force", true)
            if (proxyUrl.isNotBlank()) put("proxyUrl", proxyUrl)
        }.toString()
        val respJson = SentinelNativeRuntime.callNative { it.SentinelCheckReleaseUpdate(reqJson) }
            ?: return CoreReleaseCheckResult(success = false, error = "Sentinel-Core native runtime unavailable")
        return try {
            SentinelJson.decodeFromString(CoreReleaseCheckResult.serializer(), respJson)
        } catch (e: Exception) {
            CoreReleaseCheckResult(success = false, error = e.message)
        }
    }

    fun invalidateReleaseCache(): Boolean {
        val resp = SentinelNativeRuntime.callNative { it.SentinelInvalidateReleaseCache() } ?: return false
        return resp.contains("\"success\":true") || resp.contains("\"success\": true")
    }

    fun downloadGeoFiles(
        binDir: String,
        geoipUrl: String = "",
        geositeUrl: String = "",
        proxyUrl: String = ""
    ): CoreGeoDownloadResult {
        val reqJson = buildJsonObject {
            put("binDir", binDir)
            if (geoipUrl.isNotBlank()) put("geoipUrl", geoipUrl)
            if (geositeUrl.isNotBlank()) put("geositeUrl", geositeUrl)
            if (proxyUrl.isNotBlank()) put("proxyUrl", proxyUrl)
        }.toString()
        val respJson = SentinelNativeRuntime.callNative { it.SentinelDownloadGeoFiles(reqJson) }
            ?: return CoreGeoDownloadResult(success = false, errors = listOf("Sentinel-Core native runtime unavailable"))
        return try {
            SentinelJson.decodeFromString(CoreGeoDownloadResult.serializer(), respJson)
        } catch (e: Exception) {
            CoreGeoDownloadResult(success = false, errors = listOf(e.message ?: "Decode error"))
        }
    }

    fun getGeoFilesStatus(
        binDir: String,
        geoipUrl: String = "",
        geositeUrl: String = ""
    ): CoreGeoFilesStatus? {
        val reqJson = buildJsonObject {
            put("binDir", binDir)
            if (geoipUrl.isNotBlank()) put("geoipUrl", geoipUrl)
            if (geositeUrl.isNotBlank()) put("geositeUrl", geositeUrl)
        }.toString()
        val respJson = SentinelNativeRuntime.callNative { it.SentinelGetGeoFilesStatus(reqJson) } ?: return null
        return try {
            SentinelJson.decodeFromString(CoreGeoFilesStatus.serializer(), respJson)
        } catch (_: Exception) {
            null
        }
    }

    fun compareVersions(versionA: String, versionB: String): CoreVersionCompareResult {
        val respJson = SentinelNativeRuntime.callNative { it.SentinelCompareVersions(versionA, versionB) }
            ?: return CoreVersionCompareResult()
        return try {
            SentinelJson.decodeFromString(CoreVersionCompareResult.serializer(), respJson)
        } catch (_: Exception) {
            CoreVersionCompareResult()
        }
    }

    fun isPrereleaseTag(tag: String, explicitFlag: Boolean = false): Boolean {
        val respJson = SentinelNativeRuntime.callNative {
            it.SentinelIsPrereleaseTag(tag, if (explicitFlag) 1 else 0)
        } ?: return explicitFlag
        return try {
            val obj = SentinelJson.parseToJsonElement(respJson) as? JsonObject
            (obj?.get("prerelease") as? JsonPrimitive)?.content?.toBooleanStrictOrNull() ?: explicitFlag
        } catch (_: Exception) {
            explicitFlag
        }
    }

    fun validateRoutingRule(request: RoutingRuleValidationRequest): RoutingRuleValidationResult {
        val reqJson = SentinelJson.encodeToString(RoutingRuleValidationRequest.serializer(), request)
        val respJson = SentinelNativeRuntime.callNative { it.SentinelValidateRoutingRule(reqJson) }
            ?: return RoutingRuleValidationResult(valid = false, error = "Sentinel-Core native runtime unavailable")
        return try {
            SentinelJson.decodeFromString(RoutingRuleValidationResult.serializer(), respJson)
        } catch (e: Exception) {
            RoutingRuleValidationResult(valid = false, error = e.message)
        }
    }

    fun downloadCoreArtifact(request: DownloadArtifactRequest): DownloadArtifactResult {
        val reqJson = SentinelJson.encodeToString(DownloadArtifactRequest.serializer(), request)
        val respJson = SentinelNativeRuntime.callNative { it.SentinelDownloadCoreArtifact(reqJson) }
            ?: return DownloadArtifactResult(success = false, error = "Sentinel-Core native runtime unavailable")
        return try {
            SentinelJson.decodeFromString(DownloadArtifactResult.serializer(), respJson)
        } catch (e: Exception) {
            DownloadArtifactResult(success = false, error = e.message)
        }
    }

    fun getDownloadProgress(taskKey: String): DownloadProgressSnapshot {
        val respJson = SentinelNativeRuntime.callNative { it.SentinelGetDownloadProgress(taskKey) }
            ?: return DownloadProgressSnapshot()
        return try {
            SentinelJson.decodeFromString(DownloadProgressSnapshot.serializer(), respJson)
        } catch (_: Exception) {
            DownloadProgressSnapshot()
        }
    }
}
