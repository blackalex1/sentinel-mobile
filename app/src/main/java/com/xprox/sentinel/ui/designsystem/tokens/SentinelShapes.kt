package com.xprox.sentinel.ui.designsystem.tokens

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class SentinelShapes(
    val xs: Dp = 6.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 20.dp,
    val cardOuterRadius: Dp = 18.dp,
    val cardInnerRadius: Dp = 14.dp,
    val buttonRadius: Dp = 12.dp,
    val inputRadius: Dp = 10.dp,
    val badgeRadius: Dp = 8.dp
) {
    fun toMaterialShapes(): Shapes = Shapes(
        extraSmall = RoundedCornerShape(xs),
        small = RoundedCornerShape(sm),
        medium = RoundedCornerShape(md),
        large = RoundedCornerShape(lg),
        extraLarge = RoundedCornerShape(xl)
    )
}
