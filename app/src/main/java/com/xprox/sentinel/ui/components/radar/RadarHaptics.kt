package com.xprox.sentinel.ui.components.radar

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

internal enum class RadarHapticKind {
    CONNECT,
    DISCONNECT,
    TAP
}

internal data class HapticPrimitiveStep(
    val primitiveId: Int,
    val scale: Float,
    val delayMs: Int = 0
)

internal sealed interface RadarHapticPlan {
    data class Waveform(val timings: LongArray, val amplitudes: IntArray) : RadarHapticPlan
    data class Composition(val steps: List<HapticPrimitiveStep>) : RadarHapticPlan
    data class Predefined(val effectId: Int) : RadarHapticPlan
    data class OneShot(val durationMs: Long, val amplitude: Int) : RadarHapticPlan
    data class ViewFeedback(val constant: Int) : RadarHapticPlan
}

internal object RadarHaptics {
    // Tight double micro-impact (Haptic Lab W8) for VPN connect.
    internal val CONNECT_TIMINGS = longArrayOf(4L, 18L, 6L)
    internal val CONNECT_AMPLITUDES = intArrayOf(120, 0, 240)

    // Springy quick-rise + crisp click (Haptic Lab B6) for VPN disconnect.
    internal const val DISCONNECT_QUICK_RISE_SCALE = 0.45f
    internal const val DISCONNECT_CLICK_SCALE = 0.85f
    internal const val DISCONNECT_GAP_MS = 12

    // Subtle micro-tick for auxiliary HUD actions (copy IP, ping, refresh).
    internal const val TAP_TICK_SCALE = 0.50f

    internal fun selectButtonKind(isRunning: Boolean, isConnecting: Boolean): RadarHapticKind {
        return if (isRunning || isConnecting) {
            RadarHapticKind.DISCONNECT
        } else {
            RadarHapticKind.CONNECT
        }
    }

    @SuppressLint("NewApi")
    internal fun resolvePlan(
        kind: RadarHapticKind,
        hasVibrator: Boolean,
        sdkInt: Int,
        supportsPrimitives: (IntArray) -> Boolean
    ): RadarHapticPlan {
        if (!hasVibrator) {
            return RadarHapticPlan.ViewFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }

        return when (kind) {
            RadarHapticKind.CONNECT -> {
                RadarHapticPlan.Waveform(CONNECT_TIMINGS, CONNECT_AMPLITUDES)
            }

            RadarHapticKind.DISCONNECT -> {
                val disconnectIds = intArrayOf(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_CLICK
                )
                when {
                    sdkInt >= Build.VERSION_CODES.R && supportsPrimitives(disconnectIds) -> {
                        RadarHapticPlan.Composition(
                            listOf(
                                HapticPrimitiveStep(
                                    primitiveId = VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                                    scale = DISCONNECT_QUICK_RISE_SCALE,
                                    delayMs = 0
                                ),
                                HapticPrimitiveStep(
                                    primitiveId = VibrationEffect.Composition.PRIMITIVE_CLICK,
                                    scale = DISCONNECT_CLICK_SCALE,
                                    delayMs = DISCONNECT_GAP_MS
                                )
                            )
                        )
                    }

                    sdkInt >= Build.VERSION_CODES.Q -> {
                        RadarHapticPlan.Predefined(VibrationEffect.EFFECT_CLICK)
                    }

                    else -> {
                        RadarHapticPlan.OneShot(durationMs = 8L, amplitude = 200)
                    }
                }
            }

            RadarHapticKind.TAP -> {
                val tickIds = intArrayOf(VibrationEffect.Composition.PRIMITIVE_TICK)
                when {
                    sdkInt >= Build.VERSION_CODES.R && supportsPrimitives(tickIds) -> {
                        RadarHapticPlan.Composition(
                            listOf(
                                HapticPrimitiveStep(
                                    primitiveId = VibrationEffect.Composition.PRIMITIVE_TICK,
                                    scale = TAP_TICK_SCALE,
                                    delayMs = 0
                                )
                            )
                        )
                    }

                    sdkInt >= Build.VERSION_CODES.Q -> {
                        RadarHapticPlan.Predefined(VibrationEffect.EFFECT_TICK)
                    }

                    else -> {
                        RadarHapticPlan.OneShot(durationMs = 5L, amplitude = 150)
                    }
                }
            }
        }
    }

    internal fun trigger(
        vibrator: Vibrator?,
        view: View,
        kind: RadarHapticKind
    ) {
        try {
            val hasVibrator = vibrator?.hasVibrator() == true
            val plan = resolvePlan(
                kind = kind,
                hasVibrator = hasVibrator,
                sdkInt = Build.VERSION.SDK_INT,
                supportsPrimitives = { ids ->
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                        vibrator != null &&
                        vibrator.areAllPrimitivesSupported(*ids)
                }
            )
            playPlan(vibrator, view, plan)
        } catch (_: Throwable) {
            // Ignore hardware vibration exception
        }
    }

    private fun playPlan(
        vibrator: Vibrator?,
        view: View,
        plan: RadarHapticPlan
    ) {
        if (plan is RadarHapticPlan.ViewFeedback) {
            view.performHapticFeedback(plan.constant)
            return
        }
        if (vibrator == null) return

        val effect: VibrationEffect? = when (plan) {
            is RadarHapticPlan.Waveform -> {
                VibrationEffect.createWaveform(plan.timings, plan.amplitudes, -1)
            }

            is RadarHapticPlan.Composition -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val comp = VibrationEffect.startComposition()
                    plan.steps.forEach { step ->
                        comp.addPrimitive(step.primitiveId, step.scale, step.delayMs)
                    }
                    comp.compose()
                } else {
                    null
                }
            }

            is RadarHapticPlan.Predefined -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    VibrationEffect.createPredefined(plan.effectId)
                } else {
                    null
                }
            }

            is RadarHapticPlan.OneShot -> {
                VibrationEffect.createOneShot(plan.durationMs, plan.amplitude)
            }

            is RadarHapticPlan.ViewFeedback -> null
        }

        if (effect != null) {
            vibrateWithAlarmUsage(vibrator, effect)
        } else {
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }

    // USAGE_ALARM ensures haptic playback is not muted by vendor/MIUI touch-feedback gates.
    private fun vibrateWithAlarmUsage(vibrator: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
            vibrator.vibrate(effect, attrs)
        } else {
            vibrator.vibrate(effect)
        }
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

internal fun triggerRadarHapticFeedback(
    vibrator: Vibrator?,
    view: View,
    kind: RadarHapticKind = RadarHapticKind.TAP
) {
    RadarHaptics.trigger(vibrator, view, kind)
}
