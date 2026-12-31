package com.nanobot.ai

import com.nanobot.data.ApiKeyEntity

/**
 * Known BYOK providers. Selecting a preset in the key vault fills in the
 * provider kind, base URL and a sensible default model, so the user only has
 * to paste the key they already own.
 */
data class ProviderPreset(
    val id: String,
    val label: String,
    /** "openai" | "gemini" | "custom" | "local" */
    val providerKind: String,
    val baseUrl: String?,
    val defaultModel: String,
    val keyHint: String,
    val needsKey: Boolean = true,
    val keyPrefix: String? = null,
    val docsUrl: String? = null
)

object ProviderPresets {

    const val KIND_OPENAI = "openai"
    const val KIND_GEMINI = "gemini"
    const val KIND_CUSTOM = "custom"
    const val KIND_LOCAL = "local"

    val all: List<ProviderPreset> = listOf(
        ProviderPreset(
            id = "openai",
            label = "OpenAI",
            providerKind = KIND_OPENAI,
            baseUrl = "https://api.openai.com/v1",
            defaultModel = "gpt-4o-mini",
            keyHint = "sk-…",
            keyPrefix = "sk-",
            docsUrl = "https://platform.openai.com/api-keys"
        ),
        ProviderPreset(
            id = "openrouter",
            label = "OpenRouter",
            providerKind = KIND_CUSTOM,
            baseUrl = "https://openrouter.ai/api/v1",
            defaultModel = "openai/gpt-4o-mini",
            keyHint = "sk-or-…",
            keyPrefix = "sk-or-",
            docsUrl = "https://openrouter.ai/keys"
        ),
        ProviderPreset(
            id = "groq",
            label = "Groq",
            providerKind = KIND_CUSTOM,
            baseUrl = "https://api.groq.com/openai/v1",
            defaultModel = "llama-3.3-70b-versatile",
            keyHint = "gsk_…",
            keyPrefix = "gsk_",
            docsUrl = "https://console.groq.com/keys"
        ),
        ProviderPreset(
            id = "deepseek",
            label = "DeepSeek",
            providerKind = KIND_CUSTOM,
            baseUrl = "https://api.deepseek.com/v1",
            defaultModel = "deepseek-chat",
            keyHint = "sk-…",
            keyPrefix = "sk-",
            docsUrl = "https://platform.deepseek.com/api_keys"
        ),
        ProviderPreset(
            id = "together",
            label = "Together AI",
            providerKind = KIND_CUSTOM,
            baseUrl = "https://api.together.xyz/v1",
            defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
            keyHint = "together key",
            docsUrl = "https://api.together.ai/settings/api-keys"
        ),
        ProviderPreset(
            id = "mistral",
            label = "Mistral",
            providerKind = KIND_CUSTOM,
            baseUrl = "https://api.mistral.ai/v1",
            defaultModel = "mistral-small-latest",
            keyHint = "mistral key",
            docsUrl = "https://console.mistral.ai/api-keys"
        ),
        ProviderPreset(
            id = "xai",
            label = "xAI Grok",
            providerKind = KIND_CUSTOM,
            baseUrl = "https://api.x.ai/v1",
            defaultModel = "grok-2-latest",
            keyHint = "xai-…",
            keyPrefix = "xai-",
            docsUrl = "https://console.x.ai"
        ),
        ProviderPreset(
            id = "gemini",
            label = "Google Gemini",
            providerKind = KIND_GEMINI,
            baseUrl = null,
            defaultModel = "gemini-1.5-flash",
            keyHint = "AIza…",
            keyPrefix = "AIza",
            docsUrl = "https://aistudio.google.com/app/apikey"
        ),
        ProviderPreset(
            id = "ollama",
            label = "Ollama (PC)",
            providerKind = KIND_LOCAL,
            baseUrl = "http://127.0.0.1:11434/v1",
            defaultModel = "llama3.2",
            keyHint = "Not required",
            needsKey = false
        ),
        ProviderPreset(
            id = "llamacpp",
            label = "llama.cpp",
            providerKind = KIND_LOCAL,
            baseUrl = "http://127.0.0.1:8080/v1",
            defaultModel = "local-model",
            keyHint = "Not required",
            needsKey = false
        ),
        ProviderPreset(
            id = "lmstudio",
            label = "LM Studio",
            providerKind = KIND_LOCAL,
            baseUrl = "http://127.0.0.1:1234/v1",
            defaultModel = "local-model",
            keyHint = "Not required",
            needsKey = false
        ),
        ProviderPreset(
            id = "custom",
            label = "Custom endpoint",
            providerKind = KIND_CUSTOM,
            baseUrl = null,
            defaultModel = "gpt-4o-mini",
            keyHint = "Your key"
        )
    )

    fun byId(id: String): ProviderPreset =
        all.firstOrNull { it.id == id } ?: all.last()

    /** Match a saved key to the closest preset by base URL, then by kind. */
    fun match(key: ApiKeyEntity): ProviderPreset? {
        val url = normalizeBaseUrl(key.baseUrl)
        if (url != null) {
            all.firstOrNull { normalizeBaseUrl(it.baseUrl) == url }?.let { return it }
        }
        return when (key.providerKind) {
            KIND_GEMINI -> byId("gemini")
            KIND_OPENAI -> byId("openai")
            KIND_LOCAL -> byId("llamacpp")
            else -> null
        }
    }

    /** Base URL for a key: explicit value, preset default, or OpenAI's endpoint. */
    fun resolvedBaseUrl(key: ApiKeyEntity): String? {
        val explicit = normalizeBaseUrl(key.baseUrl)
        if (explicit != null) return explicit
        return match(key)?.baseUrl ?: if (key.providerKind == KIND_OPENAI) {
            "https://api.openai.com/v1"
        } else null
    }

    /**
     * Guess which provider a pasted key belongs to from its prefix. Returns
     * null when there is no clear signal (user keeps their selection).
     */
    fun guessByKeyPrefix(key: String): ProviderPreset? {
        val k = key.trim()
        if (k.isEmpty()) return null
        return all.firstOrNull { preset ->
            preset.keyPrefix != null && preset.needsKey && k.startsWith(preset.keyPrefix, ignoreCase = true)
        }
    }

    fun normalizeBaseUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
        return withScheme.trimEnd('/')
    }

    /** "sk-proj-••••4821" style masking for lists; never reveals most of the key. */
    fun maskKey(key: String): String {
        val k = key.trim()
        return when {
            k.isEmpty() -> "(no key)"
            k.length <= 8 -> "••••"
            else -> "••••" + k.takeLast(4)
        }
    }

    fun labelForKind(kind: String): String =
        all.firstOrNull { it.providerKind == kind && it.id == kind }?.label
            ?: when (kind) {
                KIND_OPENAI -> "OpenAI"
                KIND_GEMINI -> "Gemini"
                KIND_CUSTOM -> "Custom"
                KIND_LOCAL -> "Local"
                else -> kind
            }
}
