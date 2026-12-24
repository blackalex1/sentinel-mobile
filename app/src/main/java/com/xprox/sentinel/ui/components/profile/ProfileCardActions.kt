package com.xprox.sentinel.ui.components.profile

import androidx.compose.runtime.Immutable
import com.xprox.sentinel.config.model.ServerProfile

/**
 * Stable action bundle for [com.xprox.sentinel.ui.components.ServerProfileCard] rows inside
 * lazy lists, preventing per-item closure churn from invalidating visible items.
 */
@Immutable
data class ProfileCardActions(
    val onSelect: (ServerProfile) -> Unit,
    val onEdit: (ServerProfile) -> Unit,
    val onDelete: (ServerProfile) -> Unit,
    val onClone: (ServerProfile) -> Unit,
    val onExport: (ServerProfile) -> Unit,
    val onPing: (ServerProfile) -> Unit = {}
)

/**
 * Formats the secondary endpoint line shown under a profile name without allocating
 * intermediate strings inside non-memoized draw paths.
 */
internal fun formatProfileHostDisplay(profile: ServerProfile, isRu: Boolean): String {
    if (profile.type.equals("DIRECT", ignoreCase = true)) {
        return if (isRu) "DIRECT • Режим анализа трафика" else "DIRECT • Traffic Analysis Mode"
    }
    val rawHost = when {
        profile.address.isNotBlank() -> profile.address.trim()
        profile.sni.isNotBlank() -> profile.sni.trim()
        profile.host.isNotBlank() -> profile.host.trim()
        else -> return "—"
    }
    val colonIdx = rawHost.lastIndexOf(':')
    return if (colonIdx != -1 && colonIdx > rawHost.lastIndexOf(']')) {
        rawHost.substring(0, colonIdx)
    } else {
        rawHost
    }
}
