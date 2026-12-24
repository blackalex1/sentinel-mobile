package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.components.SentinelBadge
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelSectionHeader
import com.xprox.sentinel.ui.designsystem.components.SentinelTone
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemeSpec
import com.xprox.sentinel.ui.designsystem.theme.SentinelThemes
import com.xprox.sentinel.ui.designsystem.theme.ThemeManager
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle

@Composable
fun ThemeSelectorCard(context: Context) {
    val activeThemeId by ThemeManager.currentThemeId.collectAsState()
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val c = SentinelTheme.colors

    SentinelCard {
        SentinelSectionHeader(
            title = if (isRu) "ТЕМА ОФОРМЛЕНИЯ" else "APPEARANCE THEME",
            subtitle = if (isRu) "Переключение визуального стиля без перезапуска" else "Switch UI skin and surface style live",
            icon = Icons.Default.Palette,
            accentColor = c.primary,
            trailing = {
                SentinelBadge(
                    text = if (SentinelTheme.spec.isDark) "DARK" else "LIGHT",
                    tone = SentinelTone.Secondary
                )
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SentinelThemes.allBuiltIn.forEach { spec ->
                val isSelected = spec.id == activeThemeId
                ThemeOptionRow(
                    spec = spec,
                    isSelected = isSelected,
                    isRu = isRu,
                    onClick = { ThemeManager.setTheme(context, spec.id) }
                )
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    spec: SentinelThemeSpec,
    isSelected: Boolean,
    isRu: Boolean,
    onClick: () -> Unit
) {
    val c = SentinelTheme.colors
    val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
    val shape = RoundedCornerShape(SentinelTheme.shapes.md)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings.theme.${spec.id.id}")
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = when {
            isSelected -> c.primary.copy(alpha = 0.16f)
            isObsidian -> c.bgInput
            else -> c.bgSurfaceElevated
        },
        border = BorderStroke(
            width = if (isSelected) 1.25.dp else 1.dp,
            color = when {
                isSelected && isObsidian -> c.borderHighlight
                isSelected -> c.primary
                isObsidian -> c.shellBorder
                else -> c.border
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                    SwatchDot(spec.colors.bgMain, spec.colors.shellBorderHighlight)
                    SwatchDot(spec.colors.primary, spec.colors.shellBorderHighlight)
                    SwatchDot(spec.colors.secondary, spec.colors.shellBorderHighlight)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isRu) spec.displayNameRu else spec.displayNameEn,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) c.textPrimary else c.textSecondary
                        )
                        if (isObsidian) {
                            Text(
                                text = spec.id.id,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                color = c.textDim
                            )
                        }
                    }
                    Text(
                        text = if (isRu) spec.subtitleRu else spec.subtitleEn,
                        fontSize = 11.5.sp,
                        color = c.textMuted
                    )
                }
            }
            if (isSelected) {
                if (isObsidian) {
                    SentinelBadge(
                        text = if (isRu) "АКТИВНА" else "ACTIVE",
                        tone = SentinelTone.Primary,
                        showDot = true,
                        isPill = true
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SwatchDot(
    fillColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(fillColor)
            .border(1.dp, borderColor, CircleShape)
    )
}
