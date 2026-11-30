package com.smamove.melodysync

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

data class TunaChatMessage(
    val id: Long = System.nanoTime(),
    val isUser: Boolean,
    val text: String,
    val moodTag: String = "",
    val links: List<TunaActionLink> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val saveableRiffTitle: String? = null,
    val saveableProgression: String? = null
)

private data class ObsidianChatPalette(
    val canvasBg: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val rimColor: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val accentAmber: Color,
    val accentLive: Color,
    val ctaBg: Color,
    val ctaText: Color,
    val userBubbleBg: Color,
    val onUserBubbleText: Color,
    val chipBg: Color,
    val tagBg: Color,
    val tagText: Color,
    val auraTop: Color,
    val auraSide: Color
)

private fun obsidianChatPalette(isDark: Boolean): ObsidianChatPalette =
    if (isDark) {
        ObsidianChatPalette(
            canvasBg = StudioPalette.DarkCanvas,
            cardSurface = StudioPalette.DarkSurface,
            elevatedSurface = StudioPalette.DarkSurfaceElevated,
            rimColor = Color.White.copy(alpha = 0.09f),
            primaryText = StudioPalette.DarkTextPrimary,
            secondaryText = StudioPalette.DarkTextSecondary,
            mutedText = StudioPalette.DarkTextMuted,
            accentAmber = StudioPalette.AccentAmber,
            accentLive = StudioPalette.AccentLiveGreen,
            ctaBg = StudioPalette.DarkCtaBg,
            ctaText = StudioPalette.DarkCtaText,
            userBubbleBg = Color(0xFF202026),
            onUserBubbleText = StudioPalette.DarkTextPrimary,
            chipBg = StudioPalette.DarkSurfaceElevated,
            tagBg = StudioPalette.AccentAmberSoft,
            tagText = StudioPalette.AccentAmber,
            auraTop = Color(0xFF291D0A).copy(alpha = 0.50f),
            auraSide = Color(0xFF1A1A20).copy(alpha = 0.40f)
        )
    } else {
        ObsidianChatPalette(
            canvasBg = StudioPalette.LightCanvas,
            cardSurface = StudioPalette.LightSurface,
            elevatedSurface = StudioPalette.LightSurfaceElevated,
            rimColor = Color.Black.copy(alpha = 0.07f),
            primaryText = StudioPalette.LightTextPrimary,
            secondaryText = StudioPalette.LightTextSecondary,
            mutedText = Color(0xFF71717A),
            accentAmber = Color(0xFFD97706),
            accentLive = Color(0xFF16A34A),
            ctaBg = StudioPalette.LightCtaBg,
            ctaText = StudioPalette.LightCtaText,
            userBubbleBg = StudioPalette.LightCtaBg,
            onUserBubbleText = StudioPalette.LightCtaText,
            chipBg = StudioPalette.LightSurface,
            tagBg = Color(0xFFFFF3D6),
            tagText = Color(0xFFB45309),
            auraTop = Color(0xFFFFF4D6).copy(alpha = 0.65f),
            auraSide = Color(0xFFE4E4E7).copy(alpha = 0.45f)
        )
    }

private val studioBouncySpring = spring<Float>(
    dampingRatio = 0.58f,
    stiffness = 230f
)

private val studioCardSpring = spring<Float>(
    dampingRatio = 0.66f,
    stiffness = 195f
)

private val defaultStarterPrompts = listOf(
    "Build a chord progression in G major",
    "Write a verse & chorus with guitar chords",
    "Recommend an intermediate stage keyboard",
    "Explore careers & internships in music"
)

private fun buildWelcomeMessage(userName: String): TunaChatMessage {
    return TunaChatMessage(
        isUser = false,
        text = "Welcome back, $userName. How can I help you today with your music, chords, songwriting, or studio setup?",
        moodTag = "Tuna Studio AI",
        suggestions = defaultStarterPrompts
    )
}

private fun saveChatHistory(
    prefs: SharedPreferences,
    accountKey: String,
    messages: List<TunaChatMessage>
) {
    val jsonArray = JSONArray()
    messages.takeLast(60).forEach { msg ->
        val obj = JSONObject().apply {
            put("id", msg.id)
            put("isUser", msg.isUser)
            put("text", msg.text)
            put("moodTag", msg.moodTag)
            put("saveableRiffTitle", msg.saveableRiffTitle ?: JSONObject.NULL)
            put("saveableProgression", msg.saveableProgression ?: JSONObject.NULL)

            val linksArr = JSONArray()
            msg.links.forEach { link ->
                linksArr.put(
                    JSONObject().apply {
                        put("label", link.label)
                        put("url", link.url)
                    }
                )
            }
            put("links", linksArr)

            val suggArr = JSONArray()
            msg.suggestions.forEach { suggArr.put(it) }
            put("suggestions", suggArr)
        }
        jsonArray.put(obj)
    }
    prefs.edit().putString("tuna_chat_history_$accountKey", jsonArray.toString()).apply()
}

private fun loadChatHistory(
    prefs: SharedPreferences,
    accountKey: String
): List<TunaChatMessage> {
    val raw = prefs.getString("tuna_chat_history_$accountKey", null) ?: return emptyList()
    return runCatching {
        val array = JSONArray(raw)
        val result = mutableListOf<TunaChatMessage>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val links = mutableListOf<TunaActionLink>()
            val linksArr = obj.optJSONArray("links")
            if (linksArr != null) {
                for (j in 0 until linksArr.length()) {
                    val lObj = linksArr.getJSONObject(j)
                    links.add(TunaActionLink(lObj.getString("label"), lObj.getString("url")))
                }
            }
            val suggestions = mutableListOf<String>()
            val suggArr = obj.optJSONArray("suggestions")
            if (suggArr != null) {
                for (j in 0 until suggArr.length()) {
                    suggestions.add(suggArr.getString(j))
                }
            }
            result.add(
                TunaChatMessage(
                    id = obj.optLong("id", System.nanoTime()),
                    isUser = obj.getBoolean("isUser"),
                    text = obj.getString("text"),
                    moodTag = obj.optString("moodTag", ""),
                    links = links,
                    suggestions = suggestions,
                    saveableRiffTitle = obj.optString("saveableRiffTitle")
                        .takeIf { it.isNotEmpty() && it != "null" },
                    saveableProgression = obj.optString("saveableProgression")
                        .takeIf { it.isNotEmpty() && it != "null" }
                )
            )
        }
        result
    }.getOrDefault(emptyList())
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiCoachScreen() {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    val isDarkSurface = MaterialTheme.colorScheme.background.red +
            MaterialTheme.colorScheme.background.green +
            MaterialTheme.colorScheme.background.blue < 1.2f
    val palette = remember(isDarkSurface) { obsidianChatPalette(isDarkSurface) }

    val bgColor by animateColorAsState(
        targetValue = palette.canvasBg,
        animationSpec = tween(280),
        label = "chatBgColor"
    )
    val cardSurface by animateColorAsState(
        targetValue = palette.cardSurface,
        animationSpec = tween(280),
        label = "chatCardSurface"
    )

    val sessionEmail = remember { SessionManager.getUserEmail(context) ?: "Musician" }
    val isGuest = remember { SessionManager.isGuest(context) }
    val accountKey = remember(sessionEmail, isGuest) {
        if (isGuest || sessionEmail.isBlank()) "guest" else sessionEmail.trim().lowercase()
    }
    val prefs = remember { context.getSharedPreferences("melody_sync_user_prefs", Context.MODE_PRIVATE) }
    val friendlyUserName = remember(accountKey) {
        prefs.getString("saved_musician_name_$accountKey", null)
            ?.substringBefore(" ")
            ?.takeIf { it.isNotBlank() }
            ?: if (isGuest) "Musician" else sessionEmail.substringBefore("@").substringBefore(".")
                .replaceFirstChar { it.uppercaseChar() }
    }

    val savedTierId = remember(accountKey) {
        prefs.getString("tuna_selected_tier_$accountKey", TunaModelTier.LOW.id) ?: TunaModelTier.LOW.id
    }
    var selectedTier by remember {
        mutableStateOf(TunaModelTier.entries.firstOrNull { it.id == savedTierId } ?: TunaModelTier.LOW)
    }
    var engineSubtitle by remember { mutableStateOf(TunaBrainEngine.getActiveStatusSubtitle(context)) }
    var isSwitchingModel by remember { mutableStateOf(false) }
    var showModelSheet by remember { mutableStateOf(false) }

    LaunchedEffect(selectedTier) {
        isSwitchingModel = true
        TunaBrainEngine.selectModelTier(context, selectedTier)
        engineSubtitle = TunaBrainEngine.getActiveStatusSubtitle(context)
        isSwitchingModel = false
    }

    val messages = remember(accountKey) {
        val saved = loadChatHistory(prefs, accountKey)
        if (saved.isNotEmpty()) {
            mutableStateListOf<TunaChatMessage>().apply { addAll(saved) }
        } else {
            mutableStateListOf(buildWelcomeMessage(friendlyUserName))
        }
    }

    LaunchedEffect(Unit) {
        if (messages.size > 1) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    var inputText by remember { mutableStateOf("") }
    var isThinking by remember { mutableStateOf(false) }
    var streamingMessageId by remember { mutableStateOf<Long?>(null) }
    var activeStreamJob by remember { mutableStateOf<Job?>(null) }

    val isStreamingOrThinking = isThinking || streamingMessageId != null
    val isBusy = isStreamingOrThinking || isSwitchingModel
    val isKeyboardOpen = WindowInsets.isImeVisible

    val showCenterpiece = messages.size == 1 && !messages.first().isUser && !isStreamingOrThinking

    val activeQuickPrompts = remember(messages.size, streamingMessageId, isThinking) {
        if (isThinking || streamingMessageId != null) {
            emptyList()
        } else {
            messages.lastOrNull { !it.isUser }?.suggestions?.takeIf { it.isNotEmpty() }
                ?: defaultStarterPrompts
        }
    }

    fun stopStreaming() {
        val jobToCancel = activeStreamJob
        activeStreamJob = null
        isThinking = false
        streamingMessageId = null
        jobToCancel?.cancel()
        saveChatHistory(prefs, accountKey, messages)
    }

    fun sendMessage(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty() || isBusy) return

        triggerCrispAppleHaptic(context)
        inputText = ""
        messages.add(TunaChatMessage(isUser = true, text = trimmed))
        saveChatHistory(prefs, accountKey, messages)
        isThinking = true

        val job = coroutineScope.launch {
            val msgId = System.nanoTime()
            var createdBubble = false
            try {
                delay(80.milliseconds)
                if (messages.isNotEmpty()) {
                    listState.animateScrollToItem(messages.lastIndex)
                }
                delay(450.milliseconds)

                TunaBrainEngine.streamReply(trimmed, friendlyUserName).collect { partial ->
                    if (!createdBubble) {
                        isThinking = false
                        streamingMessageId = msgId
                        messages.add(
                            TunaChatMessage(
                                id = msgId,
                                isUser = false,
                                text = partial.text,
                                moodTag = partial.moodTag,
                                links = partial.links,
                                suggestions = partial.followUpSuggestions,
                                saveableRiffTitle = partial.saveableRiffTitle,
                                saveableProgression = partial.saveableProgression
                            )
                        )
                        createdBubble = true
                    } else {
                        val idx = messages.indexOfFirst { it.id == msgId }
                        if (idx >= 0) {
                            messages[idx] = messages[idx].copy(
                                text = partial.text,
                                moodTag = partial.moodTag,
                                links = partial.links,
                                suggestions = partial.followUpSuggestions,
                                saveableRiffTitle = partial.saveableRiffTitle,
                                saveableProgression = partial.saveableProgression
                            )
                        }
                    }
                    if (messages.isNotEmpty()) {
                        listState.scrollToItem(messages.lastIndex)
                    }
                    delay(20.milliseconds)
                }
            } catch (_: CancellationException) {
            } finally {
                isThinking = false
                streamingMessageId = null
                if (activeStreamJob == coroutineContext[Job]) {
                    activeStreamJob = null
                }
                saveChatHistory(prefs, accountKey, messages)
                if (messages.isNotEmpty()) {
                    runCatching { listState.animateScrollToItem(messages.lastIndex) }
                }
            }
        }
        activeStreamJob = job
    }

    fun saveRiffNote(title: String, progression: String) {
        triggerCrispAppleHaptic(context, isHeavy = true)
        val key = "tuna_saved_riffs_$accountKey"
        val existingSet = prefs.getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
        existingSet.add("$title | $progression")
        prefs.edit().putStringSet(key, existingSet).apply()
        coroutineScope.launch {
            snackbarHostState.showSnackbar("Saved \"$title\" ($progression)")
        }
    }

    val inputBottomPadding by animateDpAsState(
        targetValue = if (isKeyboardOpen) 10.dp else 14.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "inputBottomPadding"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // Subtle warm studio spotlight (zero neon blue)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.auraTop, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.05f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.05f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.auraSide, Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.60f),
                    radius = size.width * 0.65f
                ),
                radius = size.width * 0.65f,
                center = Offset(size.width * 0.85f, size.height * 0.60f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // Top Studio Header Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .studioCardSurface(isDark = isDarkSurface, cornerRadius = 22.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(palette.elevatedSurface)
                                .border(
                                    width = 1.dp,
                                    color = palette.accentAmber.copy(alpha = 0.45f),
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.tuna_bot),
                                contentDescription = "Tuna AI",
                                modifier = Modifier.size(27.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = "Tuna AI",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                letterSpacing = (-0.2).sp,
                                color = palette.primaryText
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .studioBouncyClick(pressedScale = 0.94f) {
                                        showModelSheet = true
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StudioStatusDot(isBusy = isBusy, palette = palette)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        isSwitchingModel -> "Initializing model..."
                                        isThinking -> "Thinking..."
                                        streamingMessageId != null -> "Generating..."
                                        else -> engineSubtitle
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Select AI Model",
                                    tint = palette.secondaryText,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    // Monochrome Apple/Linear style "New" pill
                    Surface(
                        modifier = Modifier
                            .studioBouncyClick(pressedScale = 0.90f) {
                                stopStreaming()
                                TunaBrainEngine.resetConversation()
                                messages.clear()
                                messages.add(buildWelcomeMessage(friendlyUserName))
                                saveChatHistory(prefs, accountKey, messages)
                            },
                        shape = CircleShape,
                        color = palette.ctaBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddComment,
                                contentDescription = "New Chat",
                                tint = palette.ctaText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "New",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.ctaText
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Crossfade(
                    targetState = showCenterpiece,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "centerpieceCrossfade"
                ) { isWelcomeHero ->
                    if (isWelcomeHero) {
                        FloatingTunaHeroCenterpiece(
                            userName = friendlyUserName,
                            palette = palette,
                            isDarkSurface = isDarkSurface,
                            onPromptSelect = { prompt -> sendMessage(prompt) }
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(messages, key = { _, msg -> msg.id }) { _, msg ->
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = true,
                                    enter = fadeIn(tween(220)) +
                                            slideInVertically(
                                                initialOffsetY = { if (msg.isUser) 30 else 38 },
                                                animationSpec = spring<IntOffset>(
                                                    dampingRatio = 0.62f,
                                                    stiffness = 210f
                                                )
                                            ) +
                                            scaleIn(
                                                initialScale = if (msg.isUser) 0.88f else 0.92f,
                                                animationSpec = studioCardSpring
                                            ),
                                    exit = fadeOut(tween(150))
                                ) {
                                    if (msg.isUser) {
                                        UserBubble(
                                            text = msg.text,
                                            palette = palette,
                                            isDarkSurface = isDarkSurface
                                        )
                                    } else {
                                        TunaAssistantCard(
                                            message = msg,
                                            palette = palette,
                                            isDarkSurface = isDarkSurface,
                                            isStreaming = streamingMessageId == msg.id,
                                            onCopy = {
                                                triggerCrispAppleHaptic(context)
                                                clipboardManager.setText(AnnotatedString(msg.text.replace("**", "")))
                                                coroutineScope.launch {
                                                    snackbarHostState.showSnackbar("Copied to clipboard")
                                                }
                                            },
                                            onOpenLink = { url ->
                                                triggerCrispAppleHaptic(context)
                                                runCatching { uriHandler.openUri(url) }
                                            },
                                            onSaveRiff = { title, prog ->
                                                saveRiffNote(title, prog)
                                            }
                                        )
                                    }
                                }
                            }

                            if (isThinking) {
                                item(key = "thinking_indicator") {
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = true,
                                        enter = fadeIn(tween(180)) +
                                                slideInVertically(
                                                    initialOffsetY = { 24 },
                                                    animationSpec = spring<IntOffset>(
                                                        dampingRatio = 0.6f,
                                                        stiffness = 220f
                                                    )
                                                ) +
                                                scaleIn(
                                                    initialScale = 0.88f,
                                                    animationSpec = studioBouncySpring
                                                ),
                                        exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.88f)
                                    ) {
                                        TunaOrbThinkingIndicator(
                                            palette = palette,
                                            isDarkSurface = isDarkSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!showCenterpiece && activeQuickPrompts.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeQuickPrompts) { suggestion ->
                        CompactPromptChip(
                            label = suggestion,
                            palette = palette,
                            onClick = { sendMessage(suggestion) }
                        )
                    }
                }
            }

            StudioInputBar(
                value = inputText,
                onValueChange = { inputText = it },
                palette = palette,
                isDarkSurface = isDarkSurface,
                isBusy = isBusy,
                isStreamingOrThinking = isStreamingOrThinking,
                bottomPadding = inputBottomPadding,
                onSend = { sendMessage(inputText) },
                onStop = { stopStreaming() }
            )
        }

        if (showModelSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { showModelSheet = false },
                sheetState = sheetState,
                containerColor = cardSurface,
                shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            ) {
                TunaModelPickerSheetContent(
                    context = context,
                    palette = palette,
                    currentTier = selectedTier,
                    onSelectTier = { chosenTier ->
                        triggerCrispAppleHaptic(context, isHeavy = true)
                        selectedTier = chosenTier
                        prefs.edit().putString("tuna_selected_tier_$accountKey", chosenTier.id).apply()
                        showModelSheet = false
                        coroutineScope.launch {
                            val hasFile = TunaBrainEngine.isModelFileAvailable(context, chosenTier)
                            val note = if (hasFile) {
                                "Active model: ${chosenTier.title}"
                            } else {
                                "${chosenTier.title} selected • Standard offline engine active until model pack is installed"
                            }
                            snackbarHostState.showSnackbar(note)
                        }
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 82.dp)
        )
    }
}

@Composable
private fun StudioInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    palette: ObsidianChatPalette,
    isDarkSurface: Boolean,
    isBusy: Boolean,
    isStreamingOrThinking: Boolean,
    bottomPadding: Dp,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val fieldInteraction = remember { MutableInteractionSource() }
    val isFocused by fieldInteraction.collectIsFocusedAsState()
    val hasText = value.trim().isNotEmpty()
    val canSend = hasText && !isBusy

    val borderColor by animateColorAsState(
        targetValue = when {
            isStreamingOrThinking -> palette.accentAmber.copy(alpha = 0.65f)
            isFocused -> if (isDarkSurface) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.22f)
            else -> palette.rimColor
        },
        animationSpec = tween(220),
        label = "inputBorderColor"
    )

    val actionInteraction = remember { MutableInteractionSource() }
    val isActionPressed by actionInteraction.collectIsPressedAsState()
    val actionScale by animateFloatAsState(
        targetValue = when {
            isActionPressed -> 0.84f
            canSend -> 1.06f
            else -> 1f
        },
        animationSpec = studioBouncySpring,
        label = "actionIconScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = bottomPadding)
            .shadow(
                elevation = if (isDarkSurface) 14.dp else 8.dp,
                shape = CircleShape,
                spotColor = Color.Black.copy(alpha = if (isDarkSurface) 0.55f else 0.08f)
            )
            .clip(CircleShape)
            .background(if (isDarkSurface) Color(0xFF141418) else Color.White)
            .border(width = 1.dp, color = borderColor, shape = CircleShape)
            .padding(start = 18.dp, end = 8.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            interactionSource = fieldInteraction,
            placeholder = {
                Text(
                    text = "Ask me anything...",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Normal,
                    color = palette.mutedText
                )
            },
            maxLines = 4,
            modifier = Modifier.weight(1f),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedTextColor = palette.primaryText,
                unfocusedTextColor = palette.primaryText,
                cursorColor = palette.accentAmber
            )
        )

        Spacer(modifier = Modifier.width(6.dp))

        Box(
            modifier = Modifier
                .size(38.dp)
                .scale(actionScale)
                .clip(CircleShape)
                .background(
                    when {
                        isStreamingOrThinking -> StudioPalette.AccentError.copy(alpha = 0.16f)
                        canSend -> palette.ctaBg
                        else -> palette.elevatedSurface
                    }
                )
                .clickable(
                    interactionSource = actionInteraction,
                    indication = null,
                    enabled = isStreamingOrThinking || canSend
                ) {
                    if (isStreamingOrThinking) onStop() else onSend()
                },
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = isStreamingOrThinking,
                transitionSpec = {
                    (scaleIn(initialScale = 0.70f, animationSpec = studioBouncySpring) + fadeIn())
                        .togetherWith(scaleOut(targetScale = 0.70f) + fadeOut())
                },
                label = "sendStopTransition"
            ) { streaming ->
                if (streaming) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop",
                        tint = StudioPalette.AccentError,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = if (canSend) palette.ctaText else palette.mutedText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingTunaHeroCenterpiece(
    userName: String,
    palette: ObsidianChatPalette,
    isDarkSurface: Boolean,
    onPromptSelect: (String) -> Unit
) {
    val floatTransition = rememberInfiniteTransition(label = "tunaHeroFloat")
    val rawFloatY by floatTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rawFloatY"
    )
    val orbitAngle by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    val springOffsetY by animateDpAsState(
        targetValue = rawFloatY.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "springOffsetY"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .studioCardSurface(isDark = isDarkSurface, cornerRadius = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = springOffsetY)
                        .size(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension * 0.44f
                        drawCircle(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    palette.accentAmber,
                                    Color.White.copy(alpha = if (isDarkSurface) 0.25f else 0.15f),
                                    palette.accentAmber.copy(alpha = 0.2f),
                                    palette.accentAmber
                                )
                            ),
                            radius = r,
                            center = center,
                            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                        )
                        val rad = orbitAngle * (PI / 180.0)
                        drawCircle(
                            color = palette.accentAmber,
                            radius = 3.5.dp.toPx(),
                            center = Offset(
                                (center.x + r * cos(rad)).toFloat(),
                                (center.y + r * sin(rad)).toFloat()
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(palette.elevatedSurface)
                            .border(1.dp, palette.rimColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tuna_bot),
                            contentDescription = "Tuna AI",
                            modifier = Modifier.size(56.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Hello $userName",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.secondaryText
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "How can I help you today?",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                    textAlign = TextAlign.Center,
                    color = palette.primaryText
                )

                Spacer(modifier = Modifier.height(18.dp))

                defaultStarterPrompts.chunked(2).forEach { rowPrompts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowPrompts.forEach { promptText ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .studioBouncyClick(pressedScale = 0.92f) {
                                        onPromptSelect(promptText)
                                    },
                                shape = RoundedCornerShape(16.dp),
                                color = palette.chipBg,
                                border = BorderStroke(1.dp, palette.rimColor)
                            ) {
                                Text(
                                    text = promptText,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = palette.primaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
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
private fun TunaModelPickerSheetContent(
    context: Context,
    palette: ObsidianChatPalette,
    currentTier: TunaModelTier,
    onSelectTier: (TunaModelTier) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        Text(
            text = "Select AI Engine",
            fontWeight = FontWeight.SemiBold,
            fontSize = 17.sp,
            color = palette.primaryText
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Choose between built-in instant responses or server generative models.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = palette.secondaryText
        )

        Spacer(modifier = Modifier.height(14.dp))

        TunaModelTier.entries.forEach { tier ->
            val isSelected = tier == currentTier
            val isFileInstalled = remember(tier) { TunaBrainEngine.isModelFileAvailable(context, tier) }
            val tierAccentColor = when (tier) {
                TunaModelTier.LOW -> palette.accentLive
                TunaModelTier.MEDIUM -> palette.accentAmber
                TunaModelTier.HIGH -> palette.primaryText
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .studioBouncyClick(pressedScale = 0.96f, isHeavyHaptic = true) {
                        onSelectTier(tier)
                    },
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) {
                    palette.accentAmber.copy(alpha = 0.10f)
                } else {
                    palette.elevatedSurface
                },
                border = BorderStroke(
                    width = if (isSelected) 1.4.dp else 1.dp,
                    color = if (isSelected) palette.accentAmber else palette.rimColor
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = tier.title,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                color = palette.primaryText
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = tierAccentColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = tier.tierBadge,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = tierAccentColor,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = palette.accentAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.OfflineBolt,
                            contentDescription = null,
                            tint = if (isFileInstalled) palette.accentLive else palette.secondaryText,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isFileInstalled) {
                                "${tier.connectivityBadge} • Ready"
                            } else {
                                "${tier.connectivityBadge} • Standard Fallback Active"
                            },
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isFileInstalled) palette.accentLive else palette.secondaryText
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = tier.description,
                        fontSize = 12.5.sp,
                        lineHeight = 17.5.sp,
                        color = palette.secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioStatusDot(isBusy: Boolean, palette: ObsidianChatPalette) {
    val transition = rememberInfiniteTransition(label = "statusDot")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "pulse"
    )
    Box(
        modifier = Modifier
            .size(7.dp)
            .clip(CircleShape)
            .background(
                if (isBusy) palette.accentAmber.copy(alpha = pulse)
                else palette.accentLive
            )
    )
}

@Composable
private fun UserBubble(
    text: String,
    palette: ObsidianChatPalette,
    isDarkSurface: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 285.dp),
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 6.dp
            ),
            color = palette.userBubbleBg,
            border = BorderStroke(
                width = 1.dp,
                brush = StudioPalette.specularBorder(isDarkSurface)
            )
        ) {
            Text(
                text = text,
                color = palette.onUserBubbleText,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 20.5.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
            )
        }
    }
}

@Composable
private fun TunaAssistantCard(
    message: TunaChatMessage,
    palette: ObsidianChatPalette,
    isDarkSurface: Boolean,
    isStreaming: Boolean,
    onCopy: () -> Unit,
    onOpenLink: (String) -> Unit,
    onSaveRiff: (String, String) -> Unit
) {
    var copiedRecently by remember { mutableStateOf(false) }
    val floatTransition = rememberInfiniteTransition(label = "msgAvatarFloat")
    val bobY by floatTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bobY"
    )
    val springBob by animateDpAsState(
        targetValue = if (isStreaming) bobY.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 240f),
        label = "springBob"
    )

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1400.milliseconds)
            copiedRecently = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .studioCardSurface(isDark = isDarkSurface, cornerRadius = 22.dp)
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .offset(y = springBob)
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(palette.elevatedSurface)
                            .border(1.dp, palette.rimColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tuna_bot),
                            contentDescription = "Tuna",
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tuna",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primaryText
                    )
                    if (message.moodTag.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = palette.tagBg
                        ) {
                            Text(
                                text = message.moodTag,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.tagText,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.5.dp)
                            )
                        }
                    }
                }

                if (!isStreaming && message.text.isNotEmpty()) {
                    val copyScale by animateFloatAsState(
                        targetValue = if (copiedRecently) 1.24f else 1f,
                        animationSpec = studioBouncySpring,
                        label = "copyScale"
                    )
                    Icon(
                        imageVector = if (copiedRecently) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copy response",
                        tint = if (copiedRecently) palette.accentLive else palette.mutedText,
                        modifier = Modifier
                            .size(16.dp)
                            .scale(copyScale)
                            .clickable {
                                copiedRecently = true
                                onCopy()
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = message.text.replace("**", ""),
                fontSize = 14.5.sp,
                lineHeight = 21.5.sp,
                color = palette.primaryText
            )

            val showSaveChip = !isStreaming && message.saveableRiffTitle != null && message.saveableProgression != null
            if (message.links.isNotEmpty() || showSaveChip) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSaveChip) {
                        ActionTagChip(
                            label = "Save Chords",
                            trailingIcon = Icons.Default.BookmarkAdd,
                            palette = palette,
                            onClick = { onSaveRiff(message.saveableRiffTitle!!, message.saveableProgression!!) }
                        )
                    }
                    message.links.forEach { link ->
                        ActionTagChip(
                            label = link.label,
                            trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                            palette = palette,
                            onClick = { onOpenLink(link.url) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactPromptChip(
    label: String,
    palette: ObsidianChatPalette,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.studioBouncyClick(pressedScale = 0.92f) { onClick() },
        shape = CircleShape,
        color = palette.chipBg,
        border = BorderStroke(1.dp, palette.rimColor)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = palette.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun ActionTagChip(
    label: String,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    palette: ObsidianChatPalette,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.studioBouncyClick(pressedScale = 0.92f) { onClick() },
        shape = CircleShape,
        color = palette.ctaBg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.ctaText
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = palette.ctaText,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun TunaOrbThinkingIndicator(
    palette: ObsidianChatPalette,
    isDarkSurface: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "irisOrbThinking")
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinDeg"
    )
    val orbPulse by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orbPulse"
    )

    Box(
        modifier = Modifier.studioCardSurface(isDark = isDarkSurface, cornerRadius = 50.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .scale(orbPulse),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val r = size.minDimension * 0.42f
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                palette.accentAmber,
                                palette.accentAmber.copy(alpha = 0.15f),
                                palette.primaryText.copy(alpha = 0.35f)
                            )
                        ),
                        radius = r,
                        center = center,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                    val rad = spinDeg * (PI / 180.0)
                    drawCircle(
                        color = palette.accentAmber,
                        radius = 3.dp.toPx(),
                        center = Offset(
                            (center.x + r * cos(rad)).toFloat(),
                            (center.y + r * sin(rad)).toFloat()
                        )
                    )
                }
                Image(
                    painter = painterResource(id = R.drawable.tuna_bot),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = "Thinking...",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = palette.secondaryText
            )
        }
    }
}