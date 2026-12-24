package com.xprox.sentinel.ui.screens.dashboard
import com.xprox.sentinel.config.model.ServerProfile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
fun ActiveProfileBox(
    activeProfile: ServerProfile,
    isRunning: Boolean = false,
    isChainActive: Boolean = false,
    chainProfiles: List<ServerProfile> = emptyList(),
    subNamesMap: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val context = LocalContext.current
    var isConfirmed by remember(isRunning) { mutableStateOf(XrayProfilePersistence.loadAnalyticsConfirmed(context)) }
    val hasMultiHop = isChainActive && chainProfiles.size >= 2
    val isDirect = !hasMultiHop && activeProfile.type.uppercase() == "DIRECT"

    if (!isDirect && (activeProfile.address.isEmpty() || activeProfile.uuid.isEmpty())) {
        SentinelCard(
            modifier = modifier.fillMaxWidth(),
            borderColor = c.danger.copy(alpha = 0.5f),
            contentPadding = PaddingValues(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = "Warning",
                    tint = c.danger,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = string("no_profile_warning"),
                    fontSize = 11.5.sp,
                    color = c.danger,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    } else {
        SentinelCard(
            modifier = modifier.fillMaxWidth(),
            isHighlighted = isRunning,
            highlightColor = if (isRunning) c.success else c.primary,
            contentPadding = PaddingValues(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        val iconTint = when {
                            isRunning -> c.success
                            isObsidian -> c.accent
                            else -> c.primary
                        }
                        Surface(
                            color = iconTint.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(if (isObsidian) shapes.md else shapes.sm),
                            border = BorderStroke(1.dp, iconTint.copy(alpha = if (isObsidian) 0.30f else 0.4f)),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (isDirect) Icons.Default.Shield else Icons.Default.Dns,
                                    contentDescription = "Active Server Node",
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = if (hasMultiHop) "${chainProfiles.first().name} ➔ ${chainProfiles.last().name}" else activeProfile.name,
                                fontSize = 14.sp,
                                fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
                                color = c.textPrimary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            val subName = activeProfile.groupId?.let { subNamesMap[it] }
                            val isRuLang = LanguageManager.currentLanguage.value.code == "ru"
                            val subtitleText = when {
                                hasMultiHop -> "Цепочка (${chainProfiles.size} узла): Вход ${chainProfiles.first().address} • Выход ${chainProfiles.last().address}"
                                isDirect -> if (isRuLang) "Прямое подключение (Аудит)" else "Direct connection (Audit mode)"
                                !subName.isNullOrBlank() -> "${activeProfile.address} • $subName"
                                subNamesMap.isNotEmpty() -> "${activeProfile.address} • ${if (isRuLang) "Свой" else "Custom"}"
                                else -> activeProfile.address
                            }
                            Text(
                                text = subtitleText,
                                fontSize = 11.sp,
                                color = if (hasMultiHop) iconTint else c.textMuted,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    SentinelBadge(
                        text = if (hasMultiHop) "MULTI-HOP" else if (isDirect) "DIRECT" else activeProfile.type.uppercase(),
                        tone = when {
                            hasMultiHop -> SentinelTone.Primary
                            isRunning -> SentinelTone.Success
                            else -> SentinelTone.Secondary
                        },
                        showDot = isObsidian && isRunning,
                        isPill = isObsidian,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }

                if (isRunning) {
                    if (!isConfirmed) {
                        Surface(
                            color = c.warningContainer,
                            shape = RoundedCornerShape(shapes.sm),
                            border = BorderStroke(1.dp, c.warning.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = "Warning",
                                        tint = c.warning,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = string("analytics_collection_warning"),
                                        fontSize = 10.sp,
                                        color = c.warning,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Button(
                                    onClick = {
                                        XrayProfilePersistence.saveAnalyticsConfirmed(context, true)
                                        isConfirmed = true
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.warning,
                                        contentColor = c.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    shape = RoundedCornerShape(shapes.xs),
                                    modifier = Modifier
                                        .height(24.dp)
                                        .padding(start = 6.dp)
                                ) {
                                    Text(
                                        text = string("analytics_confirm_btn"),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            color = c.successContainer,
                            shape = RoundedCornerShape(shapes.sm),
                            border = BorderStroke(1.dp, c.success.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Confirmed",
                                    tint = c.success,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = string("analytics_collection_approved"),
                                    fontSize = 10.sp,
                                    color = c.success,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
