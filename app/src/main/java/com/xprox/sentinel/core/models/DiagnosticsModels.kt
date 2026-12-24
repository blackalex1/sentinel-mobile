package com.xprox.sentinel.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PingTarget(
    @SerialName("id") val id: String = "",
    @SerialName("address") val address: String,
    @SerialName("port") val port: Int = 443
)

@Serializable
data class BatchPingResult(
    @SerialName("id") val id: String = "",
    @SerialName("address") val address: String = "",
    @SerialName("port") val port: Int = 0,
    @SerialName("success") val success: Boolean = false,
    @SerialName("latencyMs") val latencyMs: Double = 0.0,
    @SerialName("error") val error: String? = null
)

@Serializable
data class ProxyPingResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("latencyMs") val latencyMs: Double = 0.0,
    @SerialName("error") val error: String? = null
)

@Serializable
data class CorePingResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("latencyMs") val latencyMs: Double = 0.0,
    @SerialName("error") val error: String? = null
)

@Serializable
data class PublicIPInfo(
    @SerialName("ip") val ip: String = "",
    @SerialName("country") val country: String? = null,
    @SerialName("countryCode") val countryCode: String? = null,
    @SerialName("city") val city: String? = null,
    @SerialName("region") val region: String? = null,
    @SerialName("org") val org: String? = null,
    @SerialName("asn") val asn: String? = null,
    @SerialName("error") val error: String? = null
)

@Serializable
data class GeoCategoryInfo(
    @SerialName("tag") val tag: String = "",
    @SerialName("domainCount") val domainCount: Int = 0,
    @SerialName("sampleItems") val sampleItems: List<String> = emptyList()
)

@Serializable
data class GeoIPCountryInfo(
    @SerialName("countryCode") val countryCode: String = "",
    @SerialName("cidrCount") val cidrCount: Int = 0
)

@Serializable
data class GeoInspectReport(
    @SerialName("success") val success: Boolean = false,
    @SerialName("geositeBytes") val geositeBytes: Long = 0L,
    @SerialName("geoipBytes") val geoipBytes: Long = 0L,
    @SerialName("geositeCategories") val geositeCategories: List<GeoCategoryInfo> = emptyList(),
    @SerialName("geoipCountries") val geoipCountries: List<GeoIPCountryInfo> = emptyList(),
    @SerialName("error") val error: String? = null
)

@Serializable
data class CertPinResult(
    @SerialName("success") val success: Boolean = false,
    @SerialName("pinSha256") val pinSha256: String = "",
    @SerialName("spkiSha256") val spkiSha256: String = "",
    @SerialName("subject") val subject: String = "",
    @SerialName("error") val error: String? = null
)
