package com.xprox.sentinel.ui.screens.settings.cards.blockedapps

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelConfirmDialog

@Composable
fun UnblockConfirmationDialog(
    targetPkg: String,
    context: Context,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val appLabel = remember(targetPkg) {
        try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(targetPkg, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            targetPkg
        }
    }

    SentinelConfirmDialog(
        title = "СНЯТИЕ ИЗОЛЯЦИИ",
        message = "Вы действительно хотите полностью снять изоляцию и восстановить доступ к сети для приложения '$appLabel' ($targetPkg)? Это отключит Zero Trust блокировку и позволит приложению свободно передавать сетевые данные.",
        confirmText = "Снять блок",
        dismissText = "Отмена",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmVariant = SentinelButtonVariant.Danger
    )
}
