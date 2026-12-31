package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import com.nanobot.AppContainer
import com.nanobot.ui.Routes
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBackgroundBrush
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim

@Composable
fun OrgScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()

    var orgName by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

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

            Spacer(Modifier.height(26.dp))

            Text(
                text = "Name your organization",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = NanoText
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Every bot, chat and key stays inside this org — on this device.",
                fontSize = 14.sp,
                color = NanoTextDim
            )

            Spacer(Modifier.height(26.dp))

            OutlinedTextField(
                value = orgName,
                onValueChange = { orgName = it },
                label = { Text("Organization name") },
                placeholder = { Text("e.g. Neo", color = NanoTextDim) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
                        val r = container.finishOnboarding(orgName)
                        busy = false
                        r.onSuccess {
                            nav.navigate(Routes.HOME) {
                                popUpTo(0) { inclusive = true }
                            }
                        }.onFailure { e ->
                            error = e.message ?: "Could not create your organization."
                        }
                    }
                },
                enabled = !busy && orgName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NanoPrimary,
                    contentColor = NanoBackground
                )
            ) {
                Text("Done", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Nano will message you as soon as you're in.",
                fontSize = 12.sp,
                color = NanoTextDim
            )
        }
    }
}
