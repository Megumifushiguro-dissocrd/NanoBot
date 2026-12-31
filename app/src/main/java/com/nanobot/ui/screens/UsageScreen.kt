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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.ai.UsagePricing
import com.nanobot.data.BotEntity
import com.nanobot.data.UsageRecordEntity
import com.nanobot.data.repo.UsageGroup
import com.nanobot.data.repo.UsageRepository
import com.nanobot.data.repo.UsageTotals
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Usage & costs: every LLM call made from this device is listed in a local
 * ledger with real token counts (when the provider reports them) and an
 * estimated cost per model. BYOK with visibility — no surprises on the bill.
 */
@Composable
fun UsageScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()
    val records by container.usage.flowAll().collectAsState(initial = emptyList())
    val keys by container.keys.flowKeys().collectAsState(initial = emptyList())

    var bots by remember { mutableStateOf<List<BotEntity>>(emptyList()) }
    var grouping by remember { mutableStateOf("key") }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val user = container.auth.currentUser()
        if (user != null) {
            bots = container.bots.flowBots(user.id).first()
        }
    }

    val totals = remember(records) { UsageRepository.summarize(records) }
    val keyLabels = remember(keys) { keys.associate { it.id to it.label } }
    val botNames = remember(bots) { bots.associate { it.id to it.name } }
    val groups: List<UsageGroup> = remember(records, keyLabels, botNames, grouping) {
        if (grouping == "key") UsageRepository.groupByKey(records, keyLabels)
        else UsageRepository.groupByBot(records, botNames)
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
                    "Usage & costs",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = NanoText,
                    modifier = Modifier.weight(1f)
                )
                if (records.isNotEmpty()) {
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Clear usage history",
                            tint = NanoDanger
                        )
                    }
                }
            }

            UsageCard {
                Text(
                    "Every bot call is logged on this device with the token counts your " +
                        "provider reports. Costs are estimates based on public per-token " +
                        "prices — check your provider bill for the exact number.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // ------------------------------------------------------ totals card
            UsageCard {
                Text(
                    "ALL TIME",
                    color = NanoPrimaryGlow,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Row(Modifier.fillMaxWidth()) {
                    UsageStat("Calls", totals.calls.toString(), Modifier.weight(1f))
                    UsageStat(
                        "Est. cost",
                        UsagePricing.formatUsd(totals.estimatedUsd),
                        Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    UsageStat(
                        "Prompt tokens",
                        UsagePricing.formatTokens(totals.promptTokens),
                        Modifier.weight(1f)
                    )
                    UsageStat(
                        "Output tokens",
                        UsagePricing.formatTokens(totals.completionTokens),
                        Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth()) {
                    UsageStat(
                        "Success rate",
                        if (totals.calls == 0) "—"
                        else "${(totals.successRate * 100).toInt()}%",
                        Modifier.weight(1f)
                    )
                    UsageStat(
                        "Avg latency",
                        if (totals.calls == 0) "—" else "${totals.avgLatencyMs} ms",
                        Modifier.weight(1f)
                    )
                }
            }

            // ------------------------------------------------------ grouping
            if (records.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("key" to "By key", "bot" to "By bot").forEach { (id, label) ->
                        FilterChip(
                            selected = grouping == id,
                            onClick = { grouping = id },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedLabelColor = Color(0xFF04070D),
                                selectedContainerColor = NanoPrimary,
                                labelColor = NanoTextDim,
                                containerColor = NanoSurfaceHigh
                            ),
                        )
                    }
                }

                groups.forEach { group ->
                    UsageCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                group.label,
                                color = NanoText,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                UsagePricing.formatUsd(group.totals.estimatedUsd),
                                color = NanoPrimaryGlow,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            "${group.totals.calls} calls · " +
                                "${UsagePricing.formatTokens(group.totals.totalTokens)} tokens · " +
                                "${(group.totals.successRate * 100).toInt()}% ok · " +
                                "avg ${group.totals.avgLatencyMs} ms",
                            color = NanoTextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // -------------------------------------------------- recent calls
                Text(
                    "RECENT CALLS",
                    color = NanoPrimaryGlow,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
                records.take(40).forEach { record ->
                    UsageRecordRow(record, keyLabels, botNames)
                }
            } else {
                Text(
                    "No calls yet. Once a bot replies, every request shows up here with " +
                        "its tokens, latency and estimated cost.",
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            Spacer(Modifier.height(4.dp))
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = NanoSurface,
            title = { Text("Clear usage history?", color = NanoText) },
            text = {
                Text(
                    "This removes the local ledger of past API calls. Your keys, bots and " +
                        "chats are not touched.",
                    color = NanoTextDim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    scope.launch { container.usage.clear() }
                }) {
                    Text("Clear", color = NanoDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = NanoTextDim)
                }
            }
        )
    }
}

@Composable
private fun UsageCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(NanoSurface, RoundedCornerShape(16.dp))
            .border(1.dp, NanoBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content
    )
}

@Composable
private fun UsageStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(vertical = 4.dp)) {
        Text(
            value,
            color = NanoText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(label, color = NanoTextDim, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun UsageRecordRow(
    record: UsageRecordEntity,
    keyLabels: Map<Long, String>,
    botNames: Map<Long, String>
) {
    val dotColor = if (record.success) NanoSuccess else NanoDanger
    Column(
        Modifier
            .fillMaxWidth()
            .background(NanoSurface, RoundedCornerShape(12.dp))
            .border(1.dp, NanoBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(7.dp)
                    .height(7.dp)
                    .background(dotColor, RoundedCornerShape(50))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = record.model.ifBlank { record.providerKind.ifBlank { "unknown model" } },
                color = NanoText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatUsageTime(record.createdAt),
                color = NanoTextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
        val bot = record.botId?.let { botNames[it] } ?: "Unknown bot"
        val key = record.keyId?.let { keyLabels[it] } ?: "No key"
        Text(
            text = "$bot · $key · ${record.latencyMs} ms",
            color = NanoTextDim,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (record.success) {
            val cost = UsagePricing.estimateUsd(
                record.model,
                record.promptTokens,
                record.completionTokens,
                providerKind = record.providerKind
            )
            Text(
                text = "${UsagePricing.formatTokens(record.promptTokens.toLong())} in · " +
                    "${UsagePricing.formatTokens(record.completionTokens.toLong())} out · " +
                    "~${UsagePricing.formatUsd(cost)}",
                color = NanoPrimaryGlow,
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text(
                text = record.error?.takeIf { it.isNotBlank() } ?: "Request failed",
                color = NanoDanger,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    Spacer(Modifier.height(6.dp))
}

private fun formatUsageTime(ts: Long): String =
    SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date(ts))
