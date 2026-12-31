package com.nanobot.data.repo

import com.nanobot.ai.UsagePricing
import com.nanobot.data.UsageDao
import com.nanobot.data.UsageRecordEntity
import kotlinx.coroutines.flow.Flow

/** Roll-up numbers shown on the Usage & costs screen. */
data class UsageTotals(
    val calls: Int = 0,
    val failures: Int = 0,
    val promptTokens: Long = 0,
    val completionTokens: Long = 0,
    val estimatedUsd: Double = 0.0,
    val avgLatencyMs: Long = 0
) {
    val totalTokens: Long get() = promptTokens + completionTokens
    val successRate: Float
        get() = if (calls == 0) 1f else (calls - failures).toFloat() / calls.toFloat()
}

data class UsageGroup(
    val groupId: Long?,
    val label: String,
    val totals: UsageTotals
)

/**
 * Local usage ledger for every LLM call. Lets the BYOK user see which key and
 * which bot is spending tokens, with an estimated cost per model.
 */
class UsageRepository(private val dao: UsageDao) {

    fun flowRecent(limit: Int = 200): Flow<List<UsageRecordEntity>> = dao.flowRecent(limit)

    /** Recent 5000 records — plenty for the dashboard and cheap to aggregate. */
    fun flowAll(): Flow<List<UsageRecordEntity>> = dao.flowRecent(5000)

    suspend fun record(record: UsageRecordEntity) = dao.insert(record)

    suspend fun clear() = dao.clear()

    suspend fun deleteForKey(keyId: Long) = dao.deleteForKey(keyId)

    companion object {
        fun summarize(records: List<UsageRecordEntity>): UsageTotals {
            if (records.isEmpty()) return UsageTotals()
            var failures = 0
            var prompt = 0L
            var completion = 0L
            var usd = 0.0
            var latencySum = 0L
            records.forEach { r ->
                if (!r.success) failures++
                prompt += r.promptTokens
                completion += r.completionTokens
                usd += UsagePricing.estimateUsd(
                    r.model,
                    r.promptTokens,
                    r.completionTokens,
                    providerKind = r.providerKind
                )
                latencySum += r.latencyMs
            }
            return UsageTotals(
                calls = records.size,
                failures = failures,
                promptTokens = prompt,
                completionTokens = completion,
                estimatedUsd = usd,
                avgLatencyMs = latencySum / records.size
            )
        }

        fun groupByKey(
            records: List<UsageRecordEntity>,
            keyLabels: Map<Long, String>
        ): List<UsageGroup> =
            records.groupBy { it.keyId }
                .map { (keyId, rows) ->
                    UsageGroup(
                        groupId = keyId,
                        label = keyId?.let { keyLabels[it] ?: "Deleted key #$it" } ?: "No key",
                        totals = summarize(rows)
                    )
                }
                .sortedByDescending { it.totals.totalTokens }

        fun groupByBot(
            records: List<UsageRecordEntity>,
            botNames: Map<Long, String>
        ): List<UsageGroup> =
            records.groupBy { it.botId }
                .map { (botId, rows) ->
                    UsageGroup(
                        groupId = botId,
                        label = botId?.let { botNames[it] ?: "Deleted bot #$it" } ?: "Unknown bot",
                        totals = summarize(rows)
                    )
                }
                .sortedByDescending { it.totals.totalTokens }
    }
}
