package com.xprox.sentinel.ui.screens.profiles

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayNetworkUtils
import com.xprox.sentinel.config.model.RoutingTableRule
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.RoutingRuleValidationRequest
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun NetworkRoutingPanel(
    context: Context,
    tableRules: List<RoutingTableRule>,
    onTableRulesChanged: (List<RoutingTableRule>) -> Unit,
    customDirectRules: List<String>,
    customProxyRules: List<String>,
    customBlockRules: List<String>,
    onAddCustomRule: (target: String, rule: String) -> Unit,
    onRemoveCustomRule: (target: String, rule: String) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    var selectedTarget by remember { mutableStateOf("Direct") }
    var customInputText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            RoutingTablePriorityCard(
                tableRules = tableRules,
                isRu = isRu,
                onRulesChanged = onTableRulesChanged
            )
        }

        item {
            SentinelCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = c.secondary.copy(alpha = 0.35f),
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "ПОЛЬЗОВАТЕЛЬСКИЕ ПРАВИЛА (DOMAINS / IPS)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.secondary,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = c.bgSurfaceElevated,
                    shape = RoundedCornerShape(shapes.md),
                    border = BorderStroke(0.5.dp, c.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        listOf(
                            "Direct" to "DIRECT (Напрямую)",
                            "Proxy" to "PROXY (через VPN)",
                            "Block" to "BLOCK (Блок)"
                        ).forEach { (targetKey, targetLabel) ->
                            val isSelected = selectedTarget == targetKey
                            val targetColor = when (targetKey) {
                                "Direct" -> c.success
                                "Proxy" -> c.primary
                                else -> c.danger
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(shapes.sm))
                                    .background(if (isSelected) targetColor else Color.Transparent)
                                    .clickable { selectedTarget = targetKey }
                            ) {
                                Text(
                                    text = targetLabel,
                                    color = if (isSelected) c.onPrimary else c.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SentinelTextField(
                        value = customInputText,
                        onValueChange = { customInputText = it },
                        label = string("add_custom_domain_or_ip"),
                        accentColor = c.secondary,
                        useMonospace = true,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            val tokens = splitCustomRuleInputs(customInputText)
                            if (tokens.isNotEmpty()) {
                                val ipInputs = mutableListOf<String>()
                                val domainInputs = mutableListOf<String>()
                                for (token in tokens) {
                                    if (XrayNetworkUtils.isIpOrGeoIpMatcher(token)) {
                                        ipInputs.add(token)
                                    } else {
                                        domainInputs.add(token)
                                    }
                                }
                                val req = RoutingRuleValidationRequest(
                                    outboundTag = selectedTarget.lowercase(),
                                    domains = domainInputs,
                                    ips = ipInputs,
                                    lang = if (isRu) "ru" else "en"
                                )
                                val ruleVerdict = SentinelCore.validateRoutingRule(req)
                                if (!ruleVerdict.valid) {
                                    Toast.makeText(
                                        context,
                                        ruleVerdict.error ?: "Ошибка валидации правила",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    val normalizedEntries = ruleVerdict.normalizedDomains + ruleVerdict.normalizedIps
                                    normalizedEntries.forEach { normalized ->
                                        onAddCustomRule(selectedTarget, normalized)
                                    }
                                    customInputText = ""
                                }
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(shapes.buttonRadius))
                            .background(c.secondary)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Rule",
                            tint = c.onPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                CustomRulesChipGroup(
                    title = "${string("custom_target_direct")} (${customDirectRules.size})",
                    rules = customDirectRules,
                    chipColor = c.success,
                    onRemove = { onRemoveCustomRule("Direct", it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                CustomRulesChipGroup(
                    title = "${string("custom_target_proxy")} (${customProxyRules.size})",
                    rules = customProxyRules,
                    chipColor = c.primary,
                    onRemove = { onRemoveCustomRule("Proxy", it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                CustomRulesChipGroup(
                    title = "${string("custom_target_block")} (${customBlockRules.size})",
                    rules = customBlockRules,
                    chipColor = c.danger,
                    onRemove = { onRemoveCustomRule("Block", it) }
                )
            }
        }
    }
}

@Composable
private fun CustomRulesChipGroup(
    title: String,
    rules: List<String>,
    chipColor: Color,
    onRemove: (String) -> Unit
) {
    if (rules.isEmpty()) return
    val c = SentinelTheme.colors

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = chipColor,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.height(4.dp))

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rules.forEach { rule ->
                Surface(
                    color = chipColor.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(SentinelTheme.shapes.sm),
                    border = BorderStroke(0.5.dp, chipColor.copy(alpha = 0.4f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = rule,
                            color = c.textPrimary,
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Remove",
                            tint = chipColor,
                            modifier = Modifier
                                .size(14.dp)
                                .clickable { onRemove(rule) }
                        )
                    }
                }
            }
        }
    }
}

private fun splitCustomRuleInputs(rawInput: String): List<String> {
    val lines = rawInput.split('\n', '\r', ';').map { it.trim() }.filter { it.isNotEmpty() }
    val out = mutableListOf<String>()
    for (chunk in lines) {
        if (chunk.startsWith("regexp:") || chunk.startsWith("regex:")) {
            out.add(chunk)
        } else {
            chunk.split(',')
                .flatMap { it.trim().split(Regex("\\s+")) }
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { out.add(it) }
        }
    }
    return out
}
