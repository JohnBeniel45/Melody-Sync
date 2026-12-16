package com.smamove.melodysync

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private data class StudioNavTab(
    val route: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector
)

private val PHONE_DOCK_TABS = listOf(
    StudioNavTab("tuner", "Tuner", "Tuner", Icons.Default.Tune),
    StudioNavTab("chords", "Chords", "Chords", Icons.Default.GridOn),
    StudioNavTab("metronome", "Metronome", "Tempo", Icons.Default.Speed),
    StudioNavTab("aicoach", "Tuna AI", "Tuna AI", Icons.Default.AutoAwesome),
    StudioNavTab("profile", "Profile", "Profile", Icons.Default.Person)
)

private val TABLET_RAIL_TABS = listOf(
    StudioNavTab("tuner", "Tuner", "Tuner", Icons.Default.Tune),
    StudioNavTab("chords", "Chords", "Chords", Icons.Default.GridOn),
    StudioNavTab("metronome", "Metronome", "Tempo", Icons.Default.Speed),
    StudioNavTab("aicoach", "Tuna AI", "Tuna AI", Icons.Default.AutoAwesome),
    StudioNavTab("profile", "Profile", "Profile", Icons.Default.Person),
    StudioNavTab("vault", "Riff Vault", "Vault", Icons.Default.Bookmark)
)

@Composable
fun StudioScaffold(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentRoute by remember { mutableStateOf("tuner") }
    var referencePitchHz by remember { mutableFloatStateOf(440f) }
    var streakDays by remember { mutableIntStateOf(1) }
    var skillLevel by remember { mutableStateOf<SkillLevel?>(null) }
    var skillLoaded by remember { mutableStateOf(false) }

    val isGuest = remember { SessionManager.isGuest(context) }
    val userEmail = remember { SessionManager.getUserEmail(context) ?: "" }
    val userName = remember {
        if (isGuest || userEmail.isBlank()) "Musician"
        else userEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
    }

    LaunchedEffect(Unit) {
        if (!isGuest && userEmail.isNotBlank()) {
            ProfileRepository.fetchProfile(userEmail)?.let { prof ->
                streakDays = prof.streak_count.coerceAtLeast(1)
                skillLevel = SkillLevel.fromId(prof.skillLevel)
            }
        } else {
            val savedGuestSkill = context.getSharedPreferences("melodysync_guest_prefs", android.content.Context.MODE_PRIVATE)
                .getString("skillLevel", null)
            skillLevel = SkillLevel.fromId(savedGuestSkill)
        }
        skillLoaded = true
    }

    fun updateSkillLevel(next: SkillLevel) {
        skillLevel = next
        if (!isGuest && userEmail.isNotBlank()) {
            scope.launch { ProfileRepository.saveSkillLevel(userEmail, next) }
        } else {
            context.getSharedPreferences("melodysync_guest_prefs", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("skillLevel", next.id)
                .apply()
        }
    }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        val isTablet = maxWidth >= 600.dp

        // 70%-Transparent Interactive Ambient Canvas behind all screens
        CosmicUniverseCanvas(interactive = true)

        if (isTablet) {
            // Tablet & Chromebook Side Navigation Rail + Stage
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier
                        .width(236.dp)
                        .fillMaxHeight(),
                    cornerRadius = 26.dp,
                    elevated = true,
                    contentPadding = 14.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(bottom = 10.dp)
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.tuna_bot),
                                    contentDescription = "MelodySync",
                                    modifier = Modifier.size(34.dp)
                                )
                                Column {
                                    Text(
                                        text = "MelodySync",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 17.sp,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "ACOUSTIC STUDIO",
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 9.sp,
                                        letterSpacing = 1.4.sp,
                                        color = colors.textMuted
                                    )
                                }
                            }

                            TABLET_RAIL_TABS.forEach { tab ->
                                val active = currentRoute == tab.route
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (active) colors.innerWellPressed else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (active) colors.amber.copy(alpha = 0.4f) else Color.Transparent,
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable { currentRoute = tab.route }
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = null,
                                        tint = if (active) colors.amber else colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tab.label,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = if (active) colors.textPrimary else colors.textSecondary
                                    )
                                }
                            }
                        }

                        ScenicThemeSwitch(
                            isDark = isDarkTheme,
                            onToggle = onToggleTheme
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    StudioRouteContent(
                        route = currentRoute,
                        isCompactPhone = false,
                        userName = userName,
                        skillLevel = skillLevel ?: SkillLevel.BEGINNER,
                        onSkillLevelChange = { updateSkillLevel(it) },
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        referencePitchHz = referencePitchHz,
                        onReferencePitchChange = {
                            referencePitchHz = InputValidator.validateA4Calibration(it.toInt()).clamped.toFloat()
                        },
                        onOpenVault = { currentRoute = "vault" },
                        onBackToProfile = { currentRoute = "profile" },
                        onSavedToVault = { title -> showToast("Saved \"$title\" to Riff Vault") },
                        onSignOut = onSignOut
                    )
                }
            }
        } else {
            // Android Phone Layout (360dp - 430dp+)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Compact Frosted Glass Top Bar ([Tuna Bot] MelodySync + [🔥 streak] + [Scenic Switch])
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        elevated = true,
                        contentPadding = 10.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.clickable { currentRoute = "tuner" }
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.tuna_bot),
                                    contentDescription = "MelodySync",
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "MelodySync",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp,
                                    color = colors.textPrimary
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LiquidGlassPill(onClick = { currentRoute = "profile" }) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.LocalFireDepartment,
                                            contentDescription = "Streak",
                                            tint = colors.amber,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "$streakDays",
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = colors.amber
                                        )
                                    }
                                }

                                ScenicThemeSwitch(
                                    isDark = isDarkTheme,
                                    onToggle = onToggleTheme,
                                    compact = true
                                )
                            }
                        }
                    }
                }

                // Main Content Stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 12.dp)
                ) {
                    StudioRouteContent(
                        route = currentRoute,
                        isCompactPhone = true,
                        userName = userName,
                        skillLevel = skillLevel ?: SkillLevel.BEGINNER,
                        onSkillLevelChange = { updateSkillLevel(it) },
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        referencePitchHz = referencePitchHz,
                        onReferencePitchChange = {
                            referencePitchHz = InputValidator.validateA4Calibration(it.toInt()).clamped.toFloat()
                        },
                        onOpenVault = { currentRoute = "vault" },
                        onBackToProfile = { currentRoute = "profile" },
                        onSavedToVault = { title -> showToast("Saved \"$title\" to Riff Vault") },
                        onSignOut = onSignOut
                    )
                }

                // Floating Liquid Glass Bottom Dock (Tuner, Chords, Tempo, Tuna AI, Profile)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 26.dp,
                        elevated = true,
                        contentPadding = 6.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PHONE_DOCK_TABS.forEach { tab ->
                                val active = currentRoute == tab.route ||
                                    (tab.route == "profile" && currentRoute == "vault")
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(if (active) colors.innerWellPressed else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (active) colors.amber.copy(alpha = 0.45f) else Color.Transparent,
                                            RoundedCornerShape(20.dp)
                                        )
                                        .pressScale(haptic = true) { currentRoute = tab.route }
                                        .padding(vertical = 7.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = if (active) colors.amber else colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = tab.shortLabel,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (active) colors.textPrimary else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Borderless Floating Tuna Bot Quick-Assistant (Tablets & Chromebooks only; hidden on compact phones)
        if (isTablet && currentRoute != "aicoach") {
            FloatingTunaBot(
                onNavigate = { route -> currentRoute = route },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 18.dp, bottom = 18.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = if (isTablet) 16.dp else 82.dp)
        )

        if (skillLoaded && skillLevel == null) {
            SkillOnboardingModal(onSave = { updateSkillLevel(it) })
        }
    }
}

@Composable
private fun StudioRouteContent(
    route: String,
    isCompactPhone: Boolean,
    userName: String,
    skillLevel: SkillLevel,
    onSkillLevelChange: (SkillLevel) -> Unit,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    referencePitchHz: Float,
    onReferencePitchChange: (Float) -> Unit,
    onOpenVault: () -> Unit,
    onBackToProfile: () -> Unit,
    onSavedToVault: (String) -> Unit,
    onSignOut: () -> Unit
) {
    when (route) {
        "tuner" -> TunerScreen(
            referencePitchHz = referencePitchHz,
            skillLevel = skillLevel,
            onReferencePitchChange = onReferencePitchChange
        )
        "chords" -> ChordsScreen(
            referencePitchHz = referencePitchHz,
            skillLevel = skillLevel,
            onSavedToVault = onSavedToVault
        )
        "metronome" -> MetronomeScreen()
        "aicoach" -> TunaAiScreen(
            userName = userName,
            skillLevel = skillLevel,
            referencePitchHz = referencePitchHz,
            onSavedToVault = onSavedToVault
        )
        "vault" -> VaultScreen(
            referencePitchHz = referencePitchHz,
            showBackToProfile = isCompactPhone,
            onBackToProfile = onBackToProfile
        )
        "profile" -> ProfileScreen(
            isDarkTheme = isDarkTheme,
            onToggleTheme = onToggleTheme,
            referencePitchHz = referencePitchHz,
            onReferencePitchChange = onReferencePitchChange,
            skillLevel = skillLevel,
            onSkillLevelChange = onSkillLevelChange,
            onOpenVault = onOpenVault,
            onSignOut = onSignOut
        )
    }
}
