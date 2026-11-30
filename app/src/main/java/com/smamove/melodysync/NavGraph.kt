package com.smamove.melodysync

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlin.math.roundToInt

sealed class NavigationTab(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    data object Tuner : NavigationTab("tuner", "Tuner", Icons.Default.Tune)
    data object Chords : NavigationTab("chords", "Chords", Icons.Default.GridOn)
    data object Metronome : NavigationTab("metronome", "Metronome", Icons.Default.Speed)
    data object AiCoach : NavigationTab("aicoach", "AI Coach", Icons.Default.AutoAwesome)
    data object Profile : NavigationTab("profile", "Profile", Icons.Default.Person)
}

val bottomNavTabs = listOf(
    NavigationTab.Tuner,
    NavigationTab.Chords,
    NavigationTab.Metronome,
    NavigationTab.AiCoach,
    NavigationTab.Profile
)

private fun triggerDockHaptic(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vibrator = vibratorManager?.defaultVibrator
            if (vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true) {
                val composition = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f)
                vibrator.vibrate(composition.compose())
                return
            }
        }
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(12, 75))
        }
    } catch (_: Exception) {}
}

@Composable
fun NavGraph(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    startOnLogin: Boolean = false
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = bottomNavTabs.any { it.route == currentRoute }

    LaunchedEffect(currentRoute) {
        TunaBuddyController.onRouteChanged(currentRoute)
    }

    val hasActiveSession = remember {
        !SessionManager.getUserEmail(context).isNullOrBlank() || SessionManager.isGuest(context)
    }
    val initialRoute = if (startOnLogin || !hasActiveSession) "login" else NavigationTab.Tuner.route

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }),
                exit = slideOutVertically(targetOffsetY = { it })
            ) {
                LiquidGlassBottomDock(
                    tabs = bottomNavTabs,
                    currentRoute = currentRoute,
                    isDarkTheme = isDarkTheme,
                    onTabSelected = { tab ->
                        if (currentRoute != tab.route) {
                            if (tab.route == NavigationTab.Tuner.route) {
                                navController.popBackStack(NavigationTab.Tuner.route, false)
                            } else {
                                navController.navigate(tab.route) {
                                    popUpTo(NavigationTab.Tuner.route) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = initialRoute,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    val initialIdx = bottomNavTabs.indexOfFirst { it.route == initialState.destination.route }
                    val targetIdx = bottomNavTabs.indexOfFirst { it.route == targetState.destination.route }
                    val direction = if (initialIdx != -1 && targetIdx != -1 && targetIdx < initialIdx) -1 else 1
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> (fullWidth * 0.24f * direction).toInt() },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(
                        animationSpec = tween(240)
                    ) + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                },
                exitTransition = {
                    val initialIdx = bottomNavTabs.indexOfFirst { it.route == initialState.destination.route }
                    val targetIdx = bottomNavTabs.indexOfFirst { it.route == targetState.destination.route }
                    val direction = if (initialIdx != -1 && targetIdx != -1 && targetIdx < initialIdx) 1 else -1
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> (fullWidth * 0.18f * direction).toInt() },
                        animationSpec = tween(220)
                    ) + fadeOut(
                        animationSpec = tween(200)
                    ) + scaleOut(
                        targetScale = 0.96f,
                        animationSpec = tween(220)
                    )
                },
                popEnterTransition = {
                    slideInHorizontally(
                        initialOffsetX = { fullWidth -> -(fullWidth * 0.24f).toInt() },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn(
                        animationSpec = tween(240)
                    ) + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
                },
                popExitTransition = {
                    slideOutHorizontally(
                        targetOffsetX = { fullWidth -> (fullWidth * 0.24f).toInt() },
                        animationSpec = tween(220)
                    ) + fadeOut(
                        animationSpec = tween(200)
                    )
                }
            ) {
                composable("login") {
                    LoginScreen(
                        onLoginSuccess = {
                            navController.navigate(NavigationTab.Tuner.route) {
                                popUpTo("login") { inclusive = true }
                            }
                        }
                    )
                }

                composable(NavigationTab.Tuner.route) {
                    TunerScreen()
                }

                composable(NavigationTab.Chords.route) {
                    ChordsScreen()
                }

                composable(NavigationTab.Metronome.route) {
                    MetronomeScreen(isDarkTheme = isDarkTheme)
                }

                composable("vault") {
                    VaultScreen()
                }

                composable(NavigationTab.AiCoach.route) {
                    AiCoachScreen()
                }

                composable(NavigationTab.Profile.route) {
                    ProfileScreen(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        onSignOut = {
                            navController.navigate("login") {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onOpenVault = {
                            navController.navigate("vault")
                        }
                    )
                }
            }

            TunaBuddyOverlay(
                currentRoute = currentRoute,
                isDarkTheme = isDarkTheme,
                onOpenAiChat = {
                    navController.navigate(NavigationTab.AiCoach.route) {
                        popUpTo(NavigationTab.Tuner.route) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    }
}

@Composable
fun LiquidGlassBottomDock(
    tabs: List<NavigationTab>,
    currentRoute: String?,
    isDarkTheme: Boolean,
    onTabSelected: (NavigationTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val selectedIndex = remember(currentRoute) {
        val idx = tabs.indexOfFirst { it.route == currentRoute }
        if (idx >= 0) idx else 0
    }

    var totalWidthPx by remember { mutableFloatStateOf(0f) }

    val dockHeight = 58.dp
    val tabCount = tabs.size
    val tabWidthPx = if (totalWidthPx > 0f) totalWidthPx / tabCount else 0f
    val tabWidthDp = if (tabWidthPx > 0f) with(density) { tabWidthPx.toDp() } else 0.dp

    val capsulePadding = 4.dp
    val capsuleWidthDp = (tabWidthDp - (capsulePadding * 2)).coerceAtLeast(0.dp)

    val capsuleOffsetX = remember { Animatable(0f) }

    val springPhysics = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    LaunchedEffect(selectedIndex, tabWidthPx) {
        if (tabWidthPx > 0f) {
            capsuleOffsetX.animateTo(
                targetValue = selectedIndex * tabWidthPx,
                animationSpec = springPhysics
            )
        }
    }

    // Pure Obsidian & Alabaster dock surfaces (zero blue/slate tint)
    val dockBaseBrush = if (isDarkTheme) {
        Brush.verticalGradient(
            listOf(
                Color(0xF8151519),
                Color(0xF80C0C0F)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFAFFFFFF),
                Color(0xFAF4F4F5)
            )
        )
    }

    val dockBorderBrush = StudioPalette.specularBorder(isDarkTheme)

    val capsuleBrush = if (isDarkTheme) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF24242A),
                Color(0xFF1A1A1F)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color(0xFFFFFFFF),
                Color(0xFFEFEFF2)
            )
        )
    }

    val capsuleBorderBrush = if (isDarkTheme) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.20f),
                Color.White.copy(alpha = 0.04f)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.Black.copy(alpha = 0.08f),
                Color.Black.copy(alpha = 0.03f)
            )
        )
    }

    val activeIconTint = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val activeTextTint = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val inactiveTint = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(dockHeight)
                .onSizeChanged { totalWidthPx = it.width.toFloat() }
                .shadow(
                    elevation = if (isDarkTheme) 18.dp else 8.dp,
                    shape = RoundedCornerShape(29.dp),
                    ambientColor = Color.Black.copy(alpha = 0.6f),
                    spotColor = Color.Black.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(29.dp))
                .background(dockBaseBrush)
                .border(width = 1.dp, brush = dockBorderBrush, shape = RoundedCornerShape(29.dp))
        ) {
            if (tabWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                (capsuleOffsetX.value + with(density) { capsulePadding.toPx() }).roundToInt(),
                                0
                            )
                        }
                        .width(capsuleWidthDp)
                        .height(dockHeight)
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(capsuleBrush)
                        .border(width = 1.dp, brush = capsuleBorderBrush, shape = RoundedCornerShape(25.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, tab ->
                    val isSelected = selectedIndex == index
                    val interactionSource = remember { MutableInteractionSource() }
                    val isPressed by interactionSource.collectIsPressedAsState()

                    val iconScale by animateFloatAsState(
                        targetValue = when {
                            isPressed -> 0.88f
                            isSelected -> 1.06f
                            else -> 0.96f
                        },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "tabIconScale"
                    )

                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) activeIconTint else inactiveTint,
                        animationSpec = tween(180),
                        label = "tabIconColor"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) activeTextTint else inactiveTint,
                        animationSpec = tween(180),
                        label = "tabLabelColor"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(dockHeight)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                triggerDockHaptic(context)
                                onTabSelected(tab)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier.scale(iconScale),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title,
                                tint = iconColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = tab.title,
                                fontSize = 9.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                color = labelColor,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}