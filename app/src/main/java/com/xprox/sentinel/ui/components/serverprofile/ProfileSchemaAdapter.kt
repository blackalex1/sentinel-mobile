package com.xprox.sentinel.ui.components.serverprofile

import androidx.compose.ui.graphics.Color
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.ConfigurationSchema
import com.xprox.sentinel.core.models.ProtocolCapability
import com.xprox.sentinel.core.models.SchemaFormField
import com.xprox.sentinel.ui.designsystem.components.DropdownOption
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemes
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object ProfileSchemaAdapter {

    private val appSupportedProtocolOrder = listOf(
        "VLESS" to "vless",
        "VMESS" to "vmess",
        "TROJAN" to "trojan",
        "SHADOWSOCKS" to "shadowsocks",
        "HYSTERIA2" to "hysteria2",
        "SOCKS" to "socks",
        "DIRECT" to "direct"
    )

    fun loadSchema(langCode: String): ConfigurationSchema? =
        SentinelCore.getConfigurationSchema(langCode)

    fun normalizeEngineId(engine: String?): String = when (engine?.trim()?.lowercase()) {
        null, "", "auto" -> ""
        "xray", "xray-core" -> "xray-core"
        "singbox", "sing-box" -> "sing-box"
        "hysteria", "hysteria2", "hy2" -> "hysteria2"
        else -> engine.trim().lowercase()
    }

    fun activeEngineFor(appType: String, configuredCore: String? = null): String {
        val normConfigured = normalizeEngineId(configuredCore)
        if (normConfigured.isNotEmpty()) return normConfigured
        val protoUpper = appType.trim().uppercase()
        if (protoUpper == "HY2" || protoUpper == "HYSTERIA2") return "hysteria2"
        return when (SentinelCore.detectBestEngine(appType, configuredCore ?: "")) {
            "sing-box" -> "sing-box"
            else -> "xray-core"
        }
    }

    fun supportsEngine(supportedEngines: List<String>, activeEngine: String?): Boolean {
        val norm = normalizeEngineId(activeEngine)
        if (norm.isEmpty() || supportedEngines.isEmpty()) return true
        return supportedEngines.any { normalizeEngineId(it) == norm }
    }

    fun matchesShowIf(showIf: Map<String, JsonElement>, formValues: Map<String, String>): Boolean {
        if (showIf.isEmpty()) return true
        for ((key, expected) in showIf) {
            val actual = formValues[key] ?: ""
            val matched = when (expected) {
                is JsonArray -> expected.any { el ->
                    (el as? JsonPrimitive)?.contentOrNull.orEmpty().equals(actual, ignoreCase = true)
                }
                is JsonPrimitive -> (expected.contentOrNull ?: expected.toString()).equals(actual, ignoreCase = true)
                else -> expected.toString().equals(actual, ignoreCase = true)
            }
            if (!matched) return false
        }
        return true
    }

    fun toSchemaProtocolKey(appType: String): String = when (appType.trim().uppercase()) {
        "HY2", "HYSTERIA2" -> "hysteria2"
        "SS", "SHADOWSOCKS" -> "shadowsocks"
        "SOCKS5", "SOCKS" -> "socks"
        "FREEDOM", "DIRECT" -> "direct"
        else -> appType.trim().lowercase()
    }

    fun capabilityFor(schema: ConfigurationSchema?, appType: String): ProtocolCapability? {
        val key = toSchemaProtocolKey(appType)
        return schema?.outboundProtocols?.get(key)
    }

    fun protocolColor(
        appType: String,
        colors: SentinelColors = SentinelThemes.CyberpunkDark.colors
    ): Color = when (appType.trim().uppercase()) {
        "VLESS" -> colors.secondary
        "HYSTERIA2", "HY2" -> colors.primary
        "TROJAN" -> colors.warning
        "VMESS" -> colors.accent
        "SHADOWSOCKS", "SS" -> colors.success
        "SOCKS", "SOCKS5" -> colors.textSecondary
        "DIRECT" -> colors.success
        else -> colors.secondary
    }

    fun protocolBadge(appType: String): String = when (appType.trim().uppercase()) {
        "VLESS" -> "XTLS"
        "HYSTERIA2", "HY2" -> "QUIC"
        "TROJAN" -> "TLS"
        "VMESS" -> "V2RAY"
        "SHADOWSOCKS", "SS" -> "AEAD"
        "SOCKS", "SOCKS5" -> "SOCKS5"
        "DIRECT" -> "AUDIT"
        else -> appType.uppercase()
    }

    fun protocolOptions(
        schema: ConfigurationSchema?,
        isRu: Boolean,
        colors: SentinelColors = SentinelThemes.CyberpunkDark.colors
    ): List<DropdownOption<String>> {
        val outbounds = schema?.outboundProtocols ?: emptyMap()
        return appSupportedProtocolOrder.map { (appKey, schemaKey) ->
            val cap = outbounds[schemaKey]
            val displayName = cap?.displayName?.takeIf { it.isNotBlank() } ?: appKey
            val desc = cap?.description?.takeIf { it.isNotBlank() }
                ?: if (appKey == "DIRECT") {
                    if (isRu) "Прямой доступ и анализ трафика" else "Direct routing & traffic audit"
                } else {
                    null
                }
            DropdownOption(
                value = appKey,
                label = displayName,
                subtitle = desc,
                badge = protocolBadge(appKey),
                badgeColor = protocolColor(appKey, colors)
            )
        }
    }

    fun findField(cap: ProtocolCapability?, targetField: String): SchemaFormField? {
        if (cap == null) return null
        for (tab in cap.tabDefinitions) {
            for (group in tab.groups) {
                for (field in group.fields) {
                    if (field.targetField.equals(targetField, ignoreCase = true)) {
                        return field
                    }
                }
            }
        }
        return null
    }

    fun isFieldVisible(
        cap: ProtocolCapability?,
        targetField: String,
        activeEngine: String? = null,
        formValues: Map<String, String> = emptyMap()
    ): Boolean {
        if (cap == null) return true
        for (tab in cap.tabDefinitions) {
            for (group in tab.groups) {
                for (field in group.fields) {
                    if (field.targetField.equals(targetField, ignoreCase = true)) {
                        return supportsEngine(tab.supportedEngines, activeEngine) &&
                            supportsEngine(group.supportedEngines, activeEngine) &&
                            supportsEngine(field.supportedEngines, activeEngine) &&
                            matchesShowIf(tab.showIf, formValues) &&
                            matchesShowIf(group.showIf, formValues) &&
                            matchesShowIf(field.showIf, formValues)
                    }
                }
            }
        }
        return false
    }

    fun optionsFor(
        cap: ProtocolCapability?,
        targetField: String,
        accentColor: Color = SentinelThemes.CyberpunkDark.colors.secondary,
        fallbackOptions: List<DropdownOption<String>> = emptyList(),
        activeEngine: String? = null,
        formValues: Map<String, String> = emptyMap()
    ): List<DropdownOption<String>> {
        val field = findField(cap, targetField)
        val normEngine = normalizeEngineId(activeEngine)

        val engineAllowedValues: Set<String>? = when (targetField.lowercase()) {
            "network", "transport" -> cap?.engineTransports?.get(normEngine)?.map { it.lowercase() }?.toSet()
                ?: cap?.supportedTransports?.takeIf { it.isNotEmpty() }?.map { it.lowercase() }?.toSet()
            "security" -> cap?.engineSecurity?.get(normEngine)?.map { it.lowercase() }?.toSet()
                ?: cap?.supportedSecurity?.takeIf { it.isNotEmpty() }?.map { it.lowercase() }?.toSet()
            "fingerprint" -> cap?.engineFingerprints?.get(normEngine)?.map { it.lowercase() }?.toSet()
            else -> null
        }

        val schemaOpts = field?.options.orEmpty().filter { opt ->
            supportsEngine(opt.supportedEngines, activeEngine) &&
                matchesShowIf(opt.showIf, formValues) &&
                (engineAllowedValues == null || opt.value.lowercase() in engineAllowedValues)
        }
        if (schemaOpts.isNotEmpty()) {
            return schemaOpts.map { opt ->
                DropdownOption(
                    value = opt.value,
                    label = opt.label.ifBlank { opt.value },
                    subtitle = opt.description.takeIf { it.isNotBlank() },
                    badge = null,
                    badgeColor = accentColor
                )
            }
        }

        return if (engineAllowedValues != null) {
            fallbackOptions.filter { it.value.lowercase() in engineAllowedValues }
        } else {
            fallbackOptions
        }
    }

    fun labelFor(cap: ProtocolCapability?, targetField: String, fallback: String): String {
        return findField(cap, targetField)?.label?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun placeholderFor(cap: ProtocolCapability?, targetField: String, fallback: String): String {
        return findField(cap, targetField)?.placeholder?.takeIf { it.isNotBlank() } ?: fallback
    }

    fun defaultPortFor(schema: ConfigurationSchema?, appType: String): Int {
        val cap = capabilityFor(schema, appType)
        if (cap != null && cap.defaultPort > 0) return cap.defaultPort
        return when (appType.trim().uppercase()) {
            "SOCKS", "SOCKS5" -> 1080
            "SHADOWSOCKS", "SS" -> 8388
            "DIRECT" -> 0
            else -> 443
        }
    }
}
