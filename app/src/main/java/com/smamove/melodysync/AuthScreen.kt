package com.smamove.melodysync

import android.util.Patterns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private enum class AuthMode { SIGN_IN, SIGN_UP, RESET }

@Composable
fun AuthScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val colors = LocalMelodySyncColors.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var mode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var resetMessage by remember { mutableStateOf<String?>(null) }

    val infiniteTransition = rememberInfiniteTransition(label = "auth_tuna")
    val tunaFloatY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tuna_float_y"
    )
    val tunaTilt by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tuna_tilt"
    )

    fun submitAuth() {
        focusManager.clearFocus()
        val emailRes = InputValidator.validateEmail(email)
        val cleanEmail = emailRes.cleaned
        errorMessage = null
        resetMessage = null

        if (!emailRes.valid) {
            errorMessage = emailRes.error
            return
        }

        if (mode == AuthMode.RESET) {
            isSubmitting = true
            scope.launch {
                try {
                    FirebaseAuth.getInstance().sendPasswordResetEmail(cleanEmail).await()
                    resetMessage = "Password reset link sent to $cleanEmail."
                } catch (e: Exception) {
                    errorMessage = e.localizedMessage ?: "Unable to send reset email."
                } finally {
                    isSubmitting = false
                }
            }
            return
        }

        if (mode == AuthMode.SIGN_UP && displayName.trim().isNotEmpty()) {
            val nameRes = InputValidator.validateDisplayName(displayName)
            if (!nameRes.valid) {
                errorMessage = nameRes.error
                return
            }
        }
        val passRes = InputValidator.validatePassword(password)
        if (!passRes.valid) {
            errorMessage = passRes.error
            return
        }

        isSubmitting = true
        scope.launch {
            try {
                val ok = if (mode == AuthMode.SIGN_UP) {
                    AuthRepository.signUp(cleanEmail, password)
                } else {
                    AuthRepository.signIn(cleanEmail, password)
                }
                if (ok) {
                    val resolvedName = displayName.trim().ifBlank {
                        cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
                    }
                    if (mode == AuthMode.SIGN_UP) {
                        ProfileRepository.saveDisplayName(cleanEmail, resolvedName)
                    }
                    SessionManager.saveUserSession(context, cleanEmail)
                    onAuthenticated()
                } else {
                    errorMessage = if (mode == AuthMode.SIGN_UP) {
                        "Could not create account. Email may already be in use."
                    } else {
                        "Invalid email or password."
                    }
                }
            } catch (e: Exception) {
                errorMessage = e.localizedMessage ?: "Authentication failed."
            } finally {
                isSubmitting = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
            .imePadding()
    ) {
        // 70%-Transparent Interactive Ambient Canvas
        CosmicUniverseCanvas(interactive = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Minimal Top Bar: MelodySync Logo Pill + Scenic Light/Dark Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassPill(
                    modifier = Modifier.padding(0.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.tuna_bot),
                            contentDescription = "MelodySync",
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "MelodySync",
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = colors.textPrimary
                        )
                    }
                }

                ScenicThemeSwitch(
                    isDark = isDarkTheme,
                    onToggle = onToggleTheme,
                    compact = true
                )
            }

            // Centered Zero-Scroll Liquid Glass Auth Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    cornerRadius = 30.dp,
                    elevated = true,
                    contentPadding = 22.dp
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Borderless 68dp Floating Tuna Bot + Heading
                        Image(
                            painter = painterResource(R.drawable.tuna_bot),
                            contentDescription = "Tuna Bot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(68.dp)
                                .graphicsLayer {
                                    translationY = tunaFloatY
                                    rotationZ = tunaTilt
                                }
                        )

                        Text(
                            text = when (mode) {
                                AuthMode.SIGN_IN -> "Welcome Back"
                                AuthMode.SIGN_UP -> "Create Account"
                                AuthMode.RESET -> "Reset Password"
                            },
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            color = colors.textPrimary
                        )

                        // Animated Sign In / Create Account Pill Switcher
                        if (mode != AuthMode.RESET) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.innerWell)
                                    .border(1.dp, colors.borderHairline, RoundedCornerShape(16.dp))
                                    .padding(4.dp)
                            ) {
                                val tabWidth = maxWidth / 2
                                val capsuleOffset by animateDpAsState(
                                    targetValue = if (mode == AuthMode.SIGN_IN) 0.dp else tabWidth,
                                    animationSpec = spring<Dp>(dampingRatio = 0.75f, stiffness = 340f),
                                    label = "auth_tab_capsule"
                                )
                                Box(
                                    modifier = Modifier
                                        .offset(x = capsuleOffset)
                                        .width(tabWidth)
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (colors.isDark) colors.amber else Color(0xFF14171F))
                                )
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    listOf(
                                        AuthMode.SIGN_IN to "Sign In",
                                        AuthMode.SIGN_UP to "Create Account"
                                    ).forEach { (tabMode, label) ->
                                        val active = mode == tabMode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    mode = tabMode
                                                    errorMessage = null
                                                    resetMessage = null
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                fontFamily = PlusJakartaFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                color = if (active) {
                                                    if (colors.isDark) Color(0xFF09090B) else Color.White
                                                } else {
                                                    colors.textSecondary
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        mode = AuthMode.SIGN_IN
                                        errorMessage = null
                                        resetMessage = null
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    tint = colors.amber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Back to Sign In",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = colors.amber
                                )
                            }
                        }

                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = colors.innerWell,
                            unfocusedContainerColor = colors.innerWell,
                            focusedBorderColor = colors.amber,
                            unfocusedBorderColor = colors.borderHairline,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedPlaceholderColor = colors.textMuted,
                            unfocusedPlaceholderColor = colors.textMuted,
                            cursorColor = colors.amber
                        )

                        // Display Name (Sign Up only)
                        AnimatedVisibility(
                            visible = mode == AuthMode.SIGN_UP,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                placeholder = { Text("Display Name", fontSize = 14.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Email
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            placeholder = { Text("Email address", fontSize = 14.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = if (mode == AuthMode.RESET) ImeAction.Done else ImeAction.Next
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (mode == AuthMode.RESET) submitAuth() }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Password
                        if (mode != AuthMode.RESET) {
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                placeholder = { Text("Password", fontSize = 14.sp) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Toggle password visibility",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = { submitAuth() }),
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (mode == AuthMode.SIGN_IN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "Forgot Password?",
                                    fontFamily = PlusJakartaFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp,
                                    color = colors.amber,
                                    modifier = Modifier.clickable {
                                        mode = AuthMode.RESET
                                        errorMessage = null
                                        resetMessage = null
                                    }
                                )
                            }
                        }

                        if (errorMessage != null) {
                            Text(
                                text = errorMessage!!,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                color = colors.terracotta,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (resetMessage != null) {
                            Text(
                                text = resetMessage!!,
                                fontFamily = PlusJakartaFontFamily,
                                fontSize = 12.sp,
                                color = colors.emerald,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Primary CTA
                        Button(
                            onClick = { submitAuth() },
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.ctaBg,
                                contentColor = colors.ctaText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    color = colors.ctaText,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = when (mode) {
                                            AuthMode.SIGN_IN -> "Sign In"
                                            AuthMode.SIGN_UP -> "Create Account"
                                            AuthMode.RESET -> "Send Reset Link"
                                        },
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Continue as Guest
                        TextButton(
                            onClick = {
                                SessionManager.saveGuestSession(context)
                                onAuthenticated()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Continue as Guest",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}
