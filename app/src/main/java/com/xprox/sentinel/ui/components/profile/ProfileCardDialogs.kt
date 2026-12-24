package com.xprox.sentinel.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelConfirmDialog
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

/**
 * Context menu for a server profile card, composed only when expanded to keep
 * offscreen/scrolling LazyColumn rows free of DropdownMenu overhead.
 */
@Composable
internal fun ProfileCardContextMenu(
    isRu: Boolean,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onClone: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val c = SentinelTheme.colors

    DropdownMenu(
        expanded = true,
        onDismissRequest = onDismiss,
        modifier = Modifier
            .sizeIn(minWidth = 160.dp)
            .background(c.bgSurfaceElevated)
    ) {
        DropdownMenuItem(
            text = { Text(if (isRu) "Поделиться" else "Share", color = c.textPrimary) },
            leadingIcon = {
                Icon(Icons.Default.Share, contentDescription = null, tint = c.secondary, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onExport()
            }
        )
        DropdownMenuItem(
            text = { Text(if (isRu) "Дублировать" else "Clone", color = c.textPrimary) },
            leadingIcon = {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onClone()
            }
        )
        DropdownMenuItem(
            text = { Text(if (isRu) "Редактировать" else "Edit", color = c.textPrimary) },
            leadingIcon = {
                Icon(Icons.Default.Edit, contentDescription = null, tint = c.warning, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onEdit()
            }
        )
        DropdownMenuItem(
            text = { Text(if (isRu) "Удалить" else "Delete", color = c.danger) },
            leadingIcon = {
                Icon(Icons.Default.Delete, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
            },
            onClick = {
                onDismiss()
                onRequestDelete()
            }
        )
    }
}

/**
 * Confirmation dialog for deleting a profile card, composed only when triggered.
 */
@Composable
internal fun ProfileDeleteConfirmDialog(
    profileName: String,
    isRu: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    SentinelConfirmDialog(
        title = if (isRu) "Удалить подключение?" else "Delete Connection?",
        message = if (isRu) {
            "Вы действительно хотите навсегда удалить подключение \"$profileName\"?"
        } else {
            "Are you sure you want to permanently delete connection \"$profileName\"?"
        },
        confirmText = if (isRu) "Удалить" else "Delete",
        dismissText = if (isRu) "Отмена" else "Cancel",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        confirmVariant = SentinelButtonVariant.Danger
    )
}
