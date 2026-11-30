package com.smamove.melodysync

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(onLoginSuccess: () -> Unit) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val prefs = remember {
        context.getSharedPreferences("melody_sync_user_prefs", Context.MODE_PRIVATE)
    }

    var savedThemeMode by remember {
        mutableStateOf(prefs.getString("app_theme_mode", "system") ?: "system")
    }

    DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { sharedPrefs, key ->
            if (key == "app_theme_mode" || key == null) {
                savedThemeMode = sharedPrefs.getString("app_theme_mode", "system") ?: "system"
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    val isDark = when (savedThemeMode) {
        "dark" -> true
        "light" -> false
        else -> systemDark
    }

    var isSignUpMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Non-consuming global touch state for 3D universe parallax & ripples
    var touchNormalized by remember { mutableStateOf(Offset(0.5f, 0.45f)) }
    var isTouching by remember { mutableStateOf(false) }
    var rippleTrigger by remember { mutableIntStateOf(0) }
    var rippleOrigin by remember { mutableStateOf(Offset(0.5f, 0.45f)) }

    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val cardFill = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0F1526).copy(alpha = 0.72f),
                Color(0xFF0A0E1B).copy(alpha = 0.66f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.76f),
                Color.White.copy(alpha = 0.62f)
            )
        )
    }

    val glassBorderBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF7DD3FC).copy(alpha = 0.32f),
                Color.White.copy(alpha = 0.08f),
                Color(0xFFC084FC).copy(alpha = 0.28f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFF94A3B8).copy(alpha = 0.25f),
                Color.White.copy(alpha = 0.80f)
            )
        )
    }

    val primaryTextColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val secondaryTextColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
    val mutedTextColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    val fieldBgColor = if (isDark) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.64f)
    val fieldBorderColor = if (isDark) Color.White.copy(alpha = 0.18f) else Color(0xFF0F172A).copy(alpha = 0.14f)
    val focusBorderColor = if (isDark) Color(0xFF7DD3FC) else Color(0xFF2563EB)

    val ctaButtonBg = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val ctaButtonText = if (isDark) Color(0xFF0F172A) else Color.White

    val floatTransition = rememberInfiniteTransition(label = "loginTunaFloat")
    val rawBobY by floatTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rawBobY"
    )
    val floatingOffsetY by animateDpAsState(
        targetValue = rawBobY.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "floatingOffsetY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        if (change != null) {
                            val nx = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            touchNormalized = Offset(nx, ny)
                            isTouching = change.pressed
                            if (event.type == PointerEventType.Press) {
                                rippleOrigin = Offset(nx, ny)
                                rippleTrigger++
                            }
                        }
                    }
                }
            }
    ) {
        CosmicUniverseCanvas(
            isDarkTheme = isDark,
            touchNormalized = touchNormalized,
            isTouching = isTouching,
            rippleTrigger = rippleTrigger,
            rippleOrigin = rippleOrigin
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(28.dp),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f)
                    )
                    .clip(RoundedCornerShape(28.dp))
                    .background(cardFill)
                    .border(1.dp, glassBorderBrush, RoundedCornerShape(28.dp))
                    .padding(horizontal = 22.dp, vertical = 24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .offset(y = floatingOffsetY)
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDark) Color.White.copy(alpha = 0.08f)
                                else Color.White.copy(alpha = 0.80f)
                            )
                            .border(1.dp, glassBorderBrush, CircleShape)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.tuna_bot),
                            contentDescription = "Tuna",
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = if (isSignUpMode) "Welcome to MelodySync" else "Welcome",
                        color = primaryTextColor,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = if (isSignUpMode) {
                            "Create your studio account to sync riffs & sessions"
                        } else {
                            "Sign in to access your tuner, chords & riff vault"
                        },
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf("Sign In" to false, "Sign Up" to true).forEach { (label, mode) ->
                            val selected = isSignUpMode == mode
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        triggerCrispAppleHaptic(context)
                                        isSignUpMode = mode
                                        errorMessage = null
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) primaryTextColor else mutedTextColor,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.5.sp,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(2.dp)
                                        .background(
                                            if (selected) primaryTextColor
                                            else primaryTextColor.copy(alpha = 0.12f)
                                        )
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Email",
                            color = secondaryTextColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                errorMessage = null
                            },
                            placeholder = {
                                Text(
                                    text = "you@example.com",
                                    color = mutedTextColor,
                                    fontSize = 14.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = focusBorderColor,
                                unfocusedBorderColor = fieldBorderColor,
                                focusedTextColor = primaryTextColor,
                                unfocusedTextColor = primaryTextColor,
                                cursorColor = primaryTextColor,
                                focusedContainerColor = fieldBgColor,
                                unfocusedContainerColor = fieldBgColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Password",
                            color = secondaryTextColor,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                errorMessage = null
                            },
                            placeholder = {
                                Text(
                                    text = "Enter your password",
                                    color = mutedTextColor,
                                    fontSize = 14.sp
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = secondaryTextColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            },
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = "Toggle Password",
                                        tint = secondaryTextColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = focusBorderColor,
                                unfocusedBorderColor = fieldBorderColor,
                                focusedTextColor = primaryTextColor,
                                unfocusedTextColor = primaryTextColor,
                                cursorColor = primaryTextColor,
                                focusedContainerColor = fieldBgColor,
                                unfocusedContainerColor = fieldBgColor
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = errorMessage ?: "",
                            color = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    val btnScale by animateFloatAsState(
                        targetValue = if (isLoading) 0.97f else 1f,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "btnScale"
                    )

                    Button(
                        onClick = {
                            val cleanEmail = email.trim()
                            if (cleanEmail.isBlank() || password.isBlank()) {
                                errorMessage = "Please enter both email and password."
                                return@Button
                            }
                            if (password.length < 4) {
                                errorMessage = "Password must be at least 4 characters."
                                return@Button
                            }

                            triggerCrispAppleHaptic(context, isHeavy = true)
                            isLoading = true
                            errorMessage = null

                            coroutineScope.launch {
                                val success = if (isSignUpMode) {
                                    AuthRepository.signUp(cleanEmail, password)
                                } else {
                                    AuthRepository.signIn(cleanEmail, password)
                                }
                                isLoading = false

                                if (success) {
                                    SessionManager.saveUserSession(context, cleanEmail)
                                    Toast.makeText(
                                        context,
                                        if (isSignUpMode) "Account created & synced!" else "Welcome back!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    onLoginSuccess()
                                } else {
                                    errorMessage = if (isSignUpMode) {
                                        "Could not create account. Email may already exist."
                                    } else {
                                        "Invalid credentials. Try again or switch to Sign Up."
                                    }
                                }
                            }
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ctaButtonBg,
                            contentColor = ctaButtonText
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .scale(btnScale)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = ctaButtonText,
                                strokeWidth = 2.4.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            AnimatedContent(targetState = isSignUpMode, label = "ctaText") { signUp ->
                                Text(
                                    text = if (signUp) "Create Account & Sync" else "Sign In to Studio",
                                    color = ctaButtonText,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (isSignUpMode) "Already have an account?" else "Don't have an account?",
                            color = mutedTextColor,
                            fontSize = 12.5.sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isSignUpMode) "Sign in" else "Sign up",
                            color = primaryTextColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                triggerCrispAppleHaptic(context)
                                isSignUpMode = !isSignUpMode
                                errorMessage = null
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            TextButton(
                onClick = {
                    triggerCrispAppleHaptic(context)
                    SessionManager.saveGuestSession(context)
                    onLoginSuccess()
                },
                enabled = !isLoading
            ) {
                Text(
                    text = "Continue as Guest (Offline Mode)",
                    color = secondaryTextColor,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp
                )
            }
        }
    }
}