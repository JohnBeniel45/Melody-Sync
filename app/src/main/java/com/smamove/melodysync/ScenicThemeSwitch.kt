package com.smamove.melodysync

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScenicThemeSwitch(
    isDark: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val colors = LocalMelodySyncColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val trackWidth = if (compact) 68.dp else 80.dp
    val trackHeight = if (compact) 30.dp else 34.dp
    val thumbSize = if (compact) 24.dp else 28.dp

    val thumbOffset by animateDpAsState(
        targetValue = if (isDark) trackWidth - thumbSize - 6.dp else 0.dp,
        animationSpec = spring<Dp>(dampingRatio = 0.75f, stiffness = 340f),
        label = "scenic_thumb_offset"
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isPressed) 1.24f else 1f,
        animationSpec = MotionSprings.bouncyTap,
        label = "scenic_thumb_scale"
    )
    val dayOpacity by animateFloatAsState(
        targetValue = if (isDark) 0f else 1f,
        animationSpec = tween(350),
        label = "day_opacity"
    )
    val nightOpacity by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = tween(350),
        label = "night_opacity"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isDark) Color.White.copy(alpha = 0.22f) else Color(0xFF7DD3FC),
        animationSpec = tween(400),
        label = "scenic_border"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "scenic_sky")
    val cloudDrift by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cloud_drift"
    )
    val starTwinkle by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "star_twinkle"
    )

    val trackBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF09090B), Color(0xFF141418), Color(0xFF1E1E24))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF38BDF8), Color(0xFF7DD3FC), Color(0xFFBAE6FD))
        )
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!compact) {
            Text(
                text = "Light",
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (!isDark) colors.textPrimary else colors.textMuted
            )
        }

        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(trackHeight)
                .clip(RoundedCornerShape(999.dp))
                .background(trackBrush)
                .border(1.dp, borderColor, RoundedCornerShape(999.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Switch
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggle()
                }
                .padding(3.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            // Sky & Night Scenery Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Daytime sky: warm sun + drifting clouds
                if (dayOpacity > 0.01f) {
                    drawCircle(
                        color = Color(0xFFFDE047).copy(alpha = dayOpacity),
                        radius = h * 0.24f,
                        center = Offset(w * 0.78f, h * 0.34f)
                    )
                    // Soft cloud puffs
                    val cx = w * 0.52f + cloudDrift
                    val cy = h * 0.74f
                    drawCircle(
                        color = Color.White.copy(alpha = 0.9f * dayOpacity),
                        radius = h * 0.24f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.88f * dayOpacity),
                        radius = h * 0.30f,
                        center = Offset(cx + h * 0.24f, cy - h * 0.06f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.85f * dayOpacity),
                        radius = h * 0.22f,
                        center = Offset(cx + h * 0.48f, cy)
                    )
                }

                // Nighttime sky: stars + crescent moon
                if (nightOpacity > 0.01f) {
                    drawCircle(
                        color = Color.White.copy(alpha = starTwinkle * nightOpacity),
                        radius = 1.8f,
                        center = Offset(w * 0.22f, h * 0.30f)
                    )
                    drawCircle(
                        color = Color(0xFFFCD34D).copy(alpha = 0.9f * nightOpacity),
                        radius = 2.2f,
                        center = Offset(w * 0.36f, h * 0.72f)
                    )
                    drawCircle(
                        color = Color(0xFFBAE6FD).copy(alpha = 0.85f * nightOpacity),
                        radius = 1.6f,
                        center = Offset(w * 0.48f, h * 0.35f)
                    )
                    // Crescent moon on left
                    val moonCenter = Offset(w * 0.16f, h * 0.45f)
                    val moonR = h * 0.22f
                    val moonPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                moonCenter.x - moonR,
                                moonCenter.y - moonR,
                                moonCenter.x + moonR,
                                moonCenter.y + moonR
                            )
                        )
                    }
                    drawPath(moonPath, color = Color(0xFFFDE68A).copy(alpha = 0.95f * nightOpacity))
                    drawCircle(
                        color = Color(0xFF101014).copy(alpha = nightOpacity),
                        radius = moonR * 0.82f,
                        center = Offset(moonCenter.x + moonR * 0.45f, moonCenter.y - moonR * 0.22f)
                    )
                }
            }

            // Magnifying Liquid Glass Lens Thumb
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(thumbSize)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.98f),
                                Color.White.copy(alpha = 0.82f),
                                Color.White.copy(alpha = 0.65f)
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.9f), CircleShape)
            )
        }

        if (!compact) {
            Text(
                text = "Dark",
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = if (isDark) colors.textPrimary else colors.textMuted
            )
        }
    }
}
