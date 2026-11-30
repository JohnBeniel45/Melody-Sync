package com.smamove.melodysync.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun MelodySyncSplashIntro(
    darkTheme: Boolean = isSystemInDarkTheme(),
    onFinished: () -> Unit,
    tunaIconContent: @Composable () -> Unit
) {
    val warpProgress = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textSpacing = remember { Animatable(10f) }

    var touchOrigin by remember { mutableStateOf(Offset(0.5f, 0.45f)) }
    val smoothOrigin by animateOffsetAsState(
        targetValue = touchOrigin,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 180f),
        label = "warpOrigin"
    )

    // 42 lightweight radial warp rays (< 1 KB RAM)
    val rayCount = 42
    val rayAngles = remember { FloatArray(rayCount) { (it.toFloat() / rayCount) * (2f * PI.toFloat()) + Random.nextFloat() * 0.08f } }
    val rayStartOffset = remember { FloatArray(rayCount) { 0.06f + Random.nextFloat() * 0.35f } }
    val rayLengthFactor = remember { FloatArray(rayCount) { 0.6f + Random.nextFloat() * 0.9f } }
    val rayIsViolet = remember { BooleanArray(rayCount) { it % 3 == 0 } }

    LaunchedEffect(Unit) {
        launch {
            warpProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1350, easing = FastOutSlowInEasing)
            )
        }
        delay(420)
        launch {
            logoAlpha.animateTo(1f, tween(450))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        delay(220)
        launch { textAlpha.animateTo(1f, tween(450)) }
        launch { textSpacing.animateTo(1.5f, tween(550, easing = FastOutSlowInEasing)) }

        delay(1050)
        onFinished()
    }

    val bgColor = if (darkTheme) Color(0xFF04060C) else Color(0xFFF7F9FD)
    val cyanStreak = if (darkTheme) Color(0xFF38BDF8) else Color(0xFF2563EB)
    val violetStreak = if (darkTheme) Color(0xFFC084FC) else Color(0xFF7C3AED)
    val titleColor = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val subtitleColor = if (darkTheme) Color(0xFF94A3B8) else Color(0xFF475569)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    touchOrigin = Offset(
                        (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.15f, 0.85f),
                        (offset.y / size.height.coerceAtLeast(1)).coerceIn(0.15f, 0.85f)
                    )
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    touchOrigin = Offset(
                        (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.15f, 0.85f),
                        (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0.15f, 0.85f)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(bgColor)

            val cx = smoothOrigin.x * size.width
            val cy = smoothOrigin.y * size.height
            val maxDist = size.height * 0.78f
            val p = warpProgress.value

            // Center core bloom
            val coreAlpha = (1f - p * 0.65f) * (if (darkTheme) 0.32f else 0.16f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(cyanStreak.copy(alpha = coreAlpha), violetStreak.copy(alpha = coreAlpha * 0.6f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.55f
                ),
                radius = size.width * 0.55f,
                center = Offset(cx, cy)
            )

            // Radial light-speed streaks
            val streakAlpha = ((1f - p) * 0.9f + 0.12f) * (if (darkTheme) 0.9f else 0.42f)
            for (i in 0 until rayCount) {
                val angle = rayAngles[i]
                val travel = ((rayStartOffset[i] + p * 1.15f) % 1.15f)
                val innerR = travel * maxDist * 0.65f
                val streakLen = (24f + p * 95f) * rayLengthFactor[i] * density
                val outerR = innerR + streakLen

                val cosA = cos(angle)
                val sinA = sin(angle)
                val start = Offset(cx + cosA * innerR, cy + sinA * innerR)
                val end = Offset(cx + cosA * outerR, cy + sinA * outerR)

                val baseColor = if (rayIsViolet[i]) violetStreak else cyanStreak
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, baseColor.copy(alpha = streakAlpha), Color.White.copy(alpha = streakAlpha * 0.85f)),
                        start = start,
                        end = end
                    ),
                    start = start,
                    end = end,
                    strokeWidth = (1.6f + travel * 1.4f) * density,
                    cap = StrokeCap.Round
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value),
                contentAlignment = Alignment.Center
            ) {
                tunaIconContent()
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = "MelodySync",
                color = titleColor,
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = textSpacing.value.sp,
                modifier = Modifier.alpha(textAlpha.value)
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "Tuna AI Studio",
                color = subtitleColor,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.alpha(textAlpha.value * 0.85f)
            )
        }
    }
}