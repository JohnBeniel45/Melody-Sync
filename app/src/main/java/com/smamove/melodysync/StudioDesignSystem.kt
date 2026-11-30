package com.smamove.melodysync

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Flagship "Obsidian & Analog Amber" Studio Design System.
 * Zero generic AI blue. Pure neutral carbon surfaces + crisp monochrome + warm analog amber.
 */
object StudioPalette {
    // Dark Theme — Neutral Obsidian & Matte Carbon
    val DarkCanvas = Color(0xFF09090B)          // True obsidian background
    val DarkSurface = Color(0xFF121215)         // Primary card surface
    val DarkSurfaceElevated = Color(0xFF1A1A1F) // Inputs, pills, user chat bubble
    val DarkSurfacePressed = Color(0xFF23232A)  // Active/pressed states
    val DarkTextPrimary = Color(0xFFFAFAFA)     // Crisp off-white
    val DarkTextSecondary = Color(0xFFA1A1AA)   // Clean zinc gray
    val DarkTextMuted = Color(0xFF71717A)       // Subtle metadata

    // Signature Studio Accents (Warm Analog Hardware feel)
    val AccentAmber = Color(0xFFF59E0B)         // Active indicators, streaks, studio warmth
    val AccentAmberSoft = Color(0xFF291D0A)     // Subtle tinted badge background
    val AccentLiveGreen = Color(0xFF34D399)     // In-tune / online dot
    val AccentError = Color(0xFFFB7185)         // Soft coral error

    // Primary CTA in Dark Mode (Apple / Linear monochrome style)
    val DarkCtaBg = Color(0xFFF4F4F5)
    val DarkCtaText = Color(0xFF09090B)

    // Light Theme — Clean Alabaster & Ink
    val LightCanvas = Color(0xFFF8F9FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceElevated = Color(0xFFF1F3F5)
    val LightTextPrimary = Color(0xFF111113)
    val LightTextSecondary = Color(0xFF52525B)
    val LightCtaBg = Color(0xFF111113)
    val LightCtaText = Color(0xFFFFFFFF)

    fun specularBorder(isDark: Boolean): Brush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.13f),
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.02f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.08f),
                Color.Black.copy(alpha = 0.04f)
            )
        )
    }

    fun ambientTopGlow(isDark: Boolean): Brush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1C1710).copy(alpha = 0.55f), // Subtle warm studio spotlight at top
                DarkCanvas,
                DarkCanvas
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFBF2),
                LightCanvas,
                LightCanvas
            )
        )
    }
}

/**
 * Reusable Obsidian/Alabaster card surface with top-lit 1.dp specular hairline border.
 */
fun Modifier.studioCardSurface(
    isDark: Boolean,
    cornerRadius: Dp = 22.dp,
    elevated: Boolean = false
): Modifier {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fill = when {
        isDark && elevated -> StudioPalette.DarkSurfaceElevated
        isDark -> StudioPalette.DarkSurface
        elevated -> StudioPalette.LightSurfaceElevated
        else -> StudioPalette.LightSurface
    }
    return this
        .clip(shape)
        .background(fill)
        .border(width = 1.dp, brush = StudioPalette.specularBorder(isDark), shape = shape)
}

/**
 * iOS-grade tactile spring press animation + crisp haptic tick for every button, chip, and card.
 */
fun Modifier.studioBouncyClick(
    enabled: Boolean = true,
    pressedScale: Float = 0.96f,
    isHeavyHaptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val context = LocalContext.current
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "studioSpringScale"
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
        .clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) {
            triggerCrispAppleHaptic(context, isHeavy = isHeavyHaptic)
            onClick()
        }
}