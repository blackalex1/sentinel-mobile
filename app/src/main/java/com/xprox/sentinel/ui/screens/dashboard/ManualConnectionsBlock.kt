package com.xprox.sentinel.ui.screens.dashboard
import com.xprox.sentinel.config.model.ServerProfile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.ui.components.ServerProfileCard
import com.xprox.sentinel.ui.components.profile.ProfileCardActions
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

fun LazyListScope.manualConnectionsItems(
    manualProfiles: List<ServerProfile>,
    activeProfileId: String,
    pingingProfiles: Map<String, Boolean>,
    profilePings: Map<String, Int?>,
    isRu: Boolean,
    actions: ProfileCardActions,
    onPingAll: () -> Unit,
    showSourceBadges: Boolean = false
) {
    item(key = "manual_connections_header", contentType = "manual_header") {
        val c = SentinelTheme.colors
        val shapes = SentinelTheme.shapes

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = c.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isRu) "МОИ ПОДКЛЮЧЕНИЯ (${manualProfiles.size})" else "MY CONNECTIONS (${manualProfiles.size})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.primary,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            val badgeRadius = shapes.badgeRadius
            val shape = remember(badgeRadius) { RoundedCornerShape(badgeRadius) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(c.secondary.copy(alpha = 0.12f), shape)
                    .border(0.8.dp, c.secondary.copy(alpha = 0.35f), shape)
                    .clickable(onClick = onPingAll)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Speed,
                    contentDescription = "Test Pings",
                    tint = c.secondary,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (isRu) "ТЕСТ ПИНГА" else "TEST PINGS",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = c.secondary,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }

    items(
        items = manualProfiles,
        key = { "manual_${it.id}" },
        contentType = { "profile_card" }
    ) { profile ->
        ServerProfileCard(
            profile = profile,
            isSelected = profile.id == activeProfileId,
            actions = actions,
            pingMs = profilePings[profile.id],
            isPinging = pingingProfiles[profile.id] ?: false,
            showSourceBadge = showSourceBadges,
            isRu = isRu
        )
    }
}
