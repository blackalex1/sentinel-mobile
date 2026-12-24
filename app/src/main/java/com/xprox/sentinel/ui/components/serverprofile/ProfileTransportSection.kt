package com.xprox.sentinel.ui.components.serverprofile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelDropdownField
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
internal fun ProfileTransportSection(
    state: ServerProfileFormState,
    isRu: Boolean
) {
    if (!state.isVless && !state.isVmess && !state.isTrojan && !state.isHysteria2) return

    val c = SentinelTheme.colors
    val cap = state.capability
    val activeEngine = state.activeEngine
    val formValues = state.formValues

    ProfileSectionCard(
        title = if (isRu) "Транспорт сети" else "Network Transport",
        icon = Icons.Default.SettingsEthernet,
        accentColor = c.secondary,
        badgeText = if (state.isHysteria2) "QUIC" else state.network.uppercase()
    ) {
        if (state.isHysteria2) {
            SentinelTextField(
                value = state.portHopping,
                onValueChange = { state.portHopping = it },
                label = ProfileSchemaAdapter.labelFor(
                    cap,
                    "portHopping",
                    if (isRu) "Прыжки портов (Port Hopping)" else "Port Hopping"
                ),
                placeholder = "20000-40000",
                accentColor = c.primary,
                useMonospace = true
            )

            val showUpMbps = ProfileSchemaAdapter.isFieldVisible(cap, "upMbps", activeEngine, formValues)
            val showDownMbps = ProfileSchemaAdapter.isFieldVisible(cap, "downMbps", activeEngine, formValues)
            if (showUpMbps || showDownMbps) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showUpMbps) {
                        SentinelTextField(
                            value = state.bandwidthUp,
                            onValueChange = { state.bandwidthUp = it },
                            label = ProfileSchemaAdapter.labelFor(
                                cap,
                                "upMbps",
                                if (isRu) "Отдача (Mbps)" else "Upload (Mbps)"
                            ),
                            placeholder = "100",
                            accentColor = c.primary,
                            useMonospace = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (showDownMbps) {
                        SentinelTextField(
                            value = state.bandwidthDown,
                            onValueChange = { state.bandwidthDown = it },
                            label = ProfileSchemaAdapter.labelFor(
                                cap,
                                "downMbps",
                                if (isRu) "Загрузка (Mbps)" else "Download (Mbps)"
                            ),
                            placeholder = "100",
                            accentColor = c.primary,
                            useMonospace = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            SentinelDropdownField(
                label = ProfileSchemaAdapter.labelFor(
                    cap,
                    "obfs",
                    if (isRu) "Тип обфускации" else "Obfuscation Type"
                ),
                selectedValue = state.obfsType,
                options = state.obfsOptions,
                onSelect = { state.obfsType = it },
                icon = Icons.Default.Security,
                accentColor = c.primary
            )

            AnimatedVisibility(visible = state.obfsType.equals("salamander", ignoreCase = true)) {
                SentinelTextField(
                    value = state.obfsPassword,
                    onValueChange = { state.obfsPassword = it },
                    label = ProfileSchemaAdapter.labelFor(
                        cap,
                        "obfsPassword",
                        if (isRu) "Пароль обфускации" else "Obfuscation Password"
                    ),
                    placeholder = "Salamander Secret",
                    accentColor = c.primary,
                    useMonospace = true
                )
            }
        } else {
            SentinelDropdownField(
                label = ProfileSchemaAdapter.labelFor(cap, "network", string("transport_label")),
                selectedValue = state.network.lowercase(),
                options = state.networkOptions,
                onSelect = { nextNet ->
                    state.network = nextNet
                    if (nextNet.lowercase() in setOf("ws", "httpupgrade", "h2", "http") &&
                        state.security.equals("reality", ignoreCase = true)
                    ) {
                        state.security = "tls"
                    }
                },
                icon = Icons.Default.SettingsEthernet,
                accentColor = c.secondary
            )

            val netLower = state.network.lowercase()
            if (netLower == "tcp" && ProfileSchemaAdapter.isFieldVisible(cap, "headerType", activeEngine, formValues)) {
                SentinelDropdownField(
                    label = ProfileSchemaAdapter.labelFor(cap, "headerType", string("tcp_obfuscation")),
                    selectedValue = if (state.headerType.equals("none", ignoreCase = true)) "" else state.headerType.lowercase(),
                    options = state.headerTypeOptions,
                    onSelect = { state.headerType = it },
                    accentColor = c.secondary
                )
            }

            if ((netLower == "xhttp" || netLower == "splithttp") &&
                ProfileSchemaAdapter.isFieldVisible(cap, "xhttpMode", activeEngine, formValues)
            ) {
                SentinelDropdownField(
                    label = ProfileSchemaAdapter.labelFor(
                        cap,
                        "xhttpMode",
                        if (isRu) "Режим XHTTP" else "XHTTP Mode"
                    ),
                    selectedValue = state.xhttpMode.ifBlank { "auto" },
                    options = state.xhttpModeOptions,
                    onSelect = { state.xhttpMode = it },
                    accentColor = c.secondary
                )
            }

            val showPathAndHost = netLower in setOf("ws", "httpupgrade", "xhttp", "splithttp", "h2", "http") ||
                (netLower == "tcp" && state.headerType.equals("http", ignoreCase = true))

            if (netLower == "grpc") {
                SentinelTextField(
                    value = state.serviceName,
                    onValueChange = {
                        state.serviceName = it
                        state.path = it
                    },
                    label = ProfileSchemaAdapter.labelFor(
                        cap,
                        "serviceName",
                        if (isRu) "Имя службы gRPC (ServiceName)" else "gRPC Service Name"
                    ),
                    placeholder = "grpc-service",
                    accentColor = c.secondary,
                    useMonospace = true
                )
                if (ProfileSchemaAdapter.isFieldVisible(cap, "multiMode", activeEngine, formValues)) {
                    SentinelSwitchCard(
                        title = ProfileSchemaAdapter.labelFor(cap, "multiMode", "gRPC Multi Mode"),
                        subtitle = if (isRu) {
                            "Мультиплексирование потоков gRPC (Xray-core)"
                        } else {
                            "Multiplexed gRPC transport streams (Xray-core)"
                        },
                        checked = state.multiMode,
                        onCheckedChange = { state.multiMode = it },
                        accentColor = c.secondary
                    )
                }
            } else if (showPathAndHost) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SentinelTextField(
                        value = state.path,
                        onValueChange = { state.path = it },
                        label = ProfileSchemaAdapter.labelFor(cap, "path", string("path_label")),
                        placeholder = "/ws",
                        accentColor = c.secondary,
                        useMonospace = true,
                        modifier = Modifier.weight(1f)
                    )
                    SentinelTextField(
                        value = state.host,
                        onValueChange = { state.host = it },
                        label = ProfileSchemaAdapter.labelFor(cap, "wsHost", string("host_header")),
                        placeholder = "cdn.example.com",
                        accentColor = c.secondary,
                        useMonospace = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
