package com.xprox.sentinel.ui.screens.dashboard

import androidx.compose.runtime.Composable
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelConfirmDialog

@Composable
fun DownloadRequiredDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    SentinelConfirmDialog(
        title = string("xray_required"),
        message = string("xray_required_desc"),
        confirmText = string("go_to_settings"),
        dismissText = string("cancel"),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmVariant = SentinelButtonVariant.Primary
    )
}
