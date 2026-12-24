package com.xprox.sentinel.ui.components.serverprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.core.models.ProtocolCapability
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.DropdownOption
import com.xprox.sentinel.ui.designsystem.components.SentinelDropdownField
import com.xprox.sentinel.ui.designsystem.components.SentinelDropdownOrCustomField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun VlessSpecificFields(
    flow: String,
    onFlowChange: (String) -> Unit,
    encryption: String,
    onEncryptionChange: (String) -> Unit,
    capability: ProtocolCapability? = null,
    activeEngine: String = "xray-core",
    formValues: Map<String, String> = emptyMap(),
    isRu: Boolean = true,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    val showFlow = remember(capability, activeEngine, formValues) {
        ProfileSchemaAdapter.isFieldVisible(capability, "flow", activeEngine, formValues)
    }
    val showEncryption = remember(capability, activeEngine, formValues) {
        ProfileSchemaAdapter.isFieldVisible(capability, "encryption", activeEngine, formValues)
    }

    val flowOptions = remember(capability, activeEngine, formValues, isRu, c.secondary) {
        ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "flow",
            accentColor = c.secondary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("", if (isRu) "Без flow" else "No flow"),
                DropdownOption("xtls-rprx-vision", "xtls-rprx-vision")
            )
        )
    }

    val encryptionOptions = remember(capability, activeEngine, formValues, isRu, c.primary) {
        ProfileSchemaAdapter.optionsFor(
            cap = capability,
            targetField = "encryption",
            accentColor = c.primary,
            activeEngine = activeEngine,
            formValues = formValues,
            fallbackOptions = listOf(
                DropdownOption("none", if (isRu) "none (Без шифрования)" else "none (Plain)")
            )
        )
    }

    if (!showFlow && !showEncryption) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showFlow) {
            SentinelDropdownField(
                label = ProfileSchemaAdapter.labelFor(capability, "flow", string("vless_flow")),
                selectedValue = flow,
                options = flowOptions,
                onSelect = onFlowChange,
                icon = Icons.Default.Air,
                accentColor = c.secondary,
                fallbackLabel = { it.ifBlank { if (isRu) "Без flow" else "No flow" } }
            )
        }

        if (showEncryption) {
            SentinelDropdownOrCustomField(
                label = ProfileSchemaAdapter.labelFor(capability, "encryption", string("vless_encryption")),
                value = encryption.ifBlank { "none" },
                presets = encryptionOptions,
                onValueChange = onEncryptionChange,
                customOptionLabel = if (isRu) "Своё значение (ML-KEM / Raw)" else "Custom (ML-KEM / Raw)",
                customPlaceholder = ProfileSchemaAdapter.placeholderFor(
                    capability,
                    "encryption",
                    "mlkem768x25519plus.native..."
                ),
                icon = Icons.Default.EnhancedEncryption,
                accentColor = c.primary
            )
        }
    }
}
