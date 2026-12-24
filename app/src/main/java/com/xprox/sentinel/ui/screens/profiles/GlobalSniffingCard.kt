package com.xprox.sentinel.ui.screens.profiles

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelCheckbox
import com.xprox.sentinel.ui.designsystem.components.SentinelSwitch
import com.xprox.sentinel.ui.designsystem.components.SentinelToggleRow
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
internal fun GlobalSniffingCard(
    context: Context,
    isRu: Boolean,
    onConfigChanged: () -> Unit
) {
    val c = SentinelTheme.colors

    var sniffingEnabled by remember { mutableStateOf(XrayProfilePersistence.loadSniffingEnabled(context)) }
    var sniffHttp by remember { mutableStateOf(XrayProfilePersistence.loadSniffHttp(context)) }
    var sniffTls by remember { mutableStateOf(XrayProfilePersistence.loadSniffTls(context)) }
    var sniffQuic by remember { mutableStateOf(XrayProfilePersistence.loadSniffQuic(context)) }
    var sniffRouteOnly by remember { mutableStateOf(XrayProfilePersistence.loadSniffRouteOnly(context)) }

    SentinelCard(
        modifier = Modifier.fillMaxWidth(),
        isHighlighted = sniffingEnabled,
        highlightColor = c.primary,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                ) {
                    SentinelBadge(
                        text = "GLOBAL INBOUND SNIFFING",
                        tone = SentinelTone.Primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isRu) "Сниффинг маршрутизации (Global Sniffing)" else "Global Routing Sniffing",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isRu) {
                            "Глобальный извлекатель доменов (SNI/Host) для ВСЕХ входящих подключений (TUN, SOCKS5, Hotspot)"
                        } else {
                            "Sniffs domains (SNI/Host) globally for ALL inbounds (TUN, SOCKS5, Hotspot)"
                        },
                        fontSize = 11.sp,
                        color = c.textSecondary,
                        lineHeight = 15.sp
                    )
                }
                SentinelSwitch(
                    checked = sniffingEnabled,
                    accentColor = c.primary,
                    onCheckedChange = {
                        sniffingEnabled = it
                        XrayProfilePersistence.saveSniffingEnabled(context, it)
                        onConfigChanged()
                    }
                )
            }

            if (sniffingEnabled) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = c.border)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = if (isRu) "ПРОТОКОЛЫ ПЕРЕХВАТА:" else "INTERCEPT PROTOCOLS:",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.primary,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(8.dp))

                SniffProtocolRow("HTTP (Host)", sniffHttp) {
                    sniffHttp = it
                    XrayProfilePersistence.saveSniffHttp(context, it)
                    onConfigChanged()
                }
                SniffProtocolRow("TLS (HTTPS SNI)", sniffTls) {
                    sniffTls = it
                    XrayProfilePersistence.saveSniffTls(context, it)
                    onConfigChanged()
                }
                SniffProtocolRow("QUIC (HTTP/3)", sniffQuic) {
                    sniffQuic = it
                    XrayProfilePersistence.saveSniffQuic(context, it)
                    onConfigChanged()
                }

                Spacer(modifier = Modifier.height(8.dp))
                HorizontalDivider(color = c.border)
                Spacer(modifier = Modifier.height(8.dp))

                SentinelToggleRow(
                    title = if (isRu) "Только для маршрутизации (Route Only)" else "Route Only Mode",
                    subtitle = if (isRu) "Не перезаписывает целевой IP-адрес клиента" else "Does not override client destination IP",
                    checked = sniffRouteOnly,
                    accentColor = c.primary,
                    onCheckedChange = {
                        sniffRouteOnly = it
                        XrayProfilePersistence.saveSniffRouteOnly(context, it)
                        onConfigChanged()
                    }
                )
            }
        }
    }
}

@Composable
private fun SniffProtocolRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = SentinelTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, fontSize = 12.sp, color = c.textPrimary)
        SentinelCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            accentColor = c.primary
        )
    }
}
