package com.smamove.melodysync

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val RECOMMENDED_BY_SKILL = mapOf(
    SkillLevel.BEGINNER to setOf("steady-quarters", "island-campfire"),
    SkillLevel.INTERMEDIATE to setOf("pop-rock-drive", "acoustic-ballad", "percussive-chuck"),
    SkillLevel.PROFESSIONAL to setOf("waltz-3-4", "percussive-chuck")
)

@Composable
fun StrummingCoach(
    selectedPattern: StrummingPattern,
    onSelectPattern: (StrummingPattern) -> Unit,
    bpm: Int,
    onBpmChange: (Int) -> Unit,
    isPracticing: Boolean,
    onTogglePractice: () -> Unit,
    activeStepIndex: Int?,
    skillLevel: SkillLevel = SkillLevel.BEGINNER,
    modifier: Modifier = Modifier
) {
    val colors = LocalMelodySyncColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header Row: Strum Coach + Practice Pattern Toggle (never squishes on narrow phones)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = colors.amber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "STRUM COACH",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                        softWrap = false,
                        color = colors.textMuted
                    )
                }

                LiquidGlassPill(
                    selected = true,
                    activeColor = if (isPracticing) colors.terracotta else colors.amber,
                    onClick = onTogglePractice
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isPracticing) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = if (isPracticing) Color.White else Color(0xFF09090B),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isPracticing) "Stop Loop" else "Practice Pattern",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = if (isPracticing) Color.White else Color(0xFF09090B)
                        )
                    }
                }
            }

            LiquidGlassPill {
                Text(
                    text = "${selectedPattern.timeSignature} • ${selectedPattern.shorthand}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    color = colors.amber,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }

        // Pattern Selector Pills (with Skill-Level Recommended indicator)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val recSet = RECOMMENDED_BY_SKILL[skillLevel].orEmpty()
            STRUMMING_PATTERNS.forEach { pattern ->
                val active = pattern.id == selectedPattern.id
                val isRec = pattern.id in recSet
                LiquidGlassPill(
                    selected = active,
                    activeColor = colors.amber,
                    onClick = { onSelectPattern(pattern) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isRec) {
                            Text(
                                text = "★",
                                fontSize = 10.sp,
                                color = if (active) Color(0xFF09090B) else colors.amber
                            )
                        }
                        Text(
                            text = pattern.shortLabel,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            maxLines = 1,
                            softWrap = false,
                            color = if (active) Color(0xFF09090B) else colors.textSecondary
                        )
                    }
                }
            }
        }

        // Animated 1 & 2 & 3 & 4 & Beat Strip (4x2 / 3x2 grid on mobile for crisp unclipped layout)
        val cols = if (selectedPattern.steps.size == 6) 3 else 4
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            selectedPattern.steps.chunked(cols).forEachIndexed { rowIdx, rowSteps ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowSteps.forEachIndexed { colIdx, step ->
                        val idx = rowIdx * cols + colIdx
                        val isCurrent = activeStepIndex == idx
                        val isChuck = step.stroke == StrumStrokeType.CHUCK
                        val isGhost = step.stroke == StrumStrokeType.REST
                        val bg = when {
                            isCurrent && isChuck -> colors.terracotta.copy(alpha = 0.24f)
                            isCurrent -> colors.amber
                            else -> colors.innerWell
                        }
                        val border = when {
                            isCurrent && isChuck -> colors.terracotta
                            isCurrent -> colors.amber
                            else -> colors.borderHairline
                        }
                        val textCol = when {
                            isCurrent && isChuck -> colors.terracotta
                            isCurrent -> Color(0xFF09090B)
                            isGhost -> colors.textMuted
                            else -> colors.textPrimary
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .graphicsLayer {
                                    val s = if (isCurrent) 1.05f else 1f
                                    scaleX = s
                                    scaleY = s
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(bg)
                                .border(1.25.dp, border, RoundedCornerShape(12.dp))
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = step.beatLabel,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = textCol.copy(alpha = 0.78f)
                            )
                            Text(
                                text = when (step.stroke) {
                                    StrumStrokeType.DOWN -> if (step.accent) "↓ D>" else "↓ DN"
                                    StrumStrokeType.UP -> "↑ UP"
                                    StrumStrokeType.CHUCK -> "✕ CHK"
                                    StrumStrokeType.REST -> "•"
                                },
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = textCol
                            )
                        }
                    }
                }
            }
        }

        // BPM Slider (60 - 160 BPM)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "$bpm BPM",
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = colors.textSecondary
            )
            Slider(
                value = bpm.toFloat(),
                onValueChange = { onBpmChange(it.toInt()) },
                valueRange = 60f..160f,
                colors = SliderDefaults.colors(
                    thumbColor = colors.amber,
                    activeTrackColor = colors.amber,
                    inactiveTrackColor = colors.borderHairline
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}
