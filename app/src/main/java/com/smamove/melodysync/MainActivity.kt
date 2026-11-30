package com.smamove.melodysync

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Connects to Ollama running on this PC (via emulator 10.0.2.2).
        // When deploying on Saveetha server, replace URL with "https://your-saveetha-server/v1"
        TunaBrainEngine.configureCloudEndpoints(
            context = this,
            openAiCompatibleUrl = "http://10.0.2.2:11434/v1",
            openAiCompatibleApiKey = "ollama"
        )

        setContent {
            val systemDark = isSystemInDarkTheme()
            var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }

            MelodySyncTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MelodySyncSplashHost(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { isDarkTheme = !isDarkTheme }
                    )
                }
            }
        }
    }
}

@Composable
private fun MelodySyncSplashHost(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val context = LocalContext.current

    val hasActiveSession = remember {
        runCatching {
            val prefs = context.getSharedPreferences("melody_sync_session", Context.MODE_PRIVATE)
            val altPrefs = context.getSharedPreferences("melody_sync_user_prefs", Context.MODE_PRIVATE)
            val savedEmail = SessionManager.getUserEmail(context)
            val guest = SessionManager.isGuest(context)
            guest || !savedEmail.isNullOrBlank() ||
                    prefs.getBoolean("is_logged_in", false) ||
                    altPrefs.getBoolean("is_logged_in", false)
        }.getOrDefault(false)
    }

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var isZoomingIntoTuna by remember { mutableStateOf(false) }
    var showTitle by remember { mutableStateOf(false) }
    var tunaAppeared by remember { mutableStateOf(false) }

    LaunchedEffect(showSplash) {
        if (!showSplash) return@LaunchedEffect
        tunaAppeared = true
        delay(140.milliseconds)
        showTitle = true
        delay(2440.milliseconds)
        isZoomingIntoTuna = true
        delay(540.milliseconds)
        showSplash = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavGraph(
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            startOnLogin = !hasActiveSession
        )

        if (showSplash) {
            TunaSplashOverlay(
                isDarkTheme = isDarkTheme,
                tunaAppeared = tunaAppeared,
                showTitle = showTitle,
                isZoomingIntoTuna = isZoomingIntoTuna
            )
        }
    }
}

@Composable
private fun TunaSplashOverlay(
    isDarkTheme: Boolean,
    tunaAppeared: Boolean,
    showTitle: Boolean,
    isZoomingIntoTuna: Boolean
) {
    val wanderTransition = rememberInfiniteTransition(label = "tunaSplashWander")

    val rawDriftX by wanderTransition.animateFloat(
        initialValue = -26f,
        targetValue = 26f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rawDriftX"
    )

    val rawDriftY by wanderTransition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rawDriftY"
    )

    val rawTilt by wanderTransition.animateFloat(
        initialValue = -7f,
        targetValue = 7f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rawTilt"
    )

    val titleBreath by wanderTransition.animateFloat(
        initialValue = 0.985f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "titleBreath"
    )

    val springOffsetX by animateDpAsState(
        targetValue = if (isZoomingIntoTuna) 0.dp else rawDriftX.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 140f
        ),
        label = "springOffsetX"
    )

    val springOffsetY by animateDpAsState(
        targetValue = if (isZoomingIntoTuna) 0.dp else rawDriftY.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 160f
        ),
        label = "springOffsetY"
    )

    val springTilt by animateFloatAsState(
        targetValue = if (isZoomingIntoTuna) 0f else rawTilt,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = 150f
        ),
        label = "springTilt"
    )

    val tunaScale by animateFloatAsState(
        targetValue = when {
            isZoomingIntoTuna -> 9.8f
            tunaAppeared -> 1f
            else -> 0.65f
        },
        animationSpec = if (isZoomingIntoTuna) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessVeryLow
            )
        } else {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = 180f
            )
        },
        label = "tunaZoomScale"
    )

    val overlayAlpha by animateFloatAsState(
        targetValue = if (isZoomingIntoTuna) 0f else 1f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "overlayAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(overlayAlpha)
    ) {
        SplashWarpBackdrop(
            isDarkTheme = isDarkTheme,
            isZoomingIntoTuna = isZoomingIntoTuna
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.tuna_bot),
                contentDescription = "MelodySync Tuna",
                modifier = Modifier
                    .size(156.dp)
                    .offset(x = springOffsetX, y = springOffsetY)
                    .graphicsLayer {
                        scaleX = tunaScale
                        scaleY = tunaScale
                        rotationZ = springTilt
                        transformOrigin = TransformOrigin.Center
                    }
            )

            Spacer(modifier = Modifier.height(22.dp))

            AnimatedVisibility(
                visible = showTitle && !isZoomingIntoTuna,
                enter = fadeIn(tween(360)) +
                        slideInVertically(
                            initialOffsetY = { it },
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = 190f
                            )
                        ) +
                        scaleIn(
                            initialScale = 0.88f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = 190f
                            )
                        ),
                exit = fadeOut(tween(220))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        scaleX = titleBreath
                        scaleY = titleBreath
                    }
                ) {
                    Text(
                        text = "Melody Sync",
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp,
                        color = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tune • Groove • Create",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 1.4.sp,
                        color = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

private val DarkColorScheme = darkColorScheme(
    primary = StudioPalette.DarkCtaBg,
    onPrimary = StudioPalette.DarkCtaText,
    primaryContainer = StudioPalette.AccentAmberSoft,
    onPrimaryContainer = StudioPalette.AccentAmber,
    secondary = StudioPalette.AccentAmber,
    onSecondary = Color(0xFF1A1000),
    secondaryContainer = StudioPalette.DarkSurfaceElevated,
    onSecondaryContainer = StudioPalette.DarkTextPrimary,
    tertiary = StudioPalette.AccentLiveGreen,
    onTertiary = Color(0xFF002114),
    background = StudioPalette.DarkCanvas,
    onBackground = StudioPalette.DarkTextPrimary,
    surface = StudioPalette.DarkSurface,
    onSurface = StudioPalette.DarkTextPrimary,
    surfaceVariant = StudioPalette.DarkSurfaceElevated,
    onSurfaceVariant = StudioPalette.DarkTextSecondary,
    outline = Color(0xFF27272A),
    error = StudioPalette.AccentError,
    onError = Color(0xFF2B0710)
)

private val LightColorScheme = lightColorScheme(
    primary = StudioPalette.LightCtaBg,
    onPrimary = StudioPalette.LightCtaText,
    primaryContainer = Color(0xFFFFF3D6),
    onPrimaryContainer = Color(0xFF2A1700),
    secondary = Color(0xFFD97706),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = StudioPalette.LightSurfaceElevated,
    onSecondaryContainer = StudioPalette.LightTextPrimary,
    tertiary = Color(0xFF16A34A),
    onTertiary = Color(0xFFFFFFFF),
    background = StudioPalette.LightCanvas,
    onBackground = StudioPalette.LightTextPrimary,
    surface = StudioPalette.LightSurface,
    onSurface = StudioPalette.LightTextPrimary,
    surfaceVariant = StudioPalette.LightSurfaceElevated,
    onSurfaceVariant = StudioPalette.LightTextSecondary,
    outline = Color(0xFFD4D4D8),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun MelodySyncTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}