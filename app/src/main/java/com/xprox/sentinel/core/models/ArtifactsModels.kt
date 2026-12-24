package com.xprox.sentinel.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CoreReleaseAsset(
    @SerialName("name") val name: String = "",
    @SerialName("download_url") val downloadUrl: String = "",
    @SerialName("size") val size: Long = 0L,
    @SerialName("abi") val abi: String = ""
)

@Serializable
data class CoreReleaseEntry(
    @SerialName("tag") val tag: String = "",
    @SerialName("name") val name: String = "",
    @SerialName("download_url") val downloadUrl: String = "",
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("is_prerelease") val isPrerelease: Boolean = false,
    @SerialName("published_at") val publishedAt: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("assets") val assets: List<CoreReleaseAsset> = emptyList()
)

@Serializable
data class CoreReleaseCheckResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("error") val error: String? = null,
    @SerialName("channel") val channel: String = "stable",
    @SerialName("is_installed") val isInstalled: Boolean = false,
    @SerialName("current_version") val currentVersion: String = "",
    @SerialName("latest_version") val latestVersion: String = "",
    @SerialName("stable_version") val stableVersion: String = "",
    @SerialName("latest_any_version") val latestAnyVersion: String = "",
    @SerialName("has_update") val hasUpdate: Boolean = false,
    @SerialName("restart_required") val restartRequired: Boolean = false,
    @SerialName("changelog") val changelog: String = "",
    @SerialName("releases") val releases: List<CoreReleaseEntry> = emptyList(),
    @SerialName("download_url") val downloadUrl: String = ""
)

@Serializable
data class CoreGeoDownloadResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("geoip") val geoip: Boolean = false,
    @SerialName("geosite") val geosite: Boolean = false,
    @SerialName("errors") val errors: List<String> = emptyList()
)

@Serializable
data class CoreGeoFileMeta(
    @SerialName("exists") val exists: Boolean = false,
    @SerialName("size_kb") val sizeKb: Double = 0.0,
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class CoreGeoFilesStatus(
    @SerialName("geoip.dat") val geoip: CoreGeoFileMeta = CoreGeoFileMeta(),
    @SerialName("geosite.dat") val geosite: CoreGeoFileMeta = CoreGeoFileMeta(),
    @SerialName("geoip_url") val geoipUrl: String = "",
    @SerialName("geosite_url") val geositeUrl: String = ""
)

@Serializable
data class CoreVersionCompareResult(
    @SerialName("cmp") val cmp: Int = 0,
    @SerialName("is_newer") val isNewer: Boolean = false,
    @SerialName("valid_a") val validA: Boolean = false,
    @SerialName("valid_b") val validB: Boolean = false
)

@Serializable
data class RoutingRuleValidationRequest(
    @SerialName("outbound_tag") val outboundTag: String = "proxy",
    @SerialName("inbound_tags") val inboundTags: List<String> = emptyList(),
    @SerialName("users") val users: List<String> = emptyList(),
    @SerialName("domains") val domains: List<String> = emptyList(),
    @SerialName("ips") val ips: List<String> = emptyList(),
    @SerialName("ports") val ports: List<String> = emptyList(),
    @SerialName("protocols") val protocols: List<String> = emptyList(),
    @SerialName("lang") val lang: String = "ru"
)

@Serializable
data class RoutingRuleValidationResult(
    @SerialName("valid") val valid: Boolean = false,
    @SerialName("error") val error: String? = null,
    @SerialName("field") val field: String? = null,
    @SerialName("normalized_domains") val normalizedDomains: List<String> = emptyList(),
    @SerialName("normalized_ips") val normalizedIps: List<String> = emptyList()
)

@Serializable
data class DownloadArtifactRequest(
    @SerialName("target") val target: String,
    @SerialName("binDir") val binDir: String,
    @SerialName("version") val version: String = "",
    @SerialName("downloadUrl") val downloadUrl: String = "",
    @SerialName("channel") val channel: String = "stable",
    @SerialName("proxyUrl") val proxyUrl: String = "",
    @SerialName("force") val force: Boolean = false,
    @SerialName("taskKey") val taskKey: String = ""
)

@Serializable
data class DownloadArtifactResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("version") val version: String = "",
    @SerialName("binPath") val binPath: String = "",
    @SerialName("libPath") val libPath: String = "",
    @SerialName("msg") val msg: String = "",
    @SerialName("error") val error: String? = null
)

@Serializable
data class DownloadProgressSnapshot(
    @SerialName("active") val active: Boolean = false,
    @SerialName("percent") val percent: Int = 0,
    @SerialName("downloaded_bytes") val downloadedBytes: Long = 0L,
    @SerialName("total_bytes") val totalBytes: Long = 0L,
    @SerialName("speed") val speed: String = "",
    @SerialName("eta") val eta: String = "",
    @SerialName("stage") val stage: String = "",
    @SerialName("filename") val filename: String = "",
    @SerialName("finished") val finished: Boolean = false,
    @SerialName("success") val success: Boolean = false,
    @SerialName("error") val error: String = ""
)

@Serializable
data class PickFreePortRequest(
    @SerialName("panelPort") val panelPort: Int = 0,
    @SerialName("excludePorts") val excludePorts: List<Int> = emptyList()
)

@Serializable
data class PickFreePortResponse(
    @SerialName("success") val success: Boolean = false,
    @SerialName("port") val port: Int = 0,
    @SerialName("error") val error: String? = null
)
