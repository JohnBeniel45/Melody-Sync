package com.smamove.melodysync.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PrismTouchBackground(
    modifier: Modifier = Modifier,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Smooth spring-backed touch focal point
    var rawTouch by remember { mutableStateOf(Offset.Unspecified) }
    var isTouching by remember { mutableStateOf(false) }

    val smoothTouch by animateOffsetAsState(
        targetValue = if (rawTouch == Offset.Unspecified) Offset(0.5f, 0.42f) else rawTouch,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 140f),
        label = "touchSpring"
    )

    // Continuous lightweight phase clock (zero allocations)
    val infiniteTransition = rememberInfiniteTransition(label = "prismClock")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )

    // Pre-allocated primitive arrays for 28 ambient dust motes (< 1 KB RAM)
    val moteCount = 28
    val moteX = remember { FloatArray(moteCount) { Random.nextFloat() } }
    val moteY = remember { FloatArray(moteCount) { Random.nextFloat() } }
    val moteR = remember { FloatArray(moteCount) { 1.2f + Random.nextFloat() * 2.2f } }
    val moteSpeed = remember { FloatArray(moteCount) { 0.4f + Random.nextFloat() * 0.8f } }

    // Reusable Path objects to avoid per-frame GC churn
    val pathR = remember { Path() }
    val pathG = remember { Path() }
    val pathB = remember { Path() }

    // Theme-tuned palettes
    val bgTop = if (darkTheme) Color(0xFF06080F) else Color(0xFFF6F8FC)
    val bgBottom = if (darkTheme) Color(0xFF0B1020) else Color(0xFFEDF1FA)

    val haloPrimary = if (darkTheme) Color(0xFF38BDF8).copy(alpha = 0.22f) else Color(0xFF3B82F6).copy(alpha = 0.13f)
    val haloSecondary = if (darkTheme) Color(0xFFA855F7).copy(alpha = 0.18f) else Color(0xFF8B5CF6).copy(alpha = 0.10f)

    val prismRed = if (darkTheme) Color(0xFFFF4D6D).copy(alpha = 0.55f) else Color(0xFFF43F5E).copy(alpha = 0.22f)
    val prismGreen = if (darkTheme) Color(0xFF2EC4B6).copy(alpha = 0.60f) else Color(0xFF0EA5E9).copy(alpha = 0.24f)
    val prismBlue = if (darkTheme) Color(0xFF4EA8DE).copy(alpha = 0.72f) else Color(0xFF6366F1).copy(alpha = 0.28f)
    val moteColor = if (darkTheme) Color(0xFFBAE6FD) else Color(0xFF6366F1)

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        isTouching = true
                        rawTouch = Offset(
                            (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                            (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        )
                        tryAwaitRelease()
                        isTouching = false
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isTouching = true
                        rawTouch = Offset(
                            (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                            (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        )
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        rawTouch = Offset(
                            (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                            (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        )
                    },
                    onDragEnd = { isTouching = false },
                    onDragCancel = { isTouching = false }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tx = smoothTouch.x * w
            val ty = smoothTouch.y * h

            // 1. Clean base gradient
            drawRect(
                brush = Brush.verticalGradient(listOf(bgTop, bgBottom))
            )

            // 2. Soft nebula / touch-following glow
            val glowRadius = w * (if (isTouching) 0.75f else 0.62f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(haloPrimary, haloSecondary, Color.Transparent),
                    center = Offset(tx, ty),
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = Offset(tx, ty)
            )

            // 3. Iridescent RGB-refracted curved strings (7 clean strands, bends toward finger)
            val strandCount = 7
            for (i in 0 until strandCount) {
                val t = i.toFloat() / (strandCount - 1)
                val startX = w * (0.08f + t * 0.68f)
                val endX = w * (0.22f + t * 0.72f)
                val sway = sin(phase + i * 0.85f) * (w * 0.055f)

                // Pull control points subtly toward user's finger
                val pullFactor = (0.28f - t * 0.14f) * (if (isTouching) 1.35f else 0.85f)
                val ctrl1X = startX + sway + (tx - startX) * pullFactor
                val ctrl1Y = h * 0.66f + (ty - h * 0.66f) * 0.25f
                val ctrl2X = endX - sway + (tx - endX) * (pullFactor * 0.8f)
                val ctrl2Y = h * 0.28f + (ty - h * 0.28f) * 0.20f

                val rgbShift = (2.2f + t * 2.4f) * density
                val strokeWidth = (1.1f + (1f - t) * 0.9f) * density

                // Red channel strand
                pathR.reset()
                pathR.moveTo(startX - rgbShift, h + 12f)
                pathR.cubicTo(ctrl1X - rgbShift, ctrl1Y, ctrl2X - rgbShift, ctrl2Y, endX - rgbShift, -12f)
                drawPath(pathR, color = prismRed, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

                // Green/Cyan channel strand
                pathG.reset()
                pathG.moveTo(startX, h + 12f)
                pathG.cubicTo(ctrl1X, ctrl1Y, ctrl2X, ctrl2Y, endX, -12f)
                drawPath(pathG, color = prismGreen, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))

                // Blue/Indigo channel strand
                pathB.reset()
                pathB.moveTo(startX + rgbShift, h + 12f)
                pathB.cubicTo(ctrl1X + rgbShift, ctrl1Y, ctrl2X + rgbShift, ctrl2Y, endX + rgbShift, -12f)
                drawPath(pathB, color = prismBlue, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
            }

            // 4. Subtle drifting stardust motes
            for (i in 0 until moteCount) {
                val driftX = ((moteX[i] + sin(phase * moteSpeed[i] + i) * 0.025f) * w)
                val driftY = (((moteY[i] - (phase / (2f * PI.toFloat())) * moteSpeed[i] * 0.25f) % 1f + 1f) % 1f) * h
                val twinkle = 0.35f + 0.65f * ((sin(phase * 2f + i) + 1f) * 0.5f)
                val alpha = (if (darkTheme) 0.45f else 0.22f) * twinkle
                drawCircle(
                    color = moteColor.copy(alpha = alpha),
                    radius = moteR[i] * density,
                    center = Offset(driftX, driftY)
                )
            }
        }

        // Your login card / form sits cleanly above the canvas
        content()
    }
}