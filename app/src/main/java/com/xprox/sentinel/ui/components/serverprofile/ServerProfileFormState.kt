package com.xprox.sentinel.ui.components.serverprofile
import com.xprox.sentinel.config.model.ServerProfile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.core.models.ConfigurationSchema
import com.xprox.sentinel.core.models.ProtocolCapability
import com.xprox.sentinel.ui.designsystem.components.DropdownOption
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemes
import com.xprox.sentinel.ui.designsystem.tokens.SentinelColors
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID

/**
 * Holds form field states, schema-derived dropdown options, validation state, and
 * protocol-switching / profile-building logic for [com.xprox.sentinel.ui.components.ServerProfileDialog].
 */
@Stable
internal class ServerProfileFormState(
    val originalProfile: ServerProfile?,
    val schema: ConfigurationSchema?,
    val isRu: Boolean,
    val colors: SentinelColors = SentinelThemes.CyberpunkDark.colors
) {
    private val initialType = (originalProfile?.type ?: "VLESS").uppercase()

    var name by mutableStateOf(originalProfile?.name ?: "")
    var address by mutableStateOf(originalProfile?.address ?: "")
    var portStr by mutableStateOf(
        (if (originalProfile != null && originalProfile.port > 0) originalProfile.port else 443).toString()
    )
    var type by mutableStateOf(initialType)
    var uuid by mutableStateOf(originalProfile?.uuid ?: "")
    var username by mutableStateOf(
        if (initialType == "SOCKS") originalProfile?.username?.ifEmpty { originalProfile.uuid } ?: ""
        else originalProfile?.username ?: ""
    )
    var password by mutableStateOf(
        when (initialType) {
            "SOCKS" -> originalProfile?.password?.ifEmpty {
                if (!originalProfile.username.isNullOrEmpty()) originalProfile.path else ""
            } ?: ""
            "TROJAN", "SHADOWSOCKS", "HYSTERIA2" -> originalProfile?.password?.ifEmpty { originalProfile.uuid } ?: ""
            else -> originalProfile?.password ?: ""
        }
    )
    var ssCipher by mutableStateOf(
        if (initialType == "SHADOWSOCKS") {
            originalProfile?.path?.ifEmpty { "2022-blake3-aes-128-gcm" } ?: "2022-blake3-aes-128-gcm"
        } else {
            ""
        }
    )
    var security by mutableStateOf(
        originalProfile?.security?.lowercase()?.ifEmpty { "none" }
            ?: if (initialType == "HYSTERIA2") "tls" else "none"
    )
    var path by mutableStateOf(originalProfile?.path ?: "")
    var serviceName by mutableStateOf(originalProfile?.serviceName?.ifEmpty { originalProfile.path } ?: "")
    var sni by mutableStateOf(originalProfile?.sni ?: "")
    var pbk by mutableStateOf(originalProfile?.pbk ?: "")
    var sid by mutableStateOf(originalProfile?.sid ?: "")
    var fp by mutableStateOf(originalProfile?.fp?.ifEmpty { "chrome" } ?: "chrome")
    var network by mutableStateOf(
        originalProfile?.network?.lowercase()?.ifEmpty { "tcp" }
            ?: if (initialType == "HYSTERIA2") "hysteria" else "tcp"
    )
    var flow by mutableStateOf(originalProfile?.flow ?: "")
    var encryption by mutableStateOf(originalProfile?.encryption?.ifEmpty { "none" } ?: "none")
    var spx by mutableStateOf(originalProfile?.spx ?: "")
    var host by mutableStateOf(originalProfile?.host ?: "")
    var allowInsecure by mutableStateOf(originalProfile?.allowInsecure ?: false)
    var alpn by mutableStateOf(originalProfile?.alpn ?: "")
    var headerType by mutableStateOf(originalProfile?.headerType ?: "")
    var xhttpMode by mutableStateOf(originalProfile?.xhttpMode?.ifBlank { "auto" } ?: "auto")
    var multiMode by mutableStateOf(originalProfile?.multiMode ?: false)
    var obfsType by mutableStateOf(originalProfile?.obfsType ?: "")
    var obfsPassword by mutableStateOf(originalProfile?.obfsPassword ?: "")
    var portHopping by mutableStateOf(originalProfile?.portHopping ?: "")
    var bandwidthUp by mutableStateOf(originalProfile?.bandwidthUp ?: "")
    var bandwidthDown by mutableStateOf(originalProfile?.bandwidthDown ?: "")
    var pinnedPeerCertSha256 by mutableStateOf(originalProfile?.pinnedPeerCertSha256 ?: "")

    var showValidationErrors by mutableStateOf(false)
    var passwordVisible by mutableStateOf(false)

    val isDirect: Boolean get() = type.uppercase() == "DIRECT"
    val isHysteria2: Boolean get() = type.uppercase() == "HYSTERIA2"
    val isShadowsocks: Boolean get() = type.uppercase() == "SHADOWSOCKS"
    val isSocks: Boolean get() = type.uppercase() == "SOCKS"
    val isVless: Boolean get() = type.uppercase() == "VLESS"
    val isTrojan: Boolean get() = type.uppercase() == "TROJAN"
    val isVmess: Boolean get() = type.uppercase() == "VMESS"

    val capability: ProtocolCapability?
        get() = ProfileSchemaAdapter.capabilityFor(schema, type)

    val activeEngine: String
        get() = ProfileSchemaAdapter.activeEngineFor(type)

    val protoColor: Color
        get() = ProfileSchemaAdapter.protocolColor(type, colors)

    val formValues: Map<String, String>
        get() = mapOf(
            "network" to network.lowercase(),
            "security" to if (isHysteria2) "tls" else security.lowercase(),
            "obfs" to obfsType.lowercase()
        )

    val protocolOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.protocolOptions(schema, isRu, colors)

    val networkOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "network",
            accentColor = colors.secondary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = if (isVmess) {
                listOf(
                    DropdownOption("ws", "WebSocket (WS)"),
                    DropdownOption("tcp", "TCP"),
                    DropdownOption("grpc", "gRPC"),
                    DropdownOption("httpupgrade", "HTTPUpgrade")
                )
            } else {
                listOf(
                    DropdownOption("tcp", "TCP"),
                    DropdownOption("ws", "WebSocket (WS)"),
                    DropdownOption("grpc", "gRPC"),
                    DropdownOption("httpupgrade", "HTTPUpgrade"),
                    DropdownOption("xhttp", "XHTTP / Split-HTTP")
                )
            }
        )

    val headerTypeOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "headerType",
            accentColor = colors.secondary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("", if (isRu) "Без маскировки (none)" else "None"),
                DropdownOption("http", if (isRu) "HTTP маскировка (http)" else "HTTP Obfuscation (http)")
            )
        )

    val xhttpModeOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "xhttpMode",
            accentColor = colors.secondary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("auto", "auto"),
                DropdownOption("packet-up", "packet-up"),
                DropdownOption("stream-up", "stream-up"),
                DropdownOption("stream-one", "stream-one")
            )
        )

    val securityOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "security",
            accentColor = colors.primary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = buildList {
                if (isVless || isTrojan) {
                    add(DropdownOption("reality", "REALITY"))
                }
                add(DropdownOption("tls", "TLS"))
                add(DropdownOption("none", if (isRu) "None (Без шифрования)" else "None (Plain)"))
            }
        )

    val ssCipherOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "method",
            accentColor = colors.success,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("2022-blake3-aes-128-gcm", "2022-blake3-aes-128-gcm"),
                DropdownOption("2022-blake3-aes-256-gcm", "2022-blake3-aes-256-gcm"),
                DropdownOption("2022-blake3-chacha20-poly1305", "2022-blake3-chacha20-poly1305"),
                DropdownOption("aes-256-gcm", "aes-256-gcm"),
                DropdownOption("aes-128-gcm", "aes-128-gcm"),
                DropdownOption("chacha20-ietf-poly1305", "chacha20-ietf-poly1305")
            )
        )

    val obfsOptions: List<DropdownOption<String>>
        get() = ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "obfs",
            accentColor = colors.primary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("", if (isRu) "Отсутствует (Без обфускации)" else "None (No obfuscation)"),
                DropdownOption("salamander", "Salamander")
            )
        )

    val summaryBadge: String
        get() = when {
            isDirect -> "DIRECT • AUDIT"
            isHysteria2 -> "HYSTERIA2 • QUIC • TLS"
            isShadowsocks -> "SS • ${ssCipher.ifBlank { "AEAD" }.uppercase()}"
            isSocks -> "SOCKS5"
            else -> "${type.uppercase()} • ${network.uppercase()} • ${security.uppercase()}"
        }

    fun selectProtocol(pickedProto: String) {
        val prevProto = type.uppercase()
        type = pickedProto
        val newCap = ProfileSchemaAdapter.capabilityFor(schema, pickedProto)
        val newDefaultPort = ProfileSchemaAdapter.defaultPortFor(schema, pickedProto)
        if (newDefaultPort > 0 && (portStr.isBlank() || portStr in setOf("443", "8388", "1080", "0"))) {
            portStr = newDefaultPort.toString()
        }

        when (pickedProto) {
            "HYSTERIA2" -> {
                security = "tls"
                network = "hysteria"
            }
            "SHADOWSOCKS" -> {
                security = "none"
                if (network == "hysteria") network = "tcp"
                if (ssCipher.isBlank()) {
                    ssCipher = ProfileSchemaAdapter.findField(newCap, "method")
                        ?.defaultValue?.jsonPrimitive?.contentOrNull
                        ?: "2022-blake3-aes-128-gcm"
                }
            }
            "DIRECT" -> {
                security = "none"
                network = "tcp"
            }
            else -> {
                if (prevProto == "HYSTERIA2" || network == "hysteria") {
                    network = ProfileSchemaAdapter.findField(newCap, "network")
                        ?.defaultValue?.jsonPrimitive?.contentOrNull ?: "tcp"
                }
                val allowedSec = newCap?.supportedSecurity.orEmpty()
                if (allowedSec.isNotEmpty() && !allowedSec.any { it.equals(security, ignoreCase = true) }) {
                    security = ProfileSchemaAdapter.findField(newCap, "security")
                        ?.defaultValue?.jsonPrimitive?.contentOrNull
                        ?: allowedSec.first()
                }
            }
        }
    }

    fun buildServerProfileOrNull(): ServerProfile? {
        if (!isDirect) {
            val portCandidate = portStr.toIntOrNull()
            if (address.isBlank() || portCandidate == null || portCandidate !in 1..65535) {
                showValidationErrors = true
                return null
            }
        }

        val port = if (isDirect) 0 else (portStr.toIntOrNull() ?: 443)
        val effectiveSecurity = when {
            isDirect -> "none"
            isHysteria2 -> "tls"
            isShadowsocks || isSocks -> "none"
            else -> security.lowercase()
        }
        val effectiveNetwork = when {
            isDirect -> "tcp"
            isHysteria2 -> "hysteria"
            isShadowsocks || isSocks -> "tcp"
            else -> network.lowercase()
        }
        val effectivePath = when {
            isDirect -> ""
            isShadowsocks -> ssCipher
            effectiveNetwork == "grpc" -> serviceName
            else -> path
        }
        val effectiveUuid = when {
            isDirect -> ""
            isVless || isVmess -> uuid.trim()
            isSocks -> username.trim()
            else -> password
        }
        val effectiveUsername = when {
            isDirect -> ""
            isSocks -> username.trim()
            else -> originalProfile?.username ?: ""
        }
        val effectivePassword = when {
            isDirect -> ""
            isVless || isVmess -> originalProfile?.password ?: ""
            else -> password
        }

        return ServerProfile(
            id = originalProfile?.id ?: UUID.randomUUID().toString(),
            name = name.trim().ifEmpty {
                if (isDirect) {
                    if (isRu) "Анализ трафика" else "Traffic Analysis"
                } else {
                    "${type.uppercase()} ${address.trim()}"
                }
            },
            address = if (isDirect) "" else address.trim(),
            port = port,
            type = type.uppercase(),
            uuid = effectiveUuid,
            username = effectiveUsername,
            password = effectivePassword,
            path = effectivePath,
            security = effectiveSecurity,
            sni = if (isDirect) "" else sni.trim(),
            pbk = if (isDirect) "" else pbk.trim(),
            sid = if (isDirect) "" else sid.trim(),
            fp = if (isDirect) "chrome" else fp.ifBlank { "chrome" },
            network = effectiveNetwork,
            flow = if (isDirect || !isVless) "" else flow,
            encryption = if (isDirect || !isVless) "none" else encryption.ifBlank { "none" },
            spx = if (isDirect) "" else spx.trim(),
            host = if (isDirect) "" else host.trim(),
            allowInsecure = if (isDirect) false else allowInsecure,
            alpn = if (isDirect) "" else alpn.trim(),
            headerType = if (isDirect || effectiveNetwork != "tcp") "" else headerType,
            xhttpMode = if (isDirect || (effectiveNetwork != "xhttp" && effectiveNetwork != "splithttp")) "" else xhttpMode.ifBlank { "auto" },
            multiMode = if (isDirect || effectiveNetwork != "grpc") false else multiMode,
            pinnedPeerCertSha256 = if (isDirect) "" else pinnedPeerCertSha256.trim(),
            serviceName = if (isDirect) "" else if (effectiveNetwork == "grpc") serviceName.trim() else (originalProfile?.serviceName ?: ""),
            obfsType = if (isDirect || !isHysteria2) "" else obfsType,
            obfsPassword = if (isDirect || !isHysteria2 || obfsType.isBlank()) "" else obfsPassword,
            portHopping = if (isDirect || !isHysteria2) "" else portHopping.trim(),
            bandwidthUp = if (isDirect || !isHysteria2) "" else bandwidthUp.trim(),
            bandwidthDown = if (isDirect || !isHysteria2) "" else bandwidthDown.trim(),
            udpRelayMode = if (isDirect) "" else (originalProfile?.udpRelayMode ?: ""),
            groupId = originalProfile?.groupId,
            fullJsonConfig = originalProfile?.fullJsonConfig ?: ""
        )
    }
}

@Composable
internal fun rememberServerProfileFormState(
    profile: ServerProfile?,
    schema: ConfigurationSchema?,
    isRu: Boolean
): ServerProfileFormState {
    val colors = SentinelTheme.colors
    return remember(profile?.id, schema, isRu, colors) {
        ServerProfileFormState(
            originalProfile = profile,
            schema = schema,
            isRu = isRu,
            colors = colors
        )
    }
}
