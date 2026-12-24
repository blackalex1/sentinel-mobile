package com.xprox.sentinel.ui.screens.dashboard

import androidx.compose.runtime.Composable
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelConfirmDialog

@Composable
fun DisconnectConfirmDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    SentinelConfirmDialog(
        title = string("disconnect_confirm_title"),
        message = string("disconnect_confirm_desc"),
        confirmText = string("btn_confirm_disconnect"),
        dismissText = string("cancel"),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmVariant = SentinelButtonVariant.Primary
    )
}
