package com.xprox.sentinel.ui.screens.settings.cards.lansharing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LanSharingProxyUrlsBox(
    context: Context,
    isVpnActive: Boolean,
    activeTetherIps: List<String>,
    isHttpEnabled: Boolean,
    isSocksEnabled: Boolean,
    isAuthEnabled: Boolean,
    displayUsername: String,
    displayPassword: String,
    displayHttpPort: Int,
    displaySocksPort: Int
) {
    if (!isVpnActive || activeTetherIps.isEmpty() || (!isHttpEnabled && !isSocksEnabled)) return

    val c = SentinelTheme.colors
    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val firstIp = activeTetherIps.firstOrNull() ?: "192.168.43.1"

    val socksProxyUrl = if (isAuthEnabled) {
        "socks5://${displayUsername}:${displayPassword}@$firstIp:$displaySocksPort#Sentinel-Hotspot"
    } else {
        "socks5://$firstIp:$displaySocksPort#Sentinel-Hotspot"
    }

    val httpProxyUrl = if (isAuthEnabled) {
        "http://${displayUsername}:${displayPassword}@$firstIp:$displayHttpPort"
    } else {
        "http://$firstIp:$displayHttpPort"
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (isSocksEnabled) {
            LanProxyUrlItemCard(
                context = context,
                clipboard = sysClipboard,
                title = string("lan_socks_title"),
                titleColor = c.secondary,
                urlTextColor = c.textPrimary,
                borderColor = c.secondary.copy(alpha = 0.4f),
                url = socksProxyUrl,
                copiedMsgRu = "SOCKS5 ссылка скопирована!",
                copiedMsgEn = "SOCKS5 URL copied!"
            )
        }

        if (isSocksEnabled && isHttpEnabled) {
            Spacer(modifier = Modifier.height(8.dp))
        }

        if (isHttpEnabled) {
            LanProxyUrlItemCard(
                context = context,
                clipboard = sysClipboard,
                title = string("lan_http_title"),
                titleColor = c.textPrimary,
                urlTextColor = c.secondary,
                borderColor = c.border,
                url = httpProxyUrl,
                copiedMsgRu = "HTTP ссылка скопирована!",
                copiedMsgEn = "HTTP URL copied!"
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun LanProxyUrlItemCard(
    context: Context,
    clipboard: ClipboardManager?,
    title: String,
    titleColor: androidx.compose.ui.graphics.Color,
    urlTextColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
    url: String,
    copiedMsgRu: String,
    copiedMsgEn: String
) {
    val c = SentinelTheme.colors
    val isRu = LanguageManager.currentLanguage.value.code == "ru"

    fun copyUrl() {
        clipboard?.setPrimaryClip(ClipData.newPlainText("Proxy URL", url))
        Toast.makeText(context, if (isRu) copiedMsgRu else copiedMsgEn, Toast.LENGTH_SHORT).show()
    }

    Surface(
        color = c.bgMain,
        shape = RoundedCornerShape(SentinelTheme.shapes.md),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = titleColor)
                    Text(
                        text = string("lan_proxy_url_desc"),
                        fontSize = 8.sp,
                        color = c.textMuted,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = string("btn_share"),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.secondary,
                        modifier = Modifier.clickable {
                            try {
                                val sendIntent = Intent().apply {
                                    action = Intent.ACTION_SEND
                                    putExtra(Intent.EXTRA_TEXT, url)
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(sendIntent, null))
                            } catch (e: Exception) {
                                Toast.makeText(context, e.message ?: "Error sharing", Toast.LENGTH_SHORT).show()
                            }
                        }
                    )
                    Text(
                        text = string("btn_copy"),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.secondary,
                        modifier = Modifier.clickable { copyUrl() }
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = url,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = urlTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { copyUrl() }
            )
        }
    }
}
