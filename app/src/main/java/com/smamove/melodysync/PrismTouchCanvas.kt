package com.smamove.melodysync

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PrismTouchCanvas(
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    var rawTouch by remember { mutableStateOf(Offset(0.5f, 0.45f)) }
    var isPressed by remember { mutableStateOf(false) }

    val smoothTouch by animateOffsetAsState(
        targetValue = rawTouch,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 150f),
        label = "loginPrismTouch"
    )

    val touchBoost by animateFloatAsState(
        targetValue = if (isPressed) 1.35f else 0.85f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 180f),
        label = "loginPrismBoost"
    )

    val transition = rememberInfiniteTransition(label = "loginPrismClock")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "loginPrismPhase"
    )

    // Pre-allocated primitive arrays (< 1 KB RAM, zero GC per frame)
    val moteCount = 32
    val moteX = remember { FloatArray(moteCount) { Random.nextFloat() } }
    val moteY = remember { FloatArray(moteCount) { Random.nextFloat() } }
    val moteSize = remember { FloatArray(moteCount) { 1.2f + Random.nextFloat() * 2.0f } }
    val moteSpeed = remember { FloatArray(moteCount) { 0.35f + Random.nextFloat() * 0.75f } }

    val pathR = remember { Path() }
    val pathG = remember { Path() }
    val pathB = remember { Path() }

    val haloCore = if (isDarkTheme) Color(0xFF38BDF8).copy(alpha = 0.20f) else Color(0xFF2563EB).copy(alpha = 0.12f)
    val haloRing = if (isDarkTheme) Color(0xFFA855F7).copy(alpha = 0.14f) else Color(0xFF7C3AED).copy(alpha = 0.08f)

    val strandR = if (isDarkTheme) Color(0xFFFF4D6D).copy(alpha = 0.52f) else Color(0xFFE11D48).copy(alpha = 0.20f)
    val strandG = if (isDarkTheme) Color(0xFF2EC4B6).copy(alpha = 0.58f) else Color(0xFF0284C7).copy(alpha = 0.22f)
    val strandB = if (isDarkTheme) Color(0xFF60A5FA).copy(alpha = 0.70f) else Color(0xFF4F46E5).copy(alpha = 0.25f)
    val dustColor = if (isDarkTheme) Color(0xFFE0F2FE) else Color(0xFF4F46E5)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        isPressed = true
                        rawTouch = Offset(
                            (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                            (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        )
                        tryAwaitRelease()
                        isPressed = false
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        isPressed = true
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
                    onDragEnd = { isPressed = false },
                    onDragCancel = { isPressed = false }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val tx = smoothTouch.x * w
        val ty = smoothTouch.y * h

        // Touch-following soft prism glow
        val radius = w * (if (isPressed) 0.72f else 0.56f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(haloCore, haloRing, Color.Transparent),
                center = Offset(tx, ty),
                radius = radius
            ),
            radius = radius,
            center = Offset(tx, ty)
        )

        // 7 iridescent curved light filaments that bend smoothly toward finger
        val count = 7
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val startX = w * (0.08f + t * 0.68f)
            val endX = w * (0.22f + t * 0.72f)
            val wave = sin(phase + i * 0.85f) * (w * 0.05f)
            val pull = (0.26f - t * 0.12f) * touchBoost

            val c1x = startX + wave + (tx - startX) * pull
            val c1y = h * 0.65f + (ty - h * 0.65f) * 0.24f
            val c2x = endX - wave + (tx - endX) * (pull * 0.85f)
            val c2y = h * 0.28f + (ty - h * 0.28f) * 0.18f

            val shift = (2.0f + t * 2.2f) * density
            val strokeW = (1.1f + (1f - t) * 0.85f) * density

            pathR.reset()
            pathR.moveTo(startX - shift, h + 12f)
            pathR.cubicTo(c1x - shift, c1y, c2x - shift, c2y, endX - shift, -12f)
            drawPath(pathR, color = strandR, style = Stroke(width = strokeW, cap = StrokeCap.Round))

            pathG.reset()
            pathG.moveTo(startX, h + 12f)
            pathG.cubicTo(c1x, c1y, c2x, c2y, endX, -12f)
            drawPath(pathG, color = strandG, style = Stroke(width = strokeW, cap = StrokeCap.Round))

            pathB.reset()
            pathB.moveTo(startX + shift, h + 12f)
            pathB.cubicTo(c1x + shift, c1y, c2x + shift, c2y, endX + shift, -12f)
            drawPath(pathB, color = strandB, style = Stroke(width = strokeW, cap = StrokeCap.Round))
        }

        // Subtle drifting stardust motes
        val cycle = phase / (2f * PI.toFloat())
        for (i in 0 until moteCount) {
            val x = ((moteX[i] + sin(phase * moteSpeed[i] + i) * 0.02f) * w)
            val y = (((moteY[i] - cycle * moteSpeed[i] * 0.22f) % 1f + 1f) % 1f) * h
            val twinkle = 0.35f + 0.65f * ((sin(phase * 2f + i) + 1f) * 0.5f)
            val alpha = (if (isDarkTheme) 0.42f else 0.20f) * twinkle
            drawCircle(
                color = dustColor.copy(alpha = alpha),
                radius = moteSize[i] * density,
                center = Offset(x, y)
            )
        }
    }
}