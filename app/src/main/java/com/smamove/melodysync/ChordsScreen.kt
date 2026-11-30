package com.smamove.melodysync

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

enum class ChordCategory(val displayName: String) {
    ALL("All Chords"),
    MAJOR("Major"),
    MINOR("Minor"),
    SEVENTH("7th Chords"),
    SUS_ADD("Sus / Add")
}

data class ChordDiagramData(
    val name: String,
    val shortName: String,
    val category: ChordCategory,
    val baseFret: Int = 1,
    val frets: List<Int>,
    val fingers: List<Int>,
    val notes: String
)

val sampleGuitarChords = listOf(
    ChordDiagramData(
        name = "C Major",
        shortName = "C",
        category = ChordCategory.MAJOR,
        baseFret = 1,
        frets = listOf(-1, 3, 2, 0, 1, 0),
        fingers = listOf(0, 3, 2, 0, 1, 0),
        notes = "C - E - G"
    ),
    ChordDiagramData(
        name = "A Minor",
        shortName = "Am",
        category = ChordCategory.MINOR,
        baseFret = 1,
        frets = listOf(-1, 0, 2, 2, 1, 0),
        fingers = listOf(0, 0, 2, 3, 1, 0),
        notes = "A - C - E"
    ),
    ChordDiagramData(
        name = "G Major",
        shortName = "G",
        category = ChordCategory.MAJOR,
        baseFret = 1,
        frets = listOf(3, 2, 0, 0, 0, 3),
        fingers = listOf(2, 1, 0, 0, 0, 3),
        notes = "G - B - D"
    ),
    ChordDiagramData(
        name = "E Minor",
        shortName = "Em",
        category = ChordCategory.MINOR,
        baseFret = 1,
        frets = listOf(0, 2, 2, 0, 0, 0),
        fingers = listOf(0, 1, 2, 0, 0, 0),
        notes = "E - G - B"
    ),
    ChordDiagramData(
        name = "D Major",
        shortName = "D",
        category = ChordCategory.MAJOR,
        baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 3, 2),
        fingers = listOf(0, 0, 0, 1, 3, 2),
        notes = "D - F# - A"
    ),
    ChordDiagramData(
        name = "D Minor",
        shortName = "Dm",
        category = ChordCategory.MINOR,
        baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 3, 1),
        fingers = listOf(0, 0, 0, 2, 3, 1),
        notes = "D - F - A"
    ),
    ChordDiagramData(
        name = "F Major (Barre)",
        shortName = "F",
        category = ChordCategory.MAJOR,
        baseFret = 1,
        frets = listOf(1, 3, 3, 2, 1, 1),
        fingers = listOf(1, 3, 4, 2, 1, 1),
        notes = "F - A - C"
    ),
    ChordDiagramData(
        name = "E Major",
        shortName = "E",
        category = ChordCategory.MAJOR,
        baseFret = 1,
        frets = listOf(0, 2, 2, 1, 0, 0),
        fingers = listOf(0, 2, 3, 1, 0, 0),
        notes = "E - G# - B"
    ),
    ChordDiagramData(
        name = "A Major",
        shortName = "A",
        category = ChordCategory.MAJOR,
        baseFret = 1,
        frets = listOf(-1, 0, 2, 2, 2, 0),
        fingers = listOf(0, 0, 1, 2, 3, 0),
        notes = "A - C# - E"
    ),
    ChordDiagramData(
        name = "B7 (Dominant)",
        shortName = "B7",
        category = ChordCategory.SEVENTH,
        baseFret = 1,
        frets = listOf(-1, 2, 1, 2, 0, 2),
        fingers = listOf(0, 2, 1, 3, 0, 4),
        notes = "B - D# - F# - A"
    ),
    ChordDiagramData(
        name = "G7 (Dominant)",
        shortName = "G7",
        category = ChordCategory.SEVENTH,
        baseFret = 1,
        frets = listOf(3, 2, 0, 0, 0, 1),
        fingers = listOf(3, 2, 0, 0, 0, 1),
        notes = "G - B - D - F"
    ),
    ChordDiagramData(
        name = "Cadd9",
        shortName = "Cadd9",
        category = ChordCategory.SUS_ADD,
        baseFret = 1,
        frets = listOf(-1, 3, 2, 0, 3, 3),
        fingers = listOf(0, 2, 1, 0, 3, 4),
        notes = "C - E - G - D"
    ),
    ChordDiagramData(
        name = "Dsus4",
        shortName = "Dsus4",
        category = ChordCategory.SUS_ADD,
        baseFret = 1,
        frets = listOf(-1, -1, 0, 2, 3, 3),
        fingers = listOf(0, 0, 0, 1, 3, 4),
        notes = "D - G - A"
    ),
    ChordDiagramData(
        name = "B Minor (Barre)",
        shortName = "Bm",
        category = ChordCategory.MINOR,
        baseFret = 2,
        frets = listOf(-1, 1, 3, 3, 2, 1),
        fingers = listOf(0, 1, 3, 4, 2, 1),
        notes = "B - D - F#"
    )
)

val openStringFrequencies = listOf(82.41f, 110.00f, 146.83f, 196.00f, 246.94f, 329.63f)

fun playSteelAcousticString(frequencyHz: Float, durationSeconds: Double = 1.55) {
    if (frequencyHz <= 0f) return
    Thread {
        var audioTrack: AudioTrack? = null
        try {
            val sampleRate = 44100
            val numSamples = (durationSeconds * sampleRate).toInt()
            val rawSamples = DoubleArray(numSamples)
            val pcmSamples = ShortArray(numSamples)
            val freq = frequencyHz.toDouble()

            val detuneRatio = 2.0.pow(1.8 / 1200.0)
            val fLow = freq / detuneRatio
            val fHigh = freq * detuneRatio

            val bodyBoost = if (freq < 180.0) 1.25 else 1.05
            var prevPickSample = 0.0
            var peak = 0.001

            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate

                val pickEnv = exp(-t * 320.0) * (1.0 - exp(-t * 2500.0))
                val white = Random.nextDouble(-1.0, 1.0)
                val pickFiltered = 0.65 * prevPickSample + 0.35 * white
                prevPickSample = pickFiltered
                val pickTransient = pickFiltered * pickEnv * 0.42

                val h1 = 0.55 * sin(2.0 * PI * fLow * t) + 0.55 * sin(2.0 * PI * fHigh * t)
                val h2 = (0.42 * bodyBoost) * sin(2.0 * PI * (freq * 2.0) * t) * exp(-2.4 * t)
                val h3 = 0.24 * sin(2.0 * PI * (freq * 3.0) * t) * exp(-3.8 * t)
                val h4 = 0.12 * sin(2.0 * PI * (freq * 4.0) * t) * exp(-5.4 * t)
                val h5 = 0.05 * sin(2.0 * PI * (freq * 5.0) * t) * exp(-7.2 * t)

                val bodyDecay = exp(-1.75 * t)
                val endFade = ((durationSeconds - t) / 0.06).coerceIn(0.0, 1.0)
                val startFade = (t / 0.003).coerceIn(0.0, 1.0)

                val stringVoice = (h1 * 0.5 + h2 + h3 + h4 + h5) * bodyDecay
                val sampleVal = (stringVoice + pickTransient) * startFade * endFade
                rawSamples[i] = sampleVal
                peak = max(peak, abs(sampleVal))
            }

            val gain = 0.86 / peak
            for (i in 0 until numSamples) {
                val outVal = (rawSamples[i] * gain).coerceIn(-0.88, 0.88)
                pcmSamples[i] = (outVal * Short.MAX_VALUE).toInt().toShort()
            }

            audioTrack = AudioTrack.Builder()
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
                .setBufferSizeInBytes(numSamples * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            audioTrack.setVolume(AudioTrack.getMaxVolume())
            audioTrack.write(pcmSamples, 0, numSamples)
            audioTrack.play()
            Thread.sleep((durationSeconds * 1000).toLong() + 25)
        } catch (_: Exception) {
        } finally {
            runCatching {
                audioTrack?.stop()
                audioTrack?.release()
            }
        }
    }.start()
}

fun playGuitarPluckSound(frequency: Float) {
    playSteelAcousticString(frequency, durationSeconds = 1.45)
}

@Composable
fun ChordsScreen() {
    val isDarkTheme = MaterialTheme.colorScheme.background.red +
            MaterialTheme.colorScheme.background.green +
            MaterialTheme.colorScheme.background.blue < 1.2f

    val canvasBg = if (isDarkTheme) StudioPalette.DarkCanvas else StudioPalette.LightCanvas
    val cardSurface = if (isDarkTheme) StudioPalette.DarkSurface else StudioPalette.LightSurface
    val elevatedSurface = if (isDarkTheme) StudioPalette.DarkSurfaceElevated else StudioPalette.LightSurfaceElevated
    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val secondaryText = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary
    val mutedText = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)
    val ctaBg = if (isDarkTheme) StudioPalette.DarkCtaBg else StudioPalette.LightCtaBg
    val ctaText = if (isDarkTheme) StudioPalette.DarkCtaText else StudioPalette.LightCtaText
    val accentAmber = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val spotlightTop = if (isDarkTheme) Color(0xFF291D0A).copy(alpha = 0.45f) else Color(0xFFFFF4D6).copy(alpha = 0.65f)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(ChordCategory.ALL) }
    var selectedChord by remember { mutableStateOf(sampleGuitarChords[0]) }

    val coroutineScope = rememberCoroutineScope()
    var strummingActiveString by remember { mutableIntStateOf(-1) }

    fun playStrumAnimation() {
        TunaBuddyController.react(
            TunaMood.EXCITED,
            "Strumming ${selectedChord.name} (${selectedChord.notes})!"
        )
        coroutineScope.launch {
            for (stringIdx in 0..5) {
                val fretVal = selectedChord.frets[stringIdx]
                if (fretVal != -1) {
                    strummingActiveString = stringIdx
                    val baseFreq = openStringFrequencies[stringIdx]
                    val effectiveFret = if (fretVal == 0) 0 else (selectedChord.baseFret - 1 + fretVal)
                    val stringFreq = (baseFreq * 2.0.pow(effectiveFret / 12.0)).toFloat()

                    withContext(Dispatchers.IO) {
                        playSteelAcousticString(stringFreq, durationSeconds = 1.55)
                    }
                    delay(80.milliseconds)
                }
            }
            delay(220.milliseconds)
            strummingActiveString = -1
        }
    }

    val filteredChords = remember(searchQuery, selectedCategory) {
        sampleGuitarChords.filter { chord ->
            val matchesCategory = selectedCategory == ChordCategory.ALL || chord.category == selectedCategory
            val matchesSearch = chord.name.contains(searchQuery, ignoreCase = true) ||
                    chord.shortName.contains(searchQuery, ignoreCase = true) ||
                    chord.notes.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(280.dp)) {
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
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Text(
                text = "Guitar Chord Library",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                color = primaryText
            )
            Text(
                text = "Interactive Canvas Fretboard & Finger Positions",
                fontSize = 12.5.sp,
                color = secondaryText
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { query ->
                    searchQuery = query
                    if (query.isNotBlank()) {
                        TunaBuddyController.react(TunaMood.FOCUSED, "Searching chords for '$query'...")
                    }
                },
                placeholder = {
                    Text(
                        text = "Search chords (e.g. C, Em, B7, Barre)...",
                        color = mutedText,
                        fontSize = 14.sp
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = secondaryText,
                        modifier = Modifier.size(19.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = secondaryText
                            )
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentAmber,
                    unfocusedBorderColor = rimColor,
                    focusedTextColor = primaryText,
                    unfocusedTextColor = primaryText,
                    cursorColor = accentAmber,
                    focusedContainerColor = cardSurface,
                    unfocusedContainerColor = cardSurface
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChordCategory.entries.forEach { category ->
                    val isSelected = selectedCategory == category
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) ctaBg else elevatedSurface,
                        animationSpec = tween(180),
                        label = "chordCatBg"
                    )
                    val chipText by animateColorAsState(
                        targetValue = if (isSelected) ctaText else secondaryText,
                        animationSpec = tween(180),
                        label = "chordCatText"
                    )

                    Surface(
                        modifier = Modifier.studioBouncyClick(pressedScale = 0.92f) {
                            selectedCategory = category
                            TunaBuddyController.react(
                                TunaMood.FOCUSED,
                                "Showing ${category.displayName} voicings!"
                            )
                        },
                        shape = CircleShape,
                        color = chipBg,
                        border = BorderStroke(1.dp, if (isSelected) Color.Transparent else rimColor)
                    ) {
                        Text(
                            text = category.displayName,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = chipText,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Featured Fretboard Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .studioCardSurface(isDark = isDarkTheme, cornerRadius = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CanvasFretboard(
                        chord = selectedChord,
                        activeStrumString = strummingActiveString,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(225.dp)
                    )

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = selectedChord.shortName,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Black,
                            color = accentAmber
                        )
                        Text(
                            text = selectedChord.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Notes: ${selectedChord.notes}",
                            fontSize = 12.5.sp,
                            color = secondaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (selectedChord.baseFret > 1) "Fret Position: ${selectedChord.baseFret}" else "Position: Open Nut",
                            fontSize = 12.sp,
                            color = mutedText
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            modifier = Modifier.studioBouncyClick(pressedScale = 0.91f) {
                                playStrumAnimation()
                            },
                            shape = CircleShape,
                            color = ctaBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = "Strum Chord",
                                    tint = ctaText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Strum",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ctaText
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Browse Library (${filteredChords.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = primaryText
            )

            Spacer(modifier = Modifier.height(10.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 96.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredChords, key = { it.shortName }) { chord ->
                    val isSelected = chord.shortName == selectedChord.shortName

                    Surface(
                        modifier = Modifier.studioBouncyClick(pressedScale = 0.92f) {
                            selectedChord = chord
                            TunaBuddyController.react(
                                TunaMood.EXCITED,
                                "Loaded ${chord.name}—notes: ${chord.notes}!"
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) ctaBg else cardSurface,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) accentAmber else rimColor
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 13.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = chord.shortName,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) ctaText else primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = chord.category.displayName,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isSelected) accentAmber else mutedText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CanvasFretboard(
    chord: ChordDiagramData,
    activeStrumString: Int,
    isDarkTheme: Boolean = true,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    var dotPopTarget by remember { mutableStateOf(1f) }

    LaunchedEffect(chord.shortName) {
        dotPopTarget = 0.65f
        delay(25.milliseconds)
        dotPopTarget = 1f
    }

    val dotPopScale by animateFloatAsState(
        targetValue = dotPopTarget,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "fretDotPopScale"
    )

    val nutColor = if (isDarkTheme) Color(0xFFF4F4F5) else Color(0xFF18181B)
    val fretColor = if (isDarkTheme) Color(0xFF3F3F46) else Color(0xFFD4D4D8)
    val stringColor = if (isDarkTheme) Color(0xFF71717A) else Color(0xFFA1A1AA)
    val activeStrumColor = if (isDarkTheme) StudioPalette.AccentLiveGreen else Color(0xFF16A34A)
    val accentAmber = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val mutedMarkColor = if (isDarkTheme) StudioPalette.AccentError else Color(0xFFDC2626)

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height

        val topPadding = 32.dp.toPx()
        val bottomPadding = 18.dp.toPx()
        val sidePadding = 24.dp.toPx()

        val fretboardWidth = width - (sidePadding * 2)
        val fretboardHeight = height - topPadding - bottomPadding

        val numStrings = 6
        val numFrets = 5

        val stringSpacing = fretboardWidth / (numStrings - 1)
        val fretSpacing = fretboardHeight / numFrets

        if (chord.baseFret > 1) {
            val fretLabel = "${chord.baseFret}fr"
            val textLayout = textMeasurer.measure(
                text = fretLabel,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = accentAmber
                )
            )
            drawText(
                textMeasurer = textMeasurer,
                text = fretLabel,
                topLeft = Offset(
                    sidePadding - textLayout.size.width - 4.dp.toPx(),
                    topPadding + (fretSpacing / 2f) - (textLayout.size.height / 2f)
                ),
                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentAmber)
            )
        }

        if (chord.baseFret == 1) {
            drawLine(
                color = nutColor,
                start = Offset(sidePadding, topPadding),
                end = Offset(sidePadding + fretboardWidth, topPadding),
                strokeWidth = 5.5.dp.toPx(),
                cap = StrokeCap.Square
            )
        } else {
            drawLine(
                color = fretColor,
                start = Offset(sidePadding, topPadding),
                end = Offset(sidePadding + fretboardWidth, topPadding),
                strokeWidth = 2.dp.toPx()
            )
        }

        for (fret in 1..numFrets) {
            val y = topPadding + (fret * fretSpacing)
            drawLine(
                color = fretColor,
                start = Offset(sidePadding, y),
                end = Offset(sidePadding + fretboardWidth, y),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        for (stringIdx in 0 until numStrings) {
            val x = sidePadding + (stringIdx * stringSpacing)
            val strokeWidth = (3.4f - (stringIdx * 0.42f)).coerceAtLeast(1.0f).dp.toPx()
            val isStrummed = activeStrumString == stringIdx

            drawLine(
                color = if (isStrummed) activeStrumColor else stringColor,
                start = Offset(x, topPadding),
                end = Offset(x, topPadding + fretboardHeight),
                strokeWidth = if (isStrummed) strokeWidth * 1.75f else strokeWidth
            )

            val fretValue = chord.frets[stringIdx]
            val markerText = when (fretValue) {
                -1 -> "X"
                0 -> "O"
                else -> ""
            }

            if (markerText.isNotEmpty()) {
                val markerColor = if (fretValue == -1) mutedMarkColor else activeStrumColor
                val textLayout = textMeasurer.measure(
                    text = markerText,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = markerColor)
                )
                drawText(
                    textMeasurer = textMeasurer,
                    text = markerText,
                    topLeft = Offset(x - (textLayout.size.width / 2f), topPadding - 20.dp.toPx()),
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = markerColor)
                )
            }

            if (fretValue > 0 && fretValue <= numFrets) {
                val dotY = topPadding + ((fretValue - 0.5f) * fretSpacing)
                val dotRadius = 9.dp.toPx() * dotPopScale

                drawCircle(
                    color = accentAmber,
                    radius = dotRadius,
                    center = Offset(x, dotY)
                )

                val fingerNum = chord.fingers[stringIdx]
                if (fingerNum > 0) {
                    val fingerText = fingerNum.toString()
                    val textLayout = textMeasurer.measure(
                        text = fingerText,
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1000))
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = fingerText,
                        topLeft = Offset(x - (textLayout.size.width / 2f), dotY - (textLayout.size.height / 2f)),
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1A1000))
                    )
                }
            }
        }
    }
}