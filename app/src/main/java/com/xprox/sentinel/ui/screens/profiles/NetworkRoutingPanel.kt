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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.theme.CardBorder
import com.xprox.sentinel.theme.CyberCyan
import com.xprox.sentinel.theme.DarkCardElevated
import com.xprox.sentinel.theme.ElectricViolet
import com.xprox.sentinel.theme.SecureGreen
import com.xprox.sentinel.theme.TextGray
import com.xprox.sentinel.theme.TextWhite
import com.xprox.sentinel.theme.WarningRose
import com.xprox.sentinel.ui.components.DoppelrandCard

@Composable
fun NetworkRoutingPanel(
    context: Context,
    customDirectRules: List<String>,
    customProxyRules: List<String>,
    customBlockRules: List<String>,
    geoIpRules: Set<String>,
    geoSiteRules: Set<String>,
    onAddCustomRule: (target: String, rule: String) -> Unit,
    onRemoveCustomRule: (target: String, rule: String) -> Unit,
    onGeoIpRuleToggle: (preset: String, isChecked: Boolean) -> Unit,
    onGeoSiteRuleToggle: (preset: String, isChecked: Boolean) -> Unit,
    onGeoIpRuleRemove: (rule: String) -> Unit,
    onGeoSiteRuleRemove: (rule: String) -> Unit
) {
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    var selectedTarget by remember { mutableStateOf("Direct") }
    var customInputText by remember { mutableStateOf("") }
    var tableRules by remember { mutableStateOf(loadSavedRoutingTableRules(context, isRu)) }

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
                onRulesChanged = { updated ->
                    tableRules = updated
                    persistRoutingTableRules(context, updated)
                }
            )
        }

        item {
            DoppelrandCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = CyberCyan.copy(alpha = 0.35f),
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(
                    text = "ПОЛЬЗОВАТЕЛЬСКИЕ ПРАВИЛА (DOMAINS / IPS)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyberCyan,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp
                )
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = DarkCardElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, CardBorder),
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
                                "Direct" -> SecureGreen
                                "Proxy" -> ElectricViolet
                                else -> WarningRose
                            }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) targetColor else Color.Transparent)
                                    .clickable { selectedTarget = targetKey }
                            ) {
                                Text(
                                    text = targetLabel,
                                    color = if (isSelected) TextWhite else TextWhite.copy(alpha = 0.7f),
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
                    OutlinedTextField(
                        value = customInputText,
                        onValueChange = { customInputText = it },
                        placeholder = { Text(text = string("add_custom_domain_or_ip"), color = TextGray, fontSize = 11.sp) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, color = TextWhite, fontFamily = FontFamily.Monospace),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite,
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = CardBorder,
                            focusedContainerColor = DarkCardElevated,
                            unfocusedContainerColor = DarkCardElevated
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    IconButton(
                        onClick = {
                            val rule = customInputText.trim()
                            if (rule.isNotBlank()) {
                                val (isValid, errorMsg) = SentinelCore.validateRuleOrConfig(rule)
                                if (isValid) {
                                    onAddCustomRule(selectedTarget, rule)
                                    customInputText = ""
                                } else {
                                    Toast.makeText(context, "Ошибка валидации правила: $errorMsg", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(CyberCyan)
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Rule", tint = TextWhite)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                CustomRulesChipGroup(
                    title = "${string("custom_target_direct")} (${customDirectRules.size})",
                    rules = customDirectRules,
                    chipColor = SecureGreen,
                    onRemove = { onRemoveCustomRule("Direct", it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                CustomRulesChipGroup(
                    title = "${string("custom_target_proxy")} (${customProxyRules.size})",
                    rules = customProxyRules,
                    chipColor = ElectricViolet,
                    onRemove = { onRemoveCustomRule("Proxy", it) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                CustomRulesChipGroup(
                    title = "${string("custom_target_block")} (${customBlockRules.size})",
                    rules = customBlockRules,
                    chipColor = WarningRose,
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
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, chipColor.copy(alpha = 0.4f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = rule,
                            color = TextWhite,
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
