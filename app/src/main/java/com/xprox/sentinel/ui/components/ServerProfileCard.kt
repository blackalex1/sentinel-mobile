package com.xprox.sentinel.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.components.profile.ProfileCardActions
import com.xprox.sentinel.ui.components.profile.ProfileCardHeaderRow
import com.xprox.sentinel.ui.components.profile.ProfileCardMetaRow
import com.xprox.sentinel.ui.components.profile.ProfileDeleteConfirmDialog
import com.xprox.sentinel.ui.components.profile.formatProfileHostDisplay
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

/**
 * Lightweight, scroll-optimized server profile row card built on modular
 * [com.xprox.sentinel.ui.components.profile] building blocks.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ServerProfileCard(
    profile: ServerProfile,
    isSelected: Boolean,
    actions: ProfileCardActions,
    pingMs: Int? = null,
    isPinging: Boolean = false,
    subscriptionName: String? = null,
    showSourceBadge: Boolean = false,
    isRu: Boolean = LanguageManager.currentLanguage.value.code == "ru",
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }

    if (showDeleteConfirmation) {
        ProfileDeleteConfirmDialog(
            profileName = profile.name,
            isRu = isRu,
            onConfirm = {
                showDeleteConfirmation = false
                actions.onDelete(profile)
            },
            onDismiss = { showDeleteConfirmation = false }
        )
    }

    val protocolUpper = remember(profile.type) { profile.type.uppercase() }
    val isDirect = protocolUpper == "DIRECT"
    val hostDisplay = remember(profile.address, profile.sni, profile.host, profile.type, isRu) {
        formatProfileHostDisplay(profile, isRu)
    }

    SentinelCard(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { actions.onSelect(profile) },
                onLongClick = { menuExpanded = true }
            ),
        isHighlighted = isSelected,
        highlightColor = if (isSelected) c.primary else null,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        animateBorder = false,
        preferOpaque = true
    ) {
        ProfileCardHeaderRow(
            profileName = profile.name,
            protocolType = protocolUpper,
            isDirect = isDirect,
            isSelected = isSelected,
            pingMs = pingMs,
            isPinging = isPinging,
            isRu = isRu,
            menuExpanded = menuExpanded,
            onMenuExpand = { menuExpanded = true },
            onMenuDismiss = { menuExpanded = false },
            onPingClick = { actions.onPing(profile) },
            onExport = { actions.onExport(profile) },
            onClone = { actions.onClone(profile) },
            onEdit = { actions.onEdit(profile) },
            onRequestDelete = { showDeleteConfirmation = true }
        )

        ProfileCardMetaRow(
            hostDisplay = hostDisplay,
            isDirect = isDirect,
            subscriptionName = subscriptionName,
            showSourceBadge = showSourceBadge,
            isRu = isRu,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}
