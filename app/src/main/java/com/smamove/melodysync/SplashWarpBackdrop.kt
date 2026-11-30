package com.smamove.melodysync

import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SplashWarpBackdrop(
    isDarkTheme: Boolean,
    isZoomingIntoTuna: Boolean,
    modifier: Modifier = Modifier
) {
    var rawTouch by remember { mutableStateOf(Offset(0.5f, 0.44f)) }
    val smoothOrigin by animateOffsetAsState(
        targetValue = if (isZoomingIntoTuna) Offset(0.5f, 0.44f) else rawTouch,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 130f),
        label = "splashWarpOrigin"
    )

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    timeSec += dt
                }
                lastNanos = now
            }
        }
    }

    // 110 3D warp stars (< 2.5 KB RAM)
    val starCount = 110
    val sxArr = remember { FloatArray(starCount) { (Random.nextFloat() * 2f - 1f) * 1.3f } }
    val syArr = remember { FloatArray(starCount) { (Random.nextFloat() * 2f - 1f) * 1.3f } }
    val szArr = remember { FloatArray(starCount) { 0.05f + Random.nextFloat() * 0.95f } }
    val speedArr = remember { FloatArray(starCount) { 0.35f + Random.nextFloat() * 0.55f } }
    val tintArr = remember { IntArray(starCount) { it % 4 } }

    val bgTop = if (isDarkTheme) Color(0xFF02040A) else Color(0xFFF3F6FF)
    val bgMid = if (isDarkTheme) Color(0xFF090F24) else Color(0xFFE7EEFF)
    val bgBottom = if (isDarkTheme) Color(0xFF03050D) else Color(0xFFF8FAFF)

    val cyanColor = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF2563EB)
    val violetColor = if (isDarkTheme) Color(0xFFC084FC) else Color(0xFF7C3AED)
    val goldColor = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFD97706)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        if (change != null) {
                            rawTouch = Offset(
                                (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.15f, 0.85f),
                                (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.15f, 0.85f)
                            )
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val cx = smoothOrigin.x * w
        val cy = smoothOrigin.y * h

        drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgMid, bgBottom)))

        // Cosmic core nebula behind Tuna
        val coreR = w * (0.58f + sin(timeSec * 2.4f) * 0.04f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    cyanColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                    violetColor.copy(alpha = if (isDarkTheme) 0.18f else 0.09f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = coreR
            ),
            radius = coreR,
            center = Offset(cx, cy)
        )

        // 3D Hyperspace Star Warp (accelerates during zoom-in)
        val zoomMultiplier = if (isZoomingIntoTuna) 2.8f else 1.0f
        for (i in 0 until starCount) {
            val zRaw = (szArr[i] - timeSec * speedArr[i] * zoomMultiplier) % 1f
            val z = (if (zRaw <= 0.04f) zRaw + 1f else zRaw).coerceIn(0.05f, 1f)
            val prevZ = (z + 0.07f * zoomMultiplier).coerceAtMost(1f)

            val x = cx + (sxArr[i] / z) * (w * 0.45f)
            val y = cy + (syArr[i] / z) * (h * 0.45f)
            if (x < -60f || x > w + 60f || y < -60f || y > h + 60f) continue

            val px = cx + (sxArr[i] / prevZ) * (w * 0.45f)
            val py = cy + (syArr[i] / prevZ) * (h * 0.45f)

            val alpha = (1f - z).coerceIn(0.15f, 1f) * (if (isDarkTheme) 0.95f else 0.50f)
            val color = when (tintArr[i]) {
                0 -> cyanColor
                1 -> violetColor
                2 -> goldColor
                else -> if (isDarkTheme) Color.White else Color(0xFF1E293B)
            }

            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, color.copy(alpha = alpha)),
                    start = Offset(px, py),
                    end = Offset(x, y)
                ),
                start = Offset(px, py),
                end = Offset(x, y),
                strokeWidth = ((1f - z) * 2.4f + 0.7f) * density,
                cap = StrokeCap.Round
            )
        }

        // Orbiting celestial rings around Tuna
        val ringCenter = Offset(cx, cy)
        rotate(degrees = -16f + timeSec * 14f, pivot = ringCenter) {
            val rx = 128.dp.toPx()
            val ry = 46.dp.toPx()
            drawOval(
                color = cyanColor.copy(alpha = if (isDarkTheme) 0.28f else 0.18f),
                topLeft = Offset(ringCenter.x - rx, ringCenter.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 1.4.dp.toPx())
            )
            val a1 = timeSec * 2.2f
            drawCircle(
                color = goldColor,
                radius = 4.dp.toPx(),
                center = Offset(ringCenter.x + cos(a1) * rx, ringCenter.y + sin(a1) * ry)
            )
        }

        rotate(degrees = 24f - timeSec * 10f, pivot = ringCenter) {
            val rx = 158.dp.toPx()
            val ry = 58.dp.toPx()
            drawOval(
                color = violetColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                topLeft = Offset(ringCenter.x - rx, ringCenter.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = 1.2.dp.toPx())
            )
            val a2 = -timeSec * 1.6f
            drawCircle(
                color = cyanColor,
                radius = 3.5.dp.toPx(),
                center = Offset(ringCenter.x + cos(a2) * rx, ringCenter.y + sin(a2) * ry)
            )
        }
    }
}