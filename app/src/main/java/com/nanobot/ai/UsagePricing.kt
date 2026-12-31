package com.nanobot.ai

/**
 * Rough, transparent cost estimates (USD per 1M tokens) for the Usage & costs
 * dashboard. Prices change often, so the UI labels every number as an estimate;
 * the token counts themselves come straight from the provider's `usage` block.
 */
object UsagePricing {

    private data class Rate(val match: Regex, val inputPerM: Double, val outputPerM: Double)

    private val rates = listOf(
        Rate(Regex("^gpt-4o-mini", RegexOption.IGNORE_CASE), 0.15, 0.60),
        Rate(Regex("^gpt-4o", RegexOption.IGNORE_CASE), 2.50, 10.00),
        Rate(Regex("^gpt-4\\.1-mini", RegexOption.IGNORE_CASE), 0.40, 1.60),
        Rate(Regex("^gpt-4\\.1", RegexOption.IGNORE_CASE), 2.00, 8.00),
        Rate(Regex("^gpt-4-turbo", RegexOption.IGNORE_CASE), 10.00, 30.00),
        Rate(Regex("^o[13]-mini", RegexOption.IGNORE_CASE), 1.10, 4.40),
        Rate(Regex("^o[13]($|-)", RegexOption.IGNORE_CASE), 10.00, 40.00),
        Rate(Regex("^gemini-1\\.5-flash", RegexOption.IGNORE_CASE), 0.075, 0.30),
        Rate(Regex("^gemini-1\\.5-pro", RegexOption.IGNORE_CASE), 1.25, 5.00),
        Rate(Regex("^gemini-2\\.0-flash", RegexOption.IGNORE_CASE), 0.10, 0.40),
        Rate(Regex("^gemini-2\\.5-flash", RegexOption.IGNORE_CASE), 0.15, 0.60),
        Rate(Regex("^gemini-2\\.5-pro", RegexOption.IGNORE_CASE), 1.25, 10.00),
        Rate(Regex("^deepseek-chat", RegexOption.IGNORE_CASE), 0.27, 1.10),
        Rate(Regex("^deepseek-reasoner", RegexOption.IGNORE_CASE), 0.55, 2.19),
        Rate(Regex("^claude-.*sonnet", RegexOption.IGNORE_CASE), 3.00, 15.00),
        Rate(Regex("^claude-.*haiku", RegexOption.IGNORE_CASE), 0.80, 4.00),
        Rate(Regex("^claude-.*opus", RegexOption.IGNORE_CASE), 15.00, 75.00),
        Rate(Regex("^mistral-small", RegexOption.IGNORE_CASE), 0.20, 0.60),
        Rate(Regex("^mistral-large", RegexOption.IGNORE_CASE), 2.00, 6.00),
        Rate(Regex("^grok-", RegexOption.IGNORE_CASE), 2.00, 10.00),
        Rate(Regex("^llama", RegexOption.IGNORE_CASE), 0.20, 0.30),
        Rate(Regex("^qwen", RegexOption.IGNORE_CASE), 0.20, 0.60)
    )

    /** Unknown models fall back to a modest blend so totals stay in the ballpark. */
    private const val FALLBACK_INPUT = 0.50
    private const val FALLBACK_OUTPUT = 1.50

    fun isLocalModel(model: String, baseUrl: String? = null): Boolean {
        val m = model.lowercase()
        val url = baseUrl?.lowercase().orEmpty()
        return m.contains("local") || m.contains("llama.cpp") || m.contains("ollama") ||
            url.startsWith("file://") || url.contains("127.0.0.1") || url.contains("localhost")
    }

    fun estimateUsd(
        model: String,
        promptTokens: Int,
        completionTokens: Int,
        baseUrl: String? = null,
        providerKind: String? = null
    ): Double {
        if (promptTokens <= 0 && completionTokens <= 0) return 0.0
        if (providerKind == "local" || isLocalModel(model, baseUrl)) return 0.0
        val clean = model.substringAfter(':').ifBlank { model }.trim()
        val rate = rates.firstOrNull { it.match.containsMatchIn(clean) }
        val input = rate?.inputPerM ?: FALLBACK_INPUT
        val output = rate?.outputPerM ?: FALLBACK_OUTPUT
        return (promptTokens / 1_000_000.0) * input + (completionTokens / 1_000_000.0) * output
    }

    fun formatUsd(usd: Double): String = when {
        usd <= 0.0 -> "\$0.00"
        usd < 0.01 -> "<\$0.01"
        else -> String.format(java.util.Locale.US, "\$%.2f", usd)
    }

    fun formatTokens(count: Long): String = when {
        count >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(java.util.Locale.US, "%.1fk", count / 1_000.0)
        else -> count.toString()
    }
}
