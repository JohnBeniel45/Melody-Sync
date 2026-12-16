package com.smamove.melodysync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val GUEST_PHOTO_PREF = "melodysync_guest_photo"
private const val GUEST_PHOTO_KEY = "photoUrl"

private fun encodeUriTo160JpegDataUrl(context: Context, uri: Uri): String? {
    return runCatching {
        // Check bounds & size safely before decoding full bitmap
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null

        var inSample = 1
        while (opts.outWidth / inSample > 640 && opts.outHeight / inSample > 640) {
            inSample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }

        context.contentResolver.openInputStream(uri)?.use { stream ->
            val original = BitmapFactory.decodeStream(stream, null, decodeOpts) ?: return null
            val side = minOf(original.width, original.height)
            val xOffset = (original.width - side) / 2
            val yOffset = (original.height - side) / 2
            val square = Bitmap.createBitmap(original, xOffset, yOffset, side, side)
            val scaled = Bitmap.createScaledBitmap(square, 160, 160, true)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            val bytes = baos.toByteArray()
            if (square !== original) square.recycle()
            if (scaled !== square) scaled.recycle()
            original.recycle()
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        }
    }.getOrNull()
}

private fun decodeDataUrlToImageBitmap(dataUrl: String?): ImageBitmap? {
    if (dataUrl.isNullOrBlank()) return null
    return runCatching {
        val base64Part = if (dataUrl.contains(",")) dataUrl.substringAfter(",") else dataUrl
        val bytes = Base64.decode(base64Part, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}

@Composable
fun ProfileScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    referencePitchHz: Float,
    onReferencePitchChange: (Float) -> Unit,
    skillLevel: SkillLevel = SkillLevel.BEGINNER,
    onSkillLevelChange: (SkillLevel) -> Unit = {},
    onOpenVault: () -> Unit,
    onSignOut: () -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val isGuest = remember { SessionManager.isGuest(context) }
    val email = remember { SessionManager.getUserEmail(context) ?: "Guest Musician" }
    var displayName by remember {
        mutableStateOf(
            if (isGuest) "Guest Musician"
            else email.substringBefore("@").replaceFirstChar { it.uppercase() }
        )
    }
    var streakCount by remember { mutableIntStateOf(1) }
    var lastStreakDate by remember { mutableStateOf<String?>(null) }
    var riffCount by remember { mutableIntStateOf(0) }
    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    val checkedInToday = lastStreakDate == todayIso
    val nextMilestone = remember(streakCount) {
        listOf(3, 7, 14, 30, 60, 100).firstOrNull { streakCount < it } ?: 100
    }
    val milestonePct = remember(streakCount, nextMilestone) {
        ((streakCount.toFloat() / nextMilestone.toFloat()) * 100f).toInt().coerceIn(0, 100)
    }
    var photoUrl by remember {
        mutableStateOf(
            if (isGuest) {
                context.getSharedPreferences(GUEST_PHOTO_PREF, Context.MODE_PRIVATE)
                    .getString(GUEST_PHOTO_KEY, null)
            } else null
        )
    }
    var isUpdatingPhoto by remember { mutableStateOf(false) }
    var preciseNeedle by remember { mutableStateOf(true) }
    var hapticFeedback by remember { mutableStateOf(true) }
    var editNameOpen by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }

    val avatarBitmap = remember(photoUrl) { decodeDataUrlToImageBitmap(photoUrl) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isUpdatingPhoto = true
        scope.launch {
            val encoded = withContext(Dispatchers.IO) {
                encodeUriTo160JpegDataUrl(context, uri)
            }
            if (encoded != null) {
                photoUrl = encoded
                if (isGuest) {
                    context.getSharedPreferences(GUEST_PHOTO_PREF, Context.MODE_PRIVATE)
                        .edit()
                        .putString(GUEST_PHOTO_KEY, encoded)
                        .apply()
                } else {
                    ProfileRepository.savePhotoUrl(email, encoded)
                }
            }
            isUpdatingPhoto = false
        }
    }

    LaunchedEffect(email, isGuest) {
        if (!isGuest) {
            ProfileRepository.fetchProfile(email)?.let { prof ->
                if (prof.display_name.isNotBlank()) displayName = prof.display_name
                streakCount = prof.streak_count
                lastStreakDate = prof.last_streak_date
                photoUrl = prof.photoUrl
            }
            riffCount = VaultRepository.fetchRiffs(email).size
        } else {
            riffCount = VaultRepository.fetchRiffs("guest").size
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Profile",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = colors.textPrimary
                )
                LiquidGlassPill(
                    selected = !isGuest,
                    activeColor = colors.emerald.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isGuest) Icons.Default.CloudOff else Icons.Default.Cloud,
                            contentDescription = null,
                            tint = if (isGuest) colors.amber else colors.emerald,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isGuest) "Offline Guest" else "Cloud Synced",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (isGuest) colors.amber else colors.emerald
                        )
                    }
                }
            }

            LiquidGlassPill(
                selected = true,
                activeColor = colors.amberSoft
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = null,
                        tint = colors.amber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$streakCount Day Streak",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.amber
                    )
                }
            }
        }

        // Musician Identity Card with Interactive 84.dp Avatar + Camera Badge
        LiquidGlassCard(cornerRadius = 26.dp, elevated = true, contentPadding = 18.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .pressScale(enabled = !isUpdatingPhoto, haptic = true) {
                                imagePickerLauncher.launch("image/*")
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .clip(CircleShape)
                                .background(colors.amberSoft)
                                .border(1.8.dp, colors.amber.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = displayName.firstOrNull()?.uppercase() ?: "M",
                                    fontFamily = ChangaOneFontFamily,
                                    fontSize = 32.sp,
                                    color = colors.amber
                                )
                            }
                        }

                        // Liquid Glass Camera / Edit Badge Overlay
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (colors.isDark) Color(0xFF1E1E24) else Color.White)
                                .border(1.dp, colors.amber.copy(alpha = 0.7f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Change profile photo",
                                tint = colors.amber,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = displayName,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = email,
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                        if (!photoUrl.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .clickable(enabled = !isUpdatingPhoto) {
                                        photoUrl = null
                                        if (isGuest) {
                                            context.getSharedPreferences(GUEST_PHOTO_PREF, Context.MODE_PRIVATE)
                                                .edit()
                                                .remove(GUEST_PHOTO_KEY)
                                                .apply()
                                        } else {
                                            scope.launch { ProfileRepository.savePhotoUrl(email, null) }
                                        }
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.terracotta,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Remove Photo",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    color = colors.terracotta
                                )
                            }
                        }
                    }
                }

                if (!isGuest) {
                    IconButton(onClick = {
                        draftName = displayName
                        editNameOpen = true
                    }) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit display name",
                            tint = colors.amber
                        )
                    }
                }
            }
        }

        // Audio & Tuner Defaults Card (matching ProfilePage.tsx)
        LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "AUDIO & TUNER DEFAULTS",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.1.sp,
                    color = colors.textMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Default A4 Reference",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = colors.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(432, 440, 444).forEach { hz ->
                            val active = referencePitchHz.toInt() == hz
                            LiquidGlassPill(
                                selected = active,
                                activeColor = colors.amber,
                                onClick = { onReferencePitchChange(hz.toFloat()) }
                            ) {
                                Text(
                                    text = "$hz",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (active) Color(0xFF09090B) else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Precision Tuner Needle (±2¢)",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = colors.textPrimary
                    )
                    Switch(
                        checked = preciseNeedle,
                        onCheckedChange = { preciseNeedle = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.emerald,
                            uncheckedThumbColor = colors.textMuted,
                            uncheckedTrackColor = colors.innerWell
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Haptic & Tone Feedback",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = colors.textPrimary
                    )
                    Switch(
                        checked = hapticFeedback,
                        onCheckedChange = { hapticFeedback = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.amber,
                            uncheckedThumbColor = colors.textMuted,
                            uncheckedTrackColor = colors.innerWell
                        )
                    )
                }

                // Playing Level Selector (Beginner / Intermediate / Professional)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Playing Level",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = skillLevel.label,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = colors.amber
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SkillLevel.entries.forEach { lvl ->
                            val active = skillLevel == lvl
                            LiquidGlassPill(
                                selected = active,
                                activeColor = colors.amber,
                                onClick = { onSkillLevelChange(lvl) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lvl.label,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        color = if (active) Color(0xFF09090B) else colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Daily Practice Streak & Trophy Milestone Card
        LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Daily Practice Streak",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = colors.textPrimary
                            )
                            LiquidGlassPill(selected = true, activeColor = colors.amberSoft) {
                                Text(
                                    text = "$streakCount DAYS",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = colors.amber,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "Next trophy milestone: $nextMilestone days",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    }

                    LiquidGlassPill(
                        selected = true,
                        activeColor = if (checkedInToday) colors.emerald.copy(alpha = 0.16f) else colors.amber,
                        onClick = {
                            if (!checkedInToday) {
                                val nextCount = streakCount + 1
                                streakCount = nextCount
                                lastStreakDate = todayIso
                                if (!isGuest) {
                                    scope.launch {
                                        ProfileRepository.saveStreak(email, nextCount, todayIso, displayName)
                                    }
                                }
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (checkedInToday) colors.emerald else Color(0xFF09090B),
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (checkedInToday) "Checked In" else "Check In",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = if (checkedInToday) colors.emerald else Color(0xFF09090B)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = colors.amber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$streakCount / $nextMilestone Days",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = colors.textSecondary
                        )
                    }
                    Text(
                        text = "$milestonePct%",
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = colors.amber
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(colors.innerWell)
                        .border(1.dp, colors.borderHairline, CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(milestonePct / 100f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(colors.amber)
                    )
                }
            }
        }

        // Open Riff Vault Prominent Liquid Glass Card
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(haptic = true, onClick = onOpenVault),
            cornerRadius = 24.dp,
            elevated = true,
            contentPadding = 16.dp
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.amberSoft)
                            .border(1.dp, colors.amber.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            tint = colors.amber,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Open Riff Vault",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 16.sp,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "$riffCount saved chord progressions & riffs",
                            fontFamily = PlusJakartaFontFamily,
                            fontSize = 12.sp,
                            color = colors.textMuted
                        )
                    }
                }

                LiquidGlassPill(selected = true, activeColor = colors.amber) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open Riff Vault",
                            tint = Color(0xFF09090B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Appearance & Scenic Theme Switch
        LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Studio Appearance",
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (isDarkTheme) "Pitch-Obsidian Liquid Glass" else "Frosted Pearl Liquid Glass",
                        fontFamily = PlusJakartaFontFamily,
                        fontSize = 12.sp,
                        color = colors.textMuted
                    )
                }

                ScenicThemeSwitch(
                    isDark = isDarkTheme,
                    onToggle = onToggleTheme
                )
            }
        }

        // Reference Pitch Preference
        LiquidGlassCard(cornerRadius = 24.dp, contentPadding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "CONCERT PITCH CALIBRATION",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 0.8.sp,
                    color = colors.textMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(432, 436, 440, 442, 444).forEach { hz ->
                        val active = referencePitchHz.toInt() == hz
                        LiquidGlassPill(
                            selected = active,
                            activeColor = colors.amber,
                            onClick = { onReferencePitchChange(hz.toFloat()) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$hz Hz",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (active) Color(0xFF09090B) else colors.textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sign Out / Sign In CTA
        Button(
            onClick = {
                if (!isGuest) AuthRepository.signOut()
                SessionManager.clearSession(context)
                onSignOut()
            },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isGuest) colors.amber else colors.terracotta,
                contentColor = if (isGuest) Color(0xFF09090B) else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(
                imageVector = if (isGuest) Icons.AutoMirrored.Filled.Login else Icons.AutoMirrored.Filled.Logout,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isGuest) "Sign In to Sync Cloud" else "Sign Out",
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }

    if (editNameOpen) {
        val nameVal = InputValidator.validateDisplayName(draftName)
        AlertDialog(
            onDismissRequest = { editNameOpen = false },
            containerColor = if (colors.isDark) Color(0xFF18181C) else Color.White,
            title = {
                Text(
                    text = "Update Display Name",
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it.take(InputValidator.DISPLAY_NAME_MAX) },
                    isError = draftName.isNotEmpty() && !nameVal.valid,
                    supportingText = if (draftName.isNotEmpty() && nameVal.error != null) {
                        { Text(nameVal.error, color = colors.terracotta, fontSize = 11.sp) }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = nameVal.valid,
                    onClick = {
                        if (nameVal.valid) {
                            displayName = nameVal.cleaned
                            editNameOpen = false
                            scope.launch { ProfileRepository.saveDisplayName(email, nameVal.cleaned) }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.amber,
                        contentColor = Color(0xFF09090B)
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editNameOpen = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            }
        )
    }
}
