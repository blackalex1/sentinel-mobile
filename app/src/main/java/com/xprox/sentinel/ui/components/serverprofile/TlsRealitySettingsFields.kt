package com.xprox.sentinel.ui.components.serverprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.core.models.ProtocolCapability
import com.xprox.sentinel.data.string
import com.xprox.sentinel.theme.CyberCyan
import com.xprox.sentinel.theme.WarningAmber

@Composable
fun TlsRealitySettingsFields(
    fp: String,
    onFpChange: (String) -> Unit,
    alpn: String,
    onAlpnChange: (String) -> Unit,
    allowInsecure: Boolean,
    onAllowInsecureChange: (Boolean) -> Unit,
    capability: ProtocolCapability? = null,
    activeEngine: String = "xray-core",
    formValues: Map<String, String> = emptyMap(),
    isRu: Boolean = true,
    showFingerprint: Boolean = true,
    showAlpn: Boolean = true,
    showAllowInsecure: Boolean = true,
    modifier: Modifier = Modifier
) {
    val fingerprintOptions = remember(capability, activeEngine, formValues) {
        ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "fingerprint",
            accentColor = CyberCyan,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("chrome", "Chrome"),
                DropdownOption("firefox", "Firefox"),
                DropdownOption("safari", "Safari"),
                DropdownOption("ios", "iOS"),
                DropdownOption("android", "Android"),
                DropdownOption("edge", "Edge"),
                DropdownOption("random", "Random")
            )
        )
    }

    val alpnOptions = remember(capability, activeEngine, formValues, isRu) {
        ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "alpn",
            accentColor = CyberCyan,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("", if (isRu) "Авто / По умолчанию" else "Auto / Default"),
                DropdownOption("h2,http/1.1", "h2, http/1.1"),
                DropdownOption("h2", "h2 (HTTP/2)"),
                DropdownOption("http/1.1", "http/1.1"),
                DropdownOption("h3", "h3 (HTTP/3)")
            )
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showFingerprint) {
            SentinelDropdownField(
                label = ProfileSchemaAdapter.labelFor(capability, "fingerprint", string("tls_fingerprint")),
                selectedValue = fp.ifBlank { "chrome" },
                options = fingerprintOptions,
                onSelect = onFpChange,
                icon = Icons.Default.Fingerprint,
                accentColor = CyberCyan
            )
        }

        if (showAlpn) {
            SentinelDropdownOrCustomField(
                label = ProfileSchemaAdapter.labelFor(capability, "alpn", string("alpn_label")),
                value = alpn,
                presets = alpnOptions,
                onValueChange = onAlpnChange,
                customOptionLabel = if (isRu) "Свои ALPN (через запятую)" else "Custom ALPN (comma-separated)",
                customPlaceholder = ProfileSchemaAdapter.placeholderFor(capability, "alpn", "h2,http/1.1"),
                icon = Icons.Default.Language,
                accentColor = CyberCyan
            )
        }

        if (showAllowInsecure) {
            SentinelSwitchCard(
                title = ProfileSchemaAdapter.labelFor(capability, "allowInsecure", string("allow_insecure_label")),
                subtitle = if (isRu) {
                    "Игнорировать ошибки проверки TLS-сертификата (только для самоподписанных серверов)"
                } else {
                    "Ignore TLS certificate verification errors (self-signed servers only)"
                },
                checked = allowInsecure,
                onCheckedChange = onAllowInsecureChange,
                accentColor = WarningAmber
            )
        }
    }
}
