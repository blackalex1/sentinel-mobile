package com.xprox.sentinel.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.xprox.sentinel.service.vpn.VpnConnectionStatus
import com.xprox.sentinel.service.vpn.VpnPhase
import com.xprox.sentinel.ui.components.radar.RadarHapticKind
import com.xprox.sentinel.ui.components.radar.RadarHaptics
import com.xprox.sentinel.ui.components.radar.RadarScopeCore
import com.xprox.sentinel.ui.components.radar.RadarStatusPillAndStages
import com.xprox.sentinel.ui.components.radar.RadarTelemetryHudCard
import com.xprox.sentinel.ui.components.radar.resolveVibrator
import com.xprox.sentinel.ui.components.radar.triggerRadarHapticFeedback
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

@Composable
fun DashboardRadarButton(
    isRunning: Boolean,
    connectionStatus: VpnConnectionStatus = VpnConnectionStatus(),
    pingMs: Int? = null,
    publicIp: String? = null,
    speedText: String = "",
    hasProfile: Boolean = false,
    onPingClick: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val c = SentinelTheme.colors
    val context = LocalContext.current
    val view = LocalView.current
    val sysClipboard = remember { context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager }
    val vibrator = remember { resolveVibrator(context) }

    val isConnecting = !isRunning && connectionStatus.phase.isConnecting
    val isError = !isRunning && connectionStatus.phase == VpnPhase.ERROR
    val isScanning = isRunning || isConnecting

    val frozenRotation = remember { mutableFloatStateOf(0f) }

    val sweepRotationState = if (isScanning) {
        rememberInfiniteTransition(label = "radarSweep").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sweepRotation"
        )
    } else {
        null
    }

    val sonarWave1State = if (isScanning) {
        rememberInfiniteTransition(label = "radarSonar").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sonarWave1"
        )
    } else {
        null
    }

    val sonarWave2State = if (isScanning) {
        rememberInfiniteTransition(label = "radarSonar2").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, delayMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sonarWave2"
        )
    } else {
        null
    }

    val pulseGlowState = if (isScanning) {
        rememberInfiniteTransition(label = "radarPulse").animateFloat(
            initialValue = 0.6f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulseGlow"
        )
    } else {
        null
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleState = animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1.0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 450f),
        label = "scale"
    )

    var isRefreshing by remember { mutableStateOf(false) }
    val refreshRotation by animateFloatAsState(
        targetValue = if (isRefreshing) 360f else 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        finishedListener = { isRefreshing = false },
        label = "refreshRotation"
    )

    val animatedPrimaryColorState = animateColorAsState(
        targetValue = when {
            isRunning -> c.success
            isConnecting -> c.warning
            isError -> c.danger
            else -> c.primary
        },
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "animatedPrimaryColor"
    )

    val animatedAccentColorState = animateColorAsState(
        targetValue = when {
            isRunning || isConnecting -> c.secondary
            isError -> c.danger
            else -> c.primary
        },
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "animatedAccentColor"
    )

    val runningGlowAlphaState = animateFloatAsState(
        targetValue = when {
            isRunning -> 1.0f
            isConnecting -> 0.72f
            else -> 0.0f
        },
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "runningGlowAlpha"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        RadarScopeCore(
            isRunning = isRunning,
            isConnecting = isConnecting,
            isError = isError,
            isScanning = isScanning,
            scaleProvider = { scaleState.value },
            pulseGlowProvider = { pulseGlowState?.value ?: 0.7f },
            runningGlowAlphaProvider = { runningGlowAlphaState.value },
            sweepRotationProvider = {
                val activeRot = sweepRotationState?.value
                if (activeRot != null) {
                    frozenRotation.floatValue = activeRot
                    activeRot
                } else {
                    frozenRotation.floatValue
                }
            },
            sonarWave1Provider = { sonarWave1State?.value ?: 0f },
            sonarWave2Provider = { sonarWave2State?.value ?: 0f },
            primaryColorProvider = { animatedPrimaryColorState.value },
            accentColorProvider = { animatedAccentColorState.value },
            interactionSource = interactionSource,
            onButtonClick = {
                triggerRadarHapticFeedback(
                    vibrator = vibrator,
                    view = view,
                    kind = RadarHaptics.selectButtonKind(
                        isRunning = isRunning,
                        isConnecting = isConnecting
                    )
                )
                onClick()
            }
        )

        Spacer(modifier = Modifier.height(10.dp))

        RadarStatusPillAndStages(
            isRunning = isRunning,
            isConnecting = isConnecting,
            isError = isError,
            connectionStatus = connectionStatus
        )

        Spacer(modifier = Modifier.height(14.dp))

        RadarTelemetryHudCard(
            context = context,
            sysClipboard = sysClipboard,
            isRunning = isRunning,
            pingMs = pingMs,
            publicIp = publicIp,
            speedText = speedText,
            hasProfile = hasProfile,
            isRefreshing = isRefreshing,
            refreshRotation = refreshRotation,
            onCopyHaptic = { triggerRadarHapticFeedback(vibrator, view, RadarHapticKind.TAP) },
            onRefreshTriggered = {
                triggerRadarHapticFeedback(vibrator, view, RadarHapticKind.TAP)
                isRefreshing = true
            },
            onPingClick = onPingClick
        )
    }
}
