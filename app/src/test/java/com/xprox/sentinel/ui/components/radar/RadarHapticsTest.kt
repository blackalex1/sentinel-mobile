package com.xprox.sentinel.ui.components.radar

import android.os.Build
import android.os.VibrationEffect
import android.view.HapticFeedbackConstants
import android.view.View
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class RadarHapticsTest {

    @Test
    fun selectButtonKind_returnsConnectWhenIdle_andDisconnectWhenActiveOrConnecting() {
        assertEquals(
            RadarHapticKind.CONNECT,
            RadarHaptics.selectButtonKind(isRunning = false, isConnecting = false)
        )
        assertEquals(
            RadarHapticKind.DISCONNECT,
            RadarHaptics.selectButtonKind(isRunning = true, isConnecting = false)
        )
        assertEquals(
            RadarHapticKind.DISCONNECT,
            RadarHaptics.selectButtonKind(isRunning = false, isConnecting = true)
        )
        assertEquals(
            RadarHapticKind.DISCONNECT,
            RadarHaptics.selectButtonKind(isRunning = true, isConnecting = true)
        )
    }

    @Test
    fun resolvePlan_connectUsesTightDoubleMicroImpactWaveform() {
        val plan = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.CONNECT,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            supportsPrimitives = { true }
        )

        assertTrue(plan is RadarHapticPlan.Waveform)
        val waveform = plan as RadarHapticPlan.Waveform
        assertArrayEquals(longArrayOf(4L, 18L, 6L), waveform.timings)
        assertArrayEquals(intArrayOf(120, 0, 240), waveform.amplitudes)
    }

    @Test
    fun resolvePlan_disconnectUsesQuickRisePlusClickWhenPrimitivesSupported() {
        val plan = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.DISCONNECT,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.R,
            supportsPrimitives = { true }
        )

        assertTrue(plan is RadarHapticPlan.Composition)
        val steps = (plan as RadarHapticPlan.Composition).steps
        assertEquals(2, steps.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, steps[0].primitiveId)
        assertEquals(0.45f, steps[0].scale, 0.001f)
        assertEquals(0, steps[0].delayMs)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_CLICK, steps[1].primitiveId)
        assertEquals(0.85f, steps[1].scale, 0.001f)
        assertEquals(12, steps[1].delayMs)
    }

    @Test
    fun resolvePlan_disconnectFallsBackToPredefinedAndOneShot() {
        val api30NoPrimitives = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.DISCONNECT,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.R,
            supportsPrimitives = { false }
        )
        assertEquals(RadarHapticPlan.Predefined(VibrationEffect.EFFECT_CLICK), api30NoPrimitives)

        val api29 = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.DISCONNECT,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.Q,
            supportsPrimitives = { true }
        )
        assertEquals(RadarHapticPlan.Predefined(VibrationEffect.EFFECT_CLICK), api29)

        val api28 = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.DISCONNECT,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.P,
            supportsPrimitives = { false }
        )
        assertEquals(RadarHapticPlan.OneShot(durationMs = 8L, amplitude = 200), api28)
    }

    @Test
    fun resolvePlan_tapUsesTickPrimitiveWithCleanFallbacks() {
        val api30Supported = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.TAP,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.R,
            supportsPrimitives = { true }
        )
        assertTrue(api30Supported is RadarHapticPlan.Composition)
        val steps = (api30Supported as RadarHapticPlan.Composition).steps
        assertEquals(1, steps.size)
        assertEquals(VibrationEffect.Composition.PRIMITIVE_TICK, steps[0].primitiveId)
        assertEquals(0.50f, steps[0].scale, 0.001f)

        val api29Fallback = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.TAP,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.Q,
            supportsPrimitives = { false }
        )
        assertEquals(RadarHapticPlan.Predefined(VibrationEffect.EFFECT_TICK), api29Fallback)

        val api28Fallback = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.TAP,
            hasVibrator = true,
            sdkInt = Build.VERSION_CODES.P,
            supportsPrimitives = { false }
        )
        assertEquals(RadarHapticPlan.OneShot(durationMs = 5L, amplitude = 150), api28Fallback)
    }

    @Test
    fun resolvePlan_withoutVibratorFallsBackToViewContextClick() {
        val plan = RadarHaptics.resolvePlan(
            kind = RadarHapticKind.CONNECT,
            hasVibrator = false,
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            supportsPrimitives = { true }
        )
        assertEquals(RadarHapticPlan.ViewFeedback(HapticFeedbackConstants.CONTEXT_CLICK), plan)
    }

    @Test
    fun trigger_withNullVibratorPerformsViewHapticFeedback() {
        val view: View = mock()
        RadarHaptics.trigger(vibrator = null, view = view, kind = RadarHapticKind.CONNECT)
        verify(view).performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    }
}
