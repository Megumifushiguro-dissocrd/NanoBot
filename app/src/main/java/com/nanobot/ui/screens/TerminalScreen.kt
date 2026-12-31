package com.nanobot.ui.screens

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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.core.terminal.CommandRunner
import com.nanobot.data.repo.SettingsRepository
import com.nanobot.ui.Routes
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBackgroundBrush
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryDark
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSuccess
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import kotlinx.coroutines.launch

/**
 * Manual terminal. Commands run as the Nano Bot app user (no root); package
 * installs are handed to Termux when it is installed.
 */
@Composable
fun TerminalScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val settings by container.settings.all.collectAsState(initial = emptyMap())
    val terminalEnabled =
        settings[SettingsRepository.KEY_TERMINAL]?.toBooleanStrictOrNull() ?: false
    val termuxInstalled = remember { CommandRunner.termuxInstalled(container.context) }

    var command by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf<String?>(null) }
    var exitCode by remember { mutableStateOf<Int?>(null) }
    var termuxNote by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        history = container.settings
            .getString(SettingsRepository.KEY_TERMINAL_HISTORY, "")
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(20)
    }

    fun runCommand() {
        val cmd = command.trim()
        if (cmd.isEmpty() || running) return
        scope.launch {
            running = true
            output = null
            exitCode = null
            val result = CommandRunner.run(cmd)
            val ran = result.getOrNull()
            output = ran?.output ?: "error: ${result.exceptionOrNull()?.message}"
            exitCode = ran?.exitCode
            running = false
            val updated = (listOf(cmd) + history.filter { it != cmd }).take(20)
            history = updated
            runCatching {
                container.settings.set(
                    SettingsRepository.KEY_TERMINAL_HISTORY,
                    updated.joinToString("\n")
                )
            }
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
                    "Terminal",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText
                )
            }

            // Warning card
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(NanoSurface, RoundedCornerShape(16.dp))
                    .border(1.dp, NanoDanger, RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    "No root? Commands run as the Nano Bot app user. For package installs " +
                        "(pkg, npm, apt…) use Termux — the button below hands the command to " +
                        "Termux.",
                    color = NanoText,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // Master-switch reminder
            if (!terminalEnabled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "The terminal master switch is off. Manual runs still work here, but " +
                            "bots cannot use the terminal until you enable it.",
                        color = NanoTextDim,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                    Text(
                        "Enable the terminal master switch in Settings",
                        color = NanoPrimaryGlow
                    )
                }
            }

            // Recent commands (persisted on-device)
            if (history.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "RECENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = NanoTextDim,
                        letterSpacing = 2.sp
                    )
                    history.take(6).forEach { past ->
                        TextButton(
                            onClick = { command = past },
                            enabled = !running
                        ) {
                            Text(
                                text = "\$ $past",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                color = NanoPrimaryGlow,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Command input
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it },
                    placeholder = { Text("sh> ls -la", color = NanoTextDim) },
                    singleLine = true,
                    enabled = !running,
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
                    ),
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = { runCommand() },
                    enabled = !running && command.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NanoPrimary,
                        contentColor = NanoBackground
                    )
                ) {
                    if (running) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .width(18.dp)
                                .height(18.dp),
                            color = NanoBackground,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Run")
                    }
                }
            }

            // Console output
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(NanoBackground, RoundedCornerShape(12.dp))
                    .border(1.dp, NanoBorder, RoundedCornerShape(12.dp))
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        output ?: "No output yet — run a command above.",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = if (output == null) NanoTextDim else NanoText
                    )
                    exitCode?.let { code ->
                        Text(
                            "exit code $code",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            color = if (code == 0) NanoSuccess else NanoDanger
                        )
                    }
                }
            }

            // Termux bridge
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (termuxInstalled) {
                    Button(
                        onClick = {
                            val ok = CommandRunner.termuxRunCommand(container.context, command.trim())
                            termuxNote = if (ok) "Handed to Termux" else "Termux handoff failed"
                        },
                        enabled = command.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NanoPrimaryDark,
                            contentColor = NanoText
                        )
                    ) {
                        Text("Run in Termux")
                    }
                    termuxNote?.let { note ->
                        Text(note, color = NanoSuccess, style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    Text(
                        "Termux not detected — install it from F-Droid to use pkg/npm.",
                        color = NanoTextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = { CommandRunner.openTermux(container.context) }) {
                        Text("Open Termux page", color = NanoPrimaryGlow)
                    }
                }
            }
        }
    }
}