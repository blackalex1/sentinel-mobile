package com.xprox.sentinel.ui.components
import com.xprox.sentinel.config.model.ServerProfile

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.data.LanguageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.components.serverprofile.DirectModeBanner
import com.xprox.sentinel.ui.components.serverprofile.ProfileAuthSection
import com.xprox.sentinel.ui.components.serverprofile.ProfileSchemaAdapter
import com.xprox.sentinel.ui.components.serverprofile.ProfileSectionCard
import com.xprox.sentinel.ui.components.serverprofile.ProfileTransportSection
import com.xprox.sentinel.ui.components.serverprofile.RealitySpecificFields
import com.xprox.sentinel.ui.components.serverprofile.ServerProfileFormState
import com.xprox.sentinel.ui.components.serverprofile.TlsRealitySettingsFields
import com.xprox.sentinel.ui.components.serverprofile.rememberServerProfileFormState
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelDropdownField
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun ServerProfileDialog(
    profile: ServerProfile?,
    onDismiss: () -> Unit,
    onConfirm: (ServerProfile) -> Unit
) {
    val c = SentinelTheme.colors
    val currentLang by LanguageManager.currentLanguage.collectAsState()
    val isRu = currentLang.code == "ru"
    val schema = remember(currentLang.code) { ProfileSchemaAdapter.loadSchema(currentLang.code) }
    val state = rememberServerProfileFormState(profile = profile, schema = schema, isRu = isRu)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        SentinelCard(
            highlightColor = state.protoColor,
            isHighlighted = true,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 720.dp)
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DialogHeaderBar(state = state, isEditing = profile != null, onDismiss = onDismiss)
                HorizontalDivider(color = c.border, thickness = 1.dp)

                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    ProfileSectionCard(
                        title = if (isRu) "Профиль и Протокол" else "Profile & Protocol",
                        icon = Icons.Default.Dns,
                        accentColor = state.protoColor,
                        badgeText = state.type.uppercase()
                    ) {
                        SentinelTextField(
                            value = state.name,
                            onValueChange = { state.name = it },
                            label = string("profile_name"),
                            placeholder = if (isRu) "Например: Мой сервер" else "e.g. My Server",
                            accentColor = state.protoColor
                        )

                        SentinelDropdownField(
                            label = if (isRu) "Протокол" else "Protocol",
                            selectedValue = state.type.uppercase(),
                            options = state.protocolOptions,
                            onSelect = state::selectProtocol,
                            icon = Icons.Default.Hub,
                            accentColor = state.protoColor
                        )
                    }

                    if (state.isDirect) {
                        DirectModeBanner(isRu = isRu)
                    } else {
                        ProfileAuthSection(state = state, isRu = isRu)
                        ProfileTransportSection(state = state, isRu = isRu)
                        ProfileSecuritySection(state = state, isRu = isRu)
                    }
                }

                HorizontalDivider(color = c.border, thickness = 1.dp)
                DialogFooterBar(
                    onDismiss = onDismiss,
                    onSave = { state.buildServerProfileOrNull()?.let(onConfirm) }
                )
            }
        }
    }
}

@Composable
private fun DialogHeaderBar(
    state: ServerProfileFormState,
    isEditing: Boolean,
    onDismiss: () -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bgSurfaceElevated.copy(alpha = 0.7f))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(shapes.sm))
                    .background(state.protoColor.copy(alpha = 0.16f))
                    .border(1.dp, state.protoColor.copy(alpha = 0.45f), RoundedCornerShape(shapes.sm)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isDirect) Icons.Default.Shield else Icons.Default.Tune,
                    contentDescription = null,
                    tint = state.protoColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (!isEditing) string("profile_dialog_add_title") else string("profile_dialog_edit_title"),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    color = state.protoColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(shapes.badgeRadius),
                    border = BorderStroke(0.7.dp, state.protoColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = state.summaryBadge,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = state.protoColor,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = string("cancel"),
                tint = c.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ProfileSecuritySection(
    state: ServerProfileFormState,
    isRu: Boolean
) {
    if (state.isShadowsocks || state.isSocks) return

    val c = SentinelTheme.colors
    val cap = state.capability
    val activeEngine = state.activeEngine
    val formValues = state.formValues
    val secLower = if (state.isHysteria2) "tls" else state.security.lowercase()
    val isTlsOrReality = secLower == "tls" || secLower == "reality"

    ProfileSectionCard(
        title = if (isRu) "Безопасность и Шифрование" else "Security & Encryption",
        icon = Icons.Default.Security,
        accentColor = c.primary,
        badgeText = secLower.uppercase()
    ) {
        if (!state.isHysteria2) {
            SentinelDropdownField(
                label = ProfileSchemaAdapter.labelFor(cap, "security", string("security_label")),
                selectedValue = secLower,
                options = state.securityOptions,
                onSelect = { state.security = it },
                icon = Icons.Default.Lock,
                accentColor = c.primary
            )
        }

        if (isTlsOrReality) {
            SentinelTextField(
                value = state.sni,
                onValueChange = { state.sni = it },
                label = ProfileSchemaAdapter.labelFor(cap, "sni", string("sni_label")),
                placeholder = ProfileSchemaAdapter.placeholderFor(cap, "sni", "www.microsoft.com"),
                accentColor = c.primary,
                useMonospace = true
            )

            val schemaEngine = if (state.isHysteria2) "xray-core" else activeEngine
            val allowPinnedSha256 = secLower == "tls" &&
                ProfileSchemaAdapter.isFieldVisible(cap, "pinnedPeerCertSha256", schemaEngine, formValues)

            TlsRealitySettingsFields(
                fp = state.fp,
                onFpChange = { state.fp = it },
                alpn = state.alpn,
                onAlpnChange = { state.alpn = it },
                allowInsecure = state.allowInsecure,
                onAllowInsecureChange = { state.allowInsecure = it },
                capability = cap,
                activeEngine = activeEngine,
                formValues = formValues,
                isRu = isRu,
                showFingerprint = !state.isHysteria2 && ProfileSchemaAdapter.isFieldVisible(cap, "fingerprint", activeEngine, formValues),
                showAlpn = secLower == "tls" || state.alpn.isNotBlank(),
                showAllowInsecure = ProfileSchemaAdapter.isFieldVisible(cap, "allowInsecure", schemaEngine, formValues)
            )

            if (state.allowInsecure && state.pinnedPeerCertSha256.isBlank() && secLower == "tls") {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = c.warning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, c.warning.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (isRu) {
                            "Обнаружен устаревший флаг allowInsecure без SHA-256 закрепления. Нажмите кнопку ниже, чтобы получить отпечаток сертификата и заменить allowInsecure."
                        } else {
                            "Legacy allowInsecure flag detected without SHA-256 pinning. Fetch the server certificate pin below to migrate away from allowInsecure."
                        },
                        color = c.warning,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (allowPinnedSha256) {
                val context = LocalContext.current
                val coroutineScope = rememberCoroutineScope()
                var isFetchingPin by remember { mutableStateOf(false) }

                SentinelTextField(
                    value = state.pinnedPeerCertSha256,
                    onValueChange = { state.pinnedPeerCertSha256 = it },
                    label = ProfileSchemaAdapter.labelFor(
                        cap,
                        "pinnedPeerCertSha256",
                        "Pinned SHA256 Fingerprint"
                    ),
                    placeholder = "SHA256 Fingerprint",
                    accentColor = c.primary,
                    useMonospace = true
                )

                SentinelButton(
                    text = when {
                        isFetchingPin -> if (isRu) "Получение отпечатка..." else "Fetching PIN..."
                        isRu -> "Получить SHA-256 с сервера"
                        else -> "Fetch Server SHA-256 Pin"
                    },
                    onClick = {
                        val host = state.address.trim()
                        val port = state.portStr.toIntOrNull() ?: 443
                        if (host.isEmpty()) {
                            Toast.makeText(
                                context,
                                if (isRu) "Сначала укажите адрес сервера" else "Enter server address first",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@SentinelButton
                        }
                        isFetchingPin = true
                        coroutineScope.launch {
                            val res = withContext(Dispatchers.IO) {
                                SentinelCore.fetchCertPinSha256(
                                    address = host,
                                    port = port,
                                    sni = state.sni.trim()
                                )
                            }
                            isFetchingPin = false
                            if (res.success && res.pinSha256.isNotBlank()) {
                                state.pinnedPeerCertSha256 = res.pinSha256
                                state.allowInsecure = false
                                Toast.makeText(
                                    context,
                                    if (isRu) "Отпечаток сертификата получен" else "Certificate pin fetched",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    res.error ?: if (isRu) "Не удалось получить сертификат" else "Failed to fetch certificate",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    enabled = !isFetchingPin,
                    variant = SentinelButtonVariant.Secondary,
                    size = SentinelButtonSize.Small,
                    leadingIcon = Icons.Default.Download,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (secLower == "reality") {
                RealitySpecificFields(
                    pbk = state.pbk,
                    onPbkChange = { state.pbk = it },
                    sid = state.sid,
                    onSidChange = { state.sid = it },
                    spx = state.spx,
                    onSpxChange = { state.spx = it },
                    capability = cap,
                    showSpiderX = ProfileSchemaAdapter.isFieldVisible(cap, "spiderX", activeEngine, formValues)
                )
            }
        }
    }
}

@Composable
private fun DialogFooterBar(
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val c = SentinelTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(c.bgSurfaceElevated.copy(alpha = 0.5f))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SentinelButton(
            text = string("cancel"),
            onClick = onDismiss,
            variant = SentinelButtonVariant.Ghost,
            size = SentinelButtonSize.Large,
            modifier = Modifier.weight(0.38f)
        )

        SentinelButton(
            text = string("save_changes"),
            onClick = onSave,
            variant = SentinelButtonVariant.Primary,
            size = SentinelButtonSize.Large,
            leadingIcon = Icons.Default.Check,
            modifier = Modifier.weight(0.62f)
        )
    }
}
