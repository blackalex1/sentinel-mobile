package com.xprox.sentinel.ui.screens.settings.cards.lansharing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LanSharingActiveIpsBox(
    context: Context,
    isVpnActive: Boolean,
    activeTetherIps: List<String>
) {
    if (!isVpnActive || activeTetherIps.isEmpty()) return

    val c = SentinelTheme.colors
    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    Surface(
        color = c.bgMain,
        shape = RoundedCornerShape(SentinelTheme.shapes.sm),
        border = BorderStroke(1.dp, c.secondary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(text = string("active_hotspot_ips"), fontSize = 10.sp, color = c.textMuted)
            Spacer(modifier = Modifier.height(4.dp))
            activeTetherIps.forEach { ip ->
                Text(
                    text = "•  $ip",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = c.textPrimary,
                    modifier = Modifier.clickable {
                        sysClipboard?.setPrimaryClip(ClipData.newPlainText("IP", ip))
                        Toast.makeText(context, ip, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
}
