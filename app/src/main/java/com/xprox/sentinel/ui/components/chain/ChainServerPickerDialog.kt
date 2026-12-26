package com.xprox.sentinel.ui.components.chain
import com.xprox.sentinel.config.model.ServerProfile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun ChainServerPickerDialog(
    title: String,
    profiles: List<ServerProfile>,
    subscriptionNames: Map<String, String> = emptyMap(),
    onDismiss: () -> Unit,
    onSelectProfile: (ServerProfile) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    var searchQuery by remember { mutableStateOf("") }

    val filteredProfiles = remember(profiles, searchQuery) {
        if (searchQuery.isBlank()) {
            profiles.filter { it.type.uppercase() != "DIRECT" && it.address.isNotEmpty() }
        } else {
            val q = searchQuery.trim().lowercase()
            profiles.filter {
                it.type.uppercase() != "DIRECT" &&
                    it.address.isNotEmpty() &&
                    (it.name.lowercase().contains(q) ||
                        it.address.lowercase().contains(q) ||
                        it.type.lowercase().contains(q))
            }
        }
    }

    val manualProfiles = remember(filteredProfiles) {
        filteredProfiles.filter { it.groupId == null }
    }
    val subscriptionGroups = remember(filteredProfiles) {
        filteredProfiles.filter { it.groupId != null }.groupBy { it.groupId!! }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(shapes.lg),
            color = c.bgSurface,
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = c.textMuted
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SentinelTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Поиск",
                    placeholder = "Поиск сервера...",
                    accentColor = c.secondary,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = c.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    subscriptionGroups.forEach { (groupId, groupProfiles) ->
                        val subTitle = subscriptionNames[groupId] ?: "Подписка"
                        item(key = "sub_header_$groupId") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RssFeed,
                                    contentDescription = null,
                                    tint = c.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = subTitle.uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.accent,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                                SentinelBadge(
                                    text = "${groupProfiles.size}",
                                    tone = SentinelTone.Primary
                                )
                            }
                        }

                        items(groupProfiles, key = { "sub_${groupId}_${it.id}" }) { profile ->
                            ServerPickerItem(
                                profile = profile,
                                badgeText = subTitle,
                                badgeColor = c.accent,
                                onClick = { onSelectProfile(profile) }
                            )
                        }
                    }

                    if (manualProfiles.isNotEmpty()) {
                        item(key = "manual_header") {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = c.secondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "РУЧНЫЕ СОЕДИНЕНИЯ",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = c.secondary,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp
                                )
                            }
                        }

                        items(manualProfiles, key = { "manual_${it.id}" }) { profile ->
                            ServerPickerItem(
                                profile = profile,
                                badgeText = "Ручное",
                                badgeColor = c.secondary,
                                onClick = { onSelectProfile(profile) }
                            )
                        }
                    }

                    if (filteredProfiles.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Серверы не найдены",
                                    color = c.textMuted,
                                    fontSize = 12.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerPickerItem(
    profile: ServerProfile,
    badgeText: String,
    badgeColor: Color,
    onClick: () -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    Surface(
        color = c.bgSurfaceElevated,
        shape = RoundedCornerShape(shapes.sm),
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = profile.name.ifEmpty { "Без названия" },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = c.textPrimary,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${profile.type.uppercase()} • ${profile.address}:${profile.port}",
                    fontSize = 11.sp,
                    color = c.textSecondary,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1
                )
                val chainHint = when {
                    profile.fullJsonConfig.isNotEmpty() -> "RAW JSON не поддерживается в цепи (базовые поля)"
                    profile.type.equals("WIREGUARD", ignoreCase = true) || profile.type.equals("WG", ignoreCase = true) ->
                        "WireGuard: рекомендуется только как Hop 1"
                    else -> null
                }
                if (chainHint != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = chainHint,
                        fontSize = 9.5.sp,
                        color = c.warning,
                        maxLines = 1
                    )
                }
            }

            Surface(
                color = badgeColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(shapes.badgeRadius),
                border = BorderStroke(0.8.dp, badgeColor.copy(alpha = 0.38f))
            ) {
                Text(
                    text = badgeText,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
