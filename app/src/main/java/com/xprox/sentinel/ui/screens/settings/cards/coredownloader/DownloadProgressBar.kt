package com.xprox.sentinel.ui.screens.settings.cards.coredownloader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun DownloadProgressBar(
    downloadStatusText: String,
    downloadProgress: Float,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(16.dp))
        LinearProgressIndicator(
            progress = { downloadProgress },
            color = c.secondary,
            trackColor = c.border,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "$downloadStatusText ${(downloadProgress * 100).toInt()}%",
            fontSize = 11.sp,
            color = c.secondary,
            fontWeight = FontWeight.SemiBold
        )
    }
}
