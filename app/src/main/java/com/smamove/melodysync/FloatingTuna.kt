package com.smamove.melodysync

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

enum class TunaMood(val badge: String, val accent: Color) {
    CHILL("Chill", Color(0xFFD4D4D8)),
    FOCUSED("Focus", Color(0xFFF59E0B)),
    EXCITED("Hyped", Color(0xFF34D399)),
    HAPPY("Happy", Color(0xFFFBBF24)),
    SAD("Sad", Color(0xFFFB7185)),
    CHEER("Buddy", Color(0xFFF59E0B))
}

private enum class TunaPetActivity {
    IDLE_FLOAT,
    WAVE_HELLO,
    TURN_AND_PEEK,
    TWO_STEP_DANCE,
    HAPPY_SPIN,
    SLEEPY_NOD
}

data class TunaBubbleState(
    val mood: TunaMood = TunaMood.CHILL,
    val message: String = "Hey! Pluck a string and let's get in tune.",
    val showBubble: Boolean = true,
    val eventNonce: Long = 0L
)

object TunaBuddyController {
    var state by mutableStateOf(TunaBubbleState())
        private set

    fun onRouteChanged(route: String?) {
        state = when (route) {
            "tuner" -> TunaBubbleState(
                mood = TunaMood.FOCUSED,
                message = "Listening close! Pluck softly and aim for 0 cents.",
                showBubble = true,
                eventNonce = System.nanoTime()
            )
            "chords" -> TunaBubbleState(
                mood = TunaMood.EXCITED,
                message = "Tap any chord to inspect voicings—or ask me for progressions!",
                showBubble = true,
                eventNonce = System.nanoTime()
            )
            "metronome" -> TunaBubbleState(
                mood = TunaMood.FOCUSED,
                message = "Lock into the pocket—steady groove beats raw speed.",
                showBubble = true,
                eventNonce = System.nanoTime()
            )
            "vault" -> TunaBubbleState(
                mood = TunaMood.HAPPY,
                message = "Your riff ideas are synced privately to your cloud account.",
                showBubble = true,
                eventNonce = System.nanoTime()
            )
            "profile" -> TunaBubbleState(
                mood = TunaMood.CHEER,
                message = "Name & streak are synced! Tap me anytime to chat.",
                showBubble = true,
                eventNonce = System.nanoTime()
            )
            else -> state.copy(showBubble = false)
        }
    }

    fun react(mood: TunaMood, message: String) {
        state = TunaBubbleState(
            mood = mood,
            message = message,
            showBubble = true,
            eventNonce = System.nanoTime()
        )
    }

    fun dismissBubble() {
        state = state.copy(showBubble = false)
    }
}

@Composable
fun TunaBuddyOverlay(
    currentRoute: String?,
    isDarkTheme: Boolean,
    onOpenAiChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shouldShow = currentRoute != null &&
            currentRoute != "login" &&
            currentRoute != "aicoach"

    if (!shouldShow) return

    val context = LocalContext.current
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()
    val bubbleState = TunaBuddyController.state

    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val secondaryText = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary
    val elevatedSurface = if (isDarkTheme) StudioPalette.DarkSurfaceElevated else StudioPalette.LightSurfaceElevated
    val ctaBg = if (isDarkTheme) StudioPalette.DarkCtaBg else StudioPalette.LightCtaBg
    val ctaText = if (isDarkTheme) StudioPalette.DarkCtaText else StudioPalette.LightCtaText
    val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    var containerHeightPx by remember { mutableFloatStateOf(0f) }
    var initializedPos by remember { mutableStateOf(false) }

    val botSizeDp = 62.dp
    val botSizePx = with(density) { botSizeDp.toPx() }
    val marginPx = with(density) { 16.dp.toPx() }
    val edgeSnapThresholdPx = with(density) { 26.dp.toPx() }
    val pillMaxWidthDp = 192.dp
    val pillMaxWidthPx = with(density) { pillMaxWidthDp.toPx() }
    val pillGapPx = with(density) { 8.dp.toPx() }

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var showActionCard by remember { mutableStateOf(false) }
    var petActivity by remember { mutableStateOf(TunaPetActivity.IDLE_FLOAT) }
    var petTriggerCounter by remember { mutableIntStateOf(0) }

    val petFlipY = remember { Animatable(0f) }
    val petStepX = remember { Animatable(0f) }
    val petHopY = remember { Animatable(0f) }
    val petWaveTilt = remember { Animatable(0f) }
    val petSquashX = remember { Animatable(1f) }
    val petSquashY = remember { Animatable(1f) }

    LaunchedEffect(containerWidthPx, containerHeightPx) {
        if (containerWidthPx > 0f && containerHeightPx > 0f && !initializedPos) {
            val defaultX = (containerWidthPx - botSizePx - marginPx).coerceAtLeast(marginPx)
            val defaultY = (containerHeightPx * 0.62f).coerceIn(
                marginPx,
                (containerHeightPx - botSizePx - marginPx).coerceAtLeast(marginPx)
            )
            offsetX.snapTo(defaultX)
            offsetY.snapTo(defaultY)
            initializedPos = true
        }
    }

    LaunchedEffect(bubbleState.eventNonce) {
        if (bubbleState.showBubble) {
            delay(4500.milliseconds)
            TunaBuddyController.dismissBubble()
        }
    }

    // Autonomous Pet Life Loop
    LaunchedEffect(bubbleState.eventNonce, isDragging, showActionCard, petTriggerCounter) {
        petActivity = TunaPetActivity.IDLE_FLOAT
        petFlipY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 180f))
        petStepX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 180f))
        petHopY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 180f))
        petWaveTilt.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 180f))
        petSquashX.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 200f))
        petSquashY.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 200f))

        if (isDragging || showActionCard) return@LaunchedEffect

        delay(3600.milliseconds)

        var cycle = 0
        while (!isDragging && !showActionCard) {
            when (cycle % 4) {
                0 -> {
                    petActivity = TunaPetActivity.TURN_AND_PEEK
                    petFlipY.animateTo(180f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 150f))
                    petWaveTilt.animateTo(-12f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 180f))
                    delay(420.milliseconds)
                    petWaveTilt.animateTo(10f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 180f))
                    delay(480.milliseconds)
                    petFlipY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 150f))
                    petWaveTilt.animateTo(0f, spring(stiffness = 160f))
                    delay(900.milliseconds)
                }

                1 -> {
                    petActivity = TunaPetActivity.WAVE_HELLO
                    TunaBuddyController.react(
                        TunaMood.HAPPY,
                        "Hi there! Waving my little hand—ready to jam?"
                    )
                    repeat(3) {
                        launch {
                            petHopY.animateTo(-12f, spring(dampingRatio = 0.55f, stiffness = 240f))
                            petHopY.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 210f))
                        }
                        launch {
                            petSquashX.animateTo(0.92f, tween(130))
                            petSquashX.animateTo(1.06f, tween(140))
                            petSquashX.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 220f))
                        }
                        petWaveTilt.animateTo(18f, spring(dampingRatio = 0.5f, stiffness = 260f))
                        petWaveTilt.animateTo(-16f, spring(dampingRatio = 0.5f, stiffness = 260f))
                    }
                    petWaveTilt.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 180f))
                    delay(900.milliseconds)
                }

                2 -> {
                    petActivity = TunaPetActivity.TWO_STEP_DANCE
                    TunaBuddyController.react(
                        TunaMood.EXCITED,
                        "Doing my studio groove! Two-step & spin!"
                    )
                    launch {
                        petHopY.animateTo(-10f, spring(dampingRatio = 0.55f, stiffness = 250f))
                        petHopY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 220f))
                    }
                    petStepX.animateTo(-14f, spring(dampingRatio = 0.6f, stiffness = 200f))
                    petWaveTilt.animateTo(-14f, spring(dampingRatio = 0.6f, stiffness = 220f))
                    delay(160.milliseconds)

                    launch {
                        petFlipY.animateTo(180f, spring(dampingRatio = 0.65f, stiffness = 180f))
                    }
                    launch {
                        petHopY.animateTo(-12f, spring(dampingRatio = 0.55f, stiffness = 250f))
                        petHopY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 220f))
                    }
                    petStepX.animateTo(14f, spring(dampingRatio = 0.6f, stiffness = 200f))
                    petWaveTilt.animateTo(15f, spring(dampingRatio = 0.6f, stiffness = 220f))
                    delay(220.milliseconds)

                    petActivity = TunaPetActivity.HAPPY_SPIN
                    launch {
                        petStepX.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 180f))
                        petWaveTilt.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 180f))
                    }
                    launch {
                        petHopY.animateTo(-16f, spring(dampingRatio = 0.5f, stiffness = 220f))
                        petHopY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 200f))
                    }
                    petFlipY.animateTo(360f, spring(dampingRatio = 0.72f, stiffness = 140f))
                    petFlipY.snapTo(0f)
                    delay(1100.milliseconds)
                }

                else -> {
                    petActivity = TunaPetActivity.SLEEPY_NOD
                    petWaveTilt.animateTo(-14f, spring(dampingRatio = 0.8f, stiffness = 90f))
                    petSquashY.animateTo(0.93f, tween(500))
                    delay(650.milliseconds)
                    petWaveTilt.animateTo(6f, spring(dampingRatio = 0.55f, stiffness = 180f))
                    petSquashY.animateTo(1.03f, spring(dampingRatio = 0.6f, stiffness = 180f))
                    delay(350.milliseconds)
                    petWaveTilt.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 150f))
                    petSquashY.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 150f))
                    delay(1100.milliseconds)
                }
            }
            petActivity = TunaPetActivity.IDLE_FLOAT
            cycle++
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "TunaAmbientFloat")
    val ambientHoverY by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientHoverY"
    )

    val ambientBreath by infiniteTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1450, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambientBreath"
    )

    val moodTiltOffset = when {
        isDragging -> -10f
        bubbleState.mood == TunaMood.SAD -> -9f
        bubbleState.mood == TunaMood.HAPPY || bubbleState.mood == TunaMood.EXCITED -> 4f
        else -> 0f
    }

    val totalRotationZ by animateFloatAsState(
        targetValue = petWaveTilt.value + moodTiltOffset,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 210f),
        label = "totalRotationZ"
    )

    val dragScale by animateFloatAsState(
        targetValue = if (isDragging) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = 220f),
        label = "dragScale"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged {
                containerWidthPx = it.width.toFloat()
                containerHeightPx = it.height.toFloat()
            }
    ) {
        if (showActionCard) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.62f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showActionCard = false },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 340.dp)
                        .studioCardSurface(isDark = isDarkTheme, cornerRadius = 26.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tuna_bot),
                            contentDescription = "Tuna AI Mascot",
                            modifier = Modifier
                                .size(92.dp)
                                .graphicsLayer {
                                    rotationY = petFlipY.value
                                    rotationZ = totalRotationZ
                                    scaleX = petSquashX.value
                                    scaleY = petSquashY.value
                                    cameraDistance = 12f * density.density
                                    transformOrigin = TransformOrigin.Center
                                }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Tuna • ${bubbleState.mood.badge}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp,
                            color = primaryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bubbleState.message,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            color = secondaryText
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            modifier = Modifier.studioBouncyClick(pressedScale = 0.93f) {
                                coroutineScope.launch {
                                    TunaBuddyController.react(
                                        TunaMood.HAPPY,
                                        "Wheee! Turn around, wave & happy dance!"
                                    )
                                    launch {
                                        petHopY.animateTo(-16f, spring(dampingRatio = 0.5f, stiffness = 240f))
                                        petHopY.animateTo(0f, spring(dampingRatio = 0.55f, stiffness = 210f))
                                    }
                                    launch {
                                        petWaveTilt.animateTo(18f, spring(dampingRatio = 0.5f, stiffness = 250f))
                                        petWaveTilt.animateTo(-16f, spring(dampingRatio = 0.5f, stiffness = 250f))
                                        petWaveTilt.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 180f))
                                    }
                                    petFlipY.animateTo(360f, spring(dampingRatio = 0.7f, stiffness = 150f))
                                    petFlipY.snapTo(0f)
                                }
                            },
                            shape = CircleShape,
                            color = elevatedSurface,
                            border = BorderStroke(1.dp, rimColor)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = null,
                                    tint = StudioPalette.AccentError,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pet & Spin",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = primaryText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.studioBouncyClick(pressedScale = 0.94f) {
                                    showActionCard = false
                                },
                                shape = CircleShape,
                                color = Color.Transparent
                            ) {
                                Text(
                                    text = "Stay Here",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryText,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }

                            Surface(
                                modifier = Modifier.studioBouncyClick(pressedScale = 0.93f, isHeavyHaptic = true) {
                                    showActionCard = false
                                    onOpenAiChat()
                                },
                                shape = CircleShape,
                                color = ctaBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = ctaText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Chat with Tuna",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ctaText
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (initializedPos) {
            val minX = marginPx
            val maxX = (containerWidthPx - botSizePx - marginPx).coerceAtLeast(minX)
            val minY = marginPx
            val maxY = (containerHeightPx - botSizePx - marginPx).coerceAtLeast(minY)

            val dynamicX = if (isDragging) 0f else petStepX.value
            val dynamicY = if (isDragging) 0f else (ambientHoverY + petHopY.value)

            val clampedBotX = (offsetX.value + dynamicX).coerceIn(minX, maxX)
            val clampedBotY = (offsetY.value + dynamicY).coerceIn(minY, maxY)
            val isOnRightHalf = (clampedBotX + botSizePx / 2f) > (containerWidthPx / 2f)

            val pillX = if (isOnRightHalf) {
                (clampedBotX - pillMaxWidthPx - pillGapPx).coerceAtLeast(marginPx)
            } else {
                (clampedBotX + botSizePx + pillGapPx).coerceAtMost(
                    (containerWidthPx - pillMaxWidthPx - marginPx).coerceAtLeast(marginPx)
                )
            }

            Box(
                modifier = Modifier.offset {
                    IntOffset(pillX.roundToInt(), clampedBotY.roundToInt())
                }
            ) {
                AnimatedVisibility(
                    visible = bubbleState.showBubble && !isDragging,
                    enter = fadeIn(tween(180)) + scaleIn(
                        initialScale = 0.85f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                    exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.85f)
                ) {
                    TunaSpeechPill(
                        state = bubbleState,
                        isDarkTheme = isDarkTheme,
                        maxWidth = pillMaxWidthDp,
                        onDismiss = { TunaBuddyController.dismissBubble() },
                        onClick = { showActionCard = true }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(clampedBotX.roundToInt(), clampedBotY.roundToInt())
                    }
                    .size(botSizeDp)
                    .graphicsLayer {
                        scaleX = dragScale * ambientBreath * petSquashX.value
                        scaleY = dragScale * ambientBreath * petSquashY.value
                        rotationZ = totalRotationZ
                        transformOrigin = TransformOrigin.Center
                    }
                    .shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.55f else 0.16f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            if (isDarkTheme) {
                                listOf(Color(0xFF1F1F24), Color(0xFF121215))
                            } else {
                                listOf(Color.White, Color(0xFFF4F4F5))
                            }
                        )
                    )
                    .border(
                        width = 1.4.dp,
                        color = bubbleState.mood.accent.copy(alpha = 0.55f),
                        shape = CircleShape
                    )
                    .pointerInput(containerWidthPx, containerHeightPx) {
                        detectDragGestures(
                            onDragStart = {
                                isDragging = true
                                petActivity = TunaPetActivity.IDLE_FLOAT
                                triggerCrispAppleHaptic(context)
                            },
                            onDragEnd = {
                                isDragging = false
                                coroutineScope.launch {
                                    val snappedX = when {
                                        abs(offsetX.value - minX) <= edgeSnapThresholdPx -> minX
                                        abs(offsetX.value - maxX) <= edgeSnapThresholdPx -> maxX
                                        else -> offsetX.value.coerceIn(minX, maxX)
                                    }
                                    val snappedY = when {
                                        abs(offsetY.value - minY) <= edgeSnapThresholdPx -> minY
                                        abs(offsetY.value - maxY) <= edgeSnapThresholdPx -> maxY
                                        else -> offsetY.value.coerceIn(minY, maxY)
                                    }
                                    offsetX.animateTo(
                                        targetValue = snappedX,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                    offsetY.animateTo(
                                        targetValue = snappedY,
                                        animationSpec = spring(
                                            dampingRatio = 0.78f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            },
                            onDragCancel = { isDragging = false },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                coroutineScope.launch {
                                    offsetX.snapTo((offsetX.value + dragAmount.x).coerceIn(minX, maxX))
                                    offsetY.snapTo((offsetY.value + dragAmount.y).coerceIn(minY, maxY))
                                }
                            }
                        )
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        triggerCrispAppleHaptic(context)
                        petTriggerCounter++
                        showActionCard = true
                    },
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.tuna_bot),
                    contentDescription = "Tuna AI Mascot",
                    modifier = Modifier
                        .size(46.dp)
                        .graphicsLayer {
                            rotationY = petFlipY.value
                            cameraDistance = 12f * density.density
                            transformOrigin = TransformOrigin.Center
                        }
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
private fun TunaSpeechPill(
    state: TunaBubbleState,
    isDarkTheme: Boolean,
    maxWidth: androidx.compose.ui.unit.Dp,
    onDismiss: () -> Unit,
    onClick: () -> Unit
) {
    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val mutedText = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)

    Box(
        modifier = Modifier
            .widthIn(max = maxWidth)
            .shadow(
                elevation = if (isDarkTheme) 12.dp else 6.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = Color.Black.copy(alpha = if (isDarkTheme) 0.5f else 0.12f)
            )
            .studioCardSurface(isDark = isDarkTheme, cornerRadius = 16.dp)
            .studioBouncyClick(pressedScale = 0.96f) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = state.mood.badge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = state.mood.accent
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = state.message,
                    fontSize = 11.5.sp,
                    lineHeight = 15.sp,
                    color = primaryText
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onDismiss() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Dismiss",
                    tint = mutedText,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
fun FloatingTunaMascot(
    modifier: Modifier = Modifier,
    statusText: String = "Tuning steady! Pluck softly."
) {
    LaunchedEffect(statusText) {
        TunaBuddyController.react(TunaMood.FOCUSED, statusText)
    }
}