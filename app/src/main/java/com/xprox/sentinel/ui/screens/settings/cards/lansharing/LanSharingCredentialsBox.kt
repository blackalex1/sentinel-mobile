package com.xprox.sentinel.ui.screens.settings.cards.lansharing

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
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
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LanSharingCredentialsBox(
    context: Context,
    isAuthEnabled: Boolean,
    isRandomizeEnabled: Boolean,
    displayUsername: String,
    displayPassword: String,
    onRegenerateClick: () -> Unit
) {
    if (!isAuthEnabled) return

    val c = SentinelTheme.colors
    val isRu = LanguageManager.currentLanguage.value.code == "ru"
    var isPasswordVisible by remember { mutableStateOf(false) }
    val sysClipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    Surface(
        color = c.bgMain,
        shape = RoundedCornerShape(SentinelTheme.shapes.md),
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (!isRandomizeEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = if (isRu) "СГЕНЕРИРОВАТЬ НОВЫЕ ДАННЫЕ" else "REGENERATE NEW DATA",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = c.secondary,
                        modifier = Modifier.clickable {
                            onRegenerateClick()
                            Toast.makeText(
                                context,
                                if (isRu) "Новые данные сгенерированы!" else "New credentials generated!",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = string("lan_username"), fontSize = 10.sp, color = c.textMuted)
                        Text(
                            text = string("btn_copy"),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = c.secondary,
                            modifier = Modifier.clickable {
                                sysClipboard?.setPrimaryClip(ClipData.newPlainText("Username", displayUsername))
                                Toast.makeText(context, if (isRu) "Логин скопирован" else "Username copied", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = displayUsername,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                        modifier = Modifier.clickable {
                            sysClipboard?.setPrimaryClip(ClipData.newPlainText("Username", displayUsername))
                            Toast.makeText(context, if (isRu) "Логин скопирован" else "Username copied", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                HorizontalDivider(color = c.border.copy(alpha = 0.4f), thickness = 0.5.dp)

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = string("lan_password"), fontSize = 10.sp, color = c.textMuted)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isPasswordVisible) string("btn_hide") else string("btn_show"),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.secondary,
                                modifier = Modifier.clickable { isPasswordVisible = !isPasswordVisible }
                            )
                            Text(
                                text = string("btn_copy"),
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = c.secondary,
                                modifier = Modifier.clickable {
                                    sysClipboard?.setPrimaryClip(ClipData.newPlainText("Password", displayPassword))
                                    Toast.makeText(context, if (isRu) "Пароль скопирован" else "Password copied", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    val displayPassText = if (isPasswordVisible) displayPassword else "•".repeat(displayPassword.length)
                    Text(
                        text = displayPassText,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = c.textPrimary,
                        modifier = Modifier.clickable { isPasswordVisible = !isPasswordVisible }
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
}
