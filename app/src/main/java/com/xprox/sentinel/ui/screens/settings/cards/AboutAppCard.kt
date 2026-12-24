package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.BuildConfig
import com.xprox.sentinel.core.BundledXrayInfo
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun AboutAppCard() {
    val context = LocalContext.current
    val repoUrl = "https://github.com/blackalex1/sentinel-mobile"
    val c = SentinelTheme.colors

    SentinelCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = "Info",
                tint = c.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Sentinel Mobile v${BuildConfig.VERSION_NAME}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Sentinel-Core v${SentinelCore.getEngineVersion()} • Xray ${BundledXrayInfo.VERSION} • API 29+",
                    fontSize = 11.sp,
                    color = c.textMuted,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(SentinelTheme.shapes.xs))
                        .clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repoUrl)))
                        }
                ) {
                    Text(
                        text = "repo: ",
                        fontSize = 11.sp,
                        color = c.textMuted,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "blackalex1/sentinel-mobile",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.secondary,
                        fontFamily = FontFamily.Monospace,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }
        }
    }
}
