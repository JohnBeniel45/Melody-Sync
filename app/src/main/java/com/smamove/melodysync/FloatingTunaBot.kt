package com.smamove.melodysync

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FloatingTunaBot(
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMelodySyncColors.current
    var menuOpen by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "floating_tuna_idle")
    val bobY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -7f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floating_tuna_bob"
    )
    val tilt by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "floating_tuna_tilt"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = menuOpen,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f)
        ) {
            LiquidGlassCard(
                modifier = Modifier.widthIn(min = 190.dp, max = 230.dp),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = 12.dp
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Tuna AI Quick Jump",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = colors.amber,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = colors.textMuted,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { menuOpen = false }
                        )
                    }

                    QuickJumpRow("Tuna AI", Icons.Default.AutoAwesome) {
                        menuOpen = false
                        onNavigate("aicoach")
                    }
                    QuickJumpRow("Guitar Tuner", Icons.Default.Tune) {
                        menuOpen = false
                        onNavigate("tuner")
                    }
                    QuickJumpRow("Chord Library", Icons.Default.GridOn) {
                        menuOpen = false
                        onNavigate("chords")
                    }
                    QuickJumpRow("Metronome", Icons.Default.Speed) {
                        menuOpen = false
                        onNavigate("metronome")
                    }
                    QuickJumpRow("Riff Vault", Icons.Default.Bookmark) {
                        menuOpen = false
                        onNavigate("vault")
                    }
                    QuickJumpRow("Profile", Icons.Default.Person) {
                        menuOpen = false
                        onNavigate("profile")
                    }
                }
            }
        }

        // Borderless Animated Tuna Bot (no circular bubble container)
        Box(
            modifier = Modifier
                .size(60.dp)
                .graphicsLayer {
                    translationY = bobY
                    rotationZ = tilt
                }
                .pressScale(haptic = true) { menuOpen = !menuOpen },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.tuna_bot),
                contentDescription = "Tuna AI Assistant",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(56.dp)
            )
        }
    }
}

@Composable
private fun QuickJumpRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val colors = LocalMelodySyncColors.current
    LiquidGlassPill(onClick = onClick) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.amber,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = colors.textPrimary
            )
        }
    }
}
