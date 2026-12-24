package com.xprox.sentinel.ui.screens.trafficlogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelButton
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonSize
import com.xprox.sentinel.ui.designsystem.components.SentinelButtonVariant
import com.xprox.sentinel.ui.designsystem.components.SentinelCheckbox
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun LogsActionControls(
    filterSensitiveOnly: Boolean,
    onFilterSensitiveChanged: (Boolean) -> Unit,
    onExportClick: () -> Unit,
    onClearClick: () -> Unit
) {
    val c = SentinelTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onFilterSensitiveChanged(!filterSensitiveOnly) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SentinelCheckbox(
            checked = filterSensitiveOnly,
            onCheckedChange = onFilterSensitiveChanged,
            accentColor = c.danger
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = string("sensitive_only"),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (filterSensitiveOnly) c.danger else c.textPrimary,
            fontFamily = FontFamily.Monospace
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SentinelButton(
            text = string("export_logs"),
            onClick = onExportClick,
            variant = SentinelButtonVariant.Primary,
            size = SentinelButtonSize.Medium,
            leadingIcon = Icons.Default.Share,
            modifier = Modifier.weight(1f)
        )

        SentinelButton(
            text = string("clear_logs"),
            onClick = onClearClick,
            variant = SentinelButtonVariant.Danger,
            size = SentinelButtonSize.Medium,
            leadingIcon = Icons.Default.Delete,
            modifier = Modifier.weight(1f)
        )
    }
}
