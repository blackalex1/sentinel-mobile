package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.ui.screens.settings.cards.sensitiveports.AddPortRuleDialog
import com.xprox.sentinel.ui.screens.settings.cards.sensitiveports.DeletePortRuleDialog
import com.xprox.sentinel.ui.screens.settings.cards.sensitiveports.SensitivePortItem
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun SensitivePortsCard(context: Context) {
    val c = SentinelTheme.colors

    val lang = LanguageManager.currentLanguage.collectAsState().value.code
    var activePorts by remember { mutableStateOf(LogManager.loadActivePorts(context)) }
    var customPorts by remember { mutableStateOf(LogManager.loadCustomPorts(context)) }
    val allPorts = remember(customPorts, lang) {
        (LogManager.getAvailableSensitivePorts(lang) + customPorts).toList().sortedBy { it.first }
    }

    var showAddDialog by remember { mutableStateOf(false) }
    var portToDelete by remember { mutableStateOf<Int?>(null) }

    SentinelCard(contentPadding = PaddingValues(18.dp)) {
        SentinelSectionHeader(
            title = string("ports_selector_title").uppercase(),
            accentColor = c.textPrimary
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = string("ports_selector_desc"),
            fontSize = 10.5.sp,
            color = c.textSecondary,
            lineHeight = 14.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        val chunkedPorts = allPorts.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            chunkedPorts.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { (port, serviceName) ->
                        val isActive = activePorts.contains(port)
                        val isCustom = customPorts.containsKey(port)

                        SensitivePortItem(
                            port = port,
                            serviceName = serviceName,
                            isActive = isActive,
                            isCustom = isCustom,
                            onToggle = {
                                val nextSet = activePorts.toMutableSet()
                                if (isActive) nextSet.remove(port) else nextSet.add(port)
                                activePorts = nextSet
                                LogManager.saveActivePorts(context, nextSet)
                            },
                            onLongClick = { portToDelete = port },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size < 2) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SentinelButton(
            text = if (LanguageManager.currentLanguage.value.code == "ru") "ДОБАВИТЬ СВОЙ ПОРТ" else "ADD CUSTOM PORT",
            onClick = { showAddDialog = true },
            variant = SentinelButtonVariant.Secondary,
            size = SentinelButtonSize.Medium,
            leadingIcon = Icons.Default.Add,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showAddDialog) {
        AddPortRuleDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { portNum, serviceName ->
                LogManager.addCustomPort(context, portNum, serviceName)
                customPorts = LogManager.loadCustomPorts(context)
                activePorts = LogManager.loadActivePorts(context)
                showAddDialog = false
            }
        )
    }

    if (portToDelete != null) {
        DeletePortRuleDialog(
            port = portToDelete!!,
            onDismiss = { portToDelete = null },
            onConfirm = {
                portToDelete?.let { port ->
                    LogManager.deleteCustomPort(context, port)
                    customPorts = LogManager.loadCustomPorts(context)
                    activePorts = LogManager.loadActivePorts(context)
                }
                portToDelete = null
            }
        )
    }
}
