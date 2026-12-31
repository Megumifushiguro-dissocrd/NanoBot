package com.nanobot.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.ui.theme.NanoBackgroundBrush
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSuccess
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Local backup & restore. Exports bots, API keys, groups, chats and main
 * settings into one JSON file the user chooses via the Android file picker —
 * nothing is uploaded anywhere.
 */
@Composable
fun BackupScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            message = null
            val result = container.backup.exportJson()
            result.onSuccess { json ->
                val written = withContext(Dispatchers.IO) {
                    runCatching {
                        container.context.contentResolver
                            .openOutputStream(uri)
                            ?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                            ?: error("Could not open the selected file.")
                    }
                }
                written.onSuccess {
                    isError = false
                    message = "Backup saved (${json.length / 1024 + 1} KB). Keep it private — " +
                        "it contains your API keys."
                }.onFailure { e ->
                    isError = true
                    message = "Export failed: ${e.message ?: "unknown error"}"
                }
            }.onFailure { e ->
                isError = true
                message = "Export failed: ${e.message ?: "unknown error"}"
            }
            busy = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            message = null
            val json = withContext(Dispatchers.IO) {
                runCatching {
                    container.context.contentResolver.openInputStream(uri)
                        ?.bufferedReader(Charsets.UTF_8)
                        ?.use { it.readText() }
                        ?: error("Could not read the selected file.")
                }
            }
            json.onSuccess { text ->
                container.backup.importJson(text)
                    .onSuccess { summary ->
                        isError = false
                        message = "Restored: ${summary.bots} bots, ${summary.groups} groups, " +
                            "${summary.messages} messages, ${summary.keys} new keys."
                    }
                    .onFailure { e ->
                        isError = true
                        message = "Import failed: ${e.message ?: "invalid backup file"}"
                    }
            }.onFailure { e ->
                isError = true
                message = "Import failed: ${e.message ?: "could not read file"}"
            }
            busy = false
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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
                    "Backup & restore",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText
                )
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .background(NanoSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, NanoBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Everything is exported to a single JSON file you pick on your device. " +
                        "Nothing leaves your phone. The file includes bots, API keys, group " +
                        "chats, DM history and main settings (passwords are never exported).",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Treat the backup file like a password: it contains your API keys in " +
                        "plain text so restored bots keep working.",
                    color = NanoDanger,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                    exportLauncher.launch("nanobot-backup-$stamp.json")
                },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NanoPrimary,
                    contentColor = Color(0xFF04070D)
                )
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .width(18.dp)
                            .height(18.dp),
                        color = Color(0xFF04070D),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Export backup", fontWeight = FontWeight.SemiBold)
                }
            }

            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Import backup", color = NanoPrimaryGlow)
            }

            message?.let { msg ->
                Text(
                    msg,
                    color = if (isError) NanoDanger else NanoSuccess,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Text(
                "Restoring never overwrites existing bots or keys — imported items are added " +
                    "alongside them with unique names.",
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
