package com.xprox.sentinel.ui.components.radar

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.theme.CyberCyan
import com.xprox.sentinel.theme.ElectricViolet
import com.xprox.sentinel.theme.SecureGreen
import com.xprox.sentinel.theme.WarningAmber
import com.xprox.sentinel.theme.WarningRose
import com.xprox.sentinel.ui.components.SentinelRobotMascot
import kotlin.math.cos
import kotlin.math.sin

internal fun triggerRadarHapticFeedback(
    vibrator: Vibrator?,
    view: View,
    durationMs: Long = 16L
) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (vibrator?.hasVibrator() == true) {
                val effect = VibrationEffect.createOneShot(durationMs, 255)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val attrs = android.os.VibrationAttributes.createForUsage(
                        android.os.VibrationAttributes.USAGE_ALARM
                    )
                    vibrator.vibrate(effect, attrs)
                } else {
                    vibrator.vibrate(effect)
                }
            }
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    } catch (_: Throwable) {
        // Ignore hardware vibration exception
    }
}

internal fun resolveVibrator(context: Context): Vibrator? {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        context.getSystemService(Vibrator::class.java)
    }
}

@Composable
internal fun RadarScopeCore(
    isRunning: Boolean,
    isConnecting: Boolean,
    isError: Boolean,
    isScanning: Boolean,
    scale: Float,
    pulseGlow: Float,
    runningGlowAlpha: Float,
    sweepRotation: Float,
    sonarWave1: Float,
    sonarWave2: Float,
    primaryColor: Color,
    accentColor: Color,
    interactionSource: MutableInteractionSource,
    onButtonClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(240.dp)
    ) {
        if (runningGlowAlpha > 0.01f) {
            Surface(
                modifier = Modifier
                    .size(230.dp)
                    .graphicsLayer {
                        scaleX = pulseGlow
                        scaleY = pulseGlow
                        alpha = 0.18f * pulseGlow * runningGlowAlpha
                    },
                shape = CircleShape,
                color = SecureGreen
            ) {}
        }

        val glowAlphaKey = (runningGlowAlpha * 100).toInt()
        val cachedSweepBrush = remember(glowAlphaKey) {
            Brush.sweepGradient(
                0f to Color.Transparent,
                0.75f to Color.Transparent,
                0.833f to SecureGreen.copy(alpha = 0.04f * runningGlowAlpha),
                0.94f to SecureGreen.copy(alpha = 0.20f * runningGlowAlpha),
                1f to SecureGreen.copy(alpha = 0.45f * runningGlowAlpha)
            )
        }

        Canvas(
            modifier = Modifier
                .size(236.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.width / 2f - 2.dp.toPx()
            val coreRadius = 68.dp.toPx()

            if (runningGlowAlpha > 0.01f) {
                drawSonarRipples(center, maxRadius, coreRadius, sonarWave1, sonarWave2, runningGlowAlpha)
                drawRadarSweep(center, maxRadius, sweepRotation, runningGlowAlpha, cachedSweepBrush)
            }

            drawGridRingsAndTicks(center, maxRadius, coreRadius, isRunning, primaryColor, accentColor)
            drawRadarTargetBlips(center, maxRadius, coreRadius, isScanning, sweepRotation)
        }

        Surface(
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onButtonClick
                ),
            shape = CircleShape,
            color = Color.Transparent,
            border = BorderStroke(
                1.8.dp,
                when {
                    isRunning -> SecureGreen.copy(alpha = 0.9f)
                    isConnecting -> WarningAmber.copy(alpha = 0.85f)
                    isError -> WarningRose.copy(alpha = 0.85f)
                    else -> ElectricViolet.copy(alpha = 0.5f)
                }
            )
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        brush = if (isRunning) {
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF0D2818), Color(0xFF081810), Color(0xFF040A06))
                            )
                        } else {
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF19102E), Color(0xFF0F0A1C), Color(0xFF06040A))
                            )
                        }
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = if (isRunning) {
                                listOf(SecureGreen.copy(alpha = 0.35f), Color.Transparent)
                            } else {
                                listOf(ElectricViolet.copy(alpha = 0.25f), Color.Transparent)
                            }
                        )
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp)
                ) {
                    SentinelRobotMascot(
                        isRunning = isRunning,
                        pulseGlow = pulseGlow,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = if (isRunning) 1.04f + 0.03f * pulseGlow else 0.98f
                                scaleY = if (isRunning) 1.04f + 0.03f * pulseGlow else 0.98f
                            }
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawSonarRipples(
    center: Offset,
    maxRadius: Float,
    coreRadius: Float,
    sonarWave1: Float,
    sonarWave2: Float,
    runningGlowAlpha: Float
) {
    val strokeWidth = 1.5.dp.toPx()
    drawCircle(
        color = SecureGreen.copy(alpha = (1f - sonarWave1) * 0.35f * runningGlowAlpha),
        radius = coreRadius + (maxRadius - coreRadius) * sonarWave1,
        center = center,
        style = Stroke(width = strokeWidth)
    )
    drawCircle(
        color = CyberCyan.copy(alpha = (1f - sonarWave2) * 0.35f * runningGlowAlpha),
        radius = coreRadius + (maxRadius - coreRadius) * sonarWave2,
        center = center,
        style = Stroke(width = strokeWidth)
    )
}

private fun DrawScope.drawRadarSweep(
    center: Offset,
    maxRadius: Float,
    sweepRotation: Float,
    runningGlowAlpha: Float,
    cachedSweepBrush: Brush
) {
    drawContext.canvas.save()
    drawContext.transform.rotate(sweepRotation, center)

    drawArc(
        brush = cachedSweepBrush,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = true,
        size = Size(maxRadius * 2, maxRadius * 2),
        topLeft = Offset(center.x - maxRadius, center.y - maxRadius)
    )

    val laserBrush = Brush.linearGradient(
        colors = listOf(
            Color.Transparent,
            SecureGreen.copy(alpha = runningGlowAlpha),
            CyberCyan.copy(alpha = runningGlowAlpha)
        ),
        start = center,
        end = Offset(center.x + maxRadius, center.y)
    )
    drawLine(
        brush = laserBrush,
        start = center,
        end = Offset(center.x + maxRadius, center.y),
        strokeWidth = 2.5.dp.toPx(),
        cap = StrokeCap.Round
    )
    drawContext.canvas.restore()
}

private fun DrawScope.drawGridRingsAndTicks(
    center: Offset,
    maxRadius: Float,
    coreRadius: Float,
    isRunning: Boolean,
    primaryColor: Color,
    accentColor: Color
) {
    drawCircle(
        color = primaryColor.copy(alpha = if (isRunning) 0.6f else 0.35f),
        radius = maxRadius,
        center = center,
        style = Stroke(width = 1.5.dp.toPx())
    )
    drawCircle(
        color = primaryColor.copy(alpha = if (isRunning) 0.3f else 0.18f),
        radius = coreRadius + (maxRadius - coreRadius) * 0.62f,
        center = center,
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f))
    )
    drawCircle(
        color = primaryColor.copy(alpha = if (isRunning) 0.25f else 0.15f),
        radius = coreRadius + (maxRadius - coreRadius) * 0.30f,
        center = center,
        style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f), 0f))
    )

    for (i in 0 until 36) {
        val angleRad = Math.toRadians(i * 10.0)
        val isCardinal = i % 9 == 0
        val isMajor = i % 3 == 0
        val tickLen = when {
            isCardinal -> 9.dp.toPx()
            isMajor -> 6.dp.toPx()
            else -> 3.dp.toPx()
        }
        val tickAlpha = when {
            isCardinal -> if (isRunning) 0.9f else 0.6f
            isMajor -> if (isRunning) 0.6f else 0.4f
            else -> if (isRunning) 0.3f else 0.18f
        }
        drawLine(
            color = (if (isCardinal) accentColor else primaryColor).copy(alpha = tickAlpha),
            start = Offset(
                (center.x + (maxRadius - tickLen) * cos(angleRad)).toFloat(),
                (center.y + (maxRadius - tickLen) * sin(angleRad)).toFloat()
            ),
            end = Offset(
                (center.x + maxRadius * cos(angleRad)).toFloat(),
                (center.y + maxRadius * sin(angleRad)).toFloat()
            ),
            strokeWidth = if (isCardinal) 2.dp.toPx() else 1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }

    for (angleDeg in listOf(0.0, 90.0, 180.0, 270.0)) {
        val angleRad = Math.toRadians(angleDeg)
        drawLine(
            color = primaryColor.copy(alpha = if (isRunning) 0.25f else 0.12f),
            start = Offset(
                (center.x + (coreRadius + 4.dp.toPx()) * cos(angleRad)).toFloat(),
                (center.y + (coreRadius + 4.dp.toPx()) * sin(angleRad)).toFloat()
            ),
            end = Offset(
                (center.x + (maxRadius - 11.dp.toPx()) * cos(angleRad)).toFloat(),
                (center.y + (maxRadius - 11.dp.toPx()) * sin(angleRad)).toFloat()
            ),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
        )
    }
}

private fun DrawScope.drawRadarTargetBlips(
    center: Offset,
    maxRadius: Float,
    coreRadius: Float,
    isScanning: Boolean,
    sweepRotation: Float
) {
    val blipTargets = listOf(35f to 0.78f, 125f to 0.86f, 215f to 0.65f, 305f to 0.80f)
    for ((targetAngle, distFraction) in blipTargets) {
        val targetRad = Math.toRadians(targetAngle.toDouble())
        val blipRadius = coreRadius + (maxRadius - coreRadius) * distFraction
        val blipCenter = Offset(
            (center.x + blipRadius * cos(targetRad)).toFloat(),
            (center.y + blipRadius * sin(targetRad)).toFloat()
        )
        if (isScanning) {
            val deltaAngle = ((sweepRotation - targetAngle + 360f) % 360f)
            if (deltaAngle < 100f) {
                val intensity = 1f - deltaAngle / 100f
                drawCircle(
                    color = CyberCyan.copy(alpha = intensity * 0.6f),
                    radius = (3f + intensity * 6f).dp.toPx(),
                    center = blipCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = intensity),
                    radius = 2.2.dp.toPx(),
                    center = blipCenter
                )
            } else {
                drawCircle(
                    color = SecureGreen.copy(alpha = 0.22f),
                    radius = 1.5.dp.toPx(),
                    center = blipCenter
                )
            }
        } else {
            drawCircle(
                color = ElectricViolet.copy(alpha = 0.25f),
                radius = 1.5.dp.toPx(),
                center = blipCenter
            )
        }
    }
}
