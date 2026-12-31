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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.data.ApiKeyEntity
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBackgroundBrush
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import kotlinx.coroutines.launch

private val KeyProviderKinds = listOf("openai", "gemini", "custom")

/**
 * The API key vault. Each bot gets its own key; bots can also share a key.
 * Keys stay on the device and are only ever sent as Bearer tokens to the
 * provider chosen for that key.
 */
@Composable
fun KeysScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val keys by container.keys.flowKeys().collectAsState(initial = emptyList())

    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ApiKeyEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<ApiKeyEntity?>(null) }
    var revealedId by remember { mutableStateOf<Long?>(null) }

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
                    "API key vault",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    editing = null
                    showDialog = true
                }) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "Add key",
                        tint = NanoPrimaryGlow
                    )
                }
            }

            KeysCard {
                Text(
                    "Every bot gets its own API key. If a bot has no key, the app asks you to " +
                        "pick one from these slots — bots can share a key.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (keys.isEmpty()) {
                Text(
                    "No keys yet. Tap + to add your first API key.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            keys.forEach { key ->
                KeysKeyCard(
                    entity = key,
                    revealed = revealedId == key.id,
                    onToggleReveal = {
                        revealedId = if (revealedId == key.id) null else key.id
                    },
                    onEdit = {
                        editing = key
                        showDialog = true
                    },
                    onDelete = { pendingDelete = key }
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Keys never leave this device except as credentials to the provider you chose.",
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showDialog) {
        KeysEditorDialog(
            initial = editing,
            onDismiss = {
                showDialog = false
                editing = null
            },
            onSave = { label, kind, apiKey, baseUrl ->
                scope.launch {
                    val current = editing
                    if (current == null) {
                        container.keys.add(label, kind, apiKey, baseUrl)
                    } else {
                        container.keys.update(
                            current.copy(
                                label = label,
                                providerKind = kind,
                                apiKey = apiKey,
                                baseUrl = baseUrl
                            )
                        )
                    }
                }
                showDialog = false
                editing = null
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NanoSurface,
            title = { Text("Delete key?", color = NanoText) },
            text = {
                Text(
                    "\"${target.label}\" will be removed from the vault. Bots using it will " +
                        "need a new key.",
                    color = NanoTextDim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.keys.delete(target.id) }
                    pendingDelete = null
                }) {
                    Text("Delete", color = NanoDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = NanoTextDim)
                }
            }
        )
    }
}

@Composable
private fun KeysCard(content: @Composable ColumnScope.() -> Unit) {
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
private fun KeysKeyCard(
    entity: ApiKeyEntity,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    KeysCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entity.label,
                color = NanoText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                entity.providerKind,
                color = NanoPrimaryGlow,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .border(1.dp, NanoPrimary, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (revealed) entity.apiKey
                else "••••••••" + entity.apiKey.takeLast(4),
                color = NanoText,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onToggleReveal) {
                Icon(
                    if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (revealed) "Hide key" else "Reveal key",
                    tint = NanoTextDim
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Filled.Edit, contentDescription = "Edit key", tint = NanoPrimaryGlow)
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Delete key",
                    tint = NanoDanger
                )
            }
        }

        if (!entity.baseUrl.isNullOrBlank()) {
            Text(
                entity.baseUrl,
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun KeysEditorDialog(
    initial: ApiKeyEntity?,
    onDismiss: () -> Unit,
    onSave: (label: String, kind: String, apiKey: String, baseUrl: String?) -> Unit
) {
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var kind by remember { mutableStateOf(initial?.providerKind ?: "openai") }
    var apiKey by remember { mutableStateOf(initial?.apiKey.orEmpty()) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl.orEmpty()) }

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

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NanoSurface,
        title = {
            Text(
                if (initial == null) "Add key" else "Edit key",
                color = NanoText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeyProviderKinds.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedLabelColor = NanoBackground,
                                selectedContainerColor = NanoPrimary,
                                labelColor = NanoTextDim,
                                containerColor = NanoSurfaceHigh
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = kind == option,
                                borderColor = NanoPrimary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API key") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL (optional)") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            "OpenAI-compatible endpoint: OpenRouter, Groq, local llama.cpp " +
                                "(http://127.0.0.1:8080/v1)…",
                            color = NanoTextDim
                        )
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(label.trim(), kind, apiKey.trim(), baseUrl.trim().ifBlank { null }) },
                enabled = label.isNotBlank() && apiKey.isNotBlank()
            ) {
                Text(
                    "Save",
                    color = if (label.isNotBlank() && apiKey.isNotBlank()) NanoPrimaryGlow
                    else NanoTextDim
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NanoTextDim)
            }
        }
    )
}