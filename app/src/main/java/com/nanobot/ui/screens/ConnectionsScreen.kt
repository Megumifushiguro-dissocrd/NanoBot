package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import okhttp3.OkHttpClient
import okhttp3.Request
import com.nanobot.AppContainer
import com.nanobot.data.repo.SettingsRepository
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Third-party connections (GitHub / Gmail). Tokens are stored on-device and
 * used directly by bots with Network permission — no NanoBot server involved.
 */
@Composable
fun ConnectionsScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val settings by container.settings.all.collectAsState(initial = emptyMap())

    val githubUser = settings[SettingsRepository.KEY_GITHUB_USER]?.takeIf { it.isNotBlank() }
    val gmailUser = settings[SettingsRepository.KEY_GMAIL_USER]?.takeIf { it.isNotBlank() }

    var ghToken by remember { mutableStateOf("") }
    var ghBusy by remember { mutableStateOf(false) }
    var ghError by remember { mutableStateOf<String?>(null) }

    var gmailLabel by remember { mutableStateOf("") }
    var gmailToken by remember { mutableStateOf("") }

    val fieldColors = OutlinedTextFieldDefaults.colors(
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

    Box(
        Modifier
            .fillMaxSize()
            .background(NanoBackgroundBrush)
            .statusBarsPadding()
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.popBackStack() }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = NanoText
                    )
                }
                Spacer(Modifier.width(4.dp))
                Text(
                    "Connections",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText
                )
            }

            ConnectionsCard {
                Text(
                    "Connections are used directly from your device by bots with Network " +
                        "permission. No NanoBot server is involved.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // ---------------------------------------------------------------- GITHUB
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectionsSectionHeader("GitHub")
                ConnectionsCard {
                    if (githubUser != null) {
                        Text(
                            "Connected as $githubUser",
                            color = NanoSuccess,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        TextButton(onClick = {
                            scope.launch {
                                container.settings.remove(SettingsRepository.KEY_GITHUB_TOKEN)
                                container.settings.remove(SettingsRepository.KEY_GITHUB_USER)
                            }
                        }) {
                            Text("Disconnect", color = NanoDanger)
                        }
                    } else {
                        OutlinedTextField(
                            value = ghToken,
                            onValueChange = {
                                ghToken = it
                                ghError = null
                            },
                            label = { Text("Personal access token (classic)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            enabled = !ghBusy,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ghError?.let { error ->
                            Text(error, color = NanoDanger, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                val token = ghToken.trim()
                                if (token.isEmpty() || ghBusy) return@Button
                                scope.launch {
                                    ghBusy = true
                                    ghError = null
                                    val login = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val request = Request.Builder()
                                                .url("https://api.github.com/user")
                                                .header("Authorization", "Bearer $token")
                                                .header("Accept", "application/vnd.github+json")
                                                .get()
                                                .build()
                                            OkHttpClient().newCall(request).execute().use { response ->
                                                if (!response.isSuccessful) return@runCatching null
                                                val body = response.body?.string().orEmpty()
                                                JSONObject(body)
                                                    .optString("login")
                                                    .takeIf { it.isNotBlank() }
                                            }
                                        }.getOrNull()
                                    }
                                    if (login != null) {
                                        container.settings.set(
                                            SettingsRepository.KEY_GITHUB_TOKEN,
                                            token
                                        )
                                        container.settings.set(
                                            SettingsRepository.KEY_GITHUB_USER,
                                            login
                                        )
                                        ghToken = ""
                                    } else {
                                        ghError = "GitHub rejected that token."
                                    }
                                    ghBusy = false
                                }
                            },
                            enabled = !ghBusy && ghToken.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NanoPrimary,
                                contentColor = NanoBackground
                            )
                        ) {
                            if (ghBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(18.dp),
                                    color = NanoBackground,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Connect")
                            }
                        }
                    }
                }
            }

            // ----------------------------------------------------------------- GMAIL
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ConnectionsSectionHeader("Gmail")
                ConnectionsCard {
                    Text(
                        "Gmail's API requires a Google OAuth client. Nano Bot stores whatever " +
                            "token you paste here and bots use it directly from this device; " +
                            "wire a real OAuth flow via the README instructions.",
                        color = NanoTextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (gmailUser != null) {
                        Text(
                            "Connected as $gmailUser",
                            color = NanoSuccess,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text("Saved (local)", color = NanoSuccess, style = MaterialTheme.typography.bodySmall)
                        TextButton(onClick = {
                            scope.launch {
                                container.settings.remove(SettingsRepository.KEY_GMAIL_TOKEN)
                                container.settings.remove(SettingsRepository.KEY_GMAIL_USER)
                            }
                        }) {
                            Text("Disconnect", color = NanoDanger)
                        }
                    } else {
                        OutlinedTextField(
                            value = gmailLabel,
                            onValueChange = { gmailLabel = it },
                            label = { Text("Email/label") },
                            singleLine = true,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = gmailToken,
                            onValueChange = { gmailToken = it },
                            label = { Text("Access token") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val label = gmailLabel.trim()
                                val token = gmailToken.trim()
                                if (label.isEmpty() || token.isEmpty()) return@Button
                                scope.launch {
                                    container.settings.set(SettingsRepository.KEY_GMAIL_USER, label)
                                    container.settings.set(SettingsRepository.KEY_GMAIL_TOKEN, token)
                                    gmailLabel = ""
                                    gmailToken = ""
                                }
                            },
                            enabled = gmailLabel.isNotBlank() && gmailToken.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NanoPrimary,
                                contentColor = NanoBackground
                            )
                        ) {
                            Text("Connect")
                        }
                    }
                }
            }

            Text(
                "Tokens never leave this device except as credentials to the service you " +
                    "connected.",
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun ConnectionsSectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = NanoPrimaryGlow,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun ConnectionsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(NanoSurface, RoundedCornerShape(16.dp))
            .border(1.dp, NanoBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content
    )
}