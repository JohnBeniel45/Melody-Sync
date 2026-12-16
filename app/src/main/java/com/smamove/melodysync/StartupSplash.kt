package com.smamove.melodysync

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private data class SplashFeatureBeat(
    val id: String,
    val title: String,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float
)

private val SPLASH_BEATS = listOf(
    SplashFeatureBeat("tuner", "Tune your Guitar", -1f, -1f, 1f, -0.82f),
    SplashFeatureBeat("chords", "Chord Library", 1f, -0.82f, -1f, 0.92f),
    SplashFeatureBeat("metronome", "Metronome", -1f, 0.92f, 1f, -0.98f),
    SplashFeatureBeat("tuna-ai", "Tuna AI", 1f, -0.98f, -1f, -0.86f),
    SplashFeatureBeat("vault", "Song Idea Vault", -1f, -0.86f, 1f, 0.88f)
)

private val WEB_EASE_OUT = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val PRISM_RIM_EASE = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

@Composable
fun StartupSplash(onComplete: () -> Unit) {
    // Exact SplashIntro.tsx scheduleMs: [1020, 2040, 3060, 4120, 5140], zoom at 6220, complete at 6860
    var stageIndex by remember { mutableIntStateOf(0) }
    val progressAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 6750, easing = LinearEasing)
        )
    }

    LaunchedEffect(Unit) {
        val deltas = listOf(1020L, 1020L, 1020L, 1060L, 1020L, 1080L, 640L)
        for (i in deltas.indices) {
            delay(deltas[i])
            stageIndex = i + 1
            if (stageIndex >= 7) {
                onComplete()
                break
            }
        }
    }

    val isLightAct = stageIndex in 3..4
    val isFinale = stageIndex >= 5
    val isZoomingThrough = stageIndex >= 6

    val lightPrismProgress by animateFloatAsState(
        targetValue = if (isLightAct) 1f else 0f,
        animationSpec = tween(durationMillis = 960, easing = WEB_EASE_OUT),
        label = "light_prism_sweep"
    )
    val prismRimProgress by animateFloatAsState(
        targetValue = if (isLightAct) 1f else 0f,
        animationSpec = tween(durationMillis = 1050, easing = PRISM_RIM_EASE),
        label = "prism_rim_sweep"
    )
    val backdropAlpha by animateFloatAsState(
        targetValue = if (isZoomingThrough) 0f else 1f,
        animationSpec = tween(durationMillis = 580, easing = WEB_EASE_OUT),
        label = "splash_backdrop_alpha"
    )
    val finaleScale by animateFloatAsState(
        targetValue = if (isZoomingThrough) 2.6f else 1f,
        animationSpec = tween(durationMillis = 640, easing = WEB_EASE_OUT),
        label = "finale_zoom_scale"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_idle")
    val botFloatY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bot_float_y"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = backdropAlpha }
    ) {
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val perimeterX = (wPx * 0.30f).coerceAtMost(240f)
        val perimeterY = (hPx * 0.20f).coerceAtMost(180f)

        // Act 1 Pitch-Obsidian Canvas + Ambient Particles
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF09090B))
        ) {
            CosmicUniverseCanvas(interactive = false)
        }

        // Act 2 Radiant Light-Theme Prism Sweep from (86%, 14%) + Prismatic Dispersion Rim
        if (lightPrismProgress > 0.005f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width * 0.86f, size.height * 0.14f)
                val maxR = hypot(size.width, size.height) * 1.25f
                val r = maxR * lightPrismProgress

                val clipCircle = Path().apply {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            origin.x - r,
                            origin.y - r,
                            origin.x + r,
                            origin.y + r
                        )
                    )
                }
                clipPath(clipCircle) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFFFFF),
                                Color(0xFFF9F7F2),
                                Color(0xFFEEF4FF),
                                Color(0xFFF6F3EC)
                            ),
                            center = Offset(size.width * 0.74f, size.height * 0.18f),
                            radius = maxR * 0.85f
                        )
                    )
                }

                // Shimmering Prismatic Dispersion Rim
                val rimAlpha = if (prismRimProgress < 0.5f) prismRimProgress * 1.8f else (1f - prismRimProgress) * 1.8f
                drawCircle(
                    color = Color.White.copy(alpha = rimAlpha.coerceIn(0f, 0.9f)),
                    radius = r,
                    center = origin,
                    style = Stroke(width = 6f)
                )
            }
        }

        // Unobtrusive Liquid Glass Skip Pill
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 16.dp, end = 20.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (isLightAct) Color.White.copy(alpha = 0.82f)
                    else Color.White.copy(alpha = 0.10f)
                )
                .border(
                    1.dp,
                    if (isLightAct) Color.Black.copy(alpha = 0.10f)
                    else Color.White.copy(alpha = 0.20f),
                    RoundedCornerShape(999.dp)
                )
                .pressScale(onClick = onComplete)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Skip",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isLightAct) Color(0xFF14171F) else Color(0xFFFAFAFA)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "Skip splash",
                    tint = if (isLightAct) Color(0xFF14171F) else Color(0xFFFAFAFA),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        // Main Showcase Stage
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            if (!isFinale) {
                val activeBeat = SPLASH_BEATS[stageIndex.coerceIn(0, SPLASH_BEATS.lastIndex)]
                AnimatedContent(
                    targetState = activeBeat,
                    transitionSpec = {
                        (fadeIn(tween(360, easing = WEB_EASE_OUT)) + scaleIn(initialScale = 0.90f, animationSpec = tween(360, easing = WEB_EASE_OUT))) togetherWith
                            (fadeOut(tween(260)) + scaleOut(targetScale = 1.07f, animationSpec = tween(260)))
                    },
                    label = "splash_beat"
                ) { beat ->
                    val botX = remember(beat.id) { Animatable(beat.startX * perimeterX) }
                    val botY = remember(beat.id) { Animatable(beat.startY * perimeterY) }
                    val botWave = remember(beat.id) { Animatable(-8f) }
                    val hiProgress = remember(beat.id) { Animatable(0f) }
                    val ringScale = remember(beat.id) { Animatable(0.72f) }
                    val ringAlpha = remember(beat.id) { Animatable(0.50f) }

                    LaunchedEffect(beat.id) {
                        launch {
                            botX.animateTo(
                                beat.endX * perimeterX,
                                spring(dampingRatio = 0.72f, stiffness = 52f)
                            )
                        }
                        launch {
                            botY.animateTo(
                                beat.endY * perimeterY,
                                spring(dampingRatio = 0.72f, stiffness = 52f)
                            )
                        }
                        launch {
                            botWave.animateTo(12f, tween(240))
                            botWave.animateTo(-6f, tween(230))
                            botWave.animateTo(10f, tween(220))
                            botWave.animateTo(0f, tween(220))
                        }
                        launch {
                            hiProgress.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
                        }
                        launch {
                            ringScale.animateTo(1.48f, tween(980, easing = FastOutSlowInEasing))
                        }
                        launch {
                            ringAlpha.animateTo(0f, tween(980, easing = FastOutSlowInEasing))
                        }
                    }

                    Box(contentAlignment = Alignment.Center) {
                        // Concentric Harmonic Ring
                        Canvas(
                            modifier = Modifier
                                .size(210.dp)
                                .graphicsLayer {
                                    scaleX = ringScale.value
                                    scaleY = ringScale.value
                                    alpha = ringAlpha.value
                                }
                        ) {
                            drawCircle(
                                color = if (isLightAct) Color(0xFF14171F).copy(alpha = 0.16f)
                                else Color.White.copy(alpha = 0.22f),
                                style = Stroke(width = 3f)
                            )
                        }

                        // Borderless Animated Tuna Bot + "Hi! 👋" pill
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        botX.value.roundToInt(),
                                        (botY.value + botFloatY).roundToInt()
                                    )
                                }
                        ) {
                            Image(
                                painter = painterResource(R.drawable.tuna_bot),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(86.dp)
                                    .graphicsLayer { rotationZ = botWave.value }
                            )

                            val hp = hiProgress.value
                            val hiAlpha = if (hp < 0.25f) hp * 4f else if (hp > 0.75f) (1f - hp) * 4f else 1f
                            val hiScale = if (hp < 0.35f) 0.65f + (hp / 0.35f) * 0.41f else 1.06f - ((hp - 0.35f) / 0.65f) * 0.16f
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 26.dp, y = (-6).dp)
                                    .graphicsLayer {
                                        alpha = hiAlpha.coerceIn(0f, 1f)
                                        scaleX = hiScale
                                        scaleY = hiScale
                                        translationY = -12f * hp
                                    }
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (isLightAct) Color.White.copy(alpha = 0.92f)
                                        else Color.White.copy(alpha = 0.12f)
                                    )
                                    .border(
                                        1.dp,
                                        if (isLightAct) Color.Black.copy(alpha = 0.10f)
                                        else Color.White.copy(alpha = 0.22f),
                                        RoundedCornerShape(999.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "Hi! 👋",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (isLightAct) Color(0xFF16181D) else Color(0xFFFAFAFA)
                                )
                            }
                        }

                        // Changa One Bare Headline
                        Text(
                            text = beat.title,
                            fontFamily = ChangaOneFontFamily,
                            fontSize = 44.sp,
                            lineHeight = 48.sp,
                            textAlign = TextAlign.Center,
                            color = if (isLightAct) Color(0xFF16181D) else Color(0xFFFAFAFA)
                        )
                    }
                }
            } else {
                // Act 3: Grand Finale (Borderless Tuna Bot + MelodySync + ♪ ♫ Sparkles + Zoom-Through)
                val sparkProgress = remember { Animatable(0f) }
                val botEntryX = remember { Animatable(-90f) }
                val botEntryY = remember { Animatable(-48f) }
                val botEntryScale = remember { Animatable(0.7f) }
                val botEntryRot = remember { Animatable(-360f) }
                val titleAlpha = remember { Animatable(0f) }
                val titleSlideX = remember { Animatable(18f) }

                LaunchedEffect(Unit) {
                    launch { sparkProgress.animateTo(1f, tween(1000, easing = FastOutSlowInEasing)) }
                    launch { botEntryX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 56f)) }
                    launch { botEntryY.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 56f)) }
                    launch { botEntryScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 56f)) }
                    launch { botEntryRot.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 56f)) }
                    launch {
                        delay(140L)
                        launch { titleAlpha.animateTo(1f, tween(480)) }
                        launch { titleSlideX.animateTo(0f, tween(480, easing = WEB_EASE_OUT)) }
                    }
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.graphicsLayer {
                        scaleX = finaleScale
                        scaleY = finaleScale
                    }
                ) {
                    // Silver/White Musical Sparkles (♪ ♫) matching exact SplashIntro.tsx SPARK_POSITIONS
                    if (!isZoomingThrough) {
                        val sparkOffsets = listOf(
                            Offset(-135f, -68f) to "♪",
                            Offset(140f, -60f) to "♫",
                            Offset(-115f, 74f) to "♪",
                            Offset(128f, 66f) to "♫"
                        )
                        sparkOffsets.forEach { (target, glyph) ->
                            val p = sparkProgress.value
                            val a = if (p < 0.5f) p * 2f else (1f - p) * 2f
                            val s = 0.5f + p * 0.9f
                            Text(
                                text = glyph,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFAFAFA).copy(alpha = a.coerceIn(0f, 1f)),
                                modifier = Modifier
                                    .offset {
                                        IntOffset(
                                            (target.x * p).roundToInt(),
                                            (target.y * p).roundToInt()
                                        )
                                    }
                                    .graphicsLayer {
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.tuna_bot),
                            contentDescription = "MelodySync",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(96.dp)
                                .graphicsLayer {
                                    translationX = botEntryX.value
                                    translationY = botEntryY.value + botFloatY
                                    scaleX = botEntryScale.value
                                    scaleY = botEntryScale.value
                                    rotationZ = botEntryRot.value
                                }
                        )

                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(color = Color(0xFFFAFAFA))) {
                                    append("Melody")
                                }
                                withStyle(SpanStyle(color = Color(0xFFF59E0B))) {
                                    append("Sync")
                                }
                            },
                            fontFamily = ChangaOneFontFamily,
                            fontSize = 48.sp,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.graphicsLayer {
                                alpha = titleAlpha.value
                                translationX = titleSlideX.value
                            }
                        )
                    }
                }
            }
        }

        // Subtle Bottom Progress Rail
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
                .width(200.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    if (isLightAct) Color.Black.copy(alpha = 0.10f)
                    else Color.White.copy(alpha = 0.15f)
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFA1A1AA),
                                Color(0xFFFAFAFA),
                                Color(0xFFF59E0B)
                            )
                        )
                    )
            )
        }
    }
}
