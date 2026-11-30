package com.smamove.melodysync

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.util.UUID

data class RiffIdea(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val tuning: String,
    val progression: String,
    val tempoBpm: Int,
    val keySignature: String,
    val notes: String,
    val dateCreated: String
)

val tuningPresets = listOf(
    "Standard E (E-A-D-G-B-E)",
    "Drop D (D-A-D-G-B-E)",
    "DADGAD",
    "Half Step Down (Eb-Ab-Db-Gb-Bb-Eb)",
    "Open D (D-A-D-F#-A-D)",
    "Open G (D-G-D-G-B-D)"
)

private val vaultBouncySpring = spring<Float>(
    dampingRatio = Spring.DampingRatioMediumBouncy,
    stiffness = Spring.StiffnessMediumLow
)

@Composable
fun VaultScreen() {
    val context = LocalContext.current
    val currentUserEmail = remember { SessionManager.getUserEmail(context) ?: "" }
    val isGuest = remember { SessionManager.isGuest(context) }

    val isDarkTheme = MaterialTheme.colorScheme.background.red +
            MaterialTheme.colorScheme.background.green +
            MaterialTheme.colorScheme.background.blue < 1.2f

    val canvasBg = if (isDarkTheme) StudioPalette.DarkCanvas else StudioPalette.LightCanvas
    val cardSurface = if (isDarkTheme) StudioPalette.DarkSurface else StudioPalette.LightSurface
    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val secondaryText = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary
    val mutedText = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)
    val ctaBg = if (isDarkTheme) StudioPalette.DarkCtaBg else StudioPalette.LightCtaBg
    val ctaText = if (isDarkTheme) StudioPalette.DarkCtaText else StudioPalette.LightCtaText
    val accentAmber = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val accentAmberSoft = if (isDarkTheme) StudioPalette.AccentAmberSoft else Color(0xFFFFF3D6)
    val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.08f)
    val spotlightTop = if (isDarkTheme) Color(0xFF291D0A).copy(alpha = 0.45f) else Color(0xFFFFF4D6).copy(alpha = 0.65f)

    val riffList = remember { mutableStateListOf<RiffIdea>() }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val fabInteraction = remember { MutableInteractionSource() }
    val isFabPressed by fabInteraction.collectIsPressedAsState()
    val fabScale by animateFloatAsState(
        targetValue = if (isFabPressed) 0.88f else 1f,
        animationSpec = vaultBouncySpring,
        label = "vaultFabScale"
    )

    suspend fun loadUserRiffs() {
        isLoading = true
        riffList.clear()
        if (!isGuest && currentUserEmail.isNotBlank()) {
            val userRiffs = VaultRepository.fetchRiffs(currentUserEmail)
            riffList.addAll(userRiffs)
        }
        isLoading = false
    }

    LaunchedEffect(currentUserEmail) {
        loadUserRiffs()
    }

    val filteredRiffs = remember(searchQuery, riffList.toList()) {
        if (searchQuery.isBlank()) {
            riffList.toList()
        } else {
            riffList.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                        it.progression.contains(searchQuery, ignoreCase = true) ||
                        it.tuning.contains(searchQuery, ignoreCase = true) ||
                        it.notes.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        containerColor = canvasBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    triggerCrispAppleHaptic(context)
                    showAddDialog = true
                },
                interactionSource = fabInteraction,
                shape = CircleShape,
                containerColor = ctaBg,
                contentColor = ctaText,
                modifier = Modifier.scale(fabScale)
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Add Riff Idea")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(canvasBg)
                .padding(innerPadding)
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(280.dp)) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(spotlightTop, Color.Transparent),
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
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Musician Riff Vault",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = primaryText
                        )
                        Text(
                            text = if (isGuest) "Guest mode (sign in for cloud sync)" else "Private vault for $currentUserEmail",
                            fontSize = 12.5.sp,
                            color = secondaryText
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = accentAmberSoft,
                        border = BorderStroke(1.dp, accentAmber.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${riffList.size} Saved",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accentAmber
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = "Search riff ideas, chords, or notes...",
                            color = mutedText,
                            fontSize = 14.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Riffs",
                            tint = secondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentAmber,
                        unfocusedBorderColor = rimColor,
                        focusedTextColor = primaryText,
                        unfocusedTextColor = primaryText,
                        cursorColor = accentAmber,
                        focusedContainerColor = cardSurface,
                        unfocusedContainerColor = cardSurface
                    )
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (isLoading) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = accentAmber)
                    }
                } else if (filteredRiffs.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.MusicNote,
                                contentDescription = null,
                                tint = mutedText,
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "No Saved Riffs Yet",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = primaryText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap the + button below to save your first progression.",
                                fontSize = 13.sp,
                                color = secondaryText
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filteredRiffs, key = { it.id }) { riff ->
                            RiffIdeaCard(
                                riff = riff,
                                isDarkTheme = isDarkTheme,
                                onCopyProgression = {
                                    clipboardManager.setText(AnnotatedString(riff.progression))
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar("Copied '${riff.progression}' to clipboard")
                                    }
                                },
                                onDelete = {
                                    coroutineScope.launch {
                                        if (!isGuest && currentUserEmail.isNotBlank()) {
                                            VaultRepository.deleteRiff(riff.id, currentUserEmail)
                                        }
                                        riffList.remove(riff)
                                        snackbarHostState.showSnackbar("Deleted '${riff.title}'")
                                    }
                                },
                                modifier = Modifier.animateItem(
                                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    placementSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    fadeOutSpec = spring(stiffness = Spring.StiffnessMedium)
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        NewRiffDialog(
            isDarkTheme = isDarkTheme,
            onDismiss = { showAddDialog = false },
            onSave = { newRiff ->
                showAddDialog = false
                coroutineScope.launch {
                    if (isGuest || currentUserEmail.isBlank()) {
                        riffList.add(0, newRiff)
                        snackbarHostState.showSnackbar("Saved locally (sign in to sync across devices)")
                    } else {
                        val savedRiff = VaultRepository.insertRiff(newRiff, currentUserEmail)
                        if (savedRiff != null) {
                            loadUserRiffs()
                            snackbarHostState.showSnackbar("Saved '${savedRiff.title}' to your account")
                        } else {
                            snackbarHostState.showSnackbar("Failed to sync riff—check internet connection")
                        }
                    }
                }
            }
        )
    }
}

@Composable
fun RiffIdeaCard(
    riff: RiffIdea,
    isDarkTheme: Boolean = true,
    onCopyProgression: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    val elevatedSurface = if (isDarkTheme) StudioPalette.DarkSurfaceElevated else StudioPalette.LightSurfaceElevated
    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val secondaryText = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary
    val mutedText = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)
    val accentAmber = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val accentLive = if (isDarkTheme) StudioPalette.AccentLiveGreen else Color(0xFF16A34A)
    val accentError = if (isDarkTheme) StudioPalette.AccentError else Color(0xFFDC2626)
    val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .studioCardSurface(isDark = isDarkTheme, cornerRadius = 20.dp)
            .studioBouncyClick(pressedScale = 0.98f) { expanded = !expanded }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = riff.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = primaryText,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .size(32.dp)
                            .studioBouncyClick(pressedScale = 0.86f) { onCopyProgression() },
                        shape = CircleShape,
                        color = elevatedSurface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy Progression",
                                tint = primaryText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .size(32.dp)
                            .studioBouncyClick(pressedScale = 0.86f, isHeavyHaptic = true) { onDelete() },
                        shape = CircleShape,
                        color = accentError.copy(alpha = 0.12f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete Riff",
                                tint = accentError,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(elevatedSurface)
                    .border(1.dp, rimColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Text(
                    text = riff.progression,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    color = accentAmber
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = secondaryText
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = riff.tuning.take(12),
                        fontSize = 12.sp,
                        color = secondaryText
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Speed,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = accentAmber
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${riff.tempoBpm} BPM",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = accentLive
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = riff.keySignature,
                        fontSize = 12.sp,
                        color = secondaryText
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkVertically(animationSpec = spring(stiffness = Spring.StiffnessMedium)) + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(rimColor)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Musician Notes",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accentAmber
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = riff.notes,
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp,
                        color = primaryText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Logged: ${riff.dateCreated}",
                        fontSize = 11.5.sp,
                        color = mutedText
                    )
                }
            }
        }
    }
}

@Composable
fun NewRiffDialog(
    isDarkTheme: Boolean = true,
    onDismiss: () -> Unit,
    onSave: (RiffIdea) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedTuning by remember { mutableStateOf(tuningPresets[0]) }
    var progression by remember { mutableStateOf("") }
    var keySignature by remember { mutableStateOf("E Minor") }
    var tempoBpm by remember { mutableStateOf("100") }
    var notes by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val cardSurface = if (isDarkTheme) StudioPalette.DarkSurface else StudioPalette.LightSurface
    val primaryText = if (isDarkTheme) StudioPalette.DarkTextPrimary else StudioPalette.LightTextPrimary
    val secondaryText = if (isDarkTheme) StudioPalette.DarkTextSecondary else StudioPalette.LightTextSecondary
    val mutedText = if (isDarkTheme) StudioPalette.DarkTextMuted else Color(0xFF71717A)
    val ctaBg = if (isDarkTheme) StudioPalette.DarkCtaBg else StudioPalette.LightCtaBg
    val ctaText = if (isDarkTheme) StudioPalette.DarkCtaText else StudioPalette.LightCtaText
    val accentAmber = if (isDarkTheme) StudioPalette.AccentAmber else Color(0xFFD97706)
    val accentError = if (isDarkTheme) StudioPalette.AccentError else Color(0xFFDC2626)
    val rimColor = if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.12f)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accentAmber,
        unfocusedBorderColor = rimColor,
        focusedTextColor = primaryText,
        unfocusedTextColor = primaryText,
        cursorColor = accentAmber,
        focusedLabelColor = accentAmber,
        unfocusedLabelColor = secondaryText
    )

    val scrollState = rememberScrollState()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = cardSurface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "New Riff Idea",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = primaryText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        errorText = null
                    },
                    label = { Text("Riff Title *") },
                    placeholder = { Text("e.g. Midnight Solitude", color = mutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = progression,
                    onValueChange = {
                        progression = it
                        errorText = null
                    },
                    label = { Text("Chord Progression *") },
                    placeholder = { Text("e.g. Am7 - D9 - Gmaj7 - C", color = mutedText) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = keySignature,
                        onValueChange = { keySignature = it },
                        label = { Text("Key") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedTextField(
                        value = tempoBpm,
                        onValueChange = { tempoBpm = it },
                        label = { Text("BPM") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Tuning Preset:",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = secondaryText
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    tuningPresets.take(3).forEach { tuning ->
                        val isSelected = selectedTuning == tuning
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .studioBouncyClick(pressedScale = 0.97f) { selectedTuning = tuning }
                                .padding(vertical = 5.dp, horizontal = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) accentAmber else mutedText.copy(alpha = 0.4f))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = tuning,
                                fontSize = 12.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) primaryText else secondaryText
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Performance Notes / Strumming") },
                    placeholder = { Text("Capo 2nd fret, fingerpick with delay...", color = mutedText) },
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                )

                if (errorText != null) {
                    Text(
                        text = errorText ?: "",
                        color = accentError,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isBlank()) {
                        errorText = "Title cannot be empty."
                        return@Button
                    }
                    if (progression.isBlank()) {
                        errorText = "Progression cannot be empty."
                        return@Button
                    }
                    val bpmVal = tempoBpm.toIntOrNull() ?: 100
                    onSave(
                        RiffIdea(
                            title = title.trim(),
                            tuning = selectedTuning,
                            progression = progression.trim(),
                            tempoBpm = bpmVal,
                            keySignature = keySignature.trim().ifEmpty { "Standard" },
                            notes = notes.trim().ifEmpty { "No extra notes logged." },
                            dateCreated = "Just now"
                        )
                    )
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ctaBg,
                    contentColor = ctaText
                )
            ) {
                Text("Save to Vault", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = secondaryText)
            }
        }
    )
}