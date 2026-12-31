package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.ai.ProviderPreset
import com.nanobot.ai.ProviderPresets
import com.nanobot.ai.UsagePricing
import com.nanobot.data.ApiKeyEntity
import com.nanobot.data.repo.UsageRepository
import com.nanobot.data.repo.UsageTotals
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
 * The API key vault (BYOK). Each bot gets its own key or shares one, keys can
 * be tested against the real provider with one tap, and every key shows how
 * many tokens/calls it has spent from the local usage ledger.
 */
@Composable
fun KeysScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val keys by container.keys.flowKeys().collectAsState(initial = emptyList())
    val usageRecords by container.usage.flowAll().collectAsState(initial = emptyList())

    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ApiKeyEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<ApiKeyEntity?>(null) }
    var revealedId by remember { mutableStateOf<Long?>(null) }
    var defaultKeyId by remember { mutableStateOf<Long?>(null) }
    var botsUsing by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var testingId by remember { mutableStateOf<Long?>(null) }
    var latencyById by remember { mutableStateOf<Map<Long, Long>>(emptyMap()) }

    LaunchedEffect(keys) {
        defaultKeyId = container.keys.defaultKeyId()
        botsUsing = keys.associate { it.id to container.keys.botsUsing(it.id) }
    }

    val totalsByKey: Map<Long?, UsageTotals> = remember(usageRecords) {
        usageRecords.groupBy { it.keyId }
            .mapValues { (_, rows) -> UsageRepository.summarize(rows) }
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
                    "Every bot gets its own API key. If a bot has no key assigned it uses the " +
                        "default key below; bots can share a key. Tap Test to check a key " +
                        "against its provider without spending tokens.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            if (keys.isEmpty()) {
                Text(
                    "No keys yet. Tap + to add your first API key — OpenAI, OpenRouter, " +
                        "Groq, DeepSeek, Gemini, local Ollama and custom endpoints are " +
                        "supported.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            keys.forEach { key ->
                val liveKey = key
                val totals = totalsByKey[key.id]
                KeysKeyCard(
                    entity = liveKey,
                    revealed = revealedId == key.id,
                    isDefault = defaultKeyId == key.id,
                    botsUsing = botsUsing[key.id] ?: 0,
                    totals = totals,
                    testing = testingId == key.id,
                    latencyMs = latencyById[key.id],
                    onToggleReveal = {
                        revealedId = if (revealedId == key.id) null else key.id
                    },
                    onTest = {
                        if (testingId == null) {
                            testingId = key.id
                            scope.launch {
                                val result = container.keyTester.test(liveKey)
                                container.keys.recordTest(key.id, result.ok, result.message)
                                latencyById = latencyById + (key.id to result.latencyMs)
                                testingId = null
                            }
                        }
                    },
                    onToggleDefault = {
                        scope.launch {
                            val next = if (defaultKeyId == key.id) null else key.id
                            container.keys.setDefaultKey(next)
                            defaultKeyId = next
                        }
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
                "Keys never leave this device except as credentials to the provider you chose. " +
                    "See Settings → Usage & costs for spend per key and per bot.",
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
                                baseUrl = baseUrl,
                                lastTestedAt = 0,
                                lastTestStatus = null,
                                lastTestMessage = null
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
                        "fall back to the default key (or ask for a new key).",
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
    isDefault: Boolean,
    botsUsing: Int,
    totals: UsageTotals?,
    testing: Boolean,
    latencyMs: Long?,
    onToggleReveal: () -> Unit,
    onTest: () -> Unit,
    onToggleDefault: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val providerLabel = ProviderPresets.match(entity)?.label ?: entity.providerKind
    KeysCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                entity.label,
                color = NanoText,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isDefault) {
                Text(
                    "DEFAULT",
                    color = NanoSuccess,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .border(1.dp, NanoSuccess, RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                providerLabel,
                color = NanoPrimaryGlow,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier
                    .border(1.dp, NanoPrimary, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (revealed) entity.apiKey.ifBlank { "(no key needed)" }
                else ProviderPresets.maskKey(entity.apiKey),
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
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // -------------------------------------------------------- connection test
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onTest, enabled = !testing) {
                if (testing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        color = NanoPrimaryGlow,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Testing…", color = NanoPrimaryGlow)
                } else {
                    Text("Test key", color = NanoPrimaryGlow)
                }
            }
            val status = entity.lastTestStatus
            if (status != null && !testing) {
                val ok = status == "ok"
                Column(Modifier.weight(1f)) {
                    Text(
                        text = (entity.lastTestMessage ?: if (ok) "Key works" else "Test failed") +
                            (latencyMs?.let { " · $it ms" } ?: ""),
                        color = if (ok) NanoSuccess else NanoDanger,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (!testing) {
                Text(
                    "Not tested yet",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // -------------------------------------------------------------- usage
        if (totals != null && totals.calls > 0) {
            Text(
                text = "${totals.calls} calls · " +
                    "${UsagePricing.formatTokens(totals.totalTokens)} tokens · " +
                    "~${UsagePricing.formatUsd(totals.estimatedUsd)}",
                color = NanoPrimaryGlow,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (botsUsing == 0) "Not assigned to a bot"
                else "$botsUsing bot${if (botsUsing == 1) "" else "s"} using this key",
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onToggleDefault) {
                Text(
                    if (isDefault) "Remove default" else "Set as default",
                    color = if (isDefault) NanoTextDim else NanoPrimaryGlow
                )
            }
        }
    }
}

@Composable
private fun KeysEditorDialog(
    initial: ApiKeyEntity?,
    onDismiss: () -> Unit,
    onSave: (label: String, kind: String, apiKey: String, baseUrl: String?) -> Unit
) {
    val initialPresetId = remember {
        initial?.let { ProviderPresets.match(it)?.id } ?: if (initial == null) "openai" else "custom"
    }
    var presetId by remember { mutableStateOf(initialPresetId) }
    var presetTouched by remember { mutableStateOf(initial != null) }
    var label by remember { mutableStateOf(initial?.label.orEmpty()) }
    var kind by remember { mutableStateOf(initial?.providerKind ?: "openai") }
    var apiKey by remember { mutableStateOf(initial?.apiKey.orEmpty()) }
    var baseUrl by remember { mutableStateOf(initial?.baseUrl.orEmpty()) }

    val selectedPreset = ProviderPresets.byId(presetId)

    fun selectPreset(preset: ProviderPreset, autoLabel: Boolean) {
        presetId = preset.id
        kind = preset.providerKind
        baseUrl = preset.baseUrl.orEmpty()
        if (autoLabel && (label.isBlank() || ProviderPresets.all.any { it.label == label })) {
            label = preset.label
        }
    }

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

    val canSave = label.isNotBlank() && (apiKey.isNotBlank() || !selectedPreset.needsKey)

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
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "Provider",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProviderPresets.all.forEach { preset ->
                        FilterChip(
                            selected = presetId == preset.id,
                            onClick = {
                                presetTouched = true
                                selectPreset(preset, autoLabel = true)
                            },
                            label = { Text(preset.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedLabelColor = NanoBackground,
                                selectedContainerColor = NanoPrimary,
                                labelColor = NanoTextDim,
                                containerColor = NanoSurfaceHigh
                            ),
                        )
                    }
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { value ->
                        apiKey = value
                        if (!presetTouched) {
                            val guess = ProviderPresets.guessByKeyPrefix(value)
                            if (guess != null && guess.id != presetId) {
                                val previousLabel = selectedPreset.label
                                selectPreset(guess, autoLabel = false)
                                if (label.isBlank() || label == previousLabel) label = guess.label
                            }
                        }
                    },
                    label = {
                        Text(if (selectedPreset.needsKey) "API key" else "API key (usually blank)")
                    },
                    supportingText = {
                        Text(
                            selectedPreset.keyHint,
                            color = NanoTextDim
                        )
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL") },
                    singleLine = true,
                    supportingText = {
                        Text(
                            when {
                                selectedPreset.baseUrl != null && baseUrl == selectedPreset.baseUrl ->
                                    "${selectedPreset.label} endpoint — edit for a proxy or LAN IP"
                                selectedPreset.providerKind == ProviderPresets.KIND_GEMINI ->
                                    "Leave blank for Google's Gemini API"
                                selectedPreset.providerKind == ProviderPresets.KIND_LOCAL ->
                                    "Use your PC's LAN IP on a phone, e.g. http://192.168.1.5:11434/v1"
                                else ->
                                    "OpenAI-compatible endpoint, e.g. https://openrouter.ai/api/v1"
                            },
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
                onClick = {
                    onSave(
                        label.trim(),
                        kind,
                        apiKey.trim(),
                        baseUrl.trim().ifBlank { null }
                    )
                },
                enabled = canSave
            ) {
                Text(
                    "Save",
                    color = if (canSave) NanoPrimaryGlow else NanoTextDim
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
