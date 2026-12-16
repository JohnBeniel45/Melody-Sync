package com.smamove.melodysync

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

private enum class CosmicMotifKind { GUITAR, PICK, BEAMEAD_NOTE, SINGLE_NOTE }

private class DustMote(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val baseVx: Float,
    val baseVy: Float,
    val radius: Float,
    val alpha: Float,
    val phase: Float,
    val hueIdx: Int
)

private class CosmicMotif(
    val kind: CosmicMotifKind,
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val baseVx: Float,
    val baseVy: Float,
    var angle: Float,
    val spin: Float,
    val scaleFactor: Float,
    val phase: Float,
    val hueIdx: Int
)

private class TouchRipple(
    val x: Float,
    val y: Float,
    var radius: Float = 8f,
    val maxRadius: Float = 220f,
    var alpha: Float = 0.55f
)

private class MusicSpark(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float = 0f,
    val maxLife: Float = 0.85f,
    val isBeamed: Boolean
)

@Composable
fun CosmicUniverseCanvas(
    modifier: Modifier = Modifier,
    interactive: Boolean = true
) {
    val colors = LocalMelodySyncColors.current
    val isDark = colors.isDark

    val motes = remember { mutableListOf<DustMote>() }
    val motifs = remember { mutableListOf<CosmicMotif>() }
    val ripples = remember { mutableListOf<TouchRipple>() }
    val sparks = remember { mutableListOf<MusicSpark>() }
    val pointerPos = remember { floatArrayOf(-1000f, -1000f, 0f) } // x, y, active(1/0)
    var frameTick by remember { mutableLongStateOf(0L) }

    val guitarPath = remember {
        Path().apply {
            moveTo(0f, -24f)
            cubicTo(22f, -24f, 25f, -3f, 13f, 5f)
            cubicTo(30f, 15f, 32f, 44f, 0f, 44f)
            cubicTo(-32f, 44f, -30f, 15f, -13f, 5f)
            cubicTo(-25f, -3f, -22f, -24f, 0f, -24f)
            close()
        }
    }

    val pickPath = remember {
        Path().apply {
            moveTo(0f, 22f)
            cubicTo(-18f, 8f, -21f, -15f, 0f, -20f)
            cubicTo(21f, -15f, 18f, 8f, 0f, 22f)
            close()
        }
    }

    LaunchedEffect(Unit) {
        var lastMs = withFrameMillis { it }
        while (true) {
            val nowMs = withFrameMillis { it }
            val dt = ((nowMs - lastMs) / 1000f).coerceIn(0.004f, 0.05f)
            lastMs = nowMs

            // Update motes
            val stepScale = dt * 60f
            for (i in 0 until motes.size) {
                val m = motes[i]
                if (pointerPos[2] > 0.5f) {
                    val dx = pointerPos[0] - m.x
                    val dy = pointerPos[1] - m.y
                    val dist = hypot(dx, dy)
                    if (dist in 12f..220f) {
                        val pull = (1f - dist / 220f) * 0.08f
                        m.vx += (dx / dist) * pull
                        m.vy += (dy / dist) * pull
                    }
                }
                m.vx += (m.baseVx - m.vx) * 0.04f
                m.vy += (m.baseVy - m.vy) * 0.04f
                m.x += m.vx * stepScale
                m.y += m.vy * stepScale
            }

            // Update motifs
            for (i in 0 until motifs.size) {
                val mt = motifs[i]
                mt.vx += (mt.baseVx - mt.vx) * 0.03f
                mt.vy += (mt.baseVy - mt.vy) * 0.03f
                mt.x += mt.vx * stepScale
                mt.y += mt.vy * stepScale
                mt.angle += mt.spin * stepScale
            }

            // Update ripples
            var rIdx = ripples.size - 1
            while (rIdx >= 0) {
                val r = ripples[rIdx]
                r.radius += 260f * dt
                r.alpha -= 0.72f * dt
                if (r.alpha <= 0.01f || r.radius >= r.maxRadius) {
                    ripples.removeAt(rIdx)
                }
                rIdx--
            }

            // Update sparks
            var sIdx = sparks.size - 1
            while (sIdx >= 0) {
                val s = sparks[sIdx]
                s.life += dt
                s.x += s.vx * dt
                s.y += s.vy * dt
                s.vy += 40f * dt
                if (s.life >= s.maxLife) {
                    sparks.removeAt(sIdx)
                }
                sIdx--
            }

            frameTick = nowMs
        }
    }

    val touchModifier = if (interactive) {
        Modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                pointerPos[0] = down.position.x
                pointerPos[1] = down.position.y
                pointerPos[2] = 1f
                if (ripples.size < 10) {
                    ripples.add(TouchRipple(down.position.x, down.position.y))
                }
                if (sparks.size < 16) {
                    repeat(2) { idx ->
                        val angle = Random.nextFloat() * (2f * PI.toFloat())
                        val spd = 45f + Random.nextFloat() * 55f
                        sparks.add(
                            MusicSpark(
                                x = down.position.x,
                                y = down.position.y,
                                vx = cos(angle) * spd,
                                vy = sin(angle) * spd - 35f,
                                isBeamed = idx % 2 == 0
                            )
                        )
                    }
                }
                do {
                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                    val pos = event.changes.firstOrNull()?.position
                    if (pos != null) {
                        pointerPos[0] = pos.x
                        pointerPos[1] = pos.y
                    }
                } while (event.changes.any { it.pressed })
                pointerPos[2] = 0f
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .then(touchModifier)
    ) {
        // Read frameTick so Canvas invalidates at display refresh rate
        val tick = frameTick
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Lazy-initialize particles once canvas dimensions are known
        if (motes.isEmpty()) {
            val moteCount = 34
            repeat(moteCount) { idx ->
                val bvx = (Random.nextFloat() - 0.5f) * 0.35f
                val bvy = (Random.nextFloat() - 0.5f) * 0.25f - 0.05f
                motes.add(
                    DustMote(
                        x = Random.nextFloat() * w,
                        y = Random.nextFloat() * h,
                        vx = bvx,
                        vy = bvy,
                        baseVx = bvx,
                        baseVy = bvy,
                        radius = 2f + Random.nextFloat() * 3.5f,
                        alpha = 0.16f + Random.nextFloat() * 0.28f,
                        phase = Random.nextFloat() * 6.28f,
                        hueIdx = idx % 3
                    )
                )
            }
        }

        if (motifs.isEmpty()) {
            val kinds = CosmicMotifKind.entries
            repeat(12) { idx ->
                val bvx = (Random.nextFloat() - 0.5f) * 0.25f
                val bvy = -0.10f - Random.nextFloat() * 0.18f
                motifs.add(
                    CosmicMotif(
                        kind = kinds[idx % kinds.size],
                        x = Random.nextFloat() * w,
                        y = Random.nextFloat() * h,
                        vx = bvx,
                        vy = bvy,
                        baseVx = bvx,
                        baseVy = bvy,
                        angle = (Random.nextFloat() - 0.5f) * 30f,
                        spin = (Random.nextFloat() - 0.5f) * 0.18f,
                        scaleFactor = if (idx % 2 == 0) 0.78f else 1.05f,
                        phase = Random.nextFloat() * 6.28f,
                        hueIdx = idx % 2
                    )
                )
            }
        }

        // Subtle radial ambient glow
        if (isDark) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.045f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.5f, h * 0.36f),
                    radius = maxOf(w, h) * 0.65f
                )
            )
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF3D6).copy(alpha = 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.72f, h * 0.18f),
                    radius = maxOf(w, h) * 0.6f
                )
            )
        }

        // Wrap and draw dust motes (neutral silver/white in Dark, warm golden-amber in Light)
        val tSec = tick / 1000f
        for (i in 0 until motes.size) {
            val m = motes[i]
            if (m.x < -20f) m.x = w + 20f
            if (m.x > w + 20f) m.x = -20f
            if (m.y < -20f) m.y = h + 20f
            if (m.y > h + 20f) m.y = -20f

            val twinkle = 0.7f + 0.3f * sin(tSec * 1.8f + m.phase)
            val moteColor = if (isDark) {
                when (m.hueIdx) {
                    0 -> Color.White
                    1 -> Color(0xFFD4D4D8)
                    else -> Color(0xFFA1A1AA)
                }
            } else {
                when (m.hueIdx) {
                    0 -> Color(0xFFE89B3C)
                    1 -> Color(0xFFF59E0B)
                    else -> Color(0xFF94A3B8)
                }
            }
            drawCircle(
                color = moteColor.copy(alpha = (m.alpha * twinkle).coerceIn(0.05f, 0.45f)),
                radius = m.radius,
                center = Offset(m.x, m.y)
            )
        }

        // Wrap and draw floating guitars, picks & musical notes (70%-transparent)
        for (i in 0 until motifs.size) {
            val mt = motifs[i]
            if (mt.x < -80f) mt.x = w + 80f
            if (mt.x > w + 80f) mt.x = -80f
            if (mt.y < -80f) mt.y = h + 80f
            if (mt.y > h + 80f) mt.y = -80f

            val strokeCol = if (isDark) {
                if (mt.hueIdx == 0) Color(0xFFE4E4E7).copy(alpha = 0.34f)
                else Color(0xFFA1A1AA).copy(alpha = 0.28f)
            } else {
                if (mt.hueIdx == 0) Color(0xFFB45309).copy(alpha = 0.26f)
                else Color(0xFFD97706).copy(alpha = 0.22f)
            }
            val fillCol = if (isDark) {
                Color.White.copy(alpha = 0.07f)
            } else {
                Color(0xFFF59E0B).copy(alpha = 0.10f)
            }

            translate(left = mt.x, top = mt.y) {
                rotate(degrees = mt.angle, pivot = Offset.Zero) {
                    scale(scale = mt.scaleFactor, pivot = Offset.Zero) {
                        when (mt.kind) {
                            CosmicMotifKind.GUITAR -> drawAcousticGuitarMotif(guitarPath, strokeCol, fillCol)
                            CosmicMotifKind.PICK -> drawPickMotif(pickPath, strokeCol, fillCol)
                            CosmicMotifKind.BEAMEAD_NOTE -> drawBeamedNoteMotif(strokeCol)
                            CosmicMotifKind.SINGLE_NOTE -> drawSingleNoteMotif(strokeCol)
                        }
                    }
                }
            }
        }

        // Draw touch-reactive ripples
        for (i in 0 until ripples.size) {
            val r = ripples[i]
            val rippleColor = if (isDark) Color.White else Color(0xFFF59E0B)
            drawCircle(
                color = rippleColor.copy(alpha = r.alpha.coerceIn(0f, 0.55f)),
                radius = r.radius,
                center = Offset(r.x, r.y),
                style = Stroke(width = 2.2f)
            )
        }

        // Draw musical sparks
        for (i in 0 until sparks.size) {
            val s = sparks[i]
            val progress = (s.life / s.maxLife).coerceIn(0f, 1f)
            val alpha = (1f - progress) * 0.7f
            val sparkCol = if (isDark) Color.White.copy(alpha = alpha) else Color(0xFFD97706).copy(alpha = alpha)
            translate(left = s.x, top = s.y) {
                scale(scale = 0.45f, pivot = Offset.Zero) {
                    if (s.isBeamed) drawBeamedNoteMotif(sparkCol) else drawSingleNoteMotif(sparkCol)
                }
            }
        }
    }
}

private fun DrawScope.drawAcousticGuitarMotif(path: Path, stroke: Color, fill: Color) {
    drawPath(path = path, color = fill)
    drawPath(
        path = path,
        color = stroke,
        style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Soundhole
    drawCircle(
        color = stroke,
        radius = 7f,
        center = Offset(0f, 2f),
        style = Stroke(width = 2f)
    )
    // Bridge
    drawLine(
        color = stroke,
        start = Offset(-9f, 24f),
        end = Offset(9f, 24f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round
    )
    // Neck
    drawRect(
        color = stroke,
        topLeft = Offset(-4f, -62f),
        size = Size(8f, 38f),
        style = Stroke(width = 2f)
    )
    // Headstock
    drawRoundRect(
        color = fill,
        topLeft = Offset(-7f, -76f),
        size = Size(14f, 14f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = stroke,
        topLeft = Offset(-7f, -76f),
        size = Size(14f, 14f),
        cornerRadius = CornerRadius(4f, 4f),
        style = Stroke(width = 2f)
    )
}

private fun DrawScope.drawPickMotif(path: Path, stroke: Color, fill: Color) {
    drawPath(path = path, color = fill)
    drawPath(
        path = path,
        color = stroke,
        style = Stroke(width = 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
}

private fun DrawScope.drawSingleNoteMotif(color: Color) {
    drawCircle(color = color, radius = 6.5f, center = Offset(-4f, 10f))
    drawLine(
        color = color,
        start = Offset(2f, 10f),
        end = Offset(2f, -16f),
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = color,
        start = Offset(2f, -16f),
        end = Offset(12f, -9f),
        strokeWidth = 3.2f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawBeamedNoteMotif(color: Color) {
    drawCircle(color = color, radius = 5.5f, center = Offset(-9f, 10f))
    drawCircle(color = color, radius = 5.5f, center = Offset(9f, 7f))
    drawLine(color = color, start = Offset(-4f, 10f), end = Offset(-4f, -14f), strokeWidth = 2.8f, cap = StrokeCap.Round)
    drawLine(color = color, start = Offset(14f, 7f), end = Offset(14f, -17f), strokeWidth = 2.8f, cap = StrokeCap.Round)
    drawLine(color = color, start = Offset(-4f, -14f), end = Offset(14f, -17f), strokeWidth = 4.2f, cap = StrokeCap.Round)
}
