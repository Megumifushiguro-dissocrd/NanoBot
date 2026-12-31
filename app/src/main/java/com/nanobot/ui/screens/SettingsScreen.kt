package com.nanobot.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.BuildConfig
import com.nanobot.data.UserEntity
import com.nanobot.data.repo.SettingsRepository
import com.nanobot.island.IslandManager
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
import kotlinx.coroutines.launch

/**
 * App settings: profile, Dynamic Island, notifications, terminal master
 * switch and the library of on-device tools.
 */
@Composable
fun SettingsScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val settings by container.settings.all.collectAsState(initial = emptyMap())

    var user by remember { mutableStateOf<UserEntity?>(null) }
    var overlayGranted by remember { mutableStateOf(IslandManager.canDrawOverlays(container.context)) }
    var showLogoutDialog by remember { mutableStateOf(false) }

    // Re-check the overlay permission when the user returns from system settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = IslandManager.canDrawOverlays(container.context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        user = container.auth.currentUser()
    }

    val islandEnabled =
        settings[SettingsRepository.KEY_ISLAND_ENABLED]?.toBooleanStrictOrNull() ?: false
    val islandMode =
        settings[SettingsRepository.KEY_ISLAND_MODE] ?: SettingsRepository.MODE_ALERT_ONLY
    val notificationsOn =
        settings[SettingsRepository.KEY_NOTIFICATIONS]?.toBooleanStrictOrNull() ?: true
    val terminalOn =
        settings[SettingsRepository.KEY_TERMINAL]?.toBooleanStrictOrNull() ?: false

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
                    "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText
                )
            }

            // ---------------------------------------------------------- PROFILE
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader("Profile")
                SettingsCard {
                    SettingsInfoRow("Username", user?.username.orEmpty())
                    SettingsInfoRow("Email", user?.email.orEmpty())
                    SettingsInfoRow("Organization", user?.orgName.orEmpty())
                    Text(
                        "Signed in on this device only — Nano Bot has no cloud.",
                        style = MaterialTheme.typography.bodySmall,
                        color = NanoTextDim
                    )
                }
            }

            // --------------------------------------------------- DYNAMIC ISLAND
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader("Dynamic Island")
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Overlay permission",
                            color = NanoText,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            if (overlayGranted) "Granted" else "Not granted",
                            color = if (overlayGranted) NanoSuccess else NanoDanger,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (!overlayGranted) {
                            TextButton(onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${container.context.packageName}")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { container.context.startActivity(intent) }
                            }) {
                                Text("Grant", color = NanoPrimaryGlow)
                            }
                        }
                    }

                    SettingsToggleRow(
                        title = "Dynamic Island",
                        subtitle = null,
                        checked = islandEnabled,
                        onCheckedChange = { on ->
                            scope.launch {
                                container.settings.setBoolean(
                                    SettingsRepository.KEY_ISLAND_ENABLED,
                                    on
                                )
                            }
                            IslandManager.setEnabled(container.context, on)
                        }
                    )

                    if (islandEnabled) {
                        SettingsIslandModeCard(
                            title = "Alert only",
                            description = "When a bot needs an answer, the island shows " +
                                "'{bot} wants to ask you' instead of a notification.",
                            selected = islandMode == SettingsRepository.MODE_ALERT_ONLY,
                            onClick = {
                                scope.launch {
                                    container.settings.set(
                                        SettingsRepository.KEY_ISLAND_MODE,
                                        SettingsRepository.MODE_ALERT_ONLY
                                    )
                                }
                            }
                        )
                        SettingsIslandModeCard(
                            title = "All times",
                            description = "The island always shows the clock. When a bot needs " +
                                "an answer the phone buzzes, the clock goes away and the pill " +
                                "asks for you. Task done also flashes the pill.",
                            selected = islandMode == SettingsRepository.MODE_ALL_TIMES,
                            onClick = {
                                scope.launch {
                                    container.settings.set(
                                        SettingsRepository.KEY_ISLAND_MODE,
                                        SettingsRepository.MODE_ALL_TIMES
                                    )
                                }
                            }
                        )
                    }
                }
            }

            // ----------------------------------------------------- NOTIFICATIONS
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader("Notifications")
                SettingsCard {
                    SettingsToggleRow(
                        title = "Notifications",
                        subtitle = "Task-done and bot-question alerts, even when the app is " +
                            "closed or asleep.",
                        checked = notificationsOn,
                        onCheckedChange = { on ->
                            scope.launch {
                                container.settings.setBoolean(
                                    SettingsRepository.KEY_NOTIFICATIONS,
                                    on
                                )
                            }
                        }
                    )
                }
            }

            // ---------------------------------------------------------- TERMINAL
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader("Terminal")
                SettingsCard {
                    SettingsToggleRow(
                        title = "Terminal master switch",
                        subtitle = "Bots also need the Terminal permission each. Without root, " +
                            "package installs (pkg/npm) run through Termux.",
                        checked = terminalOn,
                        onCheckedChange = { on ->
                            scope.launch {
                                container.settings.setBoolean(
                                    SettingsRepository.KEY_TERMINAL,
                                    on
                                )
                            }
                        }
                    )
                    TextButton(onClick = { nav.navigate(Routes.TERMINAL) }) {
                        Text("Open terminal", color = NanoPrimaryGlow)
                    }
                }
            }

            // ---------------------------------------------------------- LIBRARY
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SettingsSectionHeader("Library")
                SettingsCard {
                    SettingsLibraryRow(Icons.Filled.VpnKey, "API key vault") {
                        nav.navigate(Routes.KEYS)
                    }
                    SettingsLibraryRow(Icons.Filled.Storage, "Models & providers") {
                        nav.navigate(Routes.PROVIDERS)
                    }
                    SettingsLibraryRow(Icons.Filled.Link, "Connections (GitHub / Gmail)") {
                        nav.navigate(Routes.CONNECTIONS)
                    }
                    SettingsLibraryRow(Icons.Filled.BarChart, "Usage & costs") {
                        nav.navigate(Routes.USAGE)
                    }
                    SettingsLibraryRow(Icons.Filled.Backup, "Backup & restore") {
                        nav.navigate(Routes.BACKUP)
                    }
                }
            }

            // ------------------------------------------------------------ LOGOUT
            OutlinedButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = NanoDanger),
                border = BorderStroke(1.dp, NanoDanger)
            ) {
                Text("Log out")
            }

            Text(
                "Nano Bot ${BuildConfig.VERSION_NAME} — 100% on-device. No cloud.",
                style = MaterialTheme.typography.bodySmall,
                color = NanoTextDim,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = NanoSurface,
            title = { Text("Log out?", color = NanoText) },
            text = {
                Text(
                    "You will need to sign in again on this device.",
                    color = NanoTextDim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    scope.launch {
                        container.auth.logout()
                        nav.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }) {
                    Text("Log out", color = NanoDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = NanoTextDim)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = NanoPrimaryGlow,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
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

@Composable
private fun SettingsInfoRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            color = NanoTextDim,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(110.dp)
        )
        Text(
            value.ifBlank { "—" },
            color = NanoText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = NanoText, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = NanoTextDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = NanoPrimary,
                checkedThumbColor = NanoBackground,
                uncheckedTrackColor = NanoSurfaceHigh,
                uncheckedBorderColor = NanoBorder
            )
        )
    }
}

@Composable
private fun SettingsIslandModeCard(
    title: String,
    description: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) NanoPrimary.copy(alpha = 0.12f) else NanoSurfaceHigh
            )
            .border(
                1.dp,
                if (selected) NanoPrimary else NanoBorder,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Text(
            title,
            color = if (selected) NanoPrimaryGlow else NanoText,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(description, color = NanoTextDim, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SettingsLibraryRow(icon: ImageVector, title: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = NanoPrimaryGlow)
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            color = NanoText,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Icon(
            Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            tint = NanoTextDim
        )
    }
}