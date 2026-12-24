package com.xprox.sentinel.ui.components.serverprofile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.core.models.ProtocolCapability
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun RealitySpecificFields(
    pbk: String,
    onPbkChange: (String) -> Unit,
    sid: String,
    onSidChange: (String) -> Unit,
    spx: String,
    onSpxChange: (String) -> Unit,
    capability: ProtocolCapability? = null,
    showSpiderX: Boolean = true,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SentinelTextField(
            value = pbk,
            onValueChange = onPbkChange,
            label = ProfileSchemaAdapter.labelFor(capability, "publicKey", string("reality_pubkey")),
            placeholder = ProfileSchemaAdapter.placeholderFor(capability, "publicKey", "x25519 public key"),
            accentColor = c.primary,
            useMonospace = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Key,
                    contentDescription = null,
                    tint = c.primary
                )
            }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SentinelTextField(
                value = sid,
                onValueChange = onSidChange,
                label = ProfileSchemaAdapter.labelFor(capability, "shortId", string("reality_shortid")),
                placeholder = ProfileSchemaAdapter.placeholderFor(capability, "shortId", "0123abcd"),
                accentColor = c.primary,
                useMonospace = true,
                modifier = Modifier.weight(1f)
            )
            if (showSpiderX) {
                SentinelTextField(
                    value = spx,
                    onValueChange = onSpxChange,
                    label = ProfileSchemaAdapter.labelFor(capability, "spiderX", string("reality_spiderx")),
                    placeholder = ProfileSchemaAdapter.placeholderFor(capability, "spiderX", "/"),
                    accentColor = c.primary,
                    useMonospace = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
