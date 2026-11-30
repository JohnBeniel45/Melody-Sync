package com.smamove.melodysync

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

data class TimeSignature(val beatsPerBar: Int, val noteValue: Int, val label: String)

val standardTimeSignatures = listOf(
    TimeSignature(1, 4, "1/4"),
    TimeSignature(2, 4, "2/4"),
    TimeSignature(3, 4, "3/4"),
    TimeSignature(4, 4, "4/4"),
    TimeSignature(5, 4, "5/4"),
    TimeSignature(7, 4, "7/4"),
    TimeSignature(5, 8, "5/8"),
    TimeSignature(6, 8, "6/8"),
    TimeSignature(7, 8, "7/8"),
    TimeSignature(9, 8, "9/8"),
    TimeSignature(12, 8, "12/8")
)

fun playMetronomeTickSound(isAccentedBeat: Boolean) {
    Thread {
        try {
            val sampleRate = 44100
            val durationSeconds = 0.045
            val numSamples = (durationSeconds * sampleRate).toInt()
            val sample = ShortArray(numSamples)
            val freq = if (isAccentedBeat) 2500.0 else 1350.0

            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val rawSine = sin(2.0 * PI * freq * t)
                val decay = exp(-95.0 * t)
                val value = (rawSine * decay * Short.MAX_VALUE * 0.90).toInt()
                sample[i] = value.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }

            val audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(numSamples * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.write(sample, 0, numSamples)
            audioTrack.play()
            Thread.sleep((durationSeconds * 1000).toLong() + 10)
            audioTrack.release()
        } catch (_: Exception) {}
    }.start()
}

private data class MetronomeStudioPalette(
    val canvasBg: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val rimColor: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val ctaBg: Color,
    val ctaText: Color,
    val accentAmber: Color,
    val spotlightTop: Color
)

private fun metronomeStudioPalette(isDark: Boolean): MetronomeStudioPalette =
    if (isDark) {
        MetronomeStudioPalette(
            canvasBg = StudioPalette.DarkCanvas,
            cardSurface = StudioPalette.DarkSurface,
            elevatedSurface = StudioPalette.DarkSurfaceElevated,
            rimColor = Color.White.copy(alpha = 0.09f),
            primaryText = StudioPalette.DarkTextPrimary,
            secondaryText = StudioPalette.DarkTextSecondary,
            mutedText = StudioPalette.DarkTextMuted,
            ctaBg = StudioPalette.DarkCtaBg,
            ctaText = StudioPalette.DarkCtaText,
            accentAmber = StudioPalette.AccentAmber,
            spotlightTop = Color(0xFF291D0A).copy(alpha = 0.45f)
        )
    } else {
        MetronomeStudioPalette(
            canvasBg = StudioPalette.LightCanvas,
            cardSurface = StudioPalette.LightSurface,
            elevatedSurface = StudioPalette.LightSurfaceElevated,
            rimColor = Color.Black.copy(alpha = 0.07f),
            primaryText = StudioPalette.LightTextPrimary,
            secondaryText = StudioPalette.LightTextSecondary,
            mutedText = Color(0xFF71717A),
            ctaBg = StudioPalette.LightCtaBg,
            ctaText = StudioPalette.LightCtaText,
            accentAmber = Color(0xFFD97706),
            spotlightTop = Color(0xFFFFF4D6).copy(alpha = 0.65f)
        )
    }

private val bouncyTapSpring = spring<Float>(
    dampingRatio = 0.62f,
    stiffness = 300f
)

private val beatSpring = spring<Float>(
    dampingRatio = 0.56f,
    stiffness = 360f
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetronomeScreen(
    isDarkTheme: Boolean = true
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var bpm by remember { mutableIntStateOf(120) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentTimeSignature by remember { mutableStateOf(standardTimeSignatures[3]) }
    var currentBeat by remember { mutableIntStateOf(0) }
    var lastBeatWasAccent by remember { mutableStateOf(true) }
    var isTimeSigSheetOpen by remember { mutableStateOf(false) }

    val palette = remember(isDarkTheme) { metronomeStudioPalette(isDarkTheme) }
    val bgColor by animateColorAsState(
        targetValue = palette.canvasBg,
        animationSpec = tween(280),
        label = "metronomeBgColor"
    )
    val cardSurface by animateColorAsState(
        targetValue = palette.cardSurface,
        animationSpec = tween(280),
        label = "metronomeCardSurface"
    )

    // Concentric ripple & core spring pulse synced to each beat
    val coreScale = remember { Animatable(1f) }
    val ripplePrimary = remember { Animatable(0f) }
    val rippleSecondary = remember { Animatable(0f) }
    val glowPulse = remember { Animatable(0f) }

    fun triggerBeatPulse(isAccent: Boolean, beatIndex: Int) {
        currentBeat = beatIndex
        lastBeatWasAccent = isAccent
        coroutineScope.launch {
            ripplePrimary.snapTo(0f)
            rippleSecondary.snapTo(0f)
            glowPulse.snapTo(if (isAccent) 1f else 0.65f)

            launch {
                coreScale.snapTo(if (isAccent) 1.09f else 1.05f)
                coreScale.animateTo(1f, beatSpring)
            }
            launch {
                ripplePrimary.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(70)
                rippleSecondary.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
            launch {
                glowPulse.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    val tapTimes = remember { mutableStateListOf<Long>() }
    var lastTapTime by remember { mutableLongStateOf(0L) }

    fun registerTapTempo() {
        val now = System.currentTimeMillis()
        if (now - lastTapTime > 2500) {
            tapTimes.clear()
        }
        lastTapTime = now
        tapTimes.add(now)
        triggerBeatPulse(isAccent = false, beatIndex = currentBeat)

        if (tapTimes.size >= 3) {
            if (tapTimes.size > 5) tapTimes.removeAt(0)
            val intervals = mutableListOf<Long>()
            for (i in 1 until tapTimes.size) {
                intervals.add(tapTimes[i] - tapTimes[i - 1])
            }
            val avgInterval = intervals.average()
            if (avgInterval > 0) {
                val tappedBpm = (60000.0 / avgInterval).roundToInt().coerceIn(30, 240)
                bpm = tappedBpm
                TunaBuddyController.react(
                    TunaMood.EXCITED,
                    "Locked tap tempo to $tappedBpm BPM!"
                )
            }
        } else {
            TunaBuddyController.react(
                TunaMood.FOCUSED,
                "Keep tapping (${tapTimes.size}/3) to set your tempo..."
            )
        }
    }

    LaunchedEffect(isPlaying, bpm, currentTimeSignature) {
        if (isPlaying) {
            val totalBeats = currentTimeSignature.beatsPerBar
            val intervalMs = (60_000.0 / bpm.coerceIn(30, 240)).toLong().coerceAtLeast(120L)
            val anchorStartMs = SystemClock.elapsedRealtime()
            var beatStep = 0

            while (isActive) {
                val beatIdx = beatStep % totalBeats
                val isAccent = beatIdx == 0

                playMetronomeTickSound(isAccentedBeat = isAccent)
                triggerBeatPulse(isAccent = isAccent, beatIndex = beatIdx)

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val strength = if (isAccent) 90 else 40
                    vibrator?.vibrate(VibrationEffect.createOneShot(20, strength))
                }

                beatStep++
                val nextTargetMs = anchorStartMs + (beatStep * intervalMs)
                val waitMs = (nextTargetMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                delay(waitMs)
            }
        } else {
            currentBeat = 0
            ripplePrimary.snapTo(0f)
            rippleSecondary.snapTo(0f)
            glowPulse.snapTo(0f)
            coreScale.snapTo(1f)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .padding(bottom = 104.dp)
    ) {
        // Subtle warm studio spotlight (zero neon blue/violet)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.spotlightTop, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.08f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.08f)
            )
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Metronome",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = palette.primaryText,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(50.dp)
                        .studioBouncyClick(pressedScale = 0.86f) {
                            val nextBpm = (bpm - 1).coerceAtLeast(30)
                            bpm = nextBpm
                            TunaBuddyController.react(
                                TunaMood.FOCUSED,
                                "Slowing down to $nextBpm BPM—clean & steady!"
                            )
                        },
                    shape = CircleShape,
                    color = palette.elevatedSurface,
                    border = BorderStroke(1.dp, palette.rimColor)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease BPM",
                            tint = palette.primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(26.dp))

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    AnimatedContent(
                        targetState = bpm,
                        transitionSpec = {
                            (scaleIn(initialScale = 0.86f, animationSpec = bouncyTapSpring) + fadeIn())
                                .togetherWith(scaleOut(targetScale = 1.08f) + fadeOut())
                        },
                        label = "bpmTextAnim"
                    ) { shownBpm ->
                        Text(
                            text = "$shownBpm",
                            fontSize = 54.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.SansSerif,
                            color = palette.primaryText
                        )
                    }
                    Text(
                        text = "Beats per min",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = palette.secondaryText
                    )
                }

                Spacer(modifier = Modifier.width(26.dp))

                Surface(
                    modifier = Modifier
                        .size(50.dp)
                        .studioBouncyClick(pressedScale = 0.86f) {
                            val nextBpm = (bpm + 1).coerceAtMost(240)
                            bpm = nextBpm
                            TunaBuddyController.react(
                                TunaMood.FOCUSED,
                                "Pushing up to $nextBpm BPM—keep that pocket tight!"
                            )
                        },
                    shape = CircleShape,
                    color = palette.elevatedSurface,
                    border = BorderStroke(1.dp, palette.rimColor)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase BPM",
                            tint = palette.primaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Concentric Hardware Pulse + Rotary Dial
            Box(
                modifier = Modifier.size(264.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dropTint = if (lastBeatWasAccent) palette.accentAmber else palette.primaryText

                    if (glowPulse.value > 0f) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    dropTint.copy(alpha = glowPulse.value * (if (lastBeatWasAccent) 0.22f else 0.12f)),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = size.minDimension * 0.50f
                            ),
                            radius = size.minDimension * 0.50f,
                            center = center
                        )
                    }

                    if (isPlaying && ripplePrimary.value > 0f) {
                        val r1 = size.minDimension * (0.24f + 0.25f * ripplePrimary.value)
                        drawCircle(
                            color = dropTint.copy(alpha = (1f - ripplePrimary.value) * 0.42f),
                            radius = r1,
                            center = center,
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }

                    if (isPlaying && rippleSecondary.value > 0f) {
                        val r2 = size.minDimension * (0.24f + 0.25f * rippleSecondary.value)
                        drawCircle(
                            color = palette.secondaryText.copy(alpha = (1f - rippleSecondary.value) * 0.24f),
                            radius = r2,
                            center = center,
                            style = Stroke(width = 1.4.dp.toPx())
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = coreScale.value
                            scaleY = coreScale.value
                        },
                    contentAlignment = Alignment.Center
                ) {
                    MetronomeRotaryDialCanvas(
                        bpm = bpm,
                        onBpmChange = { newBpm -> bpm = newBpm },
                        palette = palette,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        modifier = Modifier
                            .size(66.dp)
                            .studioBouncyClick(pressedScale = 0.88f, isHeavyHaptic = true) {
                                val nextPlaying = !isPlaying
                                isPlaying = nextPlaying
                                TunaBuddyController.react(
                                    mood = if (nextPlaying) TunaMood.EXCITED else TunaMood.CHILL,
                                    message = if (nextPlaying) {
                                        "Grooving at $bpm BPM in ${currentTimeSignature.label}!"
                                    } else {
                                        "Click paused—nice practice rep!"
                                    }
                                )
                            },
                        shape = CircleShape,
                        color = if (isPlaying) palette.accentAmber else palette.ctaBg,
                        border = BorderStroke(
                            width = 1.dp,
                            brush = StudioPalette.specularBorder(isDarkTheme)
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AnimatedContent(
                                targetState = isPlaying,
                                transitionSpec = {
                                    (scaleIn(initialScale = 0.72f, animationSpec = bouncyTapSpring) + fadeIn())
                                        .togetherWith(scaleOut(targetScale = 0.72f) + fadeOut())
                                },
                                label = "playIconAnim"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = if (playing) Color(0xFF1A1000) else palette.ctaText,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        modifier = Modifier
                            .size(40.dp)
                            .studioBouncyClick(pressedScale = 0.82f) {
                                registerTapTempo()
                            },
                        shape = CircleShape,
                        color = palette.elevatedSurface,
                        border = BorderStroke(1.dp, palette.rimColor)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.TouchApp,
                                contentDescription = "Tap Tempo",
                                tint = palette.accentAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Beat Indicator Pill
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .studioCardSurface(isDark = isDarkTheme, cornerRadius = 18.dp)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                for (i in 0 until currentTimeSignature.beatsPerBar) {
                    val isCurrent = isPlaying && (currentBeat == i)
                    val isAccent = i == 0

                    val dotScale by animateFloatAsState(
                        targetValue = if (isCurrent) 1.38f else 1f,
                        animationSpec = beatSpring,
                        label = "dotScale_$i"
                    )

                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .scale(dotScale)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isCurrent && isAccent -> palette.accentAmber
                                    isCurrent -> palette.primaryText
                                    isAccent -> palette.accentAmber.copy(alpha = 0.35f)
                                    else -> palette.mutedText.copy(alpha = 0.32f)
                                }
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(bottom = 4.dp)
            ) {
                Surface(
                    modifier = Modifier.studioBouncyClick(pressedScale = 0.93f) {
                        isTimeSigSheetOpen = true
                    },
                    shape = RoundedCornerShape(18.dp),
                    color = cardSurface,
                    border = BorderStroke(1.dp, palette.rimColor)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = currentTimeSignature.label,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primaryText
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Choose Time Signature",
                            tint = palette.secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Time signature",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.secondaryText
                )
            }
        }

        if (isTimeSigSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = { isTimeSigSheetOpen = false },
                containerColor = cardSurface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Time signatures",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primaryText
                        )
                        IconButton(onClick = { isTimeSigSheetOpen = false }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = palette.primaryText)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(standardTimeSignatures) { sig ->
                            val isSelected = sig.label == currentTimeSignature.label
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .studioBouncyClick(pressedScale = 0.97f) {
                                        currentTimeSignature = sig
                                        currentBeat = 0
                                        isTimeSigSheetOpen = false
                                        TunaBuddyController.react(
                                            TunaMood.FOCUSED,
                                            "Switched to ${sig.label} time signature!"
                                        )
                                    }
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = sig.label,
                                    fontSize = 17.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) palette.accentAmber else palette.primaryText
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = palette.accentAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(palette.rimColor)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun MetronomeRotaryDialCanvas(
    bpm: Int,
    onBpmChange: (Int) -> Unit,
    palette: MetronomeStudioPalette,
    modifier: Modifier = Modifier
) {
    val animatedFraction by animateFloatAsState(
        targetValue = ((bpm - 30f) / (240f - 30f)).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 320f),
        label = "dialFraction"
    )

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures { change, _ ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val touchPos = change.position
                val angleRad = atan2(touchPos.y - center.y, touchPos.x - center.x)
                var angleDeg = (angleRad * (180.0 / PI) + 90.0)
                if (angleDeg < 0) angleDeg += 360.0

                val normalizedDeg = if (angleDeg > 180) (angleDeg - 360.0) else angleDeg
                if (normalizedDeg in -120.0..120.0) {
                    val fraction = ((normalizedDeg + 120.0) / 240.0).toFloat().coerceIn(0f, 1f)
                    val targetBpm = (30 + fraction * (240 - 30)).roundToInt()
                    onBpmChange(targetBpm)
                }
            }
        }
    ) {
        val width = size.width
        val height = size.height
        val center = Offset(width / 2f, height / 2f)
        val radius = width * 0.42f

        val totalTicks = 85
        val minAngle = -120.0
        val maxAngle = 120.0

        val unselectedColor = palette.mutedText.copy(alpha = 0.28f)

        for (i in 0..totalTicks) {
            val fraction = i.toDouble() / totalTicks.toDouble()
            val angleDeg = minAngle + fraction * (maxAngle - minAngle)
            val angleRad = (angleDeg - 90.0) * (PI / 180.0)

            val isSelectedTick = fraction <= animatedFraction
            val tickLength = if (i % 5 == 0) 14.dp.toPx() else 8.dp.toPx()
            val strokeWidth = if (i % 5 == 0) 2.2.dp.toPx() else 1.2.dp.toPx()

            val outerRadius = radius
            val innerRadius = outerRadius - tickLength

            val startX = (center.x + innerRadius * cos(angleRad)).toFloat()
            val startY = (center.y + innerRadius * sin(angleRad)).toFloat()
            val endX = (center.x + outerRadius * cos(angleRad)).toFloat()
            val endY = (center.y + outerRadius * sin(angleRad)).toFloat()

            drawLine(
                color = if (isSelectedTick) palette.accentAmber else unselectedColor,
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        val currentKnobAngle = (minAngle + animatedFraction * (maxAngle - minAngle) - 90.0) * (PI / 180.0)
        val knobCenterX = (center.x + (radius - 7.dp.toPx()) * cos(currentKnobAngle)).toFloat()
        val knobCenterY = (center.y + (radius - 7.dp.toPx()) * sin(currentKnobAngle)).toFloat()

        drawCircle(
            color = palette.accentAmber.copy(alpha = 0.26f),
            radius = 15.dp.toPx(),
            center = Offset(knobCenterX, knobCenterY)
        )
        drawCircle(
            color = palette.primaryText,
            radius = 10.dp.toPx(),
            center = Offset(knobCenterX, knobCenterY),
            style = Stroke(width = 2.4.dp.toPx())
        )
    }
}