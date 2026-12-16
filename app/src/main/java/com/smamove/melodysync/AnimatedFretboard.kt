package com.smamove.melodysync

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

private val STRING_LABELS = listOf("E", "A", "D", "G", "B", "e")
private val STRING_GAUGES_DP = listOf(3.4f, 2.9f, 2.5f, 2.1f, 1.7f, 1.4f)

@Composable
fun AnimatedFretboard(
    chord: ChordDiagramData,
    modifier: Modifier = Modifier,
    vibratingStrings: Set<Int> = emptySet(),
    strumPulseNonce: Int = 0,
    strumMode: StrumStrokeType? = null,
    referencePitchHz: Float = 440f,
    compact: Boolean = false,
    onPluckString: ((stringIndex: Int, frequencyHz: Float, noteLabel: String) -> Unit)? = null
) {
    val colors = LocalMelodySyncColors.current
    val textMeasurer = rememberTextMeasurer()

    val stringStartMs = remember { mutableStateMapOf<Int, Long>() }
    var lastPluckedInfo by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var frameMs by remember { mutableLongStateOf(0L) }

    val stringMeta = remember(chord, referencePitchHz) {
        val scale = referencePitchHz / 440f
        (0 until 6).map { idx ->
            val fretVal = chord.frets.getOrElse(idx) { -1 }
            val muted = fretVal == -1
            val baseFreq = OPEN_STRING_FREQUENCIES[idx] * scale
            val effectiveFret = if (muted) 0 else if (fretVal == 0) 0 else chord.baseFret - 1 + fretVal
            val freq = if (muted) 0f else baseFreq * 2f.pow(effectiveFret / 12f)
            val noteLabel = if (muted) "X" else {
                val (n, o, _) = frequencyToNearestNote(freq, referencePitchHz)
                "$n$o"
            }
            Triple(fretVal, freq, noteLabel)
        }
    }

    // Track external vibrating strings for damped sinusoidal animation
    LaunchedEffect(vibratingStrings) {
        val now = System.currentTimeMillis()
        vibratingStrings.forEach { idx ->
            if (!stringStartMs.containsKey(idx)) {
                stringStartMs[idx] = now
            }
        }
    }

    // Strum pick-beam sweep animation
    val sweepProgress = remember { Animatable(0f) }
    var activeSweepMode by remember { mutableStateOf<StrumStrokeType?>(null) }
    LaunchedEffect(strumPulseNonce) {
        if (strumPulseNonce > 0 && (strumMode == StrumStrokeType.DOWN || strumMode == StrumStrokeType.UP || strumMode == StrumStrokeType.CHUCK)) {
            activeSweepMode = strumMode
            sweepProgress.snapTo(0f)
            sweepProgress.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
            activeSweepMode = null
        }
    }

    // Smooth spring-animated finger fret positions when morphing between chords
    val animatedFrets = (0 until 6).map { idx ->
        val target = chord.frets.getOrElse(idx) { -1 }.coerceAtLeast(0).toFloat()
        animateFloatAsState(
            targetValue = target,
            animationSpec = MotionSprings.bouncyTap,
            label = "finger_fret_$idx"
        ).value
    }

    // Drive 60-120fps string vibration decay loop only when strings are actively ringing
    LaunchedEffect(stringStartMs.size) {
        while (stringStartMs.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val expired = stringStartMs.entries.filter { now - it.value > 720L }.map { it.key }
            expired.forEach { stringStartMs.remove(it) }
            withFrameNanos { ns -> frameMs = ns / 1_000_000L }
        }
    }

    fun triggerPluck(stringIdx: Int) {
        val meta = stringMeta.getOrNull(stringIdx) ?: return
        if (meta.first == -1 || meta.second <= 0f) return
        stringStartMs[stringIdx] = System.currentTimeMillis()
        lastPluckedInfo = stringIdx to meta.third
        onPluckString?.invoke(stringIdx, meta.second, meta.third)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Floating Sounding Note Pill Badge
        Box(
            modifier = Modifier.height(28.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = lastPluckedInfo,
                transitionSpec = {
                    (fadeIn(tween(140)) + scaleIn(initialScale = 0.85f)) togetherWith
                        (fadeOut(tween(140)) + scaleOut(targetScale = 0.9f))
                },
                label = "plucked_note_pill"
            ) { info ->
                if (info != null) {
                    LiquidGlassPill {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colors.amber)
                            )
                            Text(
                                text = info.second,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.amber
                            )
                            Text(
                                text = "String ${6 - info.first}",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 10.sp,
                                color = colors.textMuted
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Tap or swipe across strings to play",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 11.sp,
                        color = colors.textMuted
                    )
                }
            }
        }

        val boardW = if (compact) 232.dp else 276.dp
        val boardH = if (compact) 210.dp else 256.dp

        Canvas(
            modifier = Modifier
                .width(boardW)
                .height(boardH)
                .pointerInput(chord, referencePitchHz) {
                    val padX = size.width * 0.14f
                    val gridW = size.width - padX * 2f
                    fun resolveString(x: Float): Int? {
                        if (x < padX - 28f || x > padX + gridW + 28f) return null
                        val raw = (((x - padX) / gridW) * 5f).roundToInt()
                        return raw.coerceIn(0, 5)
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var lastStr = resolveString(down.position.x)
                        if (lastStr != null) {
                            triggerPluck(lastStr)
                        }
                        var isHorizontalRake = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break
                            val dx = abs(change.position.x - down.position.x)
                            val dy = abs(change.position.y - down.position.y)
                            if (dx > 10f && dx > dy) {
                                isHorizontalRake = true
                            }
                            if (isHorizontalRake) {
                                change.consume()
                            }
                            val curStr = resolveString(change.position.x)
                            if (curStr != null && curStr != lastStr) {
                                lastStr = curStr
                                triggerPluck(curStr)
                            }
                        }
                    }
                }
        ) {
            // Observe frameMs so canvas redraws during vibrations
            @Suppress("UNUSED_VARIABLE")
            val tick = frameMs

            val padX = size.width * 0.14f
            val padTop = size.height * 0.18f
            val padBottom = size.height * 0.16f
            val gridW = size.width - padX * 2f
            val gridH = size.height - padTop - padBottom
            val fretRows = 5

            fun stringX(idx: Int): Float = padX + (idx / 5f) * gridW
            fun fretY(row: Float): Float = padTop + (row / fretRows.toFloat()) * gridH

            // Subtle fretboard backing plate
            drawRoundRect(
                color = colors.innerWell,
                topLeft = Offset(padX - 10f, padTop),
                size = Size(gridW + 20f, gridH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = colors.borderHairline,
                topLeft = Offset(padX - 10f, padTop),
                size = Size(gridW + 20f, gridH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 1.4f)
            )

            // Base fret badge for high positions
            if (chord.baseFret > 1) {
                val measured = textMeasurer.measure(
                    text = "${chord.baseFret}fr",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.amber
                    )
                )
                drawText(
                    measured,
                    topLeft = Offset(padX - measured.size.width - 14f, fretY(0.45f) - measured.size.height / 2f)
                )
            }

            // Fretboard inlay dots
            val markerFrets = setOf(3, 5, 7, 9, 12)
            for (r in 0 until fretRows) {
                val actualFret = chord.baseFret + r
                if (actualFret in markerFrets) {
                    val yMid = fretY(r + 0.5f)
                    if (actualFret == 12) {
                        drawCircle(colors.textMuted.copy(alpha = 0.25f), 5f, Offset(padX + gridW * 0.34f, yMid))
                        drawCircle(colors.textMuted.copy(alpha = 0.25f), 5f, Offset(padX + gridW * 0.66f, yMid))
                    } else {
                        drawCircle(colors.textMuted.copy(alpha = 0.25f), 5f, Offset(padX + gridW * 0.5f, yMid))
                    }
                }
            }

            // Horizontal fret wires
            for (r in 0..fretRows) {
                val y = fretY(r.toFloat())
                val isNut = r == 0 && chord.baseFret == 1
                drawLine(
                    color = if (isNut) colors.textPrimary else colors.borderHairline.copy(alpha = 0.78f),
                    start = Offset(padX, y),
                    end = Offset(padX + gridW, y),
                    strokeWidth = if (isNut) 4.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Strings, Nut Indicators (X / O), Vibrations, and Bottom Labels
            val nowMs = System.currentTimeMillis()
            for (idx in 0 until 6) {
                val x = stringX(idx)
                val (fretVal, _, noteLabel) = stringMeta[idx]
                val isMuted = fretVal == -1
                val startT = stringStartMs[idx]
                val elapsedSec = if (startT != null) (nowMs - startT) / 1000f else -1f
                val isRinging = !isMuted && ((elapsedSec in 0f..0.72f) || vibratingStrings.contains(idx))

                // Top Nut Indicator: Warm Terracotta X or Open O
                if (isMuted) {
                    val xMeas = textMeasurer.measure(
                        text = "✕",
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.terracotta
                        )
                    )
                    drawText(
                        xMeas,
                        topLeft = Offset(x - xMeas.size.width / 2f, padTop - xMeas.size.height - 8f)
                    )
                } else {
                    val nutCy = padTop - 16f
                    if (fretVal == 0 || isRinging) {
                        drawCircle(
                            color = if (isRinging) colors.amber else Color.Transparent,
                            radius = 7f,
                            center = Offset(x, nutCy)
                        )
                        drawCircle(
                            color = colors.amber,
                            radius = 7f,
                            center = Offset(x, nutCy),
                            style = Stroke(width = 2.4f)
                        )
                    } else {
                        drawCircle(
                            color = colors.borderHairline,
                            radius = 5.5f,
                            center = Offset(x, nutCy),
                            style = Stroke(width = 1.6f)
                        )
                    }

                    // Rising Sounding Note Pill above active string
                    if (isRinging) {
                        val badgeMeas = textMeasurer.measure(
                            text = noteLabel,
                            style = TextStyle(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                color = Color(0xFF09090B)
                            )
                        )
                        val bw = badgeMeas.size.width + 10f
                        val bh = badgeMeas.size.height + 4f
                        val bx = x - bw / 2f
                        val by = padTop - 42f
                        drawRoundRect(
                            color = colors.amber,
                            topLeft = Offset(bx, by),
                            size = Size(bw, bh),
                            cornerRadius = CornerRadius(bh / 2f, bh / 2f)
                        )
                        drawText(badgeMeas, topLeft = Offset(bx + 5f, by + 2f))
                    }
                }

                // String Line (Graduated .dp.toPx() Gauge + Damped Sinusoidal Vibration)
                val gauge = STRING_GAUGES_DP[idx].dp.toPx()
                val baseStringColor = if (colors.isDark) {
                    if (idx < 3) Color(0xFFE4E4E7).copy(alpha = 0.90f) else Color(0xFFA1A1AA).copy(alpha = 0.84f)
                } else {
                    if (idx < 3) Color(0xFF27272A).copy(alpha = 0.92f) else Color(0xFF3F3F46).copy(alpha = 0.88f)
                }
                if (isRinging) {
                    val t = if (elapsedSec >= 0f) elapsedSec else 0.08f
                    val amp = 4.5.dp.toPx() * exp(-t * 4.5f) * sin(t * 46f)
                    val vibPath = Path().apply {
                        moveTo(x, padTop)
                        quadraticTo(x + amp, padTop + gridH * 0.5f, x, padTop + gridH)
                    }
                    drawPath(
                        path = vibPath,
                        color = colors.amber.copy(alpha = 0.35f),
                        style = Stroke(width = gauge + 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawPath(
                        path = vibPath,
                        color = Color(0xFFFBBF24),
                        style = Stroke(width = gauge + 0.6.dp.toPx(), cap = StrokeCap.Round)
                    )
                } else {
                    drawLine(
                        color = if (isMuted) baseStringColor.copy(alpha = 0.30f) else baseStringColor,
                        start = Offset(x, padTop),
                        end = Offset(x, padTop + gridH),
                        strokeWidth = gauge,
                        cap = StrokeCap.Round
                    )
                }

                // Bottom String Letter & Sounding Pitch Label
                val lblMeas = textMeasurer.measure(
                    text = STRING_LABELS[idx],
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (isRinging) colors.amber else colors.textSecondary
                    )
                )
                drawText(
                    lblMeas,
                    topLeft = Offset(x - lblMeas.size.width / 2f, padTop + gridH + 6f)
                )
                if (!isMuted) {
                    val noteMeas = textMeasurer.measure(
                        text = noteLabel,
                        style = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 8.5.sp,
                            color = if (isRinging) colors.amber else colors.textMuted
                        )
                    )
                    drawText(
                        noteMeas,
                        topLeft = Offset(x - noteMeas.size.width / 2f, padTop + gridH + 20f)
                    )
                }
            }

            // Optional Barre Span Capsule
            if (chord.isBarre || chord.difficulty == "Barre") {
                val barreIndices = (0 until 6).filter {
                    chord.frets.getOrElse(it) { -1 } == 1 && chord.fingers.getOrElse(it) { 0 } == 1
                }
                if (barreIndices.size >= 2) {
                    val fromX = stringX(barreIndices.min())
                    val toX = stringX(barreIndices.max())
                    val y = fretY(0.5f)
                    drawRoundRect(
                        color = colors.amber.copy(alpha = 0.94f),
                        topLeft = Offset(fromX - 14f, y - 12f),
                        size = Size((toX - fromX) + 28f, 24f),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }

            // Spring-Animated Finger Dots (1-4)
            for (idx in 0 until 6) {
                val fretVal = chord.frets.getOrElse(idx) { -1 }
                if (fretVal <= 0) continue
                val x = stringX(idx)
                val animFret = animatedFrets[idx].coerceIn(0.5f, fretRows.toFloat())
                val y = fretY(animFret - 0.5f)
                val finger = chord.fingers.getOrElse(idx) { 0 }
                val isRinging = stringStartMs.containsKey(idx) || vibratingStrings.contains(idx)
                val dotR = if (isRinging) 12.dp.toPx() else 11.dp.toPx()

                drawCircle(
                    color = colors.amber,
                    radius = dotR,
                    center = Offset(x, y)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.75f),
                    radius = dotR,
                    center = Offset(x, y),
                    style = Stroke(width = 1.8.dp.toPx())
                )
                if (finger > 0) {
                    val fMeas = textMeasurer.measure(
                        text = "$finger",
                        style = TextStyle(
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color(0xFF09090B)
                        )
                    )
                    drawText(
                        fMeas,
                        topLeft = Offset(x - fMeas.size.width / 2f, y - fMeas.size.height / 2f)
                    )
                }
            }

            // Glowing Pick-Beam Sweep on Down / Up Strums & Chuck Flash
            val sweepP = sweepProgress.value
            if (activeSweepMode == StrumStrokeType.DOWN || activeSweepMode == StrumStrokeType.UP) {
                val startX = if (activeSweepMode == StrumStrokeType.DOWN) padX - 16f else padX + gridW + 16f
                val endX = if (activeSweepMode == StrumStrokeType.DOWN) padX + gridW + 16f else padX - 16f
                val beamX = startX + (endX - startX) * sweepP
                val beamAlpha = if (sweepP < 0.2f) sweepP * 5f else if (sweepP > 0.8f) (1f - sweepP) * 5f else 1f
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFBBF24).copy(alpha = 0.65f * beamAlpha),
                            Color.Transparent
                        ),
                        startX = beamX - 24f,
                        endX = beamX + 24f
                    ),
                    topLeft = Offset(beamX - 24f, padTop - 4f),
                    size = Size(48f, gridH + 8f),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                // Glowing pick triangle
                val pickY = padTop + gridH * 0.62f
                drawCircle(
                    color = colors.amber.copy(alpha = beamAlpha),
                    radius = 10f,
                    center = Offset(beamX, pickY)
                )
                drawCircle(
                    color = Color.White.copy(alpha = beamAlpha),
                    radius = 10f,
                    center = Offset(beamX, pickY),
                    style = Stroke(width = 2f)
                )
            } else if (activeSweepMode == StrumStrokeType.CHUCK) {
                val flashAlpha = (1f - sweepP) * 0.75f
                val barY = padTop + gridH * 0.50f
                drawRoundRect(
                    color = colors.terracotta.copy(alpha = flashAlpha * 0.85f),
                    topLeft = Offset(padX - 6.dp.toPx(), barY - 12.dp.toPx()),
                    size = Size(gridW + 12.dp.toPx(), 24.dp.toPx()),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )
                val chuckMeas = textMeasurer.measure(
                    text = "✕ CHUCK",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = (1f - sweepP * 0.6f).coerceIn(0f, 1f))
                    )
                )
                drawText(
                    chuckMeas,
                    topLeft = Offset(
                        padX + (gridW - chuckMeas.size.width) / 2f,
                        barY - chuckMeas.size.height / 2f
                    )
                )
            }
        }
    }
}
