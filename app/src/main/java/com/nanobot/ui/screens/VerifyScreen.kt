package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import com.nanobot.AppContainer
import com.nanobot.data.repo.WrongCodeException
import com.nanobot.ui.Routes
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBackgroundBrush
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSuccess
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim

@Composable
fun VerifyScreen(container: AppContainer, nav: NavHostController, userId: Long) {
    val scope = rememberCoroutineScope()

    var code by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showWrongCodeDialog by remember { mutableStateOf(false) }
    var resendNote by remember { mutableStateOf(false) }

    // Device-only auth: fetch (or generate) the code shown on this screen.
    LaunchedEffect(userId) {
        var c = container.auth.peekCode(userId)
        if (c == null) c = container.auth.resendCode(userId)
        code = c
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NanoBackgroundBrush),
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
                text = "Verify it's really you.",
                fontSize = 14.sp,
                color = NanoTextDim
            )

            Spacer(Modifier.height(26.dp))

            // Info card explaining the on-device verification code.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NanoSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, NanoBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Nano Bot is 100% on-device — there is no email server, so your " +
                        "8-digit verification code is shown right here. (With a cloud " +
                        "backend this is the code that gets emailed.)",
                    fontSize = 13.sp,
                    color = NanoTextDim
                )
            }

            Spacer(Modifier.height(20.dp))

            // The code itself, displayed large.
            val currentCode = code
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(NanoSurfaceHigh, RoundedCornerShape(16.dp))
                    .padding(vertical = 22.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = currentCode ?: "········",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = NanoPrimaryGlow,
                    letterSpacing = 6.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(Modifier.height(24.dp))

            OutlinedTextField(
                value = input,
                onValueChange = { newValue ->
                    resendNote = false
                    // Digits only, capped at 8 characters (KeyboardOptions has no maxLength).
                    val digits = newValue.filter { it.isDigit() }
                    if (digits.length <= 8) input = digits
                },
                label = { Text("Enter 8-digit code") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                ),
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

            if (resendNote) {
                Spacer(Modifier.height(10.dp))
                Text(text = "New code generated", color = NanoSuccess, fontSize = 13.sp)
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = {
                    error = null
                    busy = true
                    scope.launch {
                        val r = container.auth.verifyCode(userId, input)
                        busy = false
                        r.onSuccess {
                            nav.navigate(Routes.ORG) {
                                popUpTo(Routes.VERIFY) { inclusive = true }
                            }
                        }.onFailure { e ->
                            val wrong = e is WrongCodeException || e.cause is WrongCodeException
                            if (wrong) {
                                showWrongCodeDialog = true
                            } else {
                                error = e.message ?: "Verification failed."
                            }
                        }
                    }
                },
                enabled = !busy && input.length == 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NanoPrimary,
                    contentColor = NanoBackground
                )
            ) {
                Text("Verify", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }

            Spacer(Modifier.height(12.dp))

            TextButton(
                onClick = {
                    error = null
                    scope.launch {
                        code = container.auth.resendCode(userId)
                        resendNote = true
                    }
                }
            ) {
                Text("Resend code", color = NanoPrimaryGlow, fontSize = 14.sp)
            }
        }
    }

    if (showWrongCodeDialog) {
        AlertDialog(
            onDismissRequest = { showWrongCodeDialog = false },
            title = {
                Text(
                    text = "⚠ Wrong code",
                    color = NanoDanger,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "That code is not correct. Double-check the 8 digits and try again.",
                    color = NanoText
                )
            },
            confirmButton = {
                TextButton(onClick = { showWrongCodeDialog = false }) {
                    Text("Try again", color = NanoDanger)
                }
            },
            containerColor = NanoSurfaceHigh
        )
    }
}
