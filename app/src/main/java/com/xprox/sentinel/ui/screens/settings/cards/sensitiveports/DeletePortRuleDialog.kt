package com.xprox.sentinel.ui.screens.settings.cards.sensitiveports

import androidx.compose.runtime.Composable
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelConfirmDialog

@Composable
fun DeletePortRuleDialog(
    port: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val isRu = LanguageManager.currentLanguage.value.code == "ru"

    SentinelConfirmDialog(
        title = if (isRu) "Удалить порт?" else "Delete Port?",
        message = if (isRu) {
            "Вы действительно хотите удалить пользовательский порт $port?"
        } else {
            "Are you sure you want to delete custom port $port?"
        },
        confirmText = if (isRu) "Удалить" else "Delete",
        dismissText = if (isRu) "Отмена" else "Cancel",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmVariant = SentinelButtonVariant.Danger
    )
}
