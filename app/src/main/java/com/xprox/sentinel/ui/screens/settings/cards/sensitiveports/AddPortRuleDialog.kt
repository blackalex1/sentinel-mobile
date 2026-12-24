package com.xprox.sentinel.ui.screens.settings.cards.sensitiveports

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelDialog
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun AddPortRuleDialog(
    onDismiss: () -> Unit,
    onConfirm: (port: Int, service: String) -> Unit
) {
    val context = LocalContext.current
    val c = SentinelTheme.colors
    var inputPort by remember { mutableStateOf("") }
    var inputService by remember { mutableStateOf("") }
    val isRu = LanguageManager.currentLanguage.value.code == "ru"

    val dismissClean = {
        inputPort = ""
        inputService = ""
        onDismiss()
    }

    SentinelDialog(
        onDismissRequest = dismissClean,
        accentColor = c.secondary
    ) {
        Text(
            text = if (isRu) "ДОБАВИТЬ ПОРТ" else "ADD PORT",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = c.secondary
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SentinelTextField(
                value = inputPort,
                onValueChange = { inputPort = it.filter { char -> char.isDigit() } },
                label = if (isRu) "Номер порта" else "Port Number",
                accentColor = c.secondary,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                useMonospace = true
            )
            SentinelTextField(
                value = inputService,
                onValueChange = { inputService = it },
                label = if (isRu) "Описание / Сервис" else "Description / Service",
                accentColor = c.secondary
            )
        }
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SentinelButton(
                text = if (isRu) "Отмена" else "Cancel",
                onClick = dismissClean,
                variant = SentinelButtonVariant.Ghost,
                modifier = Modifier.weight(1f)
            )
            SentinelButton(
                text = if (isRu) "Добавить" else "Add",
                onClick = {
                    val portNum = inputPort.toIntOrNull()
                    if (portNum != null && portNum in 1..65535) {
                        val serviceName = inputService.trim().ifEmpty { "Custom Port" }
                        onConfirm(portNum, serviceName)
                    } else {
                        Toast.makeText(
                            context,
                            if (isRu) "Введите корректный порт (1-65535)" else "Enter a valid port (1-65535)",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                },
                variant = SentinelButtonVariant.Primary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
