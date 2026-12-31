package com.nanobot.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import com.nanobot.AppContainer
import com.nanobot.data.UserEntity
import com.nanobot.ui.Routes
import com.nanobot.ui.anim.glowPulseAlpha
import com.nanobot.ui.anim.nanoShimmerBrush
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoGlowBrush
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim

/**
 * Animated "Nano Bot" hero shown at the top of the auth screens:
 * the logo floats gently and scales in on first composition, and the glow
 * line underneath pulses.
 */
@Composable
internal fun NanoWordmark() {
    val floatTransition = rememberInfiniteTransition(label = "float")
    val floatY by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(tween(2400), RepeatMode.Reverse),
        label = "floatY"
    )
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(650)) + scaleIn(tween(650), initialScale = 0.6f)
        ) {
            AsyncImage(
                model = "file:///android_asset/logo.png",
                contentDescription = "Nano Bot logo",
                modifier = Modifier
                    .size(92.dp)
                    .graphicsLayer { translationY = floatY }
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Nano Bot",
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = NanoPrimaryGlow
        )
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 4.dp)
                .alpha(glowPulseAlpha())
                .background(NanoGlowBrush, RoundedCornerShape(2.dp))
        )
    }
}

/** Routes a freshly signed-in user to the right next screen (no OTP anymore). */
internal fun routeAfterAuth(user: UserEntity, nav: NavHostController) {
    if (user.orgName.isBlank()) {
        nav.navigate(Routes.ORG)
    } else {
        nav.navigate(Routes.HOME) { popUpTo(Routes.LOGIN) { inclusive = true } }
    }
}

@Composable
fun LoginScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()

    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    // Local Google sign-in dialog state.
    var showGoogleDialog by remember { mutableStateOf(false) }
    var googleEmail by remember { mutableStateOf("") }
    var googleUsername by remember { mutableStateOf("") }
    var googleError by remember { mutableStateOf<String?>(null) }
    var googleBusy by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(nanoShimmerBrush()),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            NanoWordmark()

            Spacer(Modifier.height(14.dp))
            Text(
                text = "Your bots. Your device. No cloud.",
                fontSize = 14.sp,
                color = NanoTextDim
            )

            Spacer(Modifier.height(34.dp))

            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = { Text("Username or email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NanoPrimary,
                    unfocusedBorderColor = NanoBorder,
                    focusedLabelColor = NanoPrimaryGlow,
                    unfocusedLabelColor = NanoTextDim,
                    focusedTextColor = NanoText,
                    unfocusedTextColor = NanoText,
                    cursorColor = NanoPrimary,
                    focusedContainerColor = NanoSurfaceHigh,
                    unfocusedContainerColor = NanoSurfaceHigh
                )
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NanoPrimary,
                    unfocusedBorderColor = NanoBorder,
                    focusedLabelColor = NanoPrimaryGlow,
                    unfocusedLabelColor = NanoTextDim,
                    focusedTextColor = NanoText,
                    unfocusedTextColor = NanoText,
                    cursorColor = NanoPrimary,
                    focusedContainerColor = NanoSurfaceHigh,
                    unfocusedContainerColor = NanoSurfaceHigh
                )
            )

            error?.let { msg ->
                Spacer(Modifier.height(10.dp))
                Text(text = msg, color = NanoDanger, fontSize = 13.sp)
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    error = null
                    busy = true
                    scope.launch {
                        val r = container.auth.login(identifier, password)
                        busy = false
                        r.onSuccess { user ->
                            routeAfterAuth(user, nav)
                        }.onFailure { e ->
                            error = e.message ?: "Sign in failed."
                        }
                    }
                },
                enabled = !busy && identifier.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NanoPrimary,
                    contentColor = NanoBackground
                )
            ) {
                Text("Sign in", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }

            Spacer(Modifier.height(14.dp))

            OutlinedButton(
                onClick = {
                    googleEmail = ""
                    googleUsername = ""
                    googleError = null
                    showGoogleDialog = true
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NanoPrimaryGlow)
            ) {
                Text("Sign in with Google", fontSize = 15.sp)
            }

            Spacer(Modifier.height(24.dp))

            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("New here?", color = NanoTextDim, fontSize = 14.sp)
                TextButton(onClick = { nav.navigate(Routes.SIGNUP) }) {
                    Text("Sign up", color = NanoPrimaryGlow, fontSize = 14.sp)
                }
            }
        }
    }

    if (showGoogleDialog) {
        AlertDialog(
            onDismissRequest = { showGoogleDialog = false },
            title = { Text("Sign in with Google", color = NanoText) },
            text = {
                Column {
                    Text(
                        text = "Local Google sign-in — this device-only build creates your " +
                            "account on-device. Add a real OAuth client ID to enable the " +
                            "Google flow (see README).",
                        fontSize = 13.sp,
                        color = NanoTextDim
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = googleEmail,
                        onValueChange = { googleEmail = it },
                        label = { Text("Google email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NanoPrimary,
                            unfocusedBorderColor = NanoBorder,
                            focusedLabelColor = NanoPrimaryGlow,
                            unfocusedLabelColor = NanoTextDim,
                            focusedTextColor = NanoText,
                            unfocusedTextColor = NanoText,
                            cursorColor = NanoPrimary,
                            focusedContainerColor = NanoSurfaceHigh,
                            unfocusedContainerColor = NanoSurfaceHigh
                        )
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = googleUsername,
                        onValueChange = { googleUsername = it },
                        label = { Text("Username") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NanoPrimary,
                            unfocusedBorderColor = NanoBorder,
                            focusedLabelColor = NanoPrimaryGlow,
                            unfocusedLabelColor = NanoTextDim,
                            focusedTextColor = NanoText,
                            unfocusedTextColor = NanoText,
                            cursorColor = NanoPrimary,
                            focusedContainerColor = NanoSurfaceHigh,
                            unfocusedContainerColor = NanoSurfaceHigh
                        )
                    )
                    googleError?.let { msg ->
                        Spacer(Modifier.height(10.dp))
                        Text(text = msg, color = NanoDanger, fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        googleError = null
                        googleBusy = true
                        scope.launch {
                            val r = container.auth.loginWithGoogle(googleEmail, googleUsername)
                            googleBusy = false
                            r.onSuccess { user ->
                                showGoogleDialog = false
                                routeAfterAuth(user, nav)
                            }.onFailure { e ->
                                googleError = e.message ?: "Google sign-in failed."
                            }
                        }
                    },
                    enabled = !googleBusy && googleEmail.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NanoPrimary,
                        contentColor = NanoBackground
                    )
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGoogleDialog = false }) {
                    Text("Cancel", color = NanoTextDim)
                }
            },
            containerColor = NanoSurfaceHigh
        )
    }
}
