package com.xprox.sentinel.ui.components.serverprofile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.string
import com.xprox.sentinel.theme.CyberCyan
import com.xprox.sentinel.theme.SecureGreen
import com.xprox.sentinel.theme.TextGray
import com.xprox.sentinel.theme.TextSecondary
import java.util.UUID

@Composable
internal fun DirectModeBanner(isRu: Boolean) {
    Surface(
        color = SecureGreen.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SecureGreen.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = SecureGreen,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = if (isRu) {
                    "Режим DIRECT направляет трафик напрямую без удалённого прокси-сервера, сохраняя локальный аудит и фильтрацию."
                } else {
                    "DIRECT mode routes traffic directly without a remote proxy server while keeping local traffic auditing and filtering active."
                },
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
internal fun ProfileAuthSection(
    state: ServerProfileFormState,
    isRu: Boolean
) {
    val addressInvalid = state.showValidationErrors && state.address.isBlank()
    val parsedPort = state.portStr.toIntOrNull()
    val portInvalid = state.showValidationErrors && (parsedPort == null || parsedPort !in 1..65535)
    val cap = state.capability

    val passwordVisualTransformation =
        if (state.passwordVisible) VisualTransformation.None else PasswordVisualTransformation()

    val togglePasswordVisibility: @Composable () -> Unit = {
        IconButton(onClick = { state.passwordVisible = !state.passwordVisible }) {
            Icon(
                imageVector = if (state.passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = null,
                tint = TextGray,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    ProfileSectionCard(
        title = if (isRu) "Сервер и Авторизация" else "Server & Authentication",
        icon = Icons.Default.Public,
        accentColor = CyberCyan
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SentinelTextField(
                value = state.address,
                onValueChange = { state.address = it },
                label = ProfileSchemaAdapter.labelFor(cap, "host", string("server_host")),
                placeholder = ProfileSchemaAdapter.placeholderFor(cap, "host", "example.com"),
                isError = addressInvalid,
                errorText = if (isRu) "Укажите адрес" else "Host required",
                accentColor = CyberCyan,
                useMonospace = true,
                modifier = Modifier.weight(0.67f)
            )

            SentinelTextField(
                value = state.portStr,
                onValueChange = { input ->
                    state.portStr = input.filter { it.isDigit() }.take(5)
                },
                label = ProfileSchemaAdapter.labelFor(cap, "port", string("server_port")),
                placeholder = "443",
                isError = portInvalid,
                errorText = "1..65535",
                accentColor = CyberCyan,
                useMonospace = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(0.33f)
            )
        }

        when {
            state.isVless || state.isVmess -> {
                SentinelTextField(
                    value = state.uuid,
                    onValueChange = { state.uuid = it },
                    label = ProfileSchemaAdapter.labelFor(cap, "uuid", string("vless_uuid")),
                    placeholder = "00000000-0000-0000-0000-000000000000",
                    accentColor = CyberCyan,
                    useMonospace = true,
                    trailingIcon = {
                        IconButton(onClick = { state.uuid = UUID.randomUUID().toString() }) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "Generate UUID",
                                tint = CyberCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
            }

            state.isShadowsocks -> {
                SentinelDropdownField(
                    label = ProfileSchemaAdapter.labelFor(
                        cap,
                        "method",
                        if (isRu) "Метод шифрования" else "Cipher Method"
                    ),
                    selectedValue = state.ssCipher,
                    options = state.ssCipherOptions,
                    onSelect = { state.ssCipher = it },
                    icon = Icons.Default.Lock,
                    accentColor = SecureGreen
                )

                SentinelTextField(
                    value = state.password,
                    onValueChange = { state.password = it },
                    label = ProfileSchemaAdapter.labelFor(
                        cap,
                        "password",
                        if (isRu) "Пароль / Ключ" else "Password / Key"
                    ),
                    placeholder = "Base64 Key or Password",
                    accentColor = SecureGreen,
                    useMonospace = true,
                    visualTransformation = passwordVisualTransformation,
                    trailingIcon = togglePasswordVisibility
                )
            }

            state.isSocks -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SentinelTextField(
                        value = state.username,
                        onValueChange = { state.username = it },
                        label = ProfileSchemaAdapter.labelFor(
                            cap,
                            "user",
                            if (isRu) "Логин (опц.)" else "Username (opt.)"
                        ),
                        accentColor = CyberCyan,
                        modifier = Modifier.weight(1f)
                    )
                    SentinelTextField(
                        value = state.password,
                        onValueChange = { state.password = it },
                        label = ProfileSchemaAdapter.labelFor(
                            cap,
                            "pass",
                            if (isRu) "Пароль (опц.)" else "Password (opt.)"
                        ),
                        accentColor = CyberCyan,
                        visualTransformation = passwordVisualTransformation,
                        trailingIcon = togglePasswordVisibility,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            else -> {
                SentinelTextField(
                    value = state.password,
                    onValueChange = { state.password = it },
                    label = if (state.isHysteria2) {
                        ProfileSchemaAdapter.labelFor(
                            cap,
                            "password",
                            if (isRu) "Пароль / Auth Token" else "Password / Auth Token"
                        )
                    } else {
                        ProfileSchemaAdapter.labelFor(
                            cap,
                            "password",
                            if (isRu) "Пароль Trojan" else "Trojan Password"
                        )
                    },
                    accentColor = state.protoColor,
                    useMonospace = true,
                    visualTransformation = passwordVisualTransformation,
                    trailingIcon = togglePasswordVisibility
                )
            }
        }

        if (state.isVless) {
            VlessSpecificFields(
                flow = state.flow,
                onFlowChange = { state.flow = it },
                encryption = state.encryption,
                onEncryptionChange = { state.encryption = it },
                capability = cap,
                activeEngine = state.activeEngine,
                formValues = state.formValues,
                isRu = isRu
            )
        }
    }
}
