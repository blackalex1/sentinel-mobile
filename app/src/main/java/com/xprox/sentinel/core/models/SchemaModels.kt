package com.xprox.sentinel.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class SchemaSelectOption(
    @SerialName("value") val value: String = "",
    @SerialName("label") val label: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("supportedEngines") val supportedEngines: List<String> = emptyList(),
    @SerialName("showIf") val showIf: Map<String, JsonElement> = emptyMap()
)

@Serializable
data class SchemaFormField(
    @SerialName("id") val id: String = "",
    @SerialName("targetField") val targetField: String = "",
    @SerialName("type") val type: String = "text",
    @SerialName("label") val label: String = "",
    @SerialName("placeholder") val placeholder: String = "",
    @SerialName("helpText") val helpText: String = "",
    @SerialName("default") val defaultValue: JsonElement? = null,
    @SerialName("options") val options: List<SchemaSelectOption> = emptyList(),
    @SerialName("gridColumn") val gridColumn: String = "col-12",
    @SerialName("supportedEngines") val supportedEngines: List<String> = emptyList(),
    @SerialName("showIf") val showIf: Map<String, JsonElement> = emptyMap()
)

@Serializable
data class SchemaFieldGroup(
    @SerialName("id") val id: String = "",
    @SerialName("title") val title: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("supportedEngines") val supportedEngines: List<String> = emptyList(),
    @SerialName("showIf") val showIf: Map<String, JsonElement> = emptyMap(),
    @SerialName("fields") val fields: List<SchemaFormField> = emptyList()
)

@Serializable
data class SchemaTabDefinition(
    @SerialName("id") val id: String = "",
    @SerialName("title") val title: String = "",
    @SerialName("icon") val icon: String = "",
    @SerialName("supportedEngines") val supportedEngines: List<String> = emptyList(),
    @SerialName("showIf") val showIf: Map<String, JsonElement> = emptyMap(),
    @SerialName("groups") val groups: List<SchemaFieldGroup> = emptyList()
)

@Serializable
data class ProtocolCapability(
    @SerialName("protocol") val protocol: String = "",
    @SerialName("displayName") val displayName: String = "",
    @SerialName("description") val description: String = "",
    @SerialName("defaultPort") val defaultPort: Int = 443,
    @SerialName("defaultTransport") val defaultTransport: String = "",
    @SerialName("defaultSecurity") val defaultSecurity: String = "",
    @SerialName("supportedEngines") val supportedEngines: List<String> = emptyList(),
    @SerialName("supportedTransports") val supportedTransports: List<String> = emptyList(),
    @SerialName("engineTransports") val engineTransports: Map<String, List<String>> = emptyMap(),
    @SerialName("supportedSecurity") val supportedSecurity: List<String> = emptyList(),
    @SerialName("engineSecurity") val engineSecurity: Map<String, List<String>> = emptyMap(),
    @SerialName("engineFingerprints") val engineFingerprints: Map<String, List<String>> = emptyMap(),
    @SerialName("supportedFlows") val supportedFlows: Map<String, List<String>> = emptyMap(),
    @SerialName("supportedCiphers") val supportedCiphers: List<String> = emptyList(),
    @SerialName("features") val features: List<String> = emptyList(),
    @SerialName("tabs") val tabs: List<String> = emptyList(),
    @SerialName("tabDefinitions") val tabDefinitions: List<SchemaTabDefinition> = emptyList()
)

@Serializable
data class ConfigurationSchema(
    @SerialName("language") val language: String = "ru",
    @SerialName("protocols") val protocols: Map<String, ProtocolCapability> = emptyMap(),
    @SerialName("outboundProtocols") val outboundProtocols: Map<String, ProtocolCapability> = emptyMap()
)
