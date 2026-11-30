package com.smamove.melodysync

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds

data class GuitarStandardString(
    val stringNumber: Int,
    val note: String,
    val octave: Int,
    val targetFrequency: Float
) {
    val displayName: String get() = "$note$octave"
}

val standardGuitarStrings = listOf(
    GuitarStandardString(6, "E", 2, 82.41f),
    GuitarStandardString(5, "A", 2, 110.00f),
    GuitarStandardString(4, "D", 3, 146.83f),
    GuitarStandardString(3, "G", 3, 196.00f),
    GuitarStandardString(2, "B", 3, 246.94f),
    GuitarStandardString(1, "E", 4, 329.63f)
)

private enum class TuningZone {
    IN_TUNE,
    SLIGHTLY_FLAT,
    VERY_FLAT,
    SLIGHTLY_SHARP,
    VERY_SHARP
}

fun playGuitarStringTone(frequencyHz: Float) {
    playSteelAcousticString(frequencyHz, durationSeconds = 1.65)
}

class AudioPitchDetector {
    private val sampleRate = 44100
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
    private val bufferSize = (if (minBuf > 0) minBuf * 2 else 16384).coerceAtLeast(16384)

    @Volatile
    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    suspend fun startListening(onPitchDetected: (frequency: Float) -> Unit) {
        stopListening()
        withContext(Dispatchers.IO) {
            try {
                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    channelConfig,
                    audioFormat,
                    bufferSize
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    recorder.release()
                    return@withContext
                }
                audioRecord = recorder
                val audioBuffer = ShortArray(bufferSize)
                recorder.startRecording()

                while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val readCount = recorder.read(audioBuffer, 0, bufferSize)
                    if (readCount > 0) {
                        val frequency = calculateDominantPitch(audioBuffer, readCount)
                        if (frequency in 65f..950f) {
                            withContext(Dispatchers.Main) {
                                onPitchDetected(frequency)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                stopListening()
            }
        }
    }

    fun stopListening() {
        try {
            val current = audioRecord
            audioRecord = null
            if (current != null) {
                if (current.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    current.stop()
                }
                current.release()
            }
        } catch (_: Exception) {}
    }

    private fun calculateDominantPitch(buffer: ShortArray, size: Int): Float {
        var sumSquares = 0.0
        for (i in 0 until size) {
            val s = buffer[i].toDouble()
            sumSquares += s * s
        }
        val rms = sqrt(sumSquares / size)
        if (rms < 280.0) return 0f

        val minLag = (sampleRate / 950.0).toInt().coerceAtLeast(1)
        val maxLag = (sampleRate / 65.0).toInt().coerceAtMost((size / 2) - 2)
        if (maxLag <= minLag + 1) return 0f

        val clarityTable = DoubleArray(maxLag + 2)
        var bestLag = -1
        var bestClarity = -1.0

        for (lag in minLag..maxLag) {
            var crossProduct = 0.0
            var energyA = 0.0
            var energyB = 0.0
            val limit = size - lag

            for (i in 0 until limit) {
                val a = buffer[i].toDouble()
                val b = buffer[i + lag].toDouble()
                crossProduct += a * b
                energyA += a * a
                energyB += b * b
            }

            val denom = sqrt(energyA * energyB)
            val clarity = if (denom > 1e-6) crossProduct / denom else -1.0
            clarityTable[lag] = clarity
            if (clarity > bestClarity) {
                bestClarity = clarity
                bestLag = lag
            }
        }

        if (bestLag <= 0 || bestClarity < 0.68) return 0f

        var refinedLag = bestLag.toDouble()
        if (bestLag in (minLag + 1) until maxLag) {
            val left = clarityTable[bestLag - 1]
            val center = clarityTable[bestLag]
            val right = clarityTable[bestLag + 1]
            val denom = 2.0 * (left - 2.0 * center + right)
            if (abs(denom) > 1e-9) {
                val delta = ((left - right) / denom).coerceIn(-0.5, 0.5)
                refinedLag += delta
            }
        }

        return (sampleRate.toDouble() / refinedLag).toFloat()
    }
}

@Composable
fun TunerScreen() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val isDarkTheme = MaterialTheme.colorScheme.background.red +
            MaterialTheme.colorScheme.background.green +
            MaterialTheme.colorScheme.background.blue < 1.2f

    val canvasBg = if (isDarkTheme) StudioPalette.DarkCanvas else StudioPalette.LightCanvas
    val elevatedSurface = if (isDarkTheme) StudioPalette.DarkSurfaceElevated else StudioPalette.LightSurfaceElevated
    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val secondaryText = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary
    val mutedText = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)
    val ctaBg = if (isDarkTheme) StudioPalette.DarkCtaBg else StudioPalette.LightCtaBg
    val ctaText = if (isDarkTheme) StudioPalette.DarkCtaText else StudioPalette.LightCtaText
    val accentAmber = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val accentLive = if (isDarkTheme) StudioPalette.AccentLiveGreen else Color(0xFF16A34A)
    val accentError = if (isDarkTheme) StudioPalette.AccentError else Color(0xFFDC2626)
    val spotlightTop = if (isDarkTheme) Color(0xFF291D0A).copy(alpha = 0.45f) else Color(0xFFFFF4D6).copy(alpha = 0.65f)

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var selectedStringIndex by remember { mutableIntStateOf(0) }
    var isAutoDetectMode by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var centsDeviation by remember { mutableFloatStateOf(0f) }
    var detectedFrequency by remember { mutableFloatStateOf(standardGuitarStrings[0].targetFrequency) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasMicPermission = isGranted
        if (isGranted) {
            isListening = true
            TunaBuddyController.react(
                TunaMood.EXCITED,
                "Mic active! Hum, speak, or pluck a string and watch me track."
            )
        } else {
            TunaBuddyController.react(
                TunaMood.CHILL,
                "No mic? Tap a string to hear its pitch or drag the slider!"
            )
        }
    }

    val activeString = standardGuitarStrings[selectedStringIndex]
    val pitchDetector = remember { AudioPitchDetector() }

    DisposableEffect(Unit) {
        onDispose {
            pitchDetector.stopListening()
        }
    }

    LaunchedEffect(hasMicPermission, isListening) {
        if (hasMicPermission && isListening) {
            pitchDetector.startListening { rawFreq ->
                if (rawFreq > 0f) {
                    detectedFrequency = detectedFrequency * 0.68f + rawFreq * 0.32f

                    if (isAutoDetectMode) {
                        var closestIndex = 0
                        var minDiff = Float.MAX_VALUE
                        standardGuitarStrings.forEachIndexed { idx, str ->
                            val diff = abs(str.targetFrequency - detectedFrequency)
                            if (diff < minDiff) {
                                minDiff = diff
                                closestIndex = idx
                            }
                        }
                        if (minDiff < 45f) {
                            selectedStringIndex = closestIndex
                        }
                    }

                    val target = standardGuitarStrings[selectedStringIndex].targetFrequency
                    val rawCents = (1200.0 * log2((detectedFrequency / target).toDouble())).toFloat()
                    val clampedCents = rawCents.coerceIn(-50f, 50f)
                    centsDeviation = centsDeviation * 0.65f + clampedCents * 0.35f
                }
            }
        } else {
            pitchDetector.stopListening()
        }
    }

    fun pluckStringSimulation(targetCents: Float = 0f) {
        TunaBuddyController.react(
            TunaMood.FOCUSED,
            "Playing ${activeString.displayName} (#${activeString.stringNumber})..."
        )
        coroutineScope.launch {
            val initialDeviation = if (targetCents == 0f) (-24..24).random().toFloat() else targetCents
            centsDeviation = initialDeviation
            val steps = 8
            repeat(steps) {
                delay(110.milliseconds)
                centsDeviation += (0f - centsDeviation) * 0.35f
                val freqRatio = 2.0.pow(centsDeviation / 1200.0)
                detectedFrequency = (activeString.targetFrequency * freqRatio).toFloat()
            }
            centsDeviation = 0f
            detectedFrequency = activeString.targetFrequency
            TunaBuddyController.react(
                TunaMood.EXCITED,
                "${activeString.displayName} is locked right on target!"
            )
        }
    }

    LaunchedEffect(selectedStringIndex) {
        val currentStr = standardGuitarStrings[selectedStringIndex]
        if (!isListening) {
            detectedFrequency = currentStr.targetFrequency
            centsDeviation = 0f
        }
    }

    val isInTune = abs(centsDeviation) <= 3f
    val isFlat = centsDeviation < -3f

    val tuningZone = when {
        abs(centsDeviation) <= 3f -> TuningZone.IN_TUNE
        centsDeviation < -15f -> TuningZone.VERY_FLAT
        centsDeviation < -3f -> TuningZone.SLIGHTLY_FLAT
        centsDeviation > 15f -> TuningZone.VERY_SHARP
        else -> TuningZone.SLIGHTLY_SHARP
    }

    var hasVibratedForCurrentTune by remember { mutableStateOf(false) }

    LaunchedEffect(tuningZone, activeString.displayName) {
        val roundedCents = centsDeviation.roundToInt()
        when (tuningZone) {
            TuningZone.IN_TUNE -> {
                TunaBuddyController.react(
                    TunaMood.EXCITED,
                    "${activeString.displayName} is IN TUNE! Sounds crisp"
                )
                if (!hasVibratedForCurrentTune) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(VibrationEffect.createOneShot(75, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator?.vibrate(75)
                    }
                    hasVibratedForCurrentTune = true
                }
            }
            TuningZone.SLIGHTLY_FLAT -> {
                hasVibratedForCurrentTune = false
                TunaBuddyController.react(
                    TunaMood.FOCUSED,
                    "Slightly flat ($roundedCents c) — tune ${activeString.displayName} slightly up"
                )
            }
            TuningZone.VERY_FLAT -> {
                hasVibratedForCurrentTune = false
                TunaBuddyController.react(
                    TunaMood.FOCUSED,
                    "Too flat ($roundedCents c) — tighten ${activeString.displayName} up"
                )
            }
            TuningZone.SLIGHTLY_SHARP -> {
                hasVibratedForCurrentTune = false
                TunaBuddyController.react(
                    TunaMood.FOCUSED,
                    "Slightly sharp (+$roundedCents c) — tune ${activeString.displayName} slightly down"
                )
            }
            TuningZone.VERY_SHARP -> {
                hasVibratedForCurrentTune = false
                TunaBuddyController.react(
                    TunaMood.FOCUSED,
                    "Too sharp (+$roundedCents c) — loosen ${activeString.displayName} down"
                )
            }
        }
    }

    val statusColor by animateColorAsState(
        targetValue = when {
            isInTune -> accentLive
            centsDeviation < -15f || centsDeviation > 15f -> accentError
            else -> accentAmber
        },
        animationSpec = tween(durationMillis = 180),
        label = "statusColor"
    )

    val animatedNeedleCents by animateFloatAsState(
        targetValue = centsDeviation.coerceIn(-50f, 50f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 240f),
        label = "needleCents"
    )

    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(300.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(spotlightTop, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.08f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.08f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .padding(bottom = 96.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Guitar Tuner",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = primaryText
                    )
                    Text(
                        text = "Standard 440 Hz • Pitch Needle Precision",
                        fontSize = 12.5.sp,
                        color = secondaryText
                    )
                }

                Surface(
                    modifier = Modifier.studioBouncyClick(pressedScale = 0.90f) {
                        if (!hasMicPermission) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            val nextListening = !isListening
                            isListening = nextListening
                            if (!nextListening) {
                                detectedFrequency = activeString.targetFrequency
                                centsDeviation = 0f
                            }
                            TunaBuddyController.react(
                                TunaMood.CHILL,
                                if (nextListening) "Mic back on—listening for your string!" else "Mic paused. Tap any string to hear its tone!"
                            )
                        }
                    },
                    shape = CircleShape,
                    color = if (isListening) accentAmber.copy(alpha = 0.16f) else elevatedSurface,
                    border = BorderStroke(
                        1.dp,
                        if (isListening) accentAmber.copy(alpha = 0.55f) else Color.White.copy(alpha = if (isDarkTheme) 0.10f else 0.0f)
                    )
                ) {
                    Box(
                        modifier = Modifier.size(44.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.Mic else Icons.Default.MicOff,
                            contentDescription = "Microphone Status",
                            tint = if (isListening) accentAmber else secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode Switcher Pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(elevatedSurface)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Auto String Detect" to true, "Manual Lock" to false).forEach { (label, autoMode) ->
                    val selected = isAutoDetectMode == autoMode
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) ctaBg else Color.Transparent,
                        animationSpec = tween(200),
                        label = "tunerModeBg"
                    )
                    val pillText by animateColorAsState(
                        targetValue = if (selected) ctaText else secondaryText,
                        animationSpec = tween(200),
                        label = "tunerModeText"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .studioBouncyClick(pressedScale = 0.95f) {
                                isAutoDetectMode = autoMode
                                TunaBuddyController.react(
                                    TunaMood.FOCUSED,
                                    if (autoMode) "Auto String Detect enabled—I'll follow whichever string you hit!"
                                    else "Manual Lock active—focusing strictly on ${activeString.displayName}!"
                                )
                            }
                            .clip(RoundedCornerShape(10.dp))
                            .background(pillBg)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pillText
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Main Pitch Gauge Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioCardSurface(isDark = isDarkTheme, cornerRadius = 26.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(1.dp, statusColor.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isInTune) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = when {
                                    isInTune -> "PERFECT PITCH • IN TUNE"
                                    isFlat -> "TOO FLAT • TUNE UP"
                                    else -> "TOO SHARP • TUNE DOWN"
                                },
                                color = statusColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                letterSpacing = 0.9.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = activeString.note,
                            fontSize = 72.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryText
                        )
                        Text(
                            text = activeString.octave.toString(),
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentAmber,
                            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
                        )
                    }

                    Text(
                        text = String.format(Locale.getDefault(), "%+.1f cents", centsDeviation),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            "Target: %.2f Hz  |  Detected: %.2f Hz",
                            activeString.targetFrequency,
                            detectedFrequency
                        ),
                        fontSize = 12.sp,
                        color = secondaryText
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    GuitarTunaPitchGaugeCanvas(
                        cents = animatedNeedleCents,
                        needleColor = statusColor,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "6 Standard Guitar Strings",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                standardGuitarStrings.forEachIndexed { index, stringItem ->
                    val isSelected = selectedStringIndex == index
                    val stringGaugePx = ((6 - index) * 1.15f + 1.8f).dp

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 3.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(50.dp)
                                .studioBouncyClick(pressedScale = 0.88f) {
                                    selectedStringIndex = index
                                    playGuitarStringTone(stringItem.targetFrequency)
                                    pluckStringSimulation()
                                },
                            shape = CircleShape,
                            color = if (isSelected) ctaBg else elevatedSurface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accentAmber else Color.White.copy(alpha = if (isDarkTheme) 0.10f else 0.0f)
                            )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = stringItem.displayName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.5.sp,
                                        color = if (isSelected) ctaText else primaryText
                                    )
                                    Text(
                                        text = "#${stringItem.stringNumber}",
                                        fontSize = 10.sp,
                                        color = if (isSelected) accentAmber else mutedText
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Box(
                            modifier = Modifier
                                .width(stringGaugePx)
                                .height(30.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(
                                    if (isSelected) accentAmber
                                    else mutedText.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Pitch Simulation & Calibration Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioCardSurface(isDark = isDarkTheme, cornerRadius = 20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Pitch Simulation & Calibration",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )

                        Surface(
                            modifier = Modifier.studioBouncyClick(pressedScale = 0.88f) {
                                playGuitarStringTone(activeString.targetFrequency)
                                pluckStringSimulation()
                            },
                            shape = CircleShape,
                            color = elevatedSurface
                        ) {
                            Box(
                                modifier = Modifier.size(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Simulate Pluck",
                                    tint = accentAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Drag slider to test needle response or tap Pluck to simulate vibration decay.",
                        fontSize = 12.sp,
                        color = secondaryText
                    )

                    Slider(
                        value = centsDeviation,
                        onValueChange = {
                            centsDeviation = it
                            val freqRatio = 2.0.pow(it / 1200.0)
                            detectedFrequency = (activeString.targetFrequency * freqRatio).toFloat()
                        },
                        valueRange = -50f..50f,
                        colors = SliderDefaults.colors(
                            thumbColor = statusColor,
                            activeTrackColor = statusColor,
                            inactiveTrackColor = mutedText.copy(alpha = 0.25f)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("-50c (Flat)", fontSize = 11.sp, color = accentError)
                        Text("0c (Perfect)", fontSize = 11.sp, color = accentLive, fontWeight = FontWeight.Bold)
                        Text("+50c (Sharp)", fontSize = 11.sp, color = accentError)
                    }
                }
            }
        }
    }
}

@Composable
fun GuitarTunaPitchGaugeCanvas(
    cents: Float,
    needleColor: Color,
    isDarkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    val arcTrackColor = if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE4E4E7)
    val majorTickColor = if (isDarkTheme) Color(0xFFA1A1AA) else Color(0xFF52525B)
    val minorTickColor = if (isDarkTheme) Color(0xFF52525B) else Color(0xFFA1A1AA)
    val pivotOuterColor = if (isDarkTheme) Color(0xFF18181B) else Color(0xFFF4F4F5)
    val sweetSpotColor = if (isDarkTheme) StudioPalette.AccentLiveGreen else Color(0xFF16A34A)

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val pivotX = width / 2f
        val pivotY = height * 0.95f
        val radius = height * 0.75f

        drawArc(
            color = arcTrackColor,
            startAngle = 225f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = Offset(pivotX - radius, pivotY - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
        )

        val sweetSpotSweep = (3f / 50f) * 45f * 2f
        drawArc(
            color = sweetSpotColor,
            startAngle = 270f - (sweetSpotSweep / 2f),
            sweepAngle = sweetSpotSweep,
            useCenter = false,
            topLeft = Offset(pivotX - radius, pivotY - radius),
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round)
        )

        for (centVal in -50..50 step 5) {
            val fraction = centVal / 50f
            val angleDeg = 270.0 + (fraction * 45.0)
            val angleRad = angleDeg * (PI / 180.0)

            val isMajor = centVal % 10 == 0
            val isZero = centVal == 0

            val tickLength = when {
                isZero -> 22.dp.toPx()
                isMajor -> 14.dp.toPx()
                else -> 8.dp.toPx()
            }

            val strokeWidth = when {
                isZero -> 3.5.dp.toPx()
                isMajor -> 2.dp.toPx()
                else -> 1.dp.toPx()
            }

            val tickColor = when {
                isZero -> sweetSpotColor
                isMajor -> majorTickColor
                else -> minorTickColor
            }

            val outerRadius = radius + 10.dp.toPx()
            val innerRadius = outerRadius - tickLength

            val startX = (pivotX + innerRadius * cos(angleRad)).toFloat()
            val startY = (pivotY + innerRadius * sin(angleRad)).toFloat()
            val endX = (pivotX + outerRadius * cos(angleRad)).toFloat()
            val endY = (pivotY + outerRadius * sin(angleRad)).toFloat()

            drawLine(
                color = tickColor,
                start = Offset(startX, startY),
                end = Offset(endX, endY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round
            )
        }

        val needleFraction = (cents / 50f).coerceIn(-1f, 1f)
        val needleAngleDeg = 270.0 + (needleFraction * 45.0)
        val needleAngleRad = needleAngleDeg * (PI / 180.0)

        val needleLength = radius * 0.92f
        val needleTipX = (pivotX + needleLength * cos(needleAngleRad)).toFloat()
        val needleTipY = (pivotY + needleLength * sin(needleAngleRad)).toFloat()

        val perpAngle = needleAngleRad + (PI / 2.0)
        val baseWidth = 6.dp.toPx()
        val baseLeftX = (pivotX + baseWidth * cos(perpAngle)).toFloat()
        val baseLeftY = (pivotY + baseWidth * sin(perpAngle)).toFloat()
        val baseRightX = (pivotX - baseWidth * cos(perpAngle)).toFloat()
        val baseRightY = (pivotY - baseWidth * sin(perpAngle)).toFloat()

        val needlePath = Path().apply {
            moveTo(needleTipX, needleTipY)
            lineTo(baseLeftX, baseLeftY)
            lineTo(baseRightX, baseRightY)
            close()
        }

        drawPath(
            path = needlePath,
            brush = Brush.linearGradient(
                colors = listOf(needleColor, needleColor.copy(alpha = 0.78f))
            )
        )

        drawCircle(
            color = pivotOuterColor,
            radius = 16.dp.toPx(),
            center = Offset(pivotX, pivotY)
        )
        drawCircle(
            color = needleColor,
            radius = 8.dp.toPx(),
            center = Offset(pivotX, pivotY)
        )
    }
}