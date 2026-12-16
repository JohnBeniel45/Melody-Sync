package com.smamove.melodysync

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.unit.DpOffset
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class TunaChatMsg(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val saveableRiffTitle: String? = null,
    val saveableProgression: String? = null,
    val suggestions: List<String> = emptyList(),
    val products: List<TunaProductBuyLink> = emptyList()
)

private val QUICK_COACH_PROMPTS = listOf(
    "Neo-soul guitar progression in A minor",
    "Dreamy DADGAD riff idea at 92 BPM",
    "Write a song about rain & friends",
    "Recommend an acoustic guitar"
)

private fun parseBoldMarkdown(raw: String, primaryColor: Color): AnnotatedString {
    return buildAnnotatedString {
        val parts = raw.split("**")
        parts.forEachIndexed { idx, segment ->
            if (idx % 2 == 1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primaryColor)) {
                    append(segment)
                }
            } else {
                append(segment)
            }
        }
    }
}

@Composable
fun TunaAiScreen(
    userName: String,
    skillLevel: SkillLevel = SkillLevel.BEGINNER,
    referencePitchHz: Float = 440f,
    onSavedToVault: (String) -> Unit = {}
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedTier by remember { mutableStateOf(TunaModelTier.LOW) }
    var modelModalOpen by remember { mutableStateOf(false) }
    var promptInput by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    var streamJob by remember { mutableStateOf<Job?>(null) }

    val messages = remember {
        mutableStateListOf(
            TunaChatMsg(
                id = "welcome",
                isUser = false,
                text = "Hey **$userName**—ask me for any chord progression, strumming pattern, songwriting topic, alternate tuning, or guitar gear!",
                saveableRiffTitle = "Neo-Soul Starter",
                saveableProgression = "Am7 - D9 - Gmaj7 - Cmaj7",
                suggestions = emptyList()
            )
        )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    fun sendPrompt(overrideText: String? = null) {
        val promptRes = InputValidator.validateChatPrompt(overrideText ?: promptInput)
        if (!promptRes.valid || isStreaming) return
        val clean = promptRes.cleaned
        val lastUserText = messages.lastOrNull { it.isUser }?.text
        if (clean == lastUserText && overrideText == null) return
        if (overrideText == null) promptInput = ""

        val userId = "u_${System.currentTimeMillis()}"
        val botId = "b_${System.currentTimeMillis() + 1}"
        messages.add(TunaChatMsg(id = userId, isUser = true, text = clean))
        messages.add(TunaChatMsg(id = botId, isUser = false, text = ""))

        isStreaming = true
        streamJob = scope.launch {
            try {
                TunaAiService.streamReply(context, clean, userName, selectedTier, skillLevel).collect { reply ->
                    val idx = messages.indexOfFirst { it.id == botId }
                    if (idx >= 0) {
                        messages[idx] = messages[idx].copy(
                            text = reply.text,
                            saveableRiffTitle = reply.saveableRiffTitle,
                            saveableProgression = reply.saveableProgression,
                            suggestions = reply.followUpSuggestions,
                            products = reply.products
                        )
                    }
                }
            } finally {
                isStreaming = false
            }
        }
    }

    fun saveProgressionToVault(title: String?, progression: String) {
        val owner = SessionManager.getUserEmail(context)?.takeIf { !SessionManager.isGuest(context) } ?: "guest"
        val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: "Tuna AI Progression"
        val today = SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
        scope.launch {
            VaultRepository.insertRiff(
                RiffIdea(
                    title = resolvedTitle,
                    tuning = "Standard E (E-A-D-G-B-E)",
                    progression = progression,
                    tempoBpm = 96,
                    keySignature = "G Major",
                    notes = "Generated in Tuna AI Studio",
                    dateCreated = today
                ),
                owner
            )
            onSavedToVault(resolvedTitle)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Compact Header: Borderless Tuna Bot + "Tuna AI" + Model Pill + New Chat
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.tuna_bot),
                    contentDescription = "Tuna AI",
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Tuna AI",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = colors.textPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box {
                    LiquidGlassPill(onClick = { modelModalOpen = true }) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = colors.amber,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = selectedTier.title.substringBefore(" ("),
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.sp,
                                color = colors.textPrimary
                            )
                            Icon(
                                imageVector = if (selectedTier == TunaModelTier.LOW) Icons.Default.WifiOff else Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (selectedTier == TunaModelTier.LOW) colors.emerald else colors.amber,
                                modifier = Modifier.size(12.dp)
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = modelModalOpen,
                        onDismissRequest = { modelModalOpen = false },
                        offset = DpOffset(0.dp, 6.dp),
                        modifier = Modifier
                            .width(250.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (colors.isDark) Color(0xEE141418) else Color(0xF5FFFFFF))
                            .border(1.25.dp, colors.borderHairline, RoundedCornerShape(18.dp))
                    ) {
                        TunaModelTier.entries.forEach { tier ->
                            val selected = tier == selectedTier
                            DropdownMenuItem(
                                onClick = {
                                    selectedTier = tier
                                    modelModalOpen = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) colors.amberSoft else Color.Transparent),
                                text = {
                                    Column(
                                        modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = tier.title,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = tier.connectivityBadge,
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 10.5.sp,
                                            color = if (tier == TunaModelTier.LOW) colors.emerald else colors.amber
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
                                } else null
                            )
                        }
                    }
                }

                LiquidGlassPill(onClick = {
                    streamJob?.cancel()
                    isStreaming = false
                    messages.clear()
                    messages.add(
                        TunaChatMsg(
                            id = "reset_${System.currentTimeMillis()}",
                            isUser = false,
                            text = "Fresh studio session ready, **$userName**. What should we play next?",
                            suggestions = QUICK_COACH_PROMPTS.take(2)
                        )
                    )
                }) {
                    Box(
                        modifier = Modifier.padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "New Chat",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Scrollable Conversation Stage
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            cornerRadius = 26.dp,
            contentPadding = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 520.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (msg.isUser) colors.amber else colors.surfaceElevated)
                                    .border(
                                        1.dp,
                                        if (msg.isUser) colors.amber else colors.borderSpecular,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .padding(14.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (msg.text.isEmpty()) {
                                        Text(
                                            text = "Composing...",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontSize = 13.sp,
                                            color = colors.textMuted
                                        )
                                    } else {
                                        Text(
                                            text = parseBoldMarkdown(
                                                msg.text,
                                                if (msg.isUser) Color(0xFF09090B) else colors.textPrimary
                                            ),
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = if (msg.isUser) FontWeight.SemiBold else FontWeight.Normal,
                                            fontSize = 14.sp,
                                            lineHeight = 20.sp,
                                            color = if (msg.isUser) Color(0xFF09090B) else colors.textPrimary
                                        )
                                    }

                                    // Clickable Buy Buttons (Amazon, Flipkart, Official Brand Website)
                                    if (!msg.isUser && msg.products.isNotEmpty()) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp)
                                        ) {
                                            msg.products.forEach { prod ->
                                                LiquidGlassWell(
                                                    cornerRadius = 16.dp,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(10.dp)
                                                ) {
                                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.ShoppingBag,
                                                                contentDescription = null,
                                                                tint = colors.amber,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Text(
                                                                text = prod.name,
                                                                fontFamily = PlusJakartaFontFamily,
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 12.sp,
                                                                color = colors.textPrimary
                                                            )
                                                        }
                                                        Row(
                                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            BuyLinkPill("Amazon", colors.amber) {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prod.amazonUrl)))
                                                            }
                                                            BuyLinkPill("Flipkart", Color(0xFF38BDF8)) {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prod.flipkartUrl)))
                                                            }
                                                            BuyLinkPill(prod.officialLabel, colors.emerald) {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(prod.officialUrl)))
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // In-Bubble Interactive Chord Player & Embedded Fretboard
                                    if (!msg.isUser && !msg.saveableProgression.isNullOrBlank()) {
                                        InBubbleProgressionPlayer(
                                            progression = msg.saveableProgression,
                                            referencePitchHz = referencePitchHz,
                                            onSaveToVault = {
                                                saveProgressionToVault(msg.saveableRiffTitle, msg.saveableProgression)
                                            }
                                        )
                                    }

                                    // Follow-up Suggestion Pills
                                    if (!msg.isUser && msg.suggestions.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            msg.suggestions.forEach { sug ->
                                                LiquidGlassPill(onClick = { sendPrompt(sug) }) {
                                                    Text(
                                                        text = sug,
                                                        fontFamily = PlusJakartaFontFamily,
                                                        fontSize = 11.sp,
                                                        color = colors.textSecondary,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Prompt Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_COACH_PROMPTS.forEach { chip ->
                        LiquidGlassPill(onClick = { sendPrompt(chip) }) {
                            Text(
                                text = chip,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 11.sp,
                                color = colors.textSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Composer Input Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = promptInput,
                        onValueChange = { promptInput = it.take(InputValidator.CHAT_PROMPT_MAX) },
                        placeholder = { Text("Ask about chords, songs, tunings, or gear...", fontSize = 13.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { sendPrompt() }),
                        shape = RoundedCornerShape(999.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.innerWell,
                            unfocusedContainerColor = colors.innerWell,
                            focusedBorderColor = colors.amber,
                            unfocusedBorderColor = colors.borderHairline,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(if (isStreaming) colors.terracotta else colors.amber)
                            .pressScale(haptic = true) {
                                if (isStreaming) {
                                    streamJob?.cancel()
                                    isStreaming = false
                                } else {
                                    sendPrompt()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isStreaming) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                            contentDescription = if (isStreaming) "Stop" else "Send",
                            tint = if (isStreaming) Color.White else Color(0xFF09090B),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BuyLinkPill(label: String, tint: Color, onClick: () -> Unit) {
    LiquidGlassPill(onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = tint
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun InBubbleProgressionPlayer(
    progression: String,
    referencePitchHz: Float,
    onSaveToVault: () -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val tokens = remember(progression, referencePitchHz) {
        parseProgressionTokens(progression, referencePitchHz)
    }

    var selectedPattern by remember { mutableStateOf(STRUMMING_PATTERNS[1]) } // Island Groove default
    var selectedChordIdx by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var vibratingStrings by remember { mutableStateOf(emptySet<Int>()) }
    var strumPulseNonce by remember { mutableIntStateOf(0) }
    var strumMode by remember { mutableStateOf<StrumStrokeType?>(null) }
    var activeJob by remember { mutableStateOf<Job?>(null) }

    fun stopPlayback() {
        activeJob?.cancel()
        activeJob = null
        isPlaying = false
        vibratingStrings = emptySet()
    }

    DisposableEffect(Unit) {
        onDispose { stopPlayback() }
    }

    val activeDiagram = tokens.getOrNull(selectedChordIdx)?.matchedDiagram ?: GUITAR_CHORDS[0]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Chord Chips + Play/Stop + Save Vault
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tokens.forEachIndexed { idx, tok ->
                val active = selectedChordIdx == idx
                LiquidGlassPill(
                    selected = active,
                    activeColor = colors.amber,
                    onClick = {
                        stopPlayback()
                        selectedChordIdx = idx
                        strumMode = StrumStrokeType.DOWN
                        strumPulseNonce++
                        if (tok.matchedDiagram != null) {
                            activeJob = AcousticGuitarSynth.strumChord(
                                frets = tok.matchedDiagram.frets,
                                baseFret = tok.matchedDiagram.baseFret,
                                directionDown = true,
                                strumDelayMs = 36L,
                                durationSec = 1.55f,
                                referencePitchHz = referencePitchHz,
                                onStringActive = { sIdx ->
                                    vibratingStrings = if (sIdx < 0) emptySet() else vibratingStrings + sIdx
                                },
                                onComplete = { vibratingStrings = emptySet() }
                            )
                        } else {
                            tok.frequenciesHz.forEach { freq ->
                                AcousticGuitarSynth.playString(freq, 1.4f, 0.32f)
                            }
                        }
                    }
                ) {
                    Text(
                        text = tok.label,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (active) Color(0xFF09090B) else colors.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassPill(
                selected = true,
                activeColor = if (isPlaying) colors.terracotta else colors.ctaBg,
                onClick = {
                    if (isPlaying) {
                        stopPlayback()
                    } else {
                        stopPlayback()
                        isPlaying = true
                        activeJob = AcousticGuitarSynth.playChordProgressionWithPattern(
                            progressionText = progression,
                            pattern = selectedPattern,
                            bpm = selectedPattern.bpmDefault,
                            referencePitchHz = referencePitchHz,
                            onChordStep = { idx, _ -> selectedChordIdx = idx },
                            onPatternStep = { _, stroke ->
                                if (stroke != StrumStrokeType.REST) {
                                    strumMode = stroke
                                    strumPulseNonce++
                                }
                            },
                            onStringActive = { sIdx ->
                                vibratingStrings = if (sIdx < 0) emptySet() else vibratingStrings + sIdx
                            },
                            onComplete = { stopPlayback() }
                        )
                    }
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = if (isPlaying) Color.White else colors.ctaText,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isPlaying) "Stop" else "Play",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = if (isPlaying) Color.White else colors.ctaText
                    )
                }
            }

            LiquidGlassPill(onClick = onSaveToVault) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = null,
                        tint = colors.amber,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Save Vault",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = colors.textPrimary
                    )
                }
            }
        }

        // Compact Strumming Pattern Selector Pills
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
                        text = pat.compactLabel,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        color = if (active) Color(0xFF09090B) else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Embedded Compact AnimatedFretboard + Active Chord Footer
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedFretboard(
                chord = activeDiagram,
                vibratingStrings = vibratingStrings,
                strumPulseNonce = strumPulseNonce,
                strumMode = strumMode,
                referencePitchHz = referencePitchHz,
                compact = true,
                onPluckString = { _, freq, _ ->
                    AcousticGuitarSynth.playString(freq, durationSec = 1.65f, gain = 0.56f)
                }
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = activeDiagram.shortName,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    color = colors.textPrimary
                )
                LiquidGlassPill(selected = true, activeColor = colors.amberSoft) {
                    Text(
                        text = selectedPattern.shorthand,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = colors.amber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Notes: ${activeDiagram.notes}",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = colors.textSecondary
            )
            Text(
                text = "Intervals: ${activeDiagram.intervals} • ${selectedPattern.bpmDefault} BPM",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = colors.textMuted
            )
        }
    }
}
