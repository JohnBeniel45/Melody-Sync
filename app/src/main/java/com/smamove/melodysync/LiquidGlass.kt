package com.smamove.melodysync

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object MotionSprings {
    val bouncyTap = spring<Float>(
        dampingRatio = 0.65f,
        stiffness = 420f
    )
    val liquidDock = spring<Float>(
        dampingRatio = 0.75f,
        stiffness = 340f
    )
    val studioCard = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 280f
    )
    val tunerNeedle = spring<Float>(
        dampingRatio = 0.75f,
        stiffness = 240f
    )
    val beatPulse = spring<Float>(
        dampingRatio = 0.58f,
        stiffness = 360f
    )
}

fun Modifier.pressScale(
    enabled: Boolean = true,
    targetScale: Float = 0.95f,
    haptic: Boolean = false,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val hapticFeedback = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) targetScale else 1f,
        animationSpec = MotionSprings.bouncyTap,
        label = "press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled
        ) {
            if (haptic) {
                hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    elevated: Boolean = false,
    contentPadding: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val shape = RoundedCornerShape(cornerRadius)

    val bgBrush = if (colors.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1C1C21).copy(alpha = if (elevated) 0.56f else 0.50f),
                Color(0xFF121215).copy(alpha = if (elevated) 0.46f else 0.42f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (elevated) 0.78f else 0.74f),
                Color.White.copy(alpha = if (elevated) 0.62f else 0.58f)
            )
        )
    }

    val borderBrush = if (colors.isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                Color.White.copy(alpha = 0.88f)
            )
        )
    }

    val shadowModifier = if (!colors.isDark) {
        Modifier
            .shadow(
                elevation = 4.dp,
                shape = shape,
                ambientColor = Color(0x140F172A),
                spotColor = Color(0x140F172A)
            )
            .border(0.75.dp, Color(0xFF0F172A).copy(alpha = 0.08f), shape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .background(bgBrush, shape)
            .border(width = 1.25.dp, brush = borderBrush, shape = shape)
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassWell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
    selected: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val bg = when {
        selected && colors.isDark -> colors.innerWellPressed
        selected && !colors.isDark -> colors.innerWellPressed
        else -> colors.innerWell
    }
    val border = if (selected) {
        colors.amber.copy(alpha = 0.55f)
    } else {
        colors.borderHairline
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.25.dp, border, shape),
        content = content
    )
}

@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    activeColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val shape = RoundedCornerShape(999.dp)
    val bg = when {
        selected && activeColor != null -> activeColor
        selected -> colors.amber
        else -> colors.innerWell
    }
    val border = when {
        selected && activeColor != null -> activeColor
        selected -> colors.amber
        else -> colors.borderHairline
    }

    val base = modifier
        .clip(shape)
        .background(bg, shape)
        .border(1.25.dp, border, shape)

    val clickableMod = if (onClick != null) {
        base.pressScale(haptic = true, onClick = onClick)
    } else {
        base
    }

    Box(
        modifier = clickableMod,
        content = content
    )
}
