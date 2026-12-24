package com.xprox.sentinel.ui.components.mascot

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke

internal data class MascotPalette(
    val activeArmor: Color,
    val eyeAccent: Color,
    val standbyMuted: Color,
    val standbyTip: Color,
    val titanium: Color,
    val titaniumLight: Color,
    val visorBg: Color,
    val armorTopRunning: Color,
    val armorMidRunning: Color,
    val armorBottomRunning: Color,
    val armorTopStandby: Color,
    val armorMidStandby: Color,
    val armorBottomStandby: Color
)

/**
 * Reusable geometry and stroke cache for [com.xprox.sentinel.ui.components.SentinelRobotMascot]
 * so per-frame animations allocate zero [Path] or [Stroke] objects.
 */
internal class MascotGeometryCache {
    private var cachedW = -1f
    private var cachedH = -1f
    private var cachedPalette: MascotPalette? = null

    var s = 1f
        private set
    var ox = 0f
        private set
    var oy = 0f
        private set

    var runningArmorBrush: Brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        private set
    var standbyArmorBrush: Brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
        private set

    val chassisPath = Path()
    val leftCowlingPath = Path()
    val rightCowlingPath = Path()
    val foreheadPath = Path()
    val visorPath = Path()
    val outerDiamondPath = Path()
    val innerPrismPath = Path()
    val singularityPath = Path()

    var chassisStroke = Stroke(width = 4f)
        private set
    var foreheadStroke = Stroke(width = 1f)
        private set
    var rivetStroke = Stroke(width = 0.6f)
        private set
    var visorStroke = Stroke(width = 0.8f)
        private set
    var clampStroke = Stroke(width = 0.8f)
        private set

    fun fx(x: Float): Float = x * s + ox
    fun fy(y: Float): Float = y * s + oy

    fun ensureSize(w: Float, h: Float, palette: MascotPalette) {
        if (cachedPalette != palette || cachedH != h) {
            cachedPalette = palette
            runningArmorBrush = Brush.verticalGradient(
                colors = listOf(palette.armorTopRunning, palette.armorMidRunning, palette.armorBottomRunning),
                startY = 0f,
                endY = h
            )
            standbyArmorBrush = Brush.verticalGradient(
                colors = listOf(palette.armorTopStandby, palette.armorMidStandby, palette.armorBottomStandby),
                startY = 0f,
                endY = h
            )
        }
        if (cachedW == w && cachedH == h) return
        cachedW = w
        cachedH = h
        s = minOf(w, h) / 100f
        ox = (w - 100f * s) / 2f
        oy = (h - 100f * s) / 2f

        chassisStroke = Stroke(width = 4.2f * s)
        foreheadStroke = Stroke(width = 0.9f * s)
        rivetStroke = Stroke(width = 0.6f * s)
        visorStroke = Stroke(width = 0.8f * s)
        clampStroke = Stroke(width = 0.8f * s)

        chassisPath.reset()
        chassisPath.arcTo(
            rect = Rect(
                left = fx(50f) - 34f * s,
                top = fy(48f) - 34f * s,
                right = fx(50f) + 34f * s,
                bottom = fy(48f) + 34f * s
            ),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 180f,
            forceMoveTo = true
        )
        chassisPath.lineTo(fx(84f), fy(68f))
        chassisPath.quadraticTo(fx(84f), fy(84f), fx(68f), fy(88f))
        chassisPath.lineTo(fx(50f), fy(92f))
        chassisPath.lineTo(fx(32f), fy(88f))
        chassisPath.quadraticTo(fx(16f), fy(84f), fx(16f), fy(68f))
        chassisPath.lineTo(fx(16f), fy(48f))
        chassisPath.close()

        leftCowlingPath.reset()
        leftCowlingPath.moveTo(fx(16f), fy(48f))
        leftCowlingPath.lineTo(fx(28f), fy(52f))
        leftCowlingPath.lineTo(fx(28f), fy(76f))
        leftCowlingPath.lineTo(fx(16f), fy(72f))
        leftCowlingPath.close()

        rightCowlingPath.reset()
        rightCowlingPath.moveTo(fx(84f), fy(48f))
        rightCowlingPath.lineTo(fx(72f), fy(52f))
        rightCowlingPath.lineTo(fx(72f), fy(76f))
        rightCowlingPath.lineTo(fx(84f), fy(72f))
        rightCowlingPath.close()

        foreheadPath.reset()
        foreheadPath.arcTo(
            rect = Rect(
                left = fx(50f) - 26f * s,
                top = fy(48f) - 26f * s,
                right = fx(50f) + 26f * s,
                bottom = fy(48f) + 26f * s
            ),
            startAngleDegrees = 205f,
            sweepAngleDegrees = 130f,
            forceMoveTo = true
        )

        visorPath.reset()
        visorPath.moveTo(fx(26f), fy(33f))
        visorPath.lineTo(fx(74f), fy(33f))
        visorPath.lineTo(fx(74f), fy(49f))
        visorPath.lineTo(fx(50f), fy(54f))
        visorPath.lineTo(fx(26f), fy(49f))
        visorPath.close()

        outerDiamondPath.reset()
        outerDiamondPath.moveTo(fx(50f), fy(51f))
        outerDiamondPath.lineTo(fx(63f), fy(64f))
        outerDiamondPath.lineTo(fx(50f), fy(84f))
        outerDiamondPath.lineTo(fx(37f), fy(64f))
        outerDiamondPath.close()

        innerPrismPath.reset()
        innerPrismPath.moveTo(fx(50f), fy(56f))
        innerPrismPath.lineTo(fx(57f), fy(64f))
        innerPrismPath.lineTo(fx(50f), fy(78f))
        innerPrismPath.lineTo(fx(43f), fy(64f))
        innerPrismPath.close()

        singularityPath.reset()
        singularityPath.moveTo(fx(50f), fy(60f))
        singularityPath.lineTo(fx(54f), fy(64f))
        singularityPath.lineTo(fx(50f), fy(70f))
        singularityPath.lineTo(fx(46f), fy(64f))
        singularityPath.close()
    }
}

internal fun DrawScope.drawMascotAntennaeAndWaves(
    geo: MascotGeometryCache,
    isRunning: Boolean,
    isAwake: Float,
    radioWaveProgress: Float,
    animatedArmorColor: Color,
    palette: MascotPalette
) {
    val s = geo.s
    val antennaStrokeWidth = 4.0f * s
    val leftTip = Offset(geo.fx(18f), geo.fy(5f))
    val rightTip = Offset(geo.fx(82f), geo.fy(5f))

    drawLine(
        color = animatedArmorColor,
        start = Offset(geo.fx(32f), geo.fy(21f)),
        end = leftTip,
        strokeWidth = antennaStrokeWidth,
        cap = StrokeCap.Round
    )
    drawLine(
        color = animatedArmorColor,
        start = Offset(geo.fx(68f), geo.fy(21f)),
        end = rightTip,
        strokeWidth = antennaStrokeWidth,
        cap = StrokeCap.Round
    )

    val tipColor = if (isRunning) Color.White else palette.standbyTip
    drawCircle(color = tipColor, radius = 3.2f * s, center = leftTip)
    drawCircle(color = tipColor, radius = 3.2f * s, center = rightTip)

    if (isAwake > 0.05f) {
        val waveAlpha = (0.35f * (1f - radioWaveProgress)) * isAwake
        val waveRadius = (3.0f + radioWaveProgress * 7.5f) * s
        val waveStroke = Stroke(width = 1.3f * s)
        drawCircle(
            color = animatedArmorColor.copy(alpha = waveAlpha),
            radius = waveRadius,
            center = leftTip,
            style = waveStroke
        )
        drawCircle(
            color = animatedArmorColor.copy(alpha = waveAlpha),
            radius = waveRadius,
            center = rightTip,
            style = waveStroke
        )
    }
}

internal fun DrawScope.drawMascotChassisAndVisor(
    geo: MascotGeometryCache,
    armorBrush: Brush,
    isRunning: Boolean,
    isAwake: Float,
    sleepProgress: Float,
    eyeOpenness: Float,
    animatedArmorColor: Color,
    animatedEyeColor: Color,
    standbyColor: Color,
    palette: MascotPalette
) {
    val s = geo.s
    drawPath(path = geo.chassisPath, brush = armorBrush, style = Fill)
    drawPath(path = geo.chassisPath, color = animatedArmorColor, style = geo.chassisStroke)

    val cowlingColor = animatedArmorColor.copy(alpha = 0.28f * isAwake + 0.12f * sleepProgress)
    drawPath(path = geo.leftCowlingPath, color = cowlingColor, style = Fill)
    drawPath(path = geo.rightCowlingPath, color = cowlingColor, style = Fill)

    val gridColor = Color.White.copy(alpha = 0.20f)
    drawLine(gridColor, Offset(geo.fx(19f), geo.fy(56f)), Offset(geo.fx(25f), geo.fy(58f)), strokeWidth = 0.8f * s)
    drawLine(gridColor, Offset(geo.fx(19f), geo.fy(62f)), Offset(geo.fx(25f), geo.fy(64f)), strokeWidth = 0.8f * s)
    drawLine(gridColor, Offset(geo.fx(81f), geo.fy(56f)), Offset(geo.fx(75f), geo.fy(58f)), strokeWidth = 0.8f * s)
    drawLine(gridColor, Offset(geo.fx(81f), geo.fy(62f)), Offset(geo.fx(75f), geo.fy(64f)), strokeWidth = 0.8f * s)

    val isActiveBars = isRunning && isAwake > 0.3f
    val barColor = if (isActiveBars) palette.activeArmor else Color.White.copy(alpha = 0.18f)
    for (b in 0 until 4) {
        val barH = (1.6f + b * 0.9f) * s
        val barY = geo.fy(50f + (3 - b) * 1.8f)
        drawRect(color = barColor, topLeft = Offset(geo.fx(19f + b * 2.0f), barY), size = Size(1.5f * s, barH))
        drawRect(color = barColor, topLeft = Offset(geo.fx(79f - b * 2.0f), barY), size = Size(1.5f * s, barH))
    }

    drawPath(path = geo.foreheadPath, color = Color.White.copy(alpha = 0.16f), style = geo.foreheadStroke)

    val rivetHighlight = Color.White.copy(alpha = 0.3f)
    val leftRivet = Offset(geo.fx(28f), geo.fy(28f))
    val rightRivet = Offset(geo.fx(72f), geo.fy(28f))
    drawCircle(color = palette.titaniumLight, radius = 1.0f * s, center = leftRivet)
    drawCircle(color = rivetHighlight, radius = 1.0f * s, center = leftRivet, style = geo.rivetStroke)
    drawCircle(color = palette.titaniumLight, radius = 1.0f * s, center = rightRivet)
    drawCircle(color = rivetHighlight, radius = 1.0f * s, center = rightRivet, style = geo.rivetStroke)

    drawPath(path = geo.visorPath, color = palette.visorBg, style = Fill)
    drawPath(path = geo.visorPath, color = Color.White.copy(alpha = 0.12f), style = geo.visorStroke)

    val currentAperture = maxOf(0.08f, eyeOpenness * isAwake)
    if (currentAperture > 0.18f) {
        val eyeW = 12f * s
        val eyeH = 7.0f * s * currentAperture
        val eyeCorner = CornerRadius(1.5f * s, 1.5f * s)
        val eyeTop = geo.fy(37.5f) - eyeH / 2f
        drawRoundRect(
            color = animatedEyeColor,
            topLeft = Offset(geo.fx(31f), eyeTop),
            size = Size(eyeW, eyeH),
            cornerRadius = eyeCorner
        )
        drawRoundRect(
            color = animatedEyeColor,
            topLeft = Offset(geo.fx(57f), eyeTop),
            size = Size(eyeW, eyeH),
            cornerRadius = eyeCorner
        )
    } else {
        val slitColor = if (isRunning) palette.eyeAccent else standbyColor
        val slitWidth = (2.2f * sleepProgress + 1.2f * isAwake) * s
        drawLine(
            color = slitColor,
            start = Offset(geo.fx(30f), geo.fy(37.5f)),
            end = Offset(geo.fx(44f), geo.fy(37.5f)),
            strokeWidth = slitWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = slitColor,
            start = Offset(geo.fx(56f), geo.fy(37.5f)),
            end = Offset(geo.fx(70f), geo.fy(37.5f)),
            strokeWidth = slitWidth,
            cap = StrokeCap.Round
        )
    }
}

internal fun DrawScope.drawMascotReactorCore(
    geo: MascotGeometryCache,
    isRunning: Boolean,
    isAwake: Float,
    reactorGlow: Float,
    animatedArmorColor: Color,
    palette: MascotPalette
) {
    val s = geo.s
    val clampHighlight = Color.White.copy(alpha = 0.2f)
    val clampX = geo.fx(46f)
    val clampSize = Size(8f * s, 3.2f * s)

    val topClamp = Offset(clampX, geo.fy(48f))
    drawRect(color = palette.titanium, topLeft = topClamp, size = clampSize)
    drawRect(color = clampHighlight, topLeft = topClamp, size = clampSize, style = geo.clampStroke)

    val bottomClamp = Offset(clampX, geo.fy(84f))
    drawRect(color = palette.titanium, topLeft = bottomClamp, size = clampSize)
    drawRect(color = clampHighlight, topLeft = bottomClamp, size = clampSize, style = geo.clampStroke)

    drawPath(path = geo.outerDiamondPath, color = animatedArmorColor, style = Fill)
    drawPath(
        path = geo.innerPrismPath,
        color = if (isRunning) palette.eyeAccent else palette.standbyMuted,
        style = Fill
    )

    val heartAlpha = (0.75f + (reactorGlow - 1.0f) * 0.4f * isAwake).coerceIn(0f, 1f)
    drawPath(
        path = geo.singularityPath,
        color = Color.White.copy(alpha = heartAlpha),
        style = Fill
    )
}
