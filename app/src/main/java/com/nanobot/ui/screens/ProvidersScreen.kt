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
import androidx.compose.foundation.layout.size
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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.data.ProviderEntity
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

private val ProviderKinds = listOf("openai", "gemini", "local")

/**
 * Models & providers catalog: built-in providers plus local GGUF models
 * auto-detected from the device.
 */
@Composable
fun ProvidersScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val providers by container.providers.flowAll().collectAsState(initial = emptyList())

    var detectionResult by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProviderEntity?>(null) }

    // Auto-detected (on-device) models first, everything else after.
    val sorted = providers.sortedByDescending { it.autoDetected }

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
                    "Models & providers",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = "Add provider",
                        tint = NanoPrimaryGlow
                    )
                }
            }

            ProvidersCard {
                Text(
                    "Models are auto-detected from your device (GGUF files in shared storage) " +
                        "plus the built-in provider catalog.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                refreshing = true
                                val n = container.providers.refreshAutoDetect()
                                detectionResult = "$n local model(s) found"
                                refreshing = false
                            }
                        },
                        enabled = !refreshing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NanoPrimary,
                            contentColor = NanoBackground
                        )
                    ) {
                        if (refreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = NanoBackground,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Refresh auto-detect")
                        }
                    }
                    detectionResult?.let { result ->
                        Text(result, color = NanoSuccess, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            if (sorted.isEmpty()) {
                Text(
                    "No providers yet. Tap refresh to seed the built-in catalog and scan the " +
                        "device for local models.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            sorted.forEach { provider ->
                ProvidersRow(
                    entity = provider,
                    onDelete = { pendingDelete = provider }
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                "Local models run on-device through llama.cpp; everything else talks directly " +
                    "to the provider you picked.",
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }

    if (showAddDialog) {
        ProvidersAddDialog(
            onDismiss = { showAddDialog = false },
            onSave = { kind, name, baseUrl ->
                scope.launch {
                    container.providers.add(kind, name, baseUrl)
                }
                showAddDialog = false
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NanoSurface,
            title = { Text("Remove provider?", color = NanoText) },
            text = {
                Text(
                    "\"${target.name}\" will be removed from the catalog. Bots using it will " +
                        "need to pick another model.",
                    color = NanoTextDim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { container.providers.remove(target.id) }
                    pendingDelete = null
                }) {
                    Text("Remove", color = NanoDanger)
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
private fun ProvidersCard(content: @Composable ColumnScope.() -> Unit) {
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
private fun ProvidersRow(entity: ProviderEntity, onDelete: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(NanoSurface, RoundedCornerShape(16.dp))
            .border(1.dp, NanoBorder, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    entity.name,
                    color = NanoText,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (entity.autoDetected) {
                        ProvidersBadge("on-device", NanoSuccess)
                    }
                    ProvidersBadge(entity.kind, NanoPrimaryGlow)
                }
                if (!entity.baseUrl.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        entity.baseUrl,
                        color = NanoTextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Remove provider",
                    tint = NanoDanger
                )
            }
        }
    }
}

@Composable
private fun ProvidersBadge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .border(1.dp, color, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}

@Composable
private fun ProvidersAddDialog(
    onDismiss: () -> Unit,
    onSave: (kind: String, name: String, baseUrl: String?) -> Unit
) {
    var kind by remember { mutableStateOf("openai") }
    var name by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("") }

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
        title = { Text("Add provider manually", color = NanoText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProviderKinds.forEach { option ->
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
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name / model") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(kind, name.trim(), baseUrl.trim().ifBlank { null }) },
                enabled = name.isNotBlank()
            ) {
                Text(
                    "Add",
                    color = if (name.isNotBlank()) NanoPrimaryGlow else NanoTextDim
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