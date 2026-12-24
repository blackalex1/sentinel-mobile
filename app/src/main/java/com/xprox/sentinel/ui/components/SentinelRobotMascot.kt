package com.xprox.sentinel.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import com.xprox.sentinel.ui.components.mascot.MascotGeometryCache
import com.xprox.sentinel.ui.components.mascot.MascotPalette
import com.xprox.sentinel.ui.components.mascot.drawMascotAntennaeAndWaves
import com.xprox.sentinel.ui.components.mascot.drawMascotChassisAndVisor
import com.xprox.sentinel.ui.components.mascot.drawMascotReactorCore
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.delay

/**
 * Official Android Sentinel Bugdroid Capsule Droid Mascot (x-prox).
 */
@Composable
fun SentinelRobotMascot(
    isRunning: Boolean,
    pulseGlowProvider: () -> Float = { 1.0f },
    modifier: Modifier = Modifier
) {
    val c = SentinelTheme.colors
    val palette = remember(c) {
        MascotPalette(
            activeArmor = c.success,
            eyeAccent = c.secondary,
            standbyMuted = c.accent,
            standbyTip = c.primaryGlow,
            titanium = lerp(c.bgSurfaceElevated, c.textSecondary, 0.14f),
            titaniumLight = lerp(c.bgSurfaceElevated, c.textSecondary, 0.28f),
            visorBg = lerp(c.bgMain, c.bgSurface, 0.25f).copy(alpha = 0.88f),
            armorTopRunning = lerp(c.bgMain, c.success, 0.14f),
            armorMidRunning = lerp(c.bgMain, c.success, 0.08f),
            armorBottomRunning = lerp(c.bgMain, c.success, 0.03f),
            armorTopStandby = lerp(c.bgMain, c.primary, 0.14f),
            armorMidStandby = lerp(c.bgMain, c.primary, 0.08f),
            armorBottomStandby = lerp(c.bgMain, c.primary, 0.03f)
        )
    }

    var currentEyeColor by remember { mutableStateOf(if (isRunning) c.secondary else c.primary) }
    var currentArmorColor by remember { mutableStateOf(if (isRunning) c.success else c.primary) }
    var isShocking by remember { mutableStateOf(false) }
    var isFallingAsleep by remember { mutableStateOf(false) }
    var previousRunningState by remember { mutableStateOf(isRunning) }

    LaunchedEffect(isRunning, c) {
        if (isRunning && !previousRunningState) {
            isFallingAsleep = false
            isShocking = true
            currentEyeColor = c.secondary
            currentArmorColor = c.secondary
            delay(120)

            currentEyeColor = c.danger
            currentArmorColor = c.danger
            delay(100)

            currentEyeColor = c.warning
            currentArmorColor = c.warning
            delay(160)

            currentEyeColor = c.secondary
            currentArmorColor = c.success
            delay(200)
            isShocking = false
        } else if (!isRunning && previousRunningState) {
            isShocking = false
            isFallingAsleep = true

            currentEyeColor = c.warning
            currentArmorColor = c.warning
            delay(200)

            currentEyeColor = c.accent
            currentArmorColor = c.accent
            delay(220)

            currentEyeColor = c.primary
            currentArmorColor = c.primary
            delay(180)
            isFallingAsleep = false
        } else if (!isRunning) {
            isShocking = false
            isFallingAsleep = false
            currentEyeColor = c.primary
            currentArmorColor = c.primary
        } else {
            isShocking = false
            isFallingAsleep = false
            currentEyeColor = c.secondary
            currentArmorColor = c.success
        }
        previousRunningState = isRunning
    }

    val eyeOpennessState = animateFloatAsState(
        targetValue = if (isRunning) 1.0f else 0.0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "eyeOpenness"
    )
    val sleepProgressState = animateFloatAsState(
        targetValue = if (!isRunning) 1.0f else 0.0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "sleepProgress"
    )
    val animatedEyeColorState = animateColorAsState(
        targetValue = currentEyeColor,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "animatedEyeColor"
    )
    val animatedArmorColorState = animateColorAsState(
        targetValue = currentArmorColor,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "animatedArmorColor"
    )

    val isActivelyAnimated = isRunning || isShocking || isFallingAsleep
    val breatheYState = if (isActivelyAnimated) {
        rememberInfiniteTransition(label = "bugdroidMascotTransition").animateFloat(
            initialValue = -1.8f,
            targetValue = 1.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isRunning) 1800 else 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "breatheY"
        )
    } else {
        null
    }
    val reactorGlowState = if (isActivelyAnimated) {
        rememberInfiniteTransition(label = "bugdroidReactorTransition").animateFloat(
            initialValue = 0.85f,
            targetValue = 1.25f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "reactorGlow"
        )
    } else {
        null
    }

    val shakeXAnim = remember { Animatable(0f) }
    val shakeYAnim = remember { Animatable(0f) }
    val geoCache = remember { MascotGeometryCache() }

    LaunchedEffect(isShocking) {
        if (isShocking) {
            while (true) {
                shakeXAnim.animateTo(
                    if (shakeXAnim.value > 0f) -2.0f else 2.0f,
                    animationSpec = tween(50, easing = LinearEasing)
                )
            }
        } else {
            shakeXAnim.animateTo(0f, animationSpec = tween(80))
        }
    }
    LaunchedEffect(isShocking) {
        if (isShocking) {
            while (true) {
                shakeYAnim.animateTo(
                    if (shakeYAnim.value > 0f) -1.8f else 1.8f,
                    animationSpec = tween(65, easing = LinearEasing)
                )
            }
        } else {
            shakeYAnim.animateTo(0f, animationSpec = tween(80))
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val scaleFactor = minOf(size.width, size.height) / 100f
                val breathe = breatheYState?.value ?: 0f
                translationX = shakeXAnim.value * scaleFactor
                translationY = (shakeYAnim.value + breathe) * scaleFactor
            }
    ) {
        geoCache.ensureSize(size.width, size.height, palette)
        val s = geoCache.s
        val reactorGlow = reactorGlowState?.value ?: 1.0f
        val radioWaveProgress = ((reactorGlow - 0.85f) / 0.40f).coerceIn(0f, 1f)
        val eyeOpenness = eyeOpennessState.value
        val sleepProgress = sleepProgressState.value
        val animatedEyeColor = animatedEyeColorState.value
        val animatedArmorColor = animatedArmorColorState.value
        val pulseGlow = pulseGlowProvider()
        val isAwake = 1.0f - sleepProgress

        val center = Offset(geoCache.fx(50f), geoCache.fy(50f))
        val haloAlpha = (0.24f * isAwake + 0.08f * sleepProgress) * pulseGlow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animatedArmorColor.copy(alpha = haloAlpha),
                    c.secondary.copy(alpha = 0.08f * isAwake),
                    Color.Transparent
                ),
                center = center,
                radius = 48f * s
            ),
            radius = 48f * s,
            center = center
        )

        val armorBrush = if (isRunning) geoCache.runningArmorBrush else geoCache.standbyArmorBrush

        drawMascotAntennaeAndWaves(
            geo = geoCache,
            isRunning = isRunning,
            isAwake = isAwake,
            radioWaveProgress = radioWaveProgress,
            animatedArmorColor = animatedArmorColor,
            palette = palette
        )

        drawMascotChassisAndVisor(
            geo = geoCache,
            armorBrush = armorBrush,
            isRunning = isRunning,
            isAwake = isAwake,
            sleepProgress = sleepProgress,
            eyeOpenness = eyeOpenness,
            animatedArmorColor = animatedArmorColor,
            animatedEyeColor = animatedEyeColor,
            standbyColor = c.primary,
            palette = palette
        )

        drawMascotReactorCore(
            geo = geoCache,
            isRunning = isRunning,
            isAwake = isAwake,
            reactorGlow = reactorGlow,
            animatedArmorColor = animatedArmorColor,
            palette = palette
        )
    }
}
