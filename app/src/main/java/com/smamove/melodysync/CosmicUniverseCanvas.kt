package com.smamove.melodysync

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun CosmicUniverseCanvas(
    isDarkTheme: Boolean,
    touchNormalized: Offset,
    isTouching: Boolean,
    rippleTrigger: Int,
    rippleOrigin: Offset,
    modifier: Modifier = Modifier
) {
    // Fluid iOS-style spring camera tracking user's finger
    val smoothTouch by animateOffsetAsState(
        targetValue = touchNormalized,
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 115f
        ),
        label = "cosmicTouchSpring"
    )

    val touchEnergy by animateFloatAsState(
        targetValue = if (isTouching) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = 160f
        ),
        label = "cosmicTouchEnergy"
    )

    // Expanding gravity ripple on every tap
    val rippleProgress = remember { Animatable(1f) }
    LaunchedEffect(rippleTrigger) {
        if (rippleTrigger > 0) {
            rippleProgress.snapTo(0f)
            rippleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing)
            )
        }
    }

    // Continuous 60/120fps time clock (never resets or stutters)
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

    // 95 3D stars in primitive FloatArrays (< 2 KB RAM, zero GC churn)
    val starCount = 95
    val starX = remember { FloatArray(starCount) { (Random.nextFloat() * 2f - 1f) * 1.4f } }
    val starY = remember { FloatArray(starCount) { (Random.nextFloat() * 2f - 1f) * 1.4f } }
    val starZ = remember { FloatArray(starCount) { 0.08f + Random.nextFloat() * 0.92f } }
    val starSpeed = remember { FloatArray(starCount) { 0.05f + Random.nextFloat() * 0.11f } }
    val starTint = remember { IntArray(starCount) { Random.nextInt(4) } }

    // Theme-tuned palettes
    val bgTop = if (isDarkTheme) Color(0xFF02040B) else Color(0xFFF3F6FF)
    val bgMid = if (isDarkTheme) Color(0xFF080D1F) else Color(0xFFE7EEFF)
    val bgBottom = if (isDarkTheme) Color(0xFF040612) else Color(0xFFF8FAFF)

    val nebulaCyan = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF2563EB)
    val nebulaViolet = if (isDarkTheme) Color(0xFFA855F7) else Color(0xFF7C3AED)
    val sunCore = if (isDarkTheme) Color(0xFFFFF7CC) else Color(0xFFFFB74D)
    val sunGlow = if (isDarkTheme) Color(0xFFFF9F1C) else Color(0xFFF59E0B)
    val orbitColor = if (isDarkTheme) Color(0xFFFFFFFF).copy(alpha = 0.11f) else Color(0xFF334155).copy(alpha = 0.12f)

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.44f

        // Parallax camera shift driven by finger
        val parallaxX = (smoothTouch.x - 0.5f) * w * 0.16f
        val parallaxY = (smoothTouch.y - 0.5f) * h * 0.12f
        val tx = smoothTouch.x * w
        val ty = smoothTouch.y * h

        // 1. Deep space / celestial base gradient
        drawRect(brush = Brush.verticalGradient(listOf(bgTop, bgMid, bgBottom)))

        // 2. Drifting cosmic nebulae with opposite-depth parallax
        val neb1Center = Offset(w * 0.24f - parallaxX * 0.55f, h * 0.22f - parallaxY * 0.55f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    nebulaViolet.copy(alpha = if (isDarkTheme) 0.24f else 0.12f),
                    Color.Transparent
                ),
                center = neb1Center,
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = neb1Center
        )

        val neb2Center = Offset(w * 0.80f + parallaxX * 0.45f, h * 0.76f + parallaxY * 0.45f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    nebulaCyan.copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                    Color.Transparent
                ),
                center = neb2Center,
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = neb2Center
        )

        // 3. 3D Perspective Starfield (stars zoom smoothly toward camera)
        val warpBoost = 1f + touchEnergy * 1.4f
        for (i in 0 until starCount) {
            val zRaw = (starZ[i] - timeSec * starSpeed[i] * warpBoost) % 1f
            val z = (if (zRaw <= 0.04f) zRaw + 1f else zRaw).coerceIn(0.05f, 1f)
            val prevZ = (z + 0.025f * warpBoost).coerceAtMost(1f)

            val sx = cx + (starX[i] / z) * (w * 0.42f) + parallaxX * (1.2f - z)
            val sy = cy + (starY[i] / z) * (h * 0.42f) + parallaxY * (1.2f - z)

            if (sx < -40f || sx > w + 40f || sy < -40f || sy > h + 40f) continue

            val px = cx + (starX[i] / prevZ) * (w * 0.42f) + parallaxX * (1.2f - prevZ)
            val py = cy + (starY[i] / prevZ) * (h * 0.42f) + parallaxY * (1.2f - prevZ)

            val depthAlpha = (1f - z).coerceIn(0.15f, 1f) * (if (isDarkTheme) 0.92f else 0.48f)
            val starColor = when (starTint[i]) {
                0 -> if (isDarkTheme) Color(0xFFFFFFFF) else Color(0xFF1E293B)
                1 -> if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF2563EB)
                2 -> if (isDarkTheme) Color(0xFFD8B4FE) else Color(0xFF7C3AED)
                else -> if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFD97706)
            }

            // Motion streak when close or when user is touching
            if (z < 0.55f || touchEnergy > 0.2f) {
                drawLine(
                    color = starColor.copy(alpha = depthAlpha * 0.65f),
                    start = Offset(px, py),
                    end = Offset(sx, sy),
                    strokeWidth = ((1f - z) * 2.1f + 0.6f) * density,
                    cap = StrokeCap.Round
                )
            }

            drawCircle(
                color = starColor.copy(alpha = depthAlpha),
                radius = ((1f - z) * 1.9f + 0.55f) * density,
                center = Offset(sx, sy)
            )
        }

        // 4. Interactive Solar System (tilted orbits + Sun + 5 orbiting planets)
        val solarCenter = Offset(cx + parallaxX * 0.65f, cy + parallaxY * 0.65f)
        val tiltDegrees = -18f + (smoothTouch.x - 0.5f) * 10f
        val orbitRadiiX = floatArrayOf(w * 0.22f, w * 0.34f, w * 0.48f, w * 0.64f, w * 0.80f)
        val orbitRadiiY = floatArrayOf(w * 0.085f, w * 0.135f, w * 0.195f, w * 0.265f, w * 0.335f)
        val orbitSpeeds = floatArrayOf(0.55f, 0.36f, 0.24f, 0.16f, 0.11f)
        val startAngles = floatArrayOf(0.6f, 2.3f, 4.1f, 1.1f, 5.2f)

        rotate(degrees = tiltDegrees, pivot = solarCenter) {
            // Draw elliptical orbit paths
            for (o in orbitRadiiX.indices) {
                val rx = orbitRadiiX[o]
                val ry = orbitRadiiY[o]
                drawOval(
                    color = orbitColor,
                    topLeft = Offset(solarCenter.x - rx, solarCenter.y - ry),
                    size = Size(rx * 2f, ry * 2f),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Glowing Sun at the center
            val sunPulse = 1f + sin(timeSec * 2.2f) * 0.05f + touchEnergy * 0.08f
            val sunCoronaR = 54.dp.toPx() * sunPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        sunCore.copy(alpha = if (isDarkTheme) 0.90f else 0.72f),
                        sunGlow.copy(alpha = if (isDarkTheme) 0.42f else 0.24f),
                        Color.Transparent
                    ),
                    center = solarCenter,
                    radius = sunCoronaR
                ),
                radius = sunCoronaR,
                center = solarCenter
            )
            drawCircle(
                color = sunCore.copy(alpha = if (isDarkTheme) 0.95f else 0.85f),
                radius = 14.dp.toPx() * sunPulse,
                center = solarCenter
            )

            // Orbiting Planets
            for (p in orbitRadiiX.indices) {
                val angle = startAngles[p] + timeSec * orbitSpeeds[p]
                val px = solarCenter.x + cos(angle) * orbitRadiiX[p]
                val py = solarCenter.y + sin(angle) * orbitRadiiY[p]
                val depthScale = 0.82f + 0.32f * ((sin(angle) + 1f) * 0.5f)
                val pCenter = Offset(px, py)

                when (p) {
                    0 -> { // Mercury / warm ember
                        val r = 4.5.dp.toPx() * depthScale
                        drawCircle(Color(0xFFF59E0B), radius = r, center = pCenter)
                    }
                    1 -> { // Earth (cyan-blue with soft atmosphere)
                        val r = 8.5.dp.toPx() * depthScale
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF38BDF8), Color(0xFF1D4ED8)),
                                center = Offset(px - r * 0.3f, py - r * 0.3f),
                                radius = r * 1.4f
                            ),
                            radius = r,
                            center = pCenter
                        )
                    }
                    2 -> { // Mars / coral
                        val r = 6.dp.toPx() * depthScale
                        drawCircle(Color(0xFFFB7185), radius = r, center = pCenter)
                    }
                    3 -> { // Saturn with tilted rings
                        val r = 11.dp.toPx() * depthScale
                        drawOval(
                            color = if (isDarkTheme) Color(0xFFFDE68A).copy(alpha = 0.55f) else Color(0xFFD97706).copy(alpha = 0.45f),
                            topLeft = Offset(px - r * 2.1f, py - r * 0.62f),
                            size = Size(r * 4.2f, r * 1.24f),
                            style = Stroke(width = 2.4.dp.toPx() * depthScale)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFFFEF08A), Color(0xFFD97706)),
                                center = Offset(px - r * 0.25f, py - r * 0.25f),
                                radius = r * 1.3f
                            ),
                            radius = r,
                            center = pCenter
                        )
                    }
                    else -> { // Distant Neptune / indigo giant
                        val r = 9.dp.toPx() * depthScale
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF818CF8), Color(0xFF312E81)),
                                center = Offset(px - r * 0.25f, py - r * 0.25f),
                                radius = r * 1.3f
                            ),
                            radius = r,
                            center = pCenter
                        )
                    }
                }
            }
        }

        // 5. Touch-following cosmic aura
        if (touchEnergy > 0.02f) {
            val auraR = w * 0.36f * (0.7f + 0.3f * touchEnergy)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        nebulaCyan.copy(alpha = (if (isDarkTheme) 0.28f else 0.16f) * touchEnergy),
                        nebulaViolet.copy(alpha = (if (isDarkTheme) 0.14f else 0.08f) * touchEnergy),
                        Color.Transparent
                    ),
                    center = Offset(tx, ty),
                    radius = auraR
                ),
                radius = auraR,
                center = Offset(tx, ty)
            )
        }

        // 6. Expanding gravity ripple on tap
        val rp = rippleProgress.value
        if (rp < 0.99f) {
            val rOrigin = Offset(rippleOrigin.x * w, rippleOrigin.y * h)
            val ringRadius = (18.dp.toPx() + rp * w * 0.48f)
            val ringAlpha = (1f - rp) * (if (isDarkTheme) 0.55f else 0.35f)
            drawCircle(
                color = nebulaCyan.copy(alpha = ringAlpha),
                radius = ringRadius,
                center = rOrigin,
                style = Stroke(width = (2.2.dp.toPx() * (1f - rp * 0.6f)))
            )
        }
    }
}