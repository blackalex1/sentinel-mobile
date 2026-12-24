package com.xprox.sentinel.ui.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemeSpec
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemes
import com.xprox.sentinel.ui.designsystem.theme.XProxTheme

@Composable
private fun DesignSystemShowcase(spec: SentinelThemeSpec) {
    XProxTheme(themeSpec = spec) {
        SentinelBackground {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SentinelSectionHeader(
                    title = spec.displayNameEn.uppercase(),
                    subtitle = spec.subtitleEn,
                    trailing = {
                        SentinelBadge(text = if (spec.isDark) "DARK" else "LIGHT", tone = SentinelTone.Secondary)
                    }
                )
                SentinelCard(isHighlighted = true) {
                    var enabled by remember { mutableStateOf(true) }
                    SentinelToggleRow(
                        title = "Kill Switch",
                        subtitle = "Block leaks outside VPN tunnel",
                        checked = enabled,
                        onCheckedChange = { enabled = it }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        var checkState by remember { mutableStateOf(true) }
                        SentinelCheckbox(checked = checkState, onCheckedChange = { checkState = it })
                    }
                    SentinelTextField(
                        value = "vless://demo-server",
                        onValueChange = {},
                        label = "Endpoint URI",
                        useMonospace = true
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SentinelButton(
                            text = "Connect",
                            onClick = {},
                            variant = SentinelButtonVariant.Primary,
                            modifier = Modifier.weight(1f)
                        )
                        SentinelButton(
                            text = "Cancel",
                            onClick = {},
                            variant = SentinelButtonVariant.Ghost,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                var tab by remember { mutableIntStateOf(0) }
                SentinelSegmentedTabs(
                    tabs = listOf(
                        SentinelTabItem("smart", "SMART"),
                        SentinelTabItem("apps", "APPS"),
                        SentinelTabItem("custom", "CUSTOM")
                    ),
                    selectedIndex = tab,
                    onSelect = { tab = it }
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PreviewCyberpunk() = DesignSystemShowcase(SentinelThemes.CyberpunkDark)

@Preview(showBackground = true)
@Composable
private fun PreviewObsidianGlass() = DesignSystemShowcase(SentinelThemes.ObsidianGlass)

@Preview(showBackground = true)
@Composable
private fun PreviewMinimalBlueprint() = DesignSystemShowcase(SentinelThemes.MinimalBlueprint)

@Preview(showBackground = true)
@Composable
private fun PreviewLightClean() = DesignSystemShowcase(SentinelThemes.LightClean)
