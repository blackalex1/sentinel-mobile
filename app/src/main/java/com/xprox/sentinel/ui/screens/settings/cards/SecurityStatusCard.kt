package com.xprox.sentinel.ui.screens.settings.cards
import com.xprox.sentinel.config.model.LocalProxyCredentials

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun SecurityStatusCard(
    isRunning: Boolean,
    credentials: LocalProxyCredentials?,
    publicIp: String? = null
) {
    val c = SentinelTheme.colors

    SentinelCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(10.dp),
                shape = CircleShape,
                color = if (isRunning) c.success else c.danger
            ) {}
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = if (isRunning) string("vpn_protection_enabled") else string("insecure_connection"),
                fontSize = 14.sp,
                color = c.textPrimary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
