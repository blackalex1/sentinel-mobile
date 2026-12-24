package com.xprox.sentinel.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
fun ProfileActionsHeader(
    onImportClipboard: () -> Unit,
    onAddProfile: () -> Unit,
    onAddDirectProfile: () -> Unit,
    onFeedClick: () -> Unit,
    modifier: Modifier = Modifier,
    showFeed: Boolean = false,
    showAddDirect: Boolean = true
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SentinelSectionHeader(
            title = string("connection_profiles"),
            accentColor = if (isObsidian) c.accent else c.textPrimary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ActionPillButton(
                icon = Icons.Default.ContentPaste,
                label = string("import_clipboard"),
                accentColor = c.secondary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard.import_btn"),
                onClick = onImportClipboard
            )

            if (showFeed) {
                ActionPillButton(
                    icon = Icons.Default.RssFeed,
                    label = string("feed_btn"),
                    accentColor = c.primary,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard.feed_btn"),
                    onClick = onFeedClick
                )
            }

            if (showAddDirect) {
                ActionPillButton(
                    icon = Icons.Default.Shield,
                    label = string("add_direct_profile_btn"),
                    accentColor = c.success,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard.direct_btn"),
                    onClick = onAddDirectProfile
                )
            }

            ActionPillButton(
                icon = Icons.Default.Add,
                label = string("add_profile_btn"),
                accentColor = c.primary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard.add_btn"),
                onClick = onAddProfile
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val shape = RoundedCornerShape(SentinelTheme.shapes.buttonRadius)

    Surface(
        color = if (isObsidian) c.bgInput else c.bgSurfaceElevated,
        shape = shape,
        border = BorderStroke(
            1.dp,
            if (isObsidian) c.shellBorder else accentColor.copy(alpha = 0.35f)
        ),
        modifier = modifier
            .height(36.dp)
            .clip(shape)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = if (isObsidian) 11.sp else 10.sp,
                color = if (isObsidian) c.textSecondary else c.textPrimary,
                fontWeight = if (isObsidian) FontWeight.SemiBold else FontWeight.Bold,
                fontFamily = if (isObsidian) FontFamily.SansSerif else FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
