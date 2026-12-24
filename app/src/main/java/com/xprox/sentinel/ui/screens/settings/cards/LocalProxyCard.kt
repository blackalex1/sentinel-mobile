package com.xprox.sentinel.ui.screens.settings.cards

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController
import com.xprox.sentinel.ui.screens.settings.cards.localproxy.LocalProxyCredentialsBox
import com.xprox.sentinel.ui.screens.settings.cards.localproxy.LocalProxyRandomizeRow
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.launch

@Composable
fun LocalProxyCard(context: Context) {
    var isRandomizeEnabled by remember { mutableStateOf(XrayProfilePersistence.loadLocalProxyRandomize(context)) }
    var refreshTrigger by remember { mutableIntStateOf(0) }

    val isVpnActive by VpnManagerService.isRunningFlow.collectAsState()
    val activeCredentials by VpnManagerService.activeCredentials.collectAsState()
    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val coroutineScope = rememberCoroutineScope()
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val c = SentinelTheme.colors

    val displayUsername = remember(isVpnActive, activeCredentials, isRandomizeEnabled, refreshTrigger) {
        when {
            isVpnActive && activeCredentials != null -> activeCredentials!!.username
            isRandomizeEnabled -> "sentinel_random"
            else -> XrayProfilePersistence.loadLocalProxyUsername(context)
        }
    }

    val displayPassword = remember(isVpnActive, activeCredentials, isRandomizeEnabled, refreshTrigger) {
        when {
            isVpnActive && activeCredentials != null -> activeCredentials!!.token
            isRandomizeEnabled -> "••••••••"
            else -> XrayProfilePersistence.loadLocalProxyPassword(context)
        }
    }

    val displayPort = remember(isVpnActive, activeCredentials, isRandomizeEnabled, refreshTrigger) {
        when {
            isVpnActive && activeCredentials != null -> activeCredentials!!.port
            isRandomizeEnabled -> 0
            else -> XrayProfilePersistence.loadLocalProxyPort(context)
        }
    }

    fun triggerRestart(ctx: Context) {
        if (!isVpnActive) return
        coroutineScope.launch {
            VpnServiceController.restartIfActiveAsync(ctx, delayMs = 800L)
            Toast.makeText(
                ctx,
                if (isRu) "Перезапуск туннеля для применения настроек..." else "Restarting tunnel to apply settings...",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun regenerateCredentials(ctx: Context) {
        val httpPort = XrayProfilePersistence.loadLanSharingHttpPort(ctx)
        val socksPort = XrayProfilePersistence.loadLanSharingSocksPort(ctx)
        var localPort = XrayConfigManager.findRandomOpenPort()
        while (localPort == httpPort || localPort == socksPort) {
            localPort = XrayConfigManager.findRandomOpenPort()
        }
        val newCreds = XrayConfigManager.generateSecureCredentials()
        XrayProfilePersistence.saveLocalProxyPort(ctx, localPort)
        XrayProfilePersistence.saveLocalProxyUsername(ctx, newCreds.username)
        XrayProfilePersistence.saveLocalProxyPassword(ctx, newCreds.token)
        refreshTrigger++
        triggerRestart(ctx)
    }

    SentinelCard(
        isHighlighted = !isRandomizeEnabled,
        highlightColor = c.secondary
    ) {
        Column {
            SentinelSectionHeader(
                title = if (isRu) "ЛОКАЛЬНАЯ ЗАЩИТА (SOCKS5)" else "LOCAL PROTECTION (SOCKS5)",
                subtitle = if (isRu) "Защита локального туннеля от перехвата другими приложениями" else "Protects the local tunnel from hijacking by other applications",
                accentColor = c.textPrimary
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = c.border, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(12.dp))

            LocalProxyRandomizeRow(
                isRandomizeEnabled = isRandomizeEnabled,
                onCheckedChange = { checked ->
                    isRandomizeEnabled = checked
                    XrayProfilePersistence.saveLocalProxyRandomize(context, checked)
                    triggerRestart(context)
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            LocalProxyCredentialsBox(
                isRandomizeEnabled = isRandomizeEnabled,
                isVpnActive = isVpnActive,
                displayUsername = displayUsername,
                displayPassword = displayPassword,
                displayPort = displayPort,
                onRegenerate = {
                    regenerateCredentials(context)
                    Toast.makeText(
                        context,
                        if (isRu) "Локальные данные обновлены!" else "Local credentials regenerated!",
                        Toast.LENGTH_SHORT
                    ).show()
                },
                onCopy = { text, successMsg ->
                    sysClipboard?.setPrimaryClip(ClipData.newPlainText("Credentials", text))
                    Toast.makeText(context, successMsg, Toast.LENGTH_SHORT).show()
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = c.bgMain,
                shape = RoundedCornerShape(SentinelTheme.shapes.sm),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isRu) {
                        "По умолчанию локальный прокси меняет порт и пароль на случайные при каждом подключении (рекомендуется для защиты). Отключение рандомизации позволяет зафиксировать данные для удобства отладки."
                    } else {
                        "By default, the local SOCKS5 proxy randomizes its port and token on every connection (recommended for maximum security). Disabling randomization allows you to use a static, persistent set of credentials."
                    },
                    fontSize = 10.sp,
                    color = c.textMuted,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}
