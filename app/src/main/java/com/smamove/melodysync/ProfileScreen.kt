package com.smamove.melodysync

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

private data class StudioProfilePalette(
    val canvasBg: Color,
    val cardSurface: Color,
    val elevatedSurface: Color,
    val cardBorder: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val ctaBg: Color,
    val ctaText: Color,
    val accentAmber: Color,
    val accentAmberSoft: Color,
    val accentLive: Color,
    val dividerColor: Color,
    val segmentedTrackBg: Color,
    val dangerText: Color,
    val dangerBg: Color,
    val dangerBorder: Color,
    val spotlightTop: Color
)

private fun studioProfilePalette(isDark: Boolean): StudioProfilePalette =
    if (isDark) {
        StudioProfilePalette(
            canvasBg = StudioPalette.DarkCanvas,
            cardSurface = StudioPalette.DarkSurface,
            elevatedSurface = StudioPalette.DarkSurfaceElevated,
            cardBorder = Color.White.copy(alpha = 0.09f),
            primaryText = StudioPalette.DarkTextPrimary,
            secondaryText = StudioPalette.DarkTextSecondary,
            mutedText = StudioPalette.DarkTextMuted,
            ctaBg = StudioPalette.DarkCtaBg,
            ctaText = StudioPalette.DarkCtaText,
            accentAmber = StudioPalette.AccentAmber,
            accentAmberSoft = StudioPalette.AccentAmberSoft,
            accentLive = StudioPalette.AccentLiveGreen,
            dividerColor = Color.White.copy(alpha = 0.06f),
            segmentedTrackBg = StudioPalette.DarkSurfaceElevated,
            dangerText = StudioPalette.AccentError,
            dangerBg = Color(0x18FB7185),
            dangerBorder = Color(0x38FB7185),
            spotlightTop = Color(0xFF291D0A).copy(alpha = 0.48f)
        )
    } else {
        StudioProfilePalette(
            canvasBg = StudioPalette.LightCanvas,
            cardSurface = StudioPalette.LightSurface,
            elevatedSurface = StudioPalette.LightSurfaceElevated,
            cardBorder = Color.Black.copy(alpha = 0.07f),
            primaryText = StudioPalette.LightTextPrimary,
            secondaryText = StudioPalette.LightTextSecondary,
            mutedText = Color(0xFF71717A),
            ctaBg = StudioPalette.LightCtaBg,
            ctaText = StudioPalette.LightCtaText,
            accentAmber = Color(0xFFD97706),
            accentAmberSoft = Color(0xFFFFF3D6),
            accentLive = Color(0xFF16A34A),
            dividerColor = Color.Black.copy(alpha = 0.06f),
            segmentedTrackBg = StudioPalette.LightSurfaceElevated,
            dangerText = Color(0xFFDC2626),
            dangerBg = Color(0x12DC2626),
            dangerBorder = Color(0x2EDC2626),
            spotlightTop = Color(0xFFFFF4D6).copy(alpha = 0.65f)
        )
    }

private val appleSpring = spring<Float>(
    dampingRatio = 0.72f,
    stiffness = 260f
)

private val liquidThumbSpring = spring<Float>(
    dampingRatio = 0.62f,
    stiffness = 240f
)

private fun buildDefaultMusicianName(email: String, isGuest: Boolean): String {
    if (isGuest || email.isBlank() || email.equals("Guest Musician", ignoreCase = true)) {
        return "Guest Musician"
    }
    val localPart = email.substringBefore("@").trim()
    val cleaned = localPart
        .replace('.', ' ')
        .replace('_', ' ')
        .replace('-', ' ')
        .split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .joinToString(" ") { part ->
            part.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
            }
        }
    return cleaned.ifBlank { "Musician" }
}

fun triggerCrispAppleHaptic(context: Context, isHeavy: Boolean = false) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vibrator = vibratorManager?.defaultVibrator
            if (vibrator?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) == true) {
                val primitive = if (isHeavy) VibrationEffect.Composition.PRIMITIVE_THUD else VibrationEffect.Composition.PRIMITIVE_CLICK
                val composition = VibrationEffect.startComposition().addPrimitive(primitive, 0.7f)
                vibrator.vibrate(composition.compose())
                return
            }
        }
        @Suppress("DEPRECATION")
        val fallbackVibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val effect = if (isHeavy) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_CLICK
            fallbackVibrator?.vibrate(VibrationEffect.createPredefined(effect))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            fallbackVibrator?.vibrate(VibrationEffect.createOneShot(15, if (isHeavy) 120 else 70))
        }
    } catch (_: Exception) {}
}

@Composable
fun ProfileScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onSignOut: () -> Unit,
    onOpenVault: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }

    val sessionEmail = remember { SessionManager.getUserEmail(context) ?: "Musician" }
    val isGuestUser = remember { SessionManager.isGuest(context) }
    val accountKey = remember(sessionEmail, isGuestUser) {
        if (isGuestUser || sessionEmail.isBlank()) "guest" else sessionEmail.trim().lowercase()
    }
    val defaultNameForAccount = remember(sessionEmail, isGuestUser) {
        buildDefaultMusicianName(sessionEmail, isGuestUser)
    }

    var animateHeader by remember { mutableStateOf(false) }
    var animateProfile by remember { mutableStateOf(false) }
    var animateSettings by remember { mutableStateOf(false) }
    var animateFooter by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(40.milliseconds)
        animateHeader = true
        delay(70.milliseconds)
        animateProfile = true
        delay(70.milliseconds)
        animateSettings = true
        delay(70.milliseconds)
        animateFooter = true
    }

    val prefs = remember { context.getSharedPreferences("melody_sync_user_prefs", Context.MODE_PRIVATE) }
    val namePrefKey = "saved_musician_name_$accountKey"
    val imagePrefKey = "saved_profile_image_uri_$accountKey"
    val streakCountKey = "practice_streak_count_$accountKey"
    val streakDateKey = "last_streak_date_$accountKey"

    var musicianName by remember(accountKey) {
        mutableStateOf(prefs.getString(namePrefKey, null) ?: defaultNameForAccount)
    }
    var profileImageUriString by remember(accountKey) {
        mutableStateOf(prefs.getString(imagePrefKey, null))
    }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var editedNameInput by remember { mutableStateOf(musicianName) }

    var concertPitchHz by remember { mutableIntStateOf(prefs.getInt("tuner_concert_pitch", 440)) }
    var isPreciseNeedle by remember { mutableStateOf(prefs.getBoolean("tuner_precise_mode", false)) }
    var isHapticEnabled by remember { mutableStateOf(prefs.getBoolean("tuner_haptic_feedback", true)) }

    var currentStreak by remember(accountKey) {
        mutableIntStateOf(prefs.getInt(streakCountKey, 1))
    }
    var streakStatusMode by remember { mutableStateOf("NORMAL") }
    var showTunaMascotModal by remember { mutableStateOf(false) }

    LaunchedEffect(accountKey) {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayDate = todayCal.time
        val todayStr = dateFormat.format(todayDate)

        val cloudProfile = if (!isGuestUser && sessionEmail.isNotBlank()) {
            ProfileRepository.fetchProfile(sessionEmail)
        } else null

        if (cloudProfile != null && cloudProfile.display_name.isNotBlank()) {
            musicianName = cloudProfile.display_name
            prefs.edit().putString(namePrefKey, cloudProfile.display_name).apply()
        } else if (!isGuestUser && sessionEmail.isNotBlank()) {
            ProfileRepository.saveDisplayName(sessionEmail, musicianName)
        }

        val lastDateStr = cloudProfile?.last_streak_date ?: prefs.getString(streakDateKey, null)
        val baseStreak = cloudProfile?.streak_count ?: prefs.getInt(streakCountKey, 1)

        if (lastDateStr == null) {
            currentStreak = 1
            prefs.edit().putString(streakDateKey, todayStr).putInt(streakCountKey, 1).apply()
            streakStatusMode = "HAPPY"
            showTunaMascotModal = true
            if (!isGuestUser && sessionEmail.isNotBlank()) {
                ProfileRepository.saveStreak(sessionEmail, 1, todayStr, musicianName)
            }
        } else {
            val lastDate = runCatching { dateFormat.parse(lastDateStr) }.getOrNull()
            if (lastDate != null) {
                val diffInMillis = todayDate.time - lastDate.time
                val daysApart = TimeUnit.MILLISECONDS.toDays(diffInMillis)

                when {
                    daysApart <= 0L -> {
                        currentStreak = baseStreak.coerceAtLeast(1)
                        prefs.edit().putString(streakDateKey, lastDateStr).putInt(streakCountKey, currentStreak).apply()
                    }
                    daysApart == 1L -> {
                        currentStreak = (baseStreak + 1).coerceAtLeast(1)
                        prefs.edit().putString(streakDateKey, todayStr).putInt(streakCountKey, currentStreak).apply()
                        streakStatusMode = "HAPPY"
                        showTunaMascotModal = true
                        if (!isGuestUser && sessionEmail.isNotBlank()) {
                            ProfileRepository.saveStreak(sessionEmail, currentStreak, todayStr, musicianName)
                        }
                    }
                    else -> {
                        currentStreak = 1
                        prefs.edit().putString(streakDateKey, todayStr).putInt(streakCountKey, 1).apply()
                        streakStatusMode = "ANGRY"
                        showTunaMascotModal = true
                        if (!isGuestUser && sessionEmail.isNotBlank()) {
                            ProfileRepository.saveStreak(sessionEmail, 1, todayStr, musicianName)
                        }
                    }
                }
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            profileImageUriString = uri.toString()
            prefs.edit().putString(imagePrefKey, uri.toString()).apply()
            coroutineScope.launch { snackbarHostState.showSnackbar("Profile picture updated!") }
        }
    }

    val avatarBitmap = remember(profileImageUriString) {
        profileImageUriString?.let { uriStr ->
            try {
                val input: InputStream? = context.contentResolver.openInputStream(Uri.parse(uriStr))
                BitmapFactory.decodeStream(input)?.asImageBitmap()
            } catch (_: Exception) { null }
        }
    }

    val targetPalette = remember(isDarkTheme) { studioProfilePalette(isDarkTheme) }
    val appBgColor by animateColorAsState(
        targetValue = targetPalette.canvasBg,
        animationSpec = tween(280),
        label = "profileBgColor"
    )
    val cardSurfaceColor by animateColorAsState(
        targetValue = targetPalette.cardSurface,
        animationSpec = tween(280),
        label = "cardSurfaceColor"
    )

    Box(modifier = Modifier.fillMaxSize().background(appBgColor)) {
        // Subtle warm studio spotlight (zero neon blue)
        Canvas(modifier = Modifier.fillMaxWidth().height(320.dp)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(targetPalette.spotlightTop, Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.08f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.08f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = animateHeader,
                enter = slideInVertically(
                    initialOffsetY = { -28 },
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = 240f)
                ) + fadeIn()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, bottom = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profile",
                        fontSize = 31.sp,
                        fontWeight = FontWeight.Bold,
                        color = targetPalette.primaryText,
                        letterSpacing = (-0.8).sp
                    )

                    Surface(
                        modifier = Modifier.studioBouncyClick(pressedScale = 0.94f) {
                            streakStatusMode = "NORMAL"
                            showTunaMascotModal = true
                        },
                        shape = CircleShape,
                        color = targetPalette.accentAmberSoft,
                        border = BorderStroke(1.dp, targetPalette.accentAmber.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Whatshot,
                                contentDescription = null,
                                tint = targetPalette.accentAmber,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "$currentStreak Day Streak",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = targetPalette.accentAmber
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = animateProfile,
                enter = slideInVertically(
                    initialOffsetY = { 44 },
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 220f)
                ) + scaleIn(initialScale = 0.95f) + fadeIn()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioCardSurface(isDark = isDarkTheme, cornerRadius = 26.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        var avatarPressed by remember { mutableStateOf(false) }
                        val avatarScale by animateFloatAsState(
                            targetValue = if (avatarPressed) 0.90f else 1f,
                            animationSpec = appleSpring,
                            label = "avatarScale"
                        )

                        Box(
                            modifier = Modifier
                                .scale(avatarScale)
                                .size(92.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            avatarPressed = true
                                            tryAwaitRelease()
                                            avatarPressed = false
                                            triggerCrispAppleHaptic(context)
                                            imagePickerLauncher.launch("image/*")
                                        }
                                    )
                                },
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        brush = Brush.linearGradient(
                                            listOf(
                                                targetPalette.accentAmber,
                                                targetPalette.accentAmber.copy(alpha = 0.25f)
                                            )
                                        ),
                                        shape = CircleShape
                                    ),
                                shape = CircleShape,
                                color = targetPalette.elevatedSurface
                            ) {
                                if (avatarBitmap != null) {
                                    Image(
                                        bitmap = avatarBitmap,
                                        contentDescription = "Profile Picture",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(targetPalette.elevatedSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Default.Person,
                                            contentDescription = null,
                                            tint = targetPalette.accentAmber,
                                            modifier = Modifier.size(44.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(28.dp)
                                    .offset(x = 2.dp, y = 2.dp),
                                shape = CircleShape,
                                color = targetPalette.elevatedSurface,
                                shadowElevation = 3.dp,
                                border = BorderStroke(1.dp, targetPalette.cardBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Default.CameraAlt,
                                        contentDescription = null,
                                        tint = targetPalette.primaryText,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = musicianName,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = targetPalette.primaryText
                        )

                        Spacer(modifier = Modifier.height(3.dp))

                        Text(
                            text = if (isGuestUser) "Guest Session (Local Only)" else sessionEmail,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = targetPalette.secondaryText
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = "Guitarist  •  MelodySync Studio",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = targetPalette.mutedText
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        // Crisp monochrome Edit Profile CTA
                        Surface(
                            modifier = Modifier.studioBouncyClick(pressedScale = 0.93f) {
                                editedNameInput = musicianName
                                showEditNameDialog = true
                            },
                            shape = CircleShape,
                            color = targetPalette.ctaBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = targetPalette.ctaText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Edit Profile",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = targetPalette.ctaText
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedVisibility(
                visible = animateSettings,
                enter = slideInVertically(
                    initialOffsetY = { 48 },
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = 220f)
                ) + fadeIn()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioCardSurface(isDark = isDarkTheme, cornerRadius = 22.dp)
                    ) {
                        Column {
                            AppleSettingsActionRow(
                                palette = targetPalette,
                                icon = Icons.Default.Whatshot,
                                iconTint = targetPalette.accentAmber,
                                title = "Practice Streak",
                                trailingText = "$currentStreak Days",
                                onClick = {
                                    streakStatusMode = "NORMAL"
                                    showTunaMascotModal = true
                                }
                            )
                            DividerLine(color = targetPalette.dividerColor)
                            AppleSettingsActionRow(
                                palette = targetPalette,
                                icon = Icons.Default.LibraryMusic,
                                iconTint = targetPalette.primaryText,
                                title = "My Song Ideas Vault",
                                trailingText = "Open",
                                onClick = onOpenVault
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioCardSurface(isDark = isDarkTheme, cornerRadius = 22.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(38.dp),
                                shape = RoundedCornerShape(11.dp),
                                color = targetPalette.elevatedSurface
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isDarkTheme) Icons.Default.DarkMode else Icons.Default.LightMode,
                                        contentDescription = null,
                                        tint = targetPalette.accentAmber,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isDarkTheme) "Night Mode" else "Day Mode",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = targetPalette.primaryText
                                )
                                Text(
                                    text = "Ambient studio appearance",
                                    fontSize = 12.sp,
                                    color = targetPalette.secondaryText
                                )
                            }

                            DayNightSkyToggle(
                                isNightMode = isDarkTheme,
                                onToggle = {
                                    triggerCrispAppleHaptic(context)
                                    onToggleTheme()
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioCardSurface(isDark = isDarkTheme, cornerRadius = 22.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Text(
                                    text = "Concert Pitch Baseline",
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = targetPalette.primaryText
                                )
                                Spacer(modifier = Modifier.height(10.dp))

                                val pitchOptions = listOf(432, 440, 444)
                                AnimatedSegmentedControl(
                                    options = pitchOptions.map { "$it Hz" },
                                    selectedIndex = pitchOptions.indexOf(concertPitchHz).coerceAtLeast(0),
                                    palette = targetPalette,
                                    onOptionSelected = { index ->
                                        concertPitchHz = pitchOptions[index]
                                        prefs.edit().putInt("tuner_concert_pitch", pitchOptions[index]).apply()
                                    }
                                )
                            }
                            DividerLine(color = targetPalette.dividerColor)
                            LiquidGlassToggleRow(
                                context = context,
                                isDarkTheme = isDarkTheme,
                                palette = targetPalette,
                                icon = Icons.Outlined.Speed,
                                title = "Precision Needle Mode",
                                subtitle = "Ultra-responsive smoothing",
                                isChecked = isPreciseNeedle,
                                onToggle = {
                                    isPreciseNeedle = it
                                    prefs.edit().putBoolean("tuner_precise_mode", it).apply()
                                }
                            )
                            DividerLine(color = targetPalette.dividerColor)
                            LiquidGlassToggleRow(
                                context = context,
                                isDarkTheme = isDarkTheme,
                                palette = targetPalette,
                                icon = Icons.Default.Vibration,
                                title = "In-Tune Haptics",
                                subtitle = "Tactile tap on pitch match",
                                isChecked = isHapticEnabled,
                                onToggle = {
                                    isHapticEnabled = it
                                    prefs.edit().putBoolean("tuner_haptic_feedback", it).apply()
                                }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            AnimatedVisibility(
                visible = animateFooter,
                enter = fadeIn(tween(420))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioBouncyClick(pressedScale = 0.96f, isHeavyHaptic = true) {
                                SessionManager.clearSession(context)
                                onSignOut()
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = targetPalette.dangerBg,
                        border = BorderStroke(1.dp, targetPalette.dangerBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sign Out",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = targetPalette.dangerText
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "MelodySync Studio v1.1.0 • Professional Edition",
                        fontSize = 11.5.sp,
                        color = targetPalette.mutedText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 80.dp)
        )

        AnimatedVisibility(
            visible = showTunaMascotModal,
            enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                initialScale = 0.65f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 220f)
            ),
            exit = fadeOut(animationSpec = tween(180)) + scaleOut(targetScale = 0.8f),
            modifier = Modifier.fillMaxSize()
        ) {
            val modalInfinite = rememberInfiniteTransition(label = "tunaModalBounce")
            val modalBob by modalInfinite.animateFloat(
                initialValue = -6f,
                targetValue = 6f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 720, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "modalBob"
            )
            val modalTilt by modalInfinite.animateFloat(
                initialValue = if (streakStatusMode == "ANGRY") -7f else -5f,
                targetValue = if (streakStatusMode == "ANGRY") 7f else 5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 560, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "modalTilt"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showTunaMascotModal = false },
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .padding(16.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {},
                    shape = RoundedCornerShape(28.dp),
                    color = cardSurfaceColor,
                    border = BorderStroke(1.dp, targetPalette.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tuna_bot),
                            contentDescription = "Tuna Mascot",
                            modifier = Modifier
                                .size(115.dp)
                                .graphicsLayer {
                                    translationY = modalBob
                                    rotationZ = modalTilt
                                    transformOrigin = TransformOrigin.Center
                                }
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = when (streakStatusMode) {
                                "ANGRY" -> "TUNA BOT IS MAD!"
                                "HAPPY" -> "PRACTICE STREAK!"
                                else -> "TUNA BOT SAYS HI!"
                            },
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = when (streakStatusMode) {
                                "ANGRY" -> targetPalette.dangerText
                                else -> targetPalette.accentAmber
                            },
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = when (streakStatusMode) {
                                "ANGRY" -> "You broke your rhythm! My digital strings are untuned. Grab your instrument and practice right now!"
                                "HAPPY" -> "You reached a $currentStreak-day streak! Keep strumming and keep Tuna smiling!"
                                else -> "Current streak: $currentStreak days. Consistent practice builds mastery!"
                            },
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            color = targetPalette.secondaryText,
                            lineHeight = 20.sp
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = {
                                triggerCrispAppleHaptic(context)
                                showTunaMascotModal = false
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (streakStatusMode == "ANGRY") targetPalette.dangerText else targetPalette.ctaBg,
                                contentColor = if (streakStatusMode == "ANGRY") Color.White else targetPalette.ctaText
                            )
                        ) {
                            Text(
                                text = if (streakStatusMode == "ANGRY") "I Will Practice Now!" else "Let's Keep Strumming!",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Edit Profile Name") },
            text = {
                OutlinedTextField(
                    value = editedNameInput,
                    onValueChange = { editedNameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editedNameInput.trim()
                        if (trimmed.isNotEmpty()) {
                            musicianName = trimmed
                            prefs.edit().putString(namePrefKey, trimmed).apply()
                            coroutineScope.launch {
                                if (!isGuestUser && sessionEmail.isNotBlank()) {
                                    ProfileRepository.saveDisplayName(sessionEmail, trimmed)
                                }
                                snackbarHostState.showSnackbar("Name synced to cloud!")
                            }
                        }
                        showEditNameDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    isDarkTheme: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val slideProgress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = liquidThumbSpring,
        label = "liquidSlideProgress"
    )

    val thumbZoom by animateFloatAsState(
        targetValue = if (isPressed) 1.18f else 1.0f,
        animationSpec = appleSpring,
        label = "liquidThumbZoom"
    )

    val trackColor by animateColorAsState(
        targetValue = if (checked) {
            StudioPalette.AccentLiveGreen
        } else {
            if (isDarkTheme) Color(0xFF27272A) else Color(0xFFE4E4E7)
        },
        animationSpec = tween(240),
        label = "liquidTrackColor"
    )

    val trackWidth = 58.dp
    val trackHeight = 32.dp
    val thumbWidth = 30.dp
    val thumbHeight = 24.dp

    Box(
        modifier = modifier
            .size(width = trackWidth, height = trackHeight)
            .clip(CircleShape)
            .background(trackColor)
            .border(
                width = 1.dp,
                color = if (checked) StudioPalette.AccentLiveGreen.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        val maxTravelPx = 58f
        val travelOffset = (slideProgress * maxTravelPx).roundToInt()

        Box(
            modifier = Modifier
                .offset { IntOffset(travelOffset, 0) }
                .size(width = thumbWidth, height = thumbHeight)
                .graphicsLayer {
                    scaleX = thumbZoom * (if (isPressed) 1.10f else 1f)
                    scaleY = thumbZoom
                    transformOrigin = TransformOrigin.Center
                }
                .shadow(
                    elevation = if (isPressed) 6.dp else 3.dp,
                    shape = CircleShape,
                    spotColor = Color.Black.copy(alpha = 0.25f)
                )
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
fun DayNightSkyToggle(
    isNightMode: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val progress by animateFloatAsState(
        targetValue = if (isNightMode) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 210f),
        label = "skyToggleProgress"
    )

    val pillScale by animateFloatAsState(
        targetValue = if (isPressed) 1.06f else 1f,
        animationSpec = appleSpring,
        label = "skyPillScale"
    )

    val skyTop by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF18181B) else Color(0xFFFDE68A),
        animationSpec = tween(320),
        label = "skyTop"
    )
    val skyBottom by animateColorAsState(
        targetValue = if (isNightMode) Color(0xFF27272A) else Color(0xFFF59E0B),
        animationSpec = tween(320),
        label = "skyBottom"
    )

    Box(
        modifier = modifier
            .scale(pillScale)
            .size(width = 72.dp, height = 34.dp)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(skyTop, skyBottom)))
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (isNightMode) 0.16f else 0.55f),
                shape = CircleShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onToggle() }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val pad = 4.dp.toPx()
            val orbRadius = (h - pad * 2) / 2f
            val orbX = pad + orbRadius + progress * (w - (pad + orbRadius) * 2f)
            val orbY = h / 2f

            val nightAlpha = progress.coerceIn(0f, 1f)
            if (nightAlpha > 0.02f) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f * nightAlpha),
                    radius = 1.5.dp.toPx(),
                    center = Offset(w * 0.24f, h * 0.32f)
                )
                drawCircle(
                    color = StudioPalette.AccentAmber.copy(alpha = 0.9f * nightAlpha),
                    radius = 1.8.dp.toPx(),
                    center = Offset(w * 0.44f, h * 0.62f)
                )
            }

            drawCircle(
                color = Color.White,
                radius = orbRadius,
                center = Offset(orbX, orbY)
            )
        }
    }
}

@Composable
private fun AppleSettingsActionRow(
    palette: StudioProfilePalette,
    icon: ImageVector,
    iconTint: Color,
    title: String,
    trailingText: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .studioBouncyClick(pressedScale = 0.97f) { onClick() }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(11.dp),
                color = palette.elevatedSurface
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = palette.primaryText
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (trailingText.isNotEmpty()) {
                Text(
                    text = trailingText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = palette.secondaryText
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Icon(
                imageVector = Icons.Default.ArrowForwardIos,
                contentDescription = null,
                tint = palette.mutedText,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun LiquidGlassToggleRow(
    context: Context,
    isDarkTheme: Boolean,
    palette: StudioProfilePalette,
    icon: ImageVector,
    title: String,
    subtitle: String,
    isChecked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .studioBouncyClick(pressedScale = 0.98f) {
                onToggle(!isChecked)
            }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = RoundedCornerShape(11.dp),
            color = palette.elevatedSurface
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.primaryText,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.primaryText
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = targetSubtitleColor(palette)
            )
        }
        LiquidGlassToggle(
            checked = isChecked,
            isDarkTheme = isDarkTheme,
            onCheckedChange = {
                triggerCrispAppleHaptic(context)
                onToggle(it)
            }
        )
    }
}

private fun targetSubtitleColor(palette: StudioProfilePalette): Color = palette.secondaryText

@Composable
private fun AnimatedSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    palette: StudioProfilePalette,
    onOptionSelected: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.segmentedTrackBg)
            .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        options.forEachIndexed { index, text ->
            val isSelected = selectedIndex == index

            val bgColor by animateColorAsState(
                targetValue = if (isSelected) palette.ctaBg else Color.Transparent,
                animationSpec = tween(220),
                label = "bgColor"
            )

            val textColor by animateColorAsState(
                targetValue = if (isSelected) palette.ctaText else palette.secondaryText,
                label = "textColor"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .studioBouncyClick(pressedScale = 0.94f) { onOptionSelected(index) }
                    .clip(RoundedCornerShape(8.dp))
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Text(text = text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textColor)
            }
        }
    }
}

@Composable
private fun DividerLine(color: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .padding(horizontal = 16.dp)
            .background(color)
    )
}