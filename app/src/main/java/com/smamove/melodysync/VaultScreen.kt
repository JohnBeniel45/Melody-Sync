package com.smamove.melodysync

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class RiffIdea(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val tuning: String,
    val progression: String,
    val tempoBpm: Int,
    val keySignature: String,
    val notes: String,
    val dateCreated: String
)

val tuningPresets = listOf(
    "Standard E (E-A-D-G-B-E)",
    "Drop D (D-A-D-G-B-E)",
    "DADGAD",
    "Open G (D-G-D-G-B-D)",
    "Open D (D-A-D-F#-A-D)",
    "Half Step Down (Eb-Ab-Db-Gb-Bb-Eb)"
)

@Composable
fun VaultScreen(
    referencePitchHz: Float = 440f,
    showBackToProfile: Boolean = false,
    onBackToProfile: () -> Unit = {}
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val ownerEmail = remember {
        val guest = SessionManager.isGuest(context)
        val email = SessionManager.getUserEmail(context)?.trim()?.lowercase()
        if (guest || email.isNullOrBlank()) "guest" else email
    }

    val riffs = remember { mutableStateListOf<RiffIdea>() }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedPattern by remember { mutableStateOf(STRUMMING_PATTERNS[1]) }
    var playingRiffId by remember { mutableStateOf<String?>(null) }
    var playJob by remember { mutableStateOf<Job?>(null) }

    var createOpen by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<RiffIdea?>(null) }
    var draftTitle by remember { mutableStateOf("") }
    var draftProgression by remember { mutableStateOf("G - D - Em - C") }
    var draftBpm by remember { mutableStateOf("96") }
    var draftKeySignature by remember { mutableStateOf("G Major") }
    var keyMenuOpen by remember { mutableStateOf(false) }
    var draftNotes by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(ownerEmail) {
        isLoading = true
        val loaded = VaultRepository.fetchRiffs(ownerEmail)
        riffs.clear()
        riffs.addAll(loaded)
        isLoading = false
    }

    DisposableEffect(Unit) {
        onDispose { playJob?.cancel() }
    }

    val filtered = remember(riffs.size, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) riffs.toList()
        else riffs.filter {
            it.title.lowercase().contains(q) ||
                it.progression.lowercase().contains(q) ||
                it.tuning.lowercase().contains(q) ||
                it.keySignature.lowercase().contains(q)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (showBackToProfile) {
            LiquidGlassPill(onClick = onBackToProfile) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to Profile",
                        tint = colors.amber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Back to Profile",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = colors.textPrimary
                    )
                }
            }
        }

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Riff Vault",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = colors.textPrimary
                )
                Text(
                    text = "${riffs.size} saved progressions • Cloud Synced",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 13.sp,
                    color = colors.textMuted
                )
            }

            LiquidGlassPill(
                selected = true,
                activeColor = colors.amber,
                onClick = {
                    draftTitle = ""
                    draftProgression = "G - D - Em - C"
                    draftBpm = "96"
                    draftNotes = ""
                    createOpen = true
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = Color(0xFF09090B),
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "New Riff",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color(0xFF09090B)
                    )
                }
            }
        }

        // Search + Playback Pattern Selector
        LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 12.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search saved riffs or chords...", fontSize = 13.sp) },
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    STRUMMING_PATTERNS.forEach { pat ->
                        val active = pat.id == selectedPattern.id
                        LiquidGlassPill(
                            selected = active,
                            activeColor = colors.amber,
                            onClick = { selectedPattern = pat }
                        ) {
                            Text(
                                text = pat.shortLabel,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = if (active) Color(0xFF09090B) else colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = colors.amber)
            }
        } else if (filtered.isEmpty()) {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                contentPadding = 24.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        tint = colors.amber,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "No riffs in your Vault yet",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Save progressions from Chords or Tuna AI, or tap New Riff above.",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        color = colors.textMuted
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { riff ->
                    val isPlaying = playingRiffId == riff.id
                    LiquidGlassCard(
                        cornerRadius = 24.dp,
                        elevated = isPlaying,
                        contentPadding = 16.dp
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = riff.title,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "${riff.tempoBpm} BPM • ${riff.tuning} • ${riff.dateCreated}",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 11.sp,
                                        color = colors.textMuted
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    LiquidGlassPill(
                                        selected = true,
                                        activeColor = if (isPlaying) colors.terracotta else colors.amber,
                                        onClick = {
                                            if (isPlaying) {
                                                playJob?.cancel()
                                                playingRiffId = null
                                            } else {
                                                playJob?.cancel()
                                                playingRiffId = riff.id
                                                playJob = AcousticGuitarSynth.playChordProgressionWithPattern(
                                                    progressionText = riff.progression,
                                                    pattern = selectedPattern,
                                                    bpm = riff.tempoBpm.coerceIn(50, 180),
                                                    referencePitchHz = referencePitchHz,
                                                    onComplete = { playingRiffId = null }
                                                )
                                            }
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = if (isPlaying) Color.White else Color(0xFF09090B),
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (isPlaying) "Stop" else "Play",
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = if (isPlaying) Color.White else Color(0xFF09090B)
                                            )
                                        }
                                    }

                                    IconButton(onClick = { deleteTarget = riff }) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete riff",
                                            tint = colors.terracotta,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            LiquidGlassWell(
                                cornerRadius = 14.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = riff.progression,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = colors.amber
                                )
                            }

                            if (riff.notes.isNotBlank()) {
                                Text(
                                    text = riff.notes,
                                    fontFamily = PlusJakartaFontFamily,
                                    fontSize = 12.sp,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (createOpen) {
        val titleVal = InputValidator.validateRiffTitle(draftTitle)
        val progVal = InputValidator.validateChordProgression(draftProgression)
        val bpmVal = InputValidator.validateBpm(draftBpm)
        val keyVal = InputValidator.validateKeySignature(draftKeySignature)
        val canSave = titleVal.valid && progVal.valid && bpmVal.valid && keyVal.valid && !isSaving

        AlertDialog(
            onDismissRequest = { createOpen = false },
            containerColor = if (colors.isDark) Color(0xFF18181C) else Color.White,
            title = {
                Text(
                    text = "New Vault Riff",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.replace("|||", "").take(InputValidator.RIFF_TITLE_MAX) },
                        label = { Text("Title (2–40 chars)") },
                        isError = draftTitle.isNotEmpty() && !titleVal.valid,
                        supportingText = if (draftTitle.isNotEmpty() && titleVal.error != null) {
                            { Text(titleVal.error, color = colors.terracotta, fontSize = 11.sp) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftProgression,
                        onValueChange = { draftProgression = it.replace("|||", "") },
                        label = { Text("Chords (e.g. G - D - Em - C)") },
                        isError = draftProgression.isNotEmpty() && !progVal.valid,
                        supportingText = if (draftProgression.isNotEmpty() && progVal.error != null) {
                            { Text(progVal.error, color = colors.terracotta, fontSize = 11.sp) }
                        } else null,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftBpm,
                        onValueChange = { draftBpm = InputValidator.sanitizeDigitsOnly(it).take(3) },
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
                            LiquidGlassPill(onClick = { keyMenuOpen = true }) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = draftKeySignature,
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
                                expanded = keyMenuOpen,
                                onDismissRequest = { keyMenuOpen = false }
                            ) {
                                InputValidator.VALID_KEY_SIGNATURES.forEach { keyOpt ->
                                    DropdownMenuItem(
                                        text = { Text(keyOpt, fontSize = 13.sp) },
                                        onClick = {
                                            draftKeySignature = keyOpt
                                            keyMenuOpen = false
                                        }
                                    )
                                }
                            }
                        }

                        LiquidGlassPill(
                            selected = true,
                            activeColor = colors.amberSoft,
                            onClick = {
                                draftKeySignature = InputValidator.autoDetectKeyFromProgression(draftProgression)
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
                    OutlinedTextField(
                        value = draftNotes,
                        onValueChange = { draftNotes = it.replace("|||", "") },
                        label = { Text("Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = canSave,
                    onClick = {
                        if (!canSave) return@Button
                        isSaving = true
                        val today = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
                        val item = RiffIdea(
                            title = titleVal.cleaned,
                            tuning = tuningPresets[0],
                            progression = progVal.cleaned,
                            tempoBpm = bpmVal.numericValue ?: 96,
                            keySignature = keyVal.cleaned,
                            notes = draftNotes.trim(),
                            dateCreated = today
                        )
                        scope.launch {
                            val saved = VaultRepository.insertRiff(item, ownerEmail)
                            if (saved != null) riffs.add(0, saved)
                            isSaving = false
                            createOpen = false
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
                TextButton(onClick = { createOpen = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }

    if (deleteTarget != null) {
        val target = deleteTarget!!
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = if (colors.isDark) Color(0xFF18181C) else Color.White,
            title = {
                Text(
                    text = "Delete Riff?",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    text = "Remove \"${target.title}\" from your synced Riff Vault? This action cannot be undone.",
                    fontFamily = PlusJakartaFontFamily,
                    fontSize = 13.sp,
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        scope.launch {
                            val ok = VaultRepository.deleteRiff(target.id, ownerEmail)
                            if (ok) riffs.removeAll { it.id == target.id }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.terracotta,
                        contentColor = Color.White
                    )
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Keep Riff", color = colors.textSecondary)
                }
            }
        )
    }
}
