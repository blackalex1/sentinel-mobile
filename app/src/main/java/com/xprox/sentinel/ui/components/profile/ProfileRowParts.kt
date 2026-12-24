package com.xprox.sentinel.ui.components.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
internal fun ProfileCardHeaderRow(
    profileName: String,
    protocolType: String,
    isDirect: Boolean,
    isSelected: Boolean,
    pingMs: Int?,
    isPinging: Boolean,
    isRu: Boolean,
    menuExpanded: Boolean,
    onMenuExpand: () -> Unit,
    onMenuDismiss: () -> Unit,
    onPingClick: () -> Unit,
    onExport: () -> Unit,
    onClone: () -> Unit,
    onEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "Selected",
            tint = if (isSelected) (if (isObsidian) c.accent else c.primary) else c.textMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = profileName,
            fontSize = 13.5.sp,
            fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
            color = if (isSelected) c.textPrimary else c.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, end = 8.dp)
        )

        SentinelBadge(
            text = if (isDirect) "DIRECT" else protocolType,
            tone = if (isSelected) SentinelTone.Secondary else SentinelTone.Neutral
        )

        if (!isDirect) {
            ProfilePingBadge(
                pingMs = pingMs,
                isPinging = isPinging,
                onClick = onPingClick,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(start = 4.dp)
                .size(26.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onMenuExpand
                )
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "Options",
                tint = c.textMuted,
                modifier = Modifier.size(17.dp)
            )

            if (menuExpanded) {
                ProfileCardContextMenu(
                    isRu = isRu,
                    onDismiss = onMenuDismiss,
                    onExport = onExport,
                    onClone = onClone,
                    onEdit = onEdit,
                    onRequestDelete = onRequestDelete
                )
            }
        }
    }
}

@Composable
internal fun ProfilePingBadge(
    pingMs: Int?,
    isPinging: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors
    if (isPinging) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .height(24.dp)
                .padding(horizontal = 6.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                color = c.secondary,
                strokeWidth = 1.8.dp
            )
        }
        return
    }

    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val badgeRadius = SentinelTheme.shapes.badgeRadius
    val shape = remember(badgeRadius) { RoundedCornerShape(badgeRadius) }
    val pingColor = when {
        pingMs == null -> c.textMuted
        pingMs < 80 -> c.success
        pingMs < 180 -> c.secondary
        pingMs < 300 -> c.warning
        else -> c.danger
    }
    val bgColor = if (isObsidian) c.bgInput else pingColor.copy(alpha = 0.12f)
    val borderColor = if (isObsidian) c.shellBorder else pingColor.copy(alpha = 0.32f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .background(bgColor, shape)
            .border(1.dp, borderColor, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 6.dp, vertical = 2.5.dp)
    ) {
        if (pingMs != null) {
            Icon(
                imageVector = Icons.Default.SignalCellularAlt,
                contentDescription = "Signal",
                tint = pingColor,
                modifier = Modifier.size(11.dp)
            )
        }
        Text(
            text = if (pingMs == null) "Ping" else "${pingMs}ms",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = pingColor,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            softWrap = false,
            modifier = if (pingMs != null) Modifier.padding(start = 3.dp) else Modifier
        )
    }
}

@Composable
internal fun ProfileCardMetaRow(
    hostDisplay: String,
    isDirect: Boolean,
    subscriptionName: String?,
    showSourceBadge: Boolean,
    isRu: Boolean,
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = hostDisplay,
            fontSize = 11.sp,
            color = c.textMuted,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            modifier = Modifier
                .weight(1f)
                .padding(start = 26.dp)
        )

        if (!isDirect && (!subscriptionName.isNullOrBlank() || showSourceBadge)) {
            ProfileSourceBadge(
                subscriptionName = subscriptionName,
                isRu = isRu
            )
        }
    }
}

@Composable
internal fun ProfileSourceBadge(
    subscriptionName: String?,
    isRu: Boolean
) {
    val c = SentinelTheme.colors
    val badgeRadius = SentinelTheme.shapes.badgeRadius
    val shape = remember(badgeRadius) { RoundedCornerShape(badgeRadius) }
    val isSub = !subscriptionName.isNullOrBlank()
    val chipColor = if (isSub) c.secondary else c.primary
    val chipText = remember(subscriptionName, isRu) {
        if (!subscriptionName.isNullOrBlank()) subscriptionName.uppercase() else if (isRu) "СВОЙ" else "OWN"
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(start = 8.dp)
            .background(chipColor.copy(alpha = 0.12f), shape)
            .border(0.6.dp, chipColor.copy(alpha = 0.35f), shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = if (isSub) Icons.Default.CloudQueue else Icons.Default.Person,
            contentDescription = null,
            tint = chipColor,
            modifier = Modifier.size(10.dp)
        )
        Text(
            text = chipText,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = chipColor,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            modifier = Modifier
                .padding(start = 4.dp)
                .sizeIn(maxWidth = 110.dp)
        )
    }
}
