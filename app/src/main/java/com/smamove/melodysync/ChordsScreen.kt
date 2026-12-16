package com.smamove.melodysync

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChordsScreen(
    referencePitchHz: Float = 440f,
    skillLevel: SkillLevel = SkillLevel.BEGINNER,
    onSavedToVault: (String) -> Unit = {}
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf(ChordCategory.ALL) }
    var forYouOnly by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedChord by remember { mutableStateOf(GUITAR_CHORDS[0]) }

    var vibratingStrings by remember { mutableStateOf(emptySet<Int>()) }
    var strumPulseNonce by remember { mutableIntStateOf(0) }
    var strumMode by remember { mutableStateOf<StrumStrokeType?>(null) }

    var selectedPattern by remember { mutableStateOf(STRUMMING_PATTERNS[1]) }
    var strumBpm by remember { mutableIntStateOf(STRUMMING_PATTERNS[1].bpmDefault) }
    var isPracticing by remember { mutableStateOf(false) }
    var activePatternStepIdx by remember { mutableStateOf<Int?>(null) }

    val progressionChain = remember { mutableStateListOf("G", "D", "Em", "C") }
    var playingChainIdx by remember { mutableStateOf<Int?>(null) }
    var isPlayingChain by remember { mutableStateOf(false) }

    var saveModalOpen by remember { mutableStateOf(false) }
    var riffTitle by remember { mutableStateOf("") }
    var saveBpmInput by remember { mutableStateOf("96") }
    var saveKeySignature by remember { mutableStateOf("G Major") }
    var saveKeyMenuOpen by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    var activeJob by remember { mutableStateOf<Job?>(null) }

    val filteredChords = remember(selectedCategory, forYouOnly, skillLevel, searchQuery) {
        val q = searchQuery.trim().lowercase()
        GUITAR_CHORDS.filter { c ->
            val catOk = when (selectedCategory) {
                ChordCategory.ALL -> true
                ChordCategory.BARRE -> c.isBarre || c.difficulty == "Barre"
                else -> c.category == selectedCategory
            }
            val skillOk = !forYouOnly || when (skillLevel) {
                SkillLevel.BEGINNER -> c.difficulty == "Beginner"
                SkillLevel.INTERMEDIATE -> c.difficulty == "Intermediate" || c.difficulty == "Barre"
                SkillLevel.PROFESSIONAL -> c.difficulty == "Professional" ||
                    c.category == ChordCategory.EXTENDED ||
                    c.category == ChordCategory.DIM_AUG ||
                    c.category == ChordCategory.SEVENTH
            }
            val qOk = q.isEmpty() ||
                c.name.lowercase().contains(q) ||
                c.shortName.lowercase().contains(q) ||
                c.notes.lowercase().contains(q)
            catOk && skillOk && qOk
        }
    }

    fun stopAllPlayback() {
        activeJob?.cancel()
        activeJob = null
        isPracticing = false
        isPlayingChain = false
        playingChainIdx = null
        activePatternStepIdx = null
        vibratingStrings = emptySet()
    }

    fun triggerSingleStrum(directionDown: Boolean, delayMs: Long = 38L) {
        stopAllPlayback()
        strumMode = if (directionDown) StrumStrokeType.DOWN else StrumStrokeType.UP
        strumPulseNonce++
        activeJob = AcousticGuitarSynth.strumChord(
            frets = selectedChord.frets,
            baseFret = selectedChord.baseFret,
            directionDown = directionDown,
            strumDelayMs = delayMs,
            durationSec = 1.75f,
            referencePitchHz = referencePitchHz,
            onStringActive = { sIdx ->
                vibratingStrings = if (sIdx < 0) emptySet() else vibratingStrings + sIdx
            },
            onComplete = { vibratingStrings = emptySet() }
        )
    }

    fun togglePracticeLoop() {
        if (isPracticing) {
            stopAllPlayback()
            return
        }
        stopAllPlayback()
        isPracticing = true
        activeJob = AcousticGuitarSynth.playChordProgressionWithPattern(
            progressionText = selectedChord.shortName,
            pattern = selectedPattern,
            bpm = strumBpm,
            referencePitchHz = referencePitchHz,
            loop = true,
            onPatternStep = { stepIdx, stroke ->
                activePatternStepIdx = stepIdx
                if (stroke != StrumStrokeType.REST) {
                    strumMode = stroke
                    strumPulseNonce++
                }
            },
            onStringActive = { sIdx ->
                vibratingStrings = if (sIdx < 0) emptySet() else vibratingStrings + sIdx
            },
            onComplete = { stopAllPlayback() }
        )
    }

    fun togglePlayChain() {
        if (isPlayingChain) {
            stopAllPlayback()
            return
        }
        if (progressionChain.isEmpty()) return
        stopAllPlayback()
        isPlayingChain = true
        val chainText = progressionChain.joinToString(" - ")
        activeJob = AcousticGuitarSynth.playChordProgressionWithPattern(
            progressionText = chainText,
            pattern = selectedPattern,
            bpm = strumBpm,
            referencePitchHz = referencePitchHz,
            loop = false,
            onChordStep = { idx, label ->
                playingChainIdx = idx
                GUITAR_CHORDS.find { it.shortName.equals(label, ignoreCase = true) }?.let {
                    selectedChord = it
                }
            },
            onPatternStep = { stepIdx, stroke ->
                activePatternStepIdx = stepIdx
                if (stroke != StrumStrokeType.REST) {
                    strumMode = stroke
                    strumPulseNonce++
                }
            },
            onStringActive = { sIdx ->
                vibratingStrings = if (sIdx < 0) emptySet() else vibratingStrings + sIdx
            },
            onComplete = { stopAllPlayback() }
        )
    }

    DisposableEffect(Unit) {
        onDispose { stopAllPlayback() }
    }

    @Composable
    fun LibraryPane(modifier: Modifier = Modifier) {
        LiquidGlassCard(
            modifier = modifier,
            cornerRadius = 26.dp,
            contentPadding = 16.dp
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SELECT VOICING",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 0.8.sp,
                    color = colors.textMuted
                )

                // Search Bar (capped at 40 chars) + For You Skill Toggle
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it.take(InputValidator.CHORD_SEARCH_MAX) },
                    placeholder = { Text("Search C, Em, 7th...", fontSize = 13.sp) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.innerWell,
                        unfocusedContainerColor = colors.innerWell,
                        focusedBorderColor = colors.amber,
                        unfocusedBorderColor = colors.borderHairline,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // For You (Skill Level) + Category Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiquidGlassPill(
                        selected = forYouOnly,
                        activeColor = colors.amber,
                        onClick = { forYouOnly = !forYouOnly }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = if (forYouOnly) Color(0xFF09090B) else colors.amber,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "For You (${skillLevel.label})",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                softWrap = false,
                                color = if (forYouOnly) Color(0xFF09090B) else colors.textPrimary
                            )
                        }
                    }

                    ChordCategory.entries.forEach { cat ->
                        val active = cat == selectedCategory
                        LiquidGlassPill(
                            selected = active,
                            activeColor = colors.amber,
                            onClick = { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat.label,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (active) Color(0xFF09090B) else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // 4-Column Compact Scrollable Chord Grid (236.dp max height) or Empty State
                if (filteredChords.isEmpty()) {
                    Text(
                        text = "No matching chord voicings.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        color = colors.textMuted,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    val gridState = rememberLazyGridState()
                    val scrollbarThumbColor = colors.textMuted.copy(alpha = 0.38f)
                    val scrollbarTrackColor = colors.borderHairline.copy(alpha = 0.4f)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 236.dp)
                            .drawWithContent {
                                drawContent()
                                val layoutInfo = gridState.layoutInfo
                                val totalItems = layoutInfo.totalItemsCount
                                val visibleItems = layoutInfo.visibleItemsInfo.size
                                if (totalItems > visibleItems && visibleItems > 0) {
                                    val thumbWidth = 3.dp.toPx()
                                    val trackX = size.width - thumbWidth
                                    drawRoundRect(
                                        color = scrollbarTrackColor,
                                        topLeft = Offset(trackX, 0f),
                                        size = Size(thumbWidth, size.height),
                                        cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f)
                                    )
                                    val totalRows = (totalItems + 3) / 4
                                    val firstVisibleRow = gridState.firstVisibleItemIndex / 4
                                    val visibleRows = (visibleItems + 3) / 4
                                    val fractionVisible = (visibleRows.toFloat() / totalRows.toFloat()).coerceIn(0.12f, 1f)
                                    val thumbHeight = (size.height * fractionVisible).coerceAtLeast(24.dp.toPx())
                                    val maxFirstRow = (totalRows - visibleRows).coerceAtLeast(1)
                                    val scrollProgress = (firstVisibleRow.toFloat() / maxFirstRow.toFloat()).coerceIn(0f, 1f)
                                    val thumbY = (size.height - thumbHeight) * scrollProgress
                                    drawRoundRect(
                                        color = scrollbarThumbColor,
                                        topLeft = Offset(trackX, thumbY),
                                        size = Size(thumbWidth, thumbHeight),
                                        cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f)
                                    )
                                }
                            }
                            .padding(end = 8.dp)
                    ) {
                        items(
                            items = filteredChords,
                            key = { it.name }
                        ) { chord ->
                            val active = chord.name == selectedChord.name
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (active) colors.amberSoft else colors.innerWell)
                                    .border(
                                        1.25.dp,
                                        if (active) colors.amber else colors.borderHairline,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .pressScale(haptic = true) {
                                        stopAllPlayback()
                                        selectedChord = chord
                                        triggerSingleStrum(directionDown = true, delayMs = 34L)
                                    }
                                    .padding(horizontal = 4.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = chord.shortName,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        maxLines = 1,
                                        color = if (active) colors.amber else colors.textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = chord.difficulty,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (chord.difficulty == "Beginner") colors.emerald else colors.textMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun StagePane(modifier: Modifier = Modifier) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Active Chord & Fretboard Card
            LiquidGlassCard(
                cornerRadius = 28.dp,
                elevated = true,
                contentPadding = 16.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Top Row: [C] badge + C Major + Notes/Intervals on left, [Beginner] pill on right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.amberSoft)
                                    .border(1.dp, colors.amber.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = selectedChord.shortName,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = colors.amber
                                )
                            }
                            Column {
                                Text(
                                    text = selectedChord.name,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 19.sp,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "Notes: ${selectedChord.notes} • Intervals: ${selectedChord.intervals}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = colors.textMuted
                                )
                            }
                        }

                        LiquidGlassPill(
                            activeColor = colors.emerald.copy(alpha = 0.16f),
                            selected = true
                        ) {
                            Text(
                                text = selectedChord.difficulty,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.emerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    AnimatedFretboard(
                        chord = selectedChord,
                        vibratingStrings = vibratingStrings,
                        strumPulseNonce = strumPulseNonce,
                        strumMode = strumMode,
                        referencePitchHz = referencePitchHz,
                        onPluckString = { _, freq, _ ->
                            AcousticGuitarSynth.playString(freq, durationSec = 1.8f, gain = 0.64f)
                        }
                    )

                    // Web-exact 2x2 Action Buttons below Fretboard
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassPill(
                                selected = true,
                                activeColor = colors.ctaBg,
                                onClick = { triggerSingleStrum(directionDown = true) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = null,
                                        tint = colors.ctaText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.size(5.dp))
                                    Text(
                                        text = "Down Strum",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.ctaText
                                    )
                                }
                            }

                            LiquidGlassPill(
                                onClick = { triggerSingleStrum(directionDown = false) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = null,
                                        tint = colors.amber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.size(5.dp))
                                    Text(
                                        text = "Up Strum",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassPill(
                                onClick = { triggerSingleStrum(directionDown = true, delayMs = 140L) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.emerald,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.size(5.dp))
                                    Text(
                                        text = "Arpeggio",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.textPrimary
                                    )
                                }
                            }

                            LiquidGlassPill(
                                selected = true,
                                activeColor = colors.copperAmber,
                                onClick = {
                                    if (progressionChain.size < 12) {
                                        progressionChain.add(selectedChord.shortName)
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = Color(0xFF09090B),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.size(5.dp))
                                    Text(
                                        text = "Add to Chain",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = Color(0xFF09090B)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Progression Chain + Save Vault (Web-exact: Header -> Chord Well -> Bottom 50/50 Action Row)
            LiquidGlassCard(cornerRadius = 26.dp, contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PROGRESSION CHAIN",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = colors.textMuted
                        )
                        if (progressionChain.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false,
                                color = colors.terracotta,
                                modifier = Modifier
                                    .clickable {
                                        stopAllPlayback()
                                        progressionChain.clear()
                                    }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    LiquidGlassWell(
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (progressionChain.isEmpty()) {
                            Text(
                                text = "Tap \"Add to Chain\" to build a progression",
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                color = colors.textMuted
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                progressionChain.forEachIndexed { idx, chordSym ->
                                    val isPlayingThis = playingChainIdx == idx
                                    LiquidGlassPill(
                                        selected = isPlayingThis,
                                        activeColor = colors.amber
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = chordSym,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                softWrap = false,
                                                color = if (isPlayingThis) Color(0xFF09090B) else colors.textPrimary,
                                                modifier = Modifier.clickable {
                                                    GUITAR_CHORDS.find { it.shortName.equals(chordSym, ignoreCase = true) }?.let {
                                                        selectedChord = it
                                                        triggerSingleStrum(directionDown = true)
                                                    }
                                                }
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove chord",
                                                tint = if (isPlayingThis) Color(0xFF09090B) else colors.textMuted,
                                                modifier = Modifier
                                                    .size(13.dp)
                                                    .clickable {
                                                        if (progressionChain.size > 1) progressionChain.removeAt(idx)
                                                    }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassPill(
                            selected = true,
                            activeColor = if (isPlayingChain) colors.terracotta else colors.ctaBg,
                            onClick = { togglePlayChain() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isPlayingChain) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = if (isPlayingChain) Color.White else colors.ctaText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.size(5.dp))
                                Text(
                                    text = if (isPlayingChain) "Stop Chain" else "Play Chain",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isPlayingChain) Color.White else colors.ctaText
                                )
                            }
                        }

                        LiquidGlassPill(
                            selected = true,
                            activeColor = colors.amber,
                            onClick = {
                                riffTitle = progressionChain.joinToString(" - ")
                                saveBpmInput = strumBpm.toString()
                                saveKeySignature = InputValidator.detectKeyFromChords(progressionChain.toList())
                                saveModalOpen = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkAdd,
                                    contentDescription = null,
                                    tint = Color(0xFF09090B),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.size(5.dp))
                                Text(
                                    text = "Save Vault",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    color = Color(0xFF09090B)
                                )
                            }
                        }
                    }
                }
            }

            // Strumming Coach
            LiquidGlassCard(cornerRadius = 26.dp, contentPadding = 16.dp) {
                StrummingCoach(
                    selectedPattern = selectedPattern,
                    onSelectPattern = {
                        selectedPattern = it
                        strumBpm = it.bpmDefault
                    },
                    bpm = strumBpm,
                    onBpmChange = { strumBpm = it },
                    isPracticing = isPracticing,
                    onTogglePractice = { togglePracticeLoop() },
                    activeStepIndex = activePatternStepIdx,
                    skillLevel = skillLevel
                )
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp
        var voiceMenuOpen by remember { mutableStateOf(false) }
        val activeVoice = GuitarVoiceState.selectedVoice

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bold Chord Library Header + 26 Voicings Badge + Guitar Voice Dropdown
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Chord Library",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = colors.textPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassPill {
                        Text(
                            text = "${filteredChords.size} Voicings",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = colors.amber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Box {
                        LiquidGlassPill(onClick = { voiceMenuOpen = true }) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MusicNote,
                                    contentDescription = null,
                                    tint = colors.amber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = activeVoice.shortLabel,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = colors.textPrimary
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select Guitar Voice",
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = voiceMenuOpen,
                            onDismissRequest = { voiceMenuOpen = false },
                            modifier = Modifier.background(if (colors.isDark) Color(0xFF18181C) else Color.White)
                        ) {
                            GuitarVoice.entries.forEach { voice ->
                                val selected = voice == activeVoice
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = voice.label,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                fontSize = 13.sp,
                                                color = if (selected) colors.amber else colors.textPrimary
                                            )
                                            Text(
                                                text = voice.description,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontSize = 10.sp,
                                                color = colors.textMuted
                                            )
                                        }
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
                                        voiceMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    LibraryPane(modifier = Modifier.weight(0.95f))
                    StagePane(modifier = Modifier.weight(1.25f))
                }
            } else {
                LibraryPane(modifier = Modifier.fillMaxWidth())
                StagePane(modifier = Modifier.fillMaxWidth())
            }
        }
    }

    if (saveModalOpen) {
        val titleVal = InputValidator.validateRiffTitle(riffTitle)
        val bpmVal = InputValidator.validateBpm(saveBpmInput)
        val canSave = titleVal.valid && bpmVal.valid && progressionChain.isNotEmpty() && !isSaving

        AlertDialog(
            onDismissRequest = { saveModalOpen = false },
            containerColor = if (colors.isDark) Color(0xFF18181C) else Color(0xFFFFFFFF),
            title = {
                Text(
                    text = "Save to Riff Vault",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Progression: ${progressionChain.joinToString(" - ")}",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = colors.amber
                    )
                    OutlinedTextField(
                        value = riffTitle,
                        onValueChange = { riffTitle = it.replace("|||", "").take(InputValidator.RIFF_TITLE_MAX) },
                        label = { Text("Riff Title") },
                        isError = riffTitle.isNotEmpty() && !titleVal.valid,
                        supportingText = if (riffTitle.isNotEmpty() && titleVal.error != null) {
                            { Text(titleVal.error, color = colors.terracotta, fontSize = 11.sp) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = saveBpmInput,
                        onValueChange = { saveBpmInput = InputValidator.sanitizeDigitsOnly(it).take(3) },
                        label = { Text("Tempo BPM (40–240)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = !bpmVal.valid,
                        supportingText = if (bpmVal.error != null) {
                            { Text(bpmVal.error, color = colors.terracotta, fontSize = 11.sp) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            LiquidGlassPill(onClick = { saveKeyMenuOpen = true }) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = saveKeySignature,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = colors.textPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Select Key Signature",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = saveKeyMenuOpen,
                                onDismissRequest = { saveKeyMenuOpen = false }
                            ) {
                                InputValidator.VALID_KEY_SIGNATURES.forEach { keyOpt ->
                                    DropdownMenuItem(
                                        text = { Text(keyOpt, fontSize = 13.sp) },
                                        onClick = {
                                            saveKeySignature = keyOpt
                                            saveKeyMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        LiquidGlassPill(
                            selected = true,
                            activeColor = colors.amberSoft,
                            onClick = {
                                saveKeySignature = InputValidator.detectKeyFromChords(progressionChain.toList())
                            }
                        ) {
                            Text(
                                text = "Auto-Detect Key",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = colors.amber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = canSave,
                    onClick = {
                        if (!canSave) return@Button
                        isSaving = true
                        val owner = SessionManager.getUserEmail(context)?.takeIf { !SessionManager.isGuest(context) }
                            ?: "guest"
                        val today = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
                        val newRiff = RiffIdea(
                            title = titleVal.cleaned,
                            tuning = "Standard E (E-A-D-G-B-E)",
                            progression = progressionChain.joinToString(" - "),
                            tempoBpm = bpmVal.numericValue ?: strumBpm,
                            keySignature = saveKeySignature,
                            notes = "Pattern: ${selectedPattern.name}",
                            dateCreated = today
                        )
                        scope.launch {
                            VaultRepository.insertRiff(newRiff, owner)
                            isSaving = false
                            saveModalOpen = false
                            onSavedToVault(newRiff.title)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.amber,
                        contentColor = Color(0xFF09090B)
                    )
                ) {
                    Text(if (isSaving) "Saving..." else "Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { saveModalOpen = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}
