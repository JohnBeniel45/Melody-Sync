package com.smamove.melodysync

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private enum class TuningZone { IDLE, FLAT, IN_TUNE, SHARP }

private val CALIBRATION_HZ = listOf(432, 436, 440, 442, 444)

@Composable
fun TunerScreen(
    referencePitchHz: Float = 440f,
    skillLevel: SkillLevel = SkillLevel.BEGINNER,
    onReferencePitchChange: (Float) -> Unit = {}
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val textMeasurer = rememberTextMeasurer()

    var selectedPreset by remember { mutableStateOf(TUNING_PRESET_LIST[0]) }
    var autoDetect by remember { mutableStateOf(true) }
    var preciseMode by remember { mutableStateOf(true) }
    var selectedStringIdx by remember { mutableIntStateOf(0) }
    var isListening by remember { mutableStateOf(false) }
    var hasSignal by remember { mutableStateOf(false) }
    var micError by remember { mutableStateOf<String?>(null) }

    var centsOffset by remember { mutableFloatStateOf(0f) }
    var detectedHz by remember { mutableFloatStateOf(82.41f) }
    var targetHz by remember { mutableFloatStateOf(82.41f) }
    var displayNote by remember { mutableStateOf("E") }
    var displayOctave by remember { mutableIntStateOf(2) }
    var tuningZone by remember { mutableStateOf(TuningZone.IDLE) }

    val detector = remember { YinPitchDetector() }

    LaunchedEffect(referencePitchHz, autoDetect, selectedStringIdx, selectedPreset, preciseMode) {
        detector.referencePitchHz = referencePitchHz
        detector.autoDetect = autoDetect
        detector.selectedStringIndex = selectedStringIdx
        detector.tuningStrings = selectedPreset.strings
        detector.preciseMode = preciseMode
        if (!hasSignal) {
            val s = selectedPreset.strings[selectedStringIdx.coerceIn(0, 5)]
            displayNote = s.note
            displayOctave = s.octave
            targetHz = scaleFrequencyForA4(s.targetFrequency, referencePitchHz)
            detectedHz = targetHz
        }
    }

    fun startMic() {
        micError = null
        isListening = true
        detector.start(
            onReading = { reading ->
                hasSignal = reading.hasSignal
                centsOffset = reading.centsDeviation
                targetHz = reading.targetFrequencyHz
                detectedHz = if (reading.hasSignal) reading.smoothedFrequencyHz else reading.targetFrequencyHz
                if (reading.hasSignal) {
                    selectedStringIdx = reading.targetStringIndex
                    displayNote = reading.targetString.note
                    displayOctave = reading.targetString.octave
                    val nextZone = when {
                        reading.isInTune -> TuningZone.IN_TUNE
                        reading.centsDeviation < 0f -> TuningZone.FLAT
                        else -> TuningZone.SHARP
                    }
                    if (nextZone == TuningZone.IN_TUNE && tuningZone != TuningZone.IN_TUNE) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    tuningZone = nextZone
                } else {
                    tuningZone = TuningZone.IDLE
                }
            },
            onError = { err ->
                micError = err
                isListening = false
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startMic() else micError = "Microphone permission is required for live pitch detection."
    }

    fun toggleMic() {
        if (isListening) {
            detector.stop()
            isListening = false
            hasSignal = false
            tuningZone = TuningZone.IDLE
            centsOffset = 0f
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) startMic() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    DisposableEffect(Unit) {
        onDispose { detector.stop() }
    }

    val needleCents = remember { Animatable(0f) }
    LaunchedEffect(centsOffset) {
        needleCents.animateTo(
            targetValue = centsOffset.coerceIn(-50f, 50f),
            animationSpec = MotionSprings.tunerNeedle
        )
    }

    val zoneColor by animateColorAsState(
        targetValue = when (tuningZone) {
            TuningZone.IN_TUNE -> colors.emerald
            TuningZone.SHARP -> colors.terracotta
            TuningZone.FLAT -> colors.amber
            TuningZone.IDLE -> colors.amber
        },
        animationSpec = tween(220),
        label = "tuner_zone_color"
    )

    val infinitePulse = rememberInfiniteTransition(label = "tuner_lock_pulse")
    val lockPulse by infinitePulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "lock_pulse"
    )

    @Composable
    fun DialPanel(modifier: Modifier = Modifier) {
        LiquidGlassCard(
            modifier = modifier,
            cornerRadius = 28.dp,
            elevated = true,
            contentPadding = 18.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1. Top row: Status Pill on left, A4 = 440 Hz Pill on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val statusText = when {
                        tuningZone == TuningZone.IN_TUNE -> "PERFECT PITCH • IN TUNE"
                        tuningZone == TuningZone.FLAT -> "TUNE UP • FLAT"
                        tuningZone == TuningZone.SHARP -> "TUNE DOWN • SHARP"
                        isListening -> "LISTENING • PLUCK STRING"
                        else -> "READY • STUDIO STANDBY"
                    }
                    LiquidGlassPill(
                        selected = tuningZone == TuningZone.IN_TUNE,
                        activeColor = colors.emerald.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (tuningZone == TuningZone.IN_TUNE) Icons.Default.CheckCircle else Icons.Default.Sensors,
                                contentDescription = null,
                                tint = if (tuningZone == TuningZone.IN_TUNE) colors.emerald else colors.textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = statusText,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 0.5.sp,
                                color = if (tuningZone == TuningZone.IN_TUNE) colors.emerald else colors.textSecondary
                            )
                        }
                    }

                    LiquidGlassPill {
                        Text(
                            text = "A4 = ${referencePitchHz.toInt()} Hz",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // 2. Large Centered Note E2 (64.sp ExtraBold with bold amber subscript 2)
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Text(
                        text = displayNote,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 64.sp,
                        lineHeight = 64.sp,
                        color = if (tuningZone == TuningZone.IN_TUNE) colors.emerald else colors.textPrimary
                    )
                    Text(
                        text = "$displayOctave",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp,
                        color = colors.amber,
                        modifier = Modifier.padding(bottom = 9.dp, start = 2.dp)
                    )
                }

                // 3. +0.0 cents (16.sp) + Target: 82.41 Hz • Detected: 82.41 Hz (13.sp)
                val sign = if (centsOffset >= 0f) "+" else ""
                Text(
                    text = if (hasSignal) "$sign${"%.1f".format(centsOffset)} cents" else "+0.0 cents",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    color = if (tuningZone == TuningZone.IN_TUNE) colors.emerald else colors.textSecondary
                )
                Text(
                    text = "Target: ${"%.2f".format(targetHz)} Hz • Detected: ${"%.2f".format(detectedHz)} Hz",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = colors.textMuted
                )

                // 4. Semicircular Gauge Dial (-50, -25, 0c, +25, +50)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .padding(top = 4.dp)
                ) {
                    val cx = size.width / 2f
                    val cy = size.height - 20f
                    val radius = (minOf(size.width * 0.36f, size.height - 46f)).coerceAtLeast(92f)
                    val maxSweep = 60f
                    fun centsToAngleRad(c: Float): Double {
                        val deg = (c.coerceIn(-50f, 50f) / 50f) * maxSweep
                        return (-90.0 + deg) * PI / 180.0
                    }

                    // Outer Track Arc (10.dp studio arc)
                    val trackWidthPx = 10.dp.toPx()
                    drawArc(
                        color = if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.12f),
                        startAngle = -150f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = trackWidthPx, cap = StrokeCap.Round)
                    )

                    // Inner Concentric Specular Guide Ring
                    val innerR = radius - 34f
                    drawArc(
                        color = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.07f),
                        startAngle = -150f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(cx - innerR, cy - innerR),
                        size = Size(innerR * 2f, innerR * 2f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // Emerald In-Tune Sweet-Spot Sector
                    val tolCents = if (preciseMode) 2f else if (skillLevel == SkillLevel.BEGINNER) 5f else 3f
                    val tolHalfDeg = ((tolCents + 1.5f) / 50f) * maxSweep
                    drawArc(
                        color = colors.emerald.copy(alpha = if (tuningZone == TuningZone.IN_TUNE) 0.95f else 0.50f),
                        startAngle = -90f - tolHalfDeg,
                        sweepAngle = tolHalfDeg * 2f,
                        useCenter = false,
                        topLeft = Offset(cx - radius, cy - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = trackWidthPx, cap = StrokeCap.Round)
                    )

                    // Ticks + Numeric Labels (-50, -25, 0c, +25, +50)
                    for (c in -50..50 step 5) {
                        val rad = centsToAngleRad(c.toFloat())
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        if (c == 0) {
                            val dx = cx + cosA * radius
                            val dy = cy + sinA * radius
                            val diamond = Path().apply {
                                moveTo(dx, dy - 10f)
                                lineTo(dx + 7f, dy)
                                lineTo(dx, dy + 10f)
                                lineTo(dx - 7f, dy)
                                close()
                            }
                            drawPath(diamond, color = colors.emerald)
                            val zeroLbl = textMeasurer.measure(
                                text = "0c",
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.emerald
                                )
                            )
                            drawText(
                                zeroLbl,
                                topLeft = Offset(
                                    cx + cosA * (radius + 24f) - zeroLbl.size.width / 2f,
                                    cy + sinA * (radius + 24f) - zeroLbl.size.height / 2f
                                )
                            )
                        } else {
                            val isMajor = c == -50 || c == -25 || c == 25 || c == 50
                            val rIn = radius - (if (isMajor) 12f else 7f)
                            val rOut = radius + (if (isMajor) 8f else 3f)
                            drawLine(
                                color = if (isMajor) colors.textSecondary else colors.textMuted.copy(alpha = 0.35f),
                                start = Offset(cx + cosA * rIn, cy + sinA * rIn),
                                end = Offset(cx + cosA * rOut, cy + sinA * rOut),
                                strokeWidth = if (isMajor) 2.8f else 1.5f,
                                cap = StrokeCap.Round
                            )
                            if (isMajor) {
                                val lblText = if (c > 0) "+$c" else "$c"
                                val meas = textMeasurer.measure(
                                    text = lblText,
                                    style = TextStyle(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = colors.textMuted
                                    )
                                )
                                drawText(
                                    meas,
                                    topLeft = Offset(
                                        cx + cosA * (radius + 24f) - meas.size.width / 2f,
                                        cy + sinA * (radius + 24f) - meas.size.height / 2f
                                    )
                                )
                            }
                        }
                    }

                    // Harmonic Lock Pulse Halo around Pivot
                    if (tuningZone == TuningZone.IN_TUNE) {
                        drawCircle(
                            color = colors.emerald.copy(alpha = 0.42f - lockPulse * 0.28f),
                            radius = 22f + lockPulse * 16f,
                            center = Offset(cx, cy),
                            style = Stroke(width = 3f)
                        )
                    }

                    // Thick Tapered Triangular Needle (12.dp base -> 2.5.dp tip)
                    val nRad = centsToAngleRad(needleCents.value)
                    val nCos = cos(nRad).toFloat()
                    val nSin = sin(nRad).toFloat()
                    val perpX = -nSin
                    val perpY = nCos
                    val tipDist = radius - 4.dp.toPx()
                    val tipX = cx + nCos * tipDist
                    val tipY = cy + nSin * tipDist
                    val baseHalf = 6.dp.toPx()
                    val tipHalf = 1.25.dp.toPx()
                    val needlePath = Path().apply {
                        moveTo(cx + perpX * baseHalf, cy + perpY * baseHalf)
                        lineTo(tipX + perpX * tipHalf, tipY + perpY * tipHalf)
                        lineTo(tipX - perpX * tipHalf, tipY - perpY * tipHalf)
                        lineTo(cx - perpX * baseHalf, cy - perpY * baseHalf)
                        close()
                    }
                    drawPath(needlePath, color = zoneColor)

                    // Circular Pivot Hub with Crisp Core
                    val hubRadius = 11.dp.toPx()
                    val innerCoreRadius = 5.5.dp.toPx()
                    drawCircle(
                        color = zoneColor,
                        radius = hubRadius,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (colors.isDark) Color(0xFF18181C) else Color.White,
                        radius = innerCoreRadius,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = zoneColor,
                        radius = 2.5.dp.toPx(),
                        center = Offset(cx, cy)
                    )
                }

                // 5. Bottom Caption (Skill-aware Lock Window Hint)
                val lockWindowCents = if (preciseMode) 2 else if (skillLevel == SkillLevel.BEGINNER) 5 else 3
                val lockWindowLabel = when {
                    preciseMode -> "Studio Precision"
                    skillLevel == SkillLevel.BEGINNER -> "Beginner Easy Lock"
                    else -> "Standard"
                }
                Text(
                    text = "Lock Window: ±${lockWindowCents}¢ • $lockWindowLabel",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 11.sp,
                    color = colors.textMuted,
                    modifier = Modifier.clickable { preciseMode = !preciseMode }
                )

                // 6. Needle Test Sweep Slider + Center (0¢)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.innerWell)
                        .border(1.dp, colors.borderHairline, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Needle Test Sweep",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                        LiquidGlassPill(
                            onClick = {
                                hasSignal = false
                                centsOffset = 0f
                                detectedHz = targetHz
                            }
                        ) {
                            Text(
                                text = "Center (0¢)",
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = colors.amber,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Slider(
                        value = centsOffset.coerceIn(-50f, 50f),
                        onValueChange = { c ->
                            hasSignal = true
                            centsOffset = c
                            detectedHz = targetHz * 2.0.pow(c / 1200.0).toFloat()
                        },
                        valueRange = -50f..50f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.amber,
                            activeTrackColor = colors.amber,
                            inactiveTrackColor = colors.borderHairline
                        ),
                        modifier = Modifier.height(28.dp)
                    )
                }

                if (micError != null) {
                    Text(
                        text = micError!!,
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        color = colors.terracotta
                    )
                }
            }
        }
    }

    @Composable
    fun ControlsPanel(modifier: Modifier = Modifier) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tuning Presets
            LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "TUNING PRESETS",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp,
                        color = colors.textMuted
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TUNING_PRESET_LIST.forEach { preset ->
                            val active = preset.id == selectedPreset.id
                            LiquidGlassPill(
                                selected = active,
                                activeColor = colors.amber,
                                onClick = { selectedPreset = preset }
                            ) {
                                Text(
                                    text = preset.shortLabel,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (active) Color(0xFF09090B) else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3x2 Interactive Reference Pegs (Tap to Pluck) + Guitar Voice Selector
            LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                var pegVoiceOpen by remember { mutableStateOf(false) }
                val activeVoice = GuitarVoiceState.selectedVoice
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "STRING REFERENCE PEGS",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            color = colors.textMuted
                        )
                        Box {
                            LiquidGlassPill(onClick = { pegVoiceOpen = true }) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MusicNote,
                                        contentDescription = null,
                                        tint = colors.amber,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = activeVoice.shortLabel,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = colors.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = pegVoiceOpen,
                                onDismissRequest = { pegVoiceOpen = false },
                                modifier = Modifier.background(if (colors.isDark) Color(0xFF18181C) else Color.White)
                            ) {
                                GuitarVoice.entries.forEach { voice ->
                                    val selected = voice == activeVoice
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = voice.label,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = if (selected) colors.amber else colors.textPrimary
                                            )
                                        },
                                        trailingIcon = if (selected) {
                                            {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = colors.amber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else null,
                                        onClick = {
                                            GuitarVoiceState.selectedVoice = voice
                                            pegVoiceOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val rows = selectedPreset.strings.chunked(2)
                    rows.forEachIndexed { rIdx, rowStrings ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowStrings.forEachIndexed { cIdx, str ->
                                val idx = rIdx * 2 + cIdx
                                val active = selectedStringIdx == idx
                                val scaledHz = scaleFrequencyForA4(str.targetFrequency, referencePitchHz)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (active) colors.amberSoft else colors.innerWell)
                                        .border(
                                            1.25.dp,
                                            if (active) colors.amber.copy(alpha = 0.65f) else colors.borderHairline,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .pressScale(haptic = true) {
                                            selectedStringIdx = idx
                                            autoDetect = false
                                            displayNote = str.note
                                            displayOctave = str.octave
                                            targetHz = scaledHz
                                            detectedHz = scaledHz
                                            AcousticGuitarSynth.playString(scaledHz, durationSec = 1.75f, gain = 0.64f)
                                        }
                                        .padding(vertical = 10.dp, horizontal = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "Str ${str.stringNumber}",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp,
                                                color = colors.textMuted
                                            )
                                            Text(
                                                text = str.displayName,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 16.sp,
                                                color = colors.textPrimary
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                                contentDescription = null,
                                                tint = if (active) colors.amber else colors.textMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "${"%.1f".format(scaledHz)}",
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 10.sp,
                                                color = colors.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 432-444 Hz Calibration Pills
            LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "A4 CONCERT PITCH",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp,
                        color = colors.textMuted
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CALIBRATION_HZ.forEach { hz ->
                            val active = referencePitchHz.toInt() == hz
                            LiquidGlassPill(
                                selected = active,
                                activeColor = colors.amber,
                                onClick = { onReferencePitchChange(hz.toFloat()) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$hz",
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (active) Color(0xFF09090B) else colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Studio Precision Lock (±2¢)",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = colors.textPrimary
                        )
                        Switch(
                            checked = preciseMode,
                            onCheckedChange = { preciseMode = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = colors.emerald,
                                uncheckedThumbColor = colors.textMuted,
                                uncheckedTrackColor = colors.innerWell
                            )
                        )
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
            // Bold Page Header Block + Control Toolbar
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column {
                    Text(
                        text = "Guitar Tuner",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "${selectedPreset.shortLabel} • A4 = ${referencePitchHz.toInt()} Hz",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 13.sp,
                        color = colors.textMuted
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Auto Detect / Manual Lock Pill Switcher
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(colors.innerWell)
                            .border(1.dp, colors.borderHairline, RoundedCornerShape(999.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiquidGlassPill(
                            selected = autoDetect,
                            activeColor = colors.amber,
                            onClick = { autoDetect = true }
                        ) {
                            Text(
                                text = "Auto Detect",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (autoDetect) Color(0xFF09090B) else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        LiquidGlassPill(
                            selected = !autoDetect,
                            activeColor = colors.amber,
                            onClick = { autoDetect = false }
                        ) {
                            Text(
                                text = "Manual Lock",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (!autoDetect) Color(0xFF09090B) else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Sleek Dark Charcoal [Start Mic] Pill
                    LiquidGlassPill(
                        selected = true,
                        activeColor = if (isListening) colors.terracotta else colors.ctaBg,
                        onClick = { toggleMic() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = null,
                                tint = if (isListening) Color.White else colors.ctaText,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isListening) "Stop Mic" else "Start Mic",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (isListening) Color.White else colors.ctaText
                            )
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    DialPanel(modifier = Modifier.weight(1f))
                    ControlsPanel(modifier = Modifier.weight(1f))
                }
            } else {
                DialPanel(modifier = Modifier.fillMaxWidth())
                ControlsPanel(modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
