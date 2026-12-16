package com.smamove.melodysync

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

private data class MetronomeTimeSig(
    val beatsPerBar: Int,
    val noteValue: Int,
    val label: String
)

private val TIME_SIGNATURES = listOf(
    MetronomeTimeSig(4, 4, "4/4"),
    MetronomeTimeSig(3, 4, "3/4"),
    MetronomeTimeSig(2, 4, "2/4"),
    MetronomeTimeSig(6, 8, "6/8"),
    MetronomeTimeSig(5, 4, "5/4"),
    MetronomeTimeSig(7, 8, "7/8"),
    MetronomeTimeSig(9, 8, "9/8"),
    MetronomeTimeSig(12, 8, "12/8"),
    MetronomeTimeSig(3, 8, "3/8"),
    MetronomeTimeSig(2, 2, "2/2"),
    MetronomeTimeSig(1, 4, "1/4")
)

private class SampleAccurateMetronomeEngine {
    private val sampleRate = 44100
    private var job: Job? = null

    @Volatile var bpm: Int = 112
    @Volatile var beatsPerBar: Int = 4

    private fun synthesizeClickPcm(accent: Boolean): ShortArray {
        val len = (sampleRate * 0.045f).toInt()
        val out = ShortArray(len)
        val primaryFreq = if (accent) 2500f else 1350f
        val bodyFreq = if (accent) 1250f else 780f
        val peak = if (accent) 0.85f else 0.58f
        for (i in 0 until len) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 95f)
            val bodyEnv = exp(-t * 140f) * 0.32f
            val s = sin(2.0 * PI * primaryFreq * t).toFloat() * env +
                sin(2.0 * PI * bodyFreq * t).toFloat() * bodyEnv
            out[i] = ((s * peak).coerceIn(-0.98f, 0.98f) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun start(
        scope: kotlinx.coroutines.CoroutineScope,
        onBeat: (beatIdx: Int, isAccent: Boolean) -> Unit
    ) {
        stop()
        val accentPcm = synthesizeClickPcm(true)
        val subPcm = synthesizeClickPcm(false)

        job = scope.launch(Dispatchers.Default) {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val silenceChunk = ShortArray(1024)
            var beatIndex = 0
            var samplesUntilNextBeat = 0L

            try {
                track.play()
                while (isActive) {
                    val samplesPerBeat = (sampleRate * 60.0 / bpm.coerceIn(40, 240)).toLong()
                    if (samplesUntilNextBeat <= 0L) {
                        val currentBeat = beatIndex % beatsPerBar.coerceAtLeast(1)
                        val isAccent = currentBeat == 0
                        val click = if (isAccent) accentPcm else subPcm
                        track.write(click, 0, click.size)
                        withContext(Dispatchers.Main) {
                            onBeat(currentBeat, isAccent)
                        }
                        beatIndex = (currentBeat + 1) % beatsPerBar.coerceAtLeast(1)
                        samplesUntilNextBeat = (samplesPerBeat - click.size).coerceAtLeast(0L)
                    } else {
                        val writeCount = minOf(samplesUntilNextBeat, silenceChunk.size.toLong()).toInt()
                        track.write(silenceChunk, 0, writeCount)
                        samplesUntilNextBeat -= writeCount
                    }
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

@Composable
fun MetronomeScreen() {
    val colors = LocalMelodySyncColors.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var bpm by remember { mutableIntStateOf(112) }
    var selectedSig by remember { mutableStateOf(TIME_SIGNATURES[0]) }
    var isPlaying by remember { mutableStateOf(false) }
    var activeBeatIdx by remember { mutableIntStateOf(0) }
    var isAccentBeat by remember { mutableStateOf(true) }
    var beatPulseNonce by remember { mutableIntStateOf(0) }
    val tapHistory = remember { mutableStateListOf<Long>() }

    val engine = remember { SampleAccurateMetronomeEngine() }
    val auraAnim = remember { Animatable(0f) }

    LaunchedEffect(bpm, selectedSig) {
        engine.bpm = bpm
        engine.beatsPerBar = selectedSig.beatsPerBar
    }

    LaunchedEffect(beatPulseNonce) {
        if (isPlaying && beatPulseNonce > 0) {
            auraAnim.snapTo(0f)
            auraAnim.animateTo(1f, tween(300))
        }
    }

    fun togglePlay() {
        if (isPlaying) {
            engine.stop()
            isPlaying = false
            activeBeatIdx = 0
        } else {
            engine.bpm = bpm
            engine.beatsPerBar = selectedSig.beatsPerBar
            isPlaying = true
            engine.start(scope) { beatIdx, accent ->
                activeBeatIdx = beatIdx
                isAccentBeat = accent
                beatPulseNonce++
            }
        }
    }

    fun updateBpm(next: Int, withHaptic: Boolean = false) {
        val clamped = next.coerceIn(40, 240)
        if (clamped != bpm) {
            bpm = clamped
            if (withHaptic) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    fun registerTap() {
        val now = System.currentTimeMillis()
        val last = tapHistory.lastOrNull()
        if (last != null && now - last > 2500L) {
            tapHistory.clear()
        }
        tapHistory.add(now)
        if (tapHistory.size > 5) tapHistory.removeAt(0)
        if (tapHistory.size >= 3) {
            var total = 0L
            for (i in 1 until tapHistory.size) {
                total += tapHistory[i] - tapHistory[i - 1]
            }
            val avg = total.toFloat() / (tapHistory.size - 1)
            if (avg > 0f) {
                updateBpm((60_000f / avg).roundToInt(), withHaptic = true)
            }
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    DisposableEffect(Unit) {
        onDispose { engine.stop() }
    }

    @Composable
    fun DialSection(modifier: Modifier = Modifier) {
        LiquidGlassCard(
            modifier = modifier,
            cornerRadius = 28.dp,
            elevated = true,
            contentPadding = 18.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ROTARY TEMPO",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = colors.textMuted
                    )
                    Text(
                        text = "${selectedSig.label} • 40–240 BPM",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = colors.amber
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // -1 BPM
                    LiquidGlassPill(onClick = { updateBpm(bpm - 1, withHaptic = true) }) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Decrease BPM",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // 85-Tick Touch-Draggable Rotary BPM Dial
                    Box(
                        modifier = Modifier.size(236.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val dx = change.position.x - cx
                                        val dy = change.position.y - cy
                                        var deg = (atan2(dx, -dy) * 180f / PI.toFloat())
                                        deg = deg.coerceIn(-132f, 132f)
                                        val pct = (deg + 132f) / 264f
                                        updateBpm((40f + pct * 200f).roundToInt(), withHaptic = true)
                                    }
                                }
                        ) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val outerR = minOf(cx, cy) - 10f
                            val ratio = (bpm - 40f) / 200f
                            val minAngle = -132f
                            val maxAngle = 132f
                            val currentAngle = minAngle + ratio * (maxAngle - minAngle)

                            // Beat Pulse Outer Aura
                            if (isPlaying) {
                                val auraR = outerR - 4f + auraAnim.value * 14f
                                val auraAlpha = (1f - auraAnim.value) * (if (isAccentBeat) 0.65f else 0.40f)
                                drawCircle(
                                    color = (if (isAccentBeat) colors.amber else colors.emerald).copy(alpha = auraAlpha),
                                    radius = auraR,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = 3f)
                                )
                            }

                            // Outer Liquid Glass Rim Ring
                            drawCircle(
                                color = colors.innerWell,
                                radius = outerR,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = colors.borderHairline,
                                radius = outerR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 2f)
                            )

                            // 85 Calibration Tick Marks
                            val totalTicks = 85
                            val tickOuterR = outerR - 8f
                            for (i in 0 until totalTicks) {
                                val frac = i.toFloat() / (totalTicks - 1)
                                val angleRad = ((minAngle + frac * (maxAngle - minAngle)) - 90f) * PI / 180.0
                                val isMajor = i % 12 == 0
                                val active = frac <= ratio + 0.005f
                                val rIn = tickOuterR - (if (isMajor) 14f else 7f)
                                val cosA = cos(angleRad).toFloat()
                                val sinA = sin(angleRad).toFloat()
                                drawLine(
                                    color = if (active) colors.amber else colors.textMuted.copy(alpha = if (isMajor) 0.7f else 0.3f),
                                    start = Offset(cx + cosA * rIn, cy + sinA * rIn),
                                    end = Offset(cx + cosA * tickOuterR, cy + sinA * tickOuterR),
                                    strokeWidth = if (isMajor) 2.8f else 1.5f,
                                    cap = StrokeCap.Round
                                )
                            }

                            // Inner Knob Disc
                            val knobR = outerR * 0.72f
                            drawCircle(
                                color = colors.surfaceElevated,
                                radius = knobR,
                                center = Offset(cx, cy)
                            )
                            drawCircle(
                                color = colors.borderSpecular,
                                radius = knobR,
                                center = Offset(cx, cy),
                                style = Stroke(width = 1.8f)
                            )

                            // Orbiting Brass Marker Thumb
                            val thumbRad = (currentAngle - 90f) * PI / 180.0
                            val thumbR = knobR - 14f
                            val tx = cx + cos(thumbRad).toFloat() * thumbR
                            val ty = cy + sin(thumbRad).toFloat() * thumbR
                            drawCircle(
                                color = colors.amber,
                                radius = 8f,
                                center = Offset(tx, ty)
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 8f,
                                center = Offset(tx, ty),
                                style = Stroke(width = 2f)
                            )
                        }

                        // Center Readout + Play/Tap Controls
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "$bpm",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 42.sp,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "BPM",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.amber
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isPlaying) colors.terracotta else colors.amber)
                                        .pressScale(haptic = true, onClick = { togglePlay() }),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "Stop" else "Start",
                                        tint = if (isPlaying) Color.White else Color(0xFF09090B),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                LiquidGlassPill(onClick = { registerTap() }) {
                                    Text(
                                        text = "TAP",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = colors.textPrimary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }
                    }

                    // +1 BPM
                    LiquidGlassPill(onClick = { updateBpm(bpm + 1, withHaptic = true) }) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Increase BPM",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun BeatAndSigSection(modifier: Modifier = Modifier) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Beat Pulse Indicators
            LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "BEAT PULSE",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                            color = colors.textMuted
                        )
                        Text(
                            text = "Beat ${if (isPlaying) activeBeatIdx + 1 else 1} / ${selectedSig.beatsPerBar}",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.amber
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val visibleBeats = selectedSig.beatsPerBar.coerceAtMost(8)
                        for (idx in 0 until visibleBeats) {
                            val isCurrent = isPlaying && (activeBeatIdx % visibleBeats) == idx
                            val isOne = idx == 0
                            val dotSize = if (isOne) 40.dp else 32.dp
                            val dotScale = if (isCurrent) 1.18f else 1f
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 4.dp)
                                    .size(dotSize)
                                    .graphicsLayer {
                                        scaleX = dotScale
                                        scaleY = dotScale
                                    }
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isCurrent && isOne -> colors.amber
                                            isCurrent -> colors.emerald
                                            else -> colors.innerWell
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        when {
                                            isCurrent && isOne -> colors.amber
                                            isCurrent -> colors.emerald
                                            else -> colors.borderHairline
                                        },
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (isCurrent) Color(0xFF09090B) else colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Time Signature Selector
            LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "TIME SIGNATURE",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 0.8.sp,
                        color = colors.textMuted
                    )
                    val rows = TIME_SIGNATURES.chunked(3)
                    rows.forEach { rowSigs ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowSigs.forEach { sig ->
                                val active = sig.label == selectedSig.label
                                LiquidGlassPill(
                                    selected = active,
                                    activeColor = colors.amber,
                                    onClick = {
                                        selectedSig = sig
                                        activeBeatIdx = 0
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = sig.label,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (active) Color(0xFF09090B) else colors.textPrimary
                                        )
                                    }
                                }
                            }
                            repeat(3 - rowSigs.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bold Page Header + Start/Stop Clock CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Metronome",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "$bpm BPM • ${selectedSig.label} Time",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 13.sp,
                        color = colors.textMuted
                    )
                }

                LiquidGlassPill(
                    selected = true,
                    activeColor = if (isPlaying) colors.terracotta else colors.ctaBg,
                    onClick = { togglePlay() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (isPlaying) Color.White else colors.ctaText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isPlaying) "Stop Clock" else "Start Clock",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (isPlaying) Color.White else colors.ctaText
                        )
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DialSection(modifier = Modifier.weight(1f))
                    BeatAndSigSection(modifier = Modifier.weight(1f))
                }
            } else {
                DialSection(modifier = Modifier.fillMaxWidth())
                BeatAndSigSection(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
