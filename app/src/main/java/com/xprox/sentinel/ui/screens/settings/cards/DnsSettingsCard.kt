package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.launch

private enum class DnsPreset(
    val title: String,
    val subtitleRu: String,
    val subtitleEn: String,
    val icon: ImageVector,
    val servers: List<String>
) {
    CLOUDFLARE(
        title = "Cloudflare",
        subtitleRu = "Быстрый 1.1.1.1 DoH",
        subtitleEn = "Fast 1.1.1.1 DoH",
        icon = Icons.Default.Security,
        servers = listOf("https://cloudflare-dns.com/dns-query", "1.1.1.1", "1.0.0.1")
    ),
    GOOGLE(
        title = "Google DNS",
        subtitleRu = "Надёжный 8.8.8.8 DoH",
        subtitleEn = "Reliable 8.8.8.8 DoH",
        icon = Icons.Default.Public,
        servers = listOf("https://dns.google/dns-query", "8.8.8.8", "8.8.4.4")
    ),
    ADGUARD(
        title = "AdGuard DNS",
        subtitleRu = "Блокировка рекламы",
        subtitleEn = "Ad & Tracker blocking",
        icon = Icons.Default.Lock,
        servers = listOf("https://dns.adguard-dns.com/dns-query", "94.140.14.14", "94.140.15.15")
    ),
    CUSTOM(
        title = "Свой DNS",
        subtitleRu = "Ручная настройка",
        subtitleEn = "Custom configuration",
        icon = Icons.Default.Settings,
        servers = emptyList()
    )
}

@Composable
fun DnsSettingsCard(context: Context) {
    val c = SentinelTheme.colors
    val coroutineScope = rememberCoroutineScope()
    val isVpnActive by VpnManagerService.isRunningFlow.collectAsState()
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    val currentServers = remember { XrayProfilePersistence.loadDnsServers(context) }
    val initialPreset = remember(currentServers) {
        when {
            currentServers == DnsPreset.CLOUDFLARE.servers ||
                currentServers == listOf("https://1.1.1.1/dns-query", "1.1.1.1", "1.0.0.1") ||
                currentServers == listOf("https://1.1.1.1/dns-query", "8.8.8.8", "1.1.1.1") -> DnsPreset.CLOUDFLARE
            currentServers == DnsPreset.GOOGLE.servers -> DnsPreset.GOOGLE
            currentServers == DnsPreset.ADGUARD.servers -> DnsPreset.ADGUARD
            else -> DnsPreset.CUSTOM
        }
    }

    var selectedPreset by remember { mutableStateOf(initialPreset) }
    var customServersInput by remember {
        mutableStateOf(if (initialPreset == DnsPreset.CUSTOM) currentServers.joinToString(", ") else "")
    }

    SentinelCard {
        SentinelSectionHeader(
            title = if (isRu) "НАСТРОЙКИ DNS-СЕРВЕРА" else "DNS SERVER CONFIGURATION",
            subtitle = if (isRu) {
                "Шифрование DNS-запросов (DoH) для защиты от перехвата и утечек провайдеру"
            } else {
                "Encrypted DNS queries (DoH) to prevent snooping and ISP leaks"
            },
            icon = Icons.Default.Security,
            accentColor = c.primary
        )

        Spacer(modifier = Modifier.height(14.dp))

        val presets = DnsPreset.entries
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (rowIndex in 0 until 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (colIndex in 0 until 2) {
                        val preset = presets[rowIndex * 2 + colIndex]
                        val isSelected = selectedPreset == preset

                        val cardBg by animateColorAsState(
                            targetValue = if (isSelected) c.primary.copy(alpha = 0.16f) else c.bgSurfaceElevated,
                            animationSpec = tween(200),
                            label = "dnsPresetBg"
                        )
                        val borderColor by animateColorAsState(
                            targetValue = if (isSelected) c.primary else c.border,
                            animationSpec = tween(200),
                            label = "dnsPresetBorder"
                        )
                        val presetShape = RoundedCornerShape(SentinelTheme.shapes.inputRadius)

                        Surface(
                            shape = presetShape,
                            color = cardBg,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp)
                                .clip(presetShape)
                                .clickable { selectedPreset = preset }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = preset.icon,
                                    contentDescription = null,
                                    tint = if (isSelected) c.secondary else c.textMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (preset == DnsPreset.CUSTOM && !isRu) "Custom" else preset.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) c.textPrimary else c.textMuted,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (isRu) preset.subtitleRu else preset.subtitleEn,
                                        fontSize = 9.5.sp,
                                        color = c.textMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (selectedPreset != DnsPreset.CUSTOM) {
            Surface(
                color = c.bgSurfaceElevated,
                shape = RoundedCornerShape(SentinelTheme.shapes.inputRadius),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isRu) "АКТИВНЫЕ РЕЗОЛВЕРЫ" else "ACTIVE RESOLVERS",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.textPrimary,
                            fontFamily = FontFamily.Monospace
                        )
                        SentinelBadge(text = "ENCRYPTED DOH", tone = SentinelTone.Success)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    selectedPreset.servers.forEach { server ->
                        val isDoh = server.startsWith("https://")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.5.dp)
                        ) {
                            SentinelBadge(
                                text = if (isDoh) "DOH" else "UDP",
                                tone = if (isDoh) SentinelTone.Primary else SentinelTone.Neutral
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = server,
                                fontSize = 11.sp,
                                color = if (isDoh) c.secondary else c.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = if (isDoh) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        } else {
            SentinelTextField(
                value = customServersInput,
                onValueChange = { customServersInput = it },
                label = if (isRu) "Список серверов (через запятую)" else "Servers list (comma-separated)",
                placeholder = "https://dns.google/dns-query, 8.8.8.8",
                useMonospace = true
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            color = c.bgSurfaceElevated.copy(alpha = 0.7f),
            shape = RoundedCornerShape(SentinelTheme.shapes.sm),
            border = BorderStroke(1.dp, c.border.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = c.secondary,
                    modifier = Modifier.size(15.dp).padding(top = 1.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isRu) {
                        "Настройки DNS применяются в ядре Sentinel-Core. При изменении активный VPN туннель перезапустится автоматически."
                    } else {
                        "DNS configurations are applied via Sentinel-Core. Active VPN tunnel will restart automatically on apply."
                    },
                    fontSize = 10.5.sp,
                    color = c.textMuted,
                    lineHeight = 14.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        SentinelButton(
            text = if (isRu) "СОХРАНИТЬ И ПРИМЕНИТЬ" else "SAVE & APPLY",
            onClick = {
                val serversToSave = when (selectedPreset) {
                    DnsPreset.CLOUDFLARE -> DnsPreset.CLOUDFLARE.servers
                    DnsPreset.GOOGLE -> DnsPreset.GOOGLE.servers
                    DnsPreset.ADGUARD -> DnsPreset.ADGUARD.servers
                    DnsPreset.CUSTOM -> customServersInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                }
                if (serversToSave.isEmpty()) {
                    Toast.makeText(
                        context,
                        if (isRu) "Пожалуйста, укажите корректные DNS-адреса" else "Please specify valid DNS addresses",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    XrayProfilePersistence.saveDnsServers(context, serversToSave)
                    Toast.makeText(
                        context,
                        if (isRu) "Настройки DNS сохранены!" else "DNS configuration saved!",
                        Toast.LENGTH_SHORT
                    ).show()
                    if (isVpnActive) {
                        coroutineScope.launch {
                            VpnServiceController.restartIfActiveAsync(context, delayMs = 800L)
                            Toast.makeText(
                                context,
                                if (isRu) "Перезапуск туннеля для применения настроек..." else "Restarting tunnel to apply settings...",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            },
            variant = SentinelButtonVariant.Primary,
            leadingIcon = Icons.Default.Check,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
