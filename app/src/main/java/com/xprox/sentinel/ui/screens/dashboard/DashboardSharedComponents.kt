package com.xprox.sentinel.ui.screens.dashboard

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.XrayProfilePersistence
import com.xprox.sentinel.theme.CyberCyan
import com.xprox.sentinel.theme.ElectricViolet
import com.xprox.sentinel.theme.SecureGreen
import com.xprox.sentinel.theme.TextWhite
import com.xprox.sentinel.ui.components.chain.ChainServerPickerDialog
import com.xprox.sentinel.ui.components.chain.VpnChainCard

@Composable
internal fun SentinelBrandHeader(isRunning: Boolean) {
    Surface(
        color = Color(0x0CFFFFFF),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0x18FFFFFF)),
        modifier = Modifier.padding(top = 2.dp, bottom = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (isRunning) SecureGreen else CyberCyan, CircleShape)
            )
            Spacer(modifier = Modifier.width(9.dp))

            Text(
                text = "SENTINEL",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextWhite,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 2.4.sp
            )
            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                color = ElectricViolet.copy(alpha = 0.18f),
                shape = RoundedCornerShape(5.dp),
                border = BorderStroke(0.8.dp, ElectricViolet.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "MOBILE",
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black,
                    color = ElectricViolet,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
internal fun DashboardVpnChainSection(
    context: Context,
    profiles: List<XrayConfigManager.ServerProfile>,
    subNamesMap: Map<String, String>,
    isRunning: Boolean,
    isChainEnabled: Boolean,
    chainProfiles: List<XrayConfigManager.ServerProfile>,
    showChainServerPicker: Boolean,
    chainPickingIndex: Int?,
    onChainEnabledChanged: (Boolean) -> Unit,
    onChainProfilesChanged: (List<XrayConfigManager.ServerProfile>) -> Unit,
    onShowPickerChanged: (Boolean) -> Unit,
    onPickingIndexChanged: (Int?) -> Unit
) {
    if (showChainServerPicker) {
        ChainServerPickerDialog(
            title = if (chainPickingIndex == null) {
                "ДОБАВИТЬ УЗЕЛ В ЦЕПОЧКУ"
            } else {
                "СМЕНИТЬ УЗЕЛ ${chainPickingIndex + 1}"
            },
            profiles = profiles,
            subscriptionNames = subNamesMap,
            onDismiss = { onShowPickerChanged(false) },
            onSelectProfile = { selected ->
                val list = chainProfiles.toMutableList()
                val idx = chainPickingIndex
                if (idx != null && idx in list.indices) {
                    list[idx] = selected
                } else {
                    list.add(selected)
                }
                onChainProfilesChanged(list)
                XrayProfilePersistence.saveChainProfileIds(context, list.map { it.id })
                onShowPickerChanged(false)
                reloadVpnConfigIfRunning(context, isRunning && isChainEnabled)
            }
        )
    }

    fun updateChainList(updated: List<XrayConfigManager.ServerProfile>) {
        onChainProfilesChanged(updated)
        XrayProfilePersistence.saveChainProfileIds(context, updated.map { it.id })
        reloadVpnConfigIfRunning(context, isRunning && isChainEnabled)
    }

    VpnChainCard(
        isChainEnabled = isChainEnabled,
        chainProfiles = chainProfiles,
        subscriptionNames = subNamesMap,
        onToggleChain = { enabled ->
            onChainEnabledChanged(enabled)
            XrayProfilePersistence.saveChainEnabled(context, enabled)
            if (enabled && chainProfiles.size < 2) {
                val validProxies = profiles.filter { it.type.uppercase() != "DIRECT" && it.address.isNotEmpty() }
                if (validProxies.size >= 2) {
                    val initial = listOf(validProxies[0], validProxies[1])
                    onChainProfilesChanged(initial)
                    XrayProfilePersistence.saveChainProfileIds(context, initial.map { it.id })
                }
            }
            reloadVpnConfigIfRunning(context, isRunning)
        },
        onAddNodeClick = {
            onPickingIndexChanged(null)
            onShowPickerChanged(true)
        },
        onChangeNodeClick = { idx ->
            onPickingIndexChanged(idx)
            onShowPickerChanged(true)
        },
        onMoveUp = { idx ->
            if (idx > 0 && idx < chainProfiles.size) {
                val list = chainProfiles.toMutableList()
                val temp = list[idx]
                list[idx] = list[idx - 1]
                list[idx - 1] = temp
                updateChainList(list)
            }
        },
        onMoveDown = { idx ->
            if (idx >= 0 && idx < chainProfiles.size - 1) {
                val list = chainProfiles.toMutableList()
                val temp = list[idx]
                list[idx] = list[idx + 1]
                list[idx + 1] = temp
                updateChainList(list)
            }
        },
        onDeleteNode = { idx ->
            if (chainProfiles.size > 2 && idx in chainProfiles.indices) {
                val list = chainProfiles.toMutableList()
                list.removeAt(idx)
                updateChainList(list)
            }
        }
    )
}
