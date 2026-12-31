package com.nanobot.ai

import com.nanobot.data.ApiKeyEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One chat message handed to an LLM provider. role: "system" | "user" | "assistant". */
data class ChatMsg(val role: String, val content: String)

/** A provider reply plus real token counts when the provider reports them. */
data class LlmResponse(
    val text: String,
    val promptTokens: Int = 0,
    val completionTokens: Int = 0
)

/**
 * A model backend. Nano Bot talks directly to providers from the device —
 * there is no NanoBot middleman server.
 */
interface LlmProvider {
    /** "openai" | "gemini" | "local" */
    val kind: String

    suspend fun complete(
        model: String,
        messages: List<ChatMsg>,
        apiKey: String,
        baseUrl: String?
    ): Result<LlmResponse>
}

/** Shared HTTP retry helper: retries once on 408/429/5xx with short backoff. */
internal object LlmHttp {
    private val retryable = setOf(408, 429, 500, 502, 503, 504)

    suspend fun execute(client: OkHttpClient, request: Request, maxAttempts: Int = 2): Response {
        var attempt = 0
        while (true) {
            val response = client.newCall(request).execute()
            if (response.isSuccessful || attempt >= maxAttempts - 1 || response.code !in retryable) {
                return response
            }
            val retryAfterSeconds = response.header("Retry-After")?.toLongOrNull()
            val waitMs = if (retryAfterSeconds != null) {
                retryAfterSeconds.coerceIn(0, 4) * 1000L
            } else {
                700L * (attempt + 1)
            }
            response.close()
            delay(waitMs)
            attempt++
        }
    }
}

/**
 * OpenAI-compatible chat completions. Works with OpenAI, OpenRouter, Groq,
 * DeepSeek, Together, Mistral, xAI, local llama.cpp / Ollama / LM Studio
 * servers — anything that speaks the same protocol.
 */
class OpenAiCompatibleProvider(
    override val kind: String = "openai",
    private val client: OkHttpClient = defaultClient()
) : LlmProvider {

    override suspend fun complete(
        model: String,
        messages: List<ChatMsg>,
        apiKey: String,
        baseUrl: String?
    ): Result<LlmResponse> = withContext(Dispatchers.IO) {
        try {
            val base = ProviderPresets.normalizeBaseUrl(baseUrl) ?: DEFAULT_BASE_URL
            val url = "$base/chat/completions"
            val body = JSONObject()
                .put("model", model)
                .put(
                    "messages",
                    JSONArray().apply {
                        messages.forEach {
                            put(JSONObject().put("role", it.role).put("content", it.content))
                        }
                    }
                )
            val builder = Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(JSON))
            if (apiKey.isNotBlank()) builder.header("Authorization", "Bearer $apiKey")
            LlmHttp.execute(client, builder.build()).use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw Exception(KeyTester.friendlyHttpError("Provider", resp.code, text))
                }
                val json = JSONObject(text)
                val content = json.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    .orEmpty()
                    .trim()
                if (content.isBlank()) {
                    val apiError = json.optJSONObject("error")?.optString("message").orEmpty()
                    throw Exception(
                        if (apiError.isNotBlank()) "Provider error: $apiError"
                        else "The provider returned an empty reply. Try another model."
                    )
                }
                val usage = json.optJSONObject("usage")
                Result.success(
                    LlmResponse(
                        text = content,
                        promptTokens = usage?.optInt("prompt_tokens", 0) ?: 0,
                        completionTokens = usage?.optInt("completion_tokens", 0) ?: 0
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://api.openai.com/v1"
        val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .build()
    }
}

/** Google Gemini (generativelanguage REST API). */
class GeminiProvider(
    private val client: OkHttpClient = OpenAiCompatibleProvider.defaultClient()
) : LlmProvider {

    override val kind = "gemini"

    override suspend fun complete(
        model: String,
        messages: List<ChatMsg>,
        apiKey: String,
        baseUrl: String?
    ): Result<LlmResponse> = withContext(Dispatchers.IO) {
        try {
            val base = ProviderPresets.normalizeBaseUrl(baseUrl)
                ?: "https://generativelanguage.googleapis.com/v1beta"
            val systemPrompt = messages.filter { it.role == "system" }
                .joinToString("\n") { it.content }
            val contents = JSONArray().apply {
                messages.filter { it.role != "system" }.forEach {
                    put(
                        JSONObject()
                            .put("role", if (it.role == "assistant") "model" else "user")
                            .put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", it.content))
                            )
                    )
                }
            }
            val body = JSONObject().put("contents", contents).apply {
                if (systemPrompt.isNotBlank()) {
                    put(
                        "systemInstruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", systemPrompt))
                        )
                    )
                }
            }
            val request = Request.Builder()
                .url("$base/models/$model:generateContent?key=$apiKey")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(OpenAiCompatibleProvider.JSON))
                .build()
            LlmHttp.execute(client, request).use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw Exception(KeyTester.friendlyHttpError("Gemini", resp.code, text))
                }
                val json = JSONObject(text)
                val candidates = json.optJSONArray("candidates")
                if (candidates == null || candidates.length() == 0) {
                    val blocked = json.optJSONObject("promptFeedback")
                        ?.optString("blockReason")
                        .orEmpty()
                    throw Exception(
                        if (blocked.isNotBlank()) "Gemini blocked this prompt ($blocked)."
                        else "Gemini returned no reply."
                    )
                }
                val content = candidates
                    .optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text")
                    .orEmpty()
                    .trim()
                if (content.isBlank()) {
                    throw Exception("Gemini returned an empty reply. Try another model.")
                }
                val usage = json.optJSONObject("usageMetadata")
                Result.success(
                    LlmResponse(
                        text = content,
                        promptTokens = usage?.optInt("promptTokenCount", 0) ?: 0,
                        completionTokens = usage?.optInt("candidatesTokenCount", 0) ?: 0
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

object LlmFactory {
    fun forKind(kind: String?): LlmProvider = when (kind) {
        "gemini" -> GeminiProvider()
        else -> OpenAiCompatibleProvider()
    }
}

/** Default model suggestions per provider kind, used by the bot editor. */
object ModelDefaults {
    fun modelFor(kind: String): String = when (kind) {
        "gemini" -> "gemini-1.5-flash"
        "local" -> "local-model"
        else -> "gpt-4o-mini"
    }

    fun baseUrlFor(kind: String, name: String): String? {
        val n = name.lowercase()
        return when {
            kind == "gemini" -> null
            n.startsWith("openrouter:") -> "https://openrouter.ai/api/v1"
            n.startsWith("groq:") -> "https://api.groq.com/openai/v1"
            n.startsWith("deepseek:") -> "https://api.deepseek.com/v1"
            n.startsWith("together:") -> "https://api.together.xyz/v1"
            n.startsWith("mistral:") -> "https://api.mistral.ai/v1"
            n.startsWith("xai:") -> "https://api.x.ai/v1"
            n.startsWith("ollama:") -> "http://127.0.0.1:11434/v1"
            n.startsWith("llama.cpp") -> "http://127.0.0.1:8080/v1"
            kind == "local" -> "http://127.0.0.1:8080/v1"
            else -> OpenAiCompatibleProvider.DEFAULT_BASE_URL
        }
    }
}

/**
 * Small helper: an ApiKeyEntity + bot model selection -> (provider, model, key, baseUrl).
 */
data class ResolvedLlm(
    val provider: LlmProvider,
    val model: String,
    val apiKey: String,
    val baseUrl: String?
)

object LlmResolver {

    /** Pseudo-prefixes used by the catalog; real model ids keep their tags (e.g. llama3:8b). */
    private val PSEUDO_PREFIXES = listOf(
        "openrouter:", "groq:", "together:", "mistral:", "deepseek:", "xai:",
        "gemini:", "openai:"
    )

    fun cleanModel(model: String): String {
        val lower = model.lowercase()
        val prefix = PSEUDO_PREFIXES.firstOrNull { lower.startsWith(it) } ?: return model
        return model.substring(prefix.length).ifBlank { model }
    }

    fun resolve(key: ApiKeyEntity, model: String?, providerKind: String?): ResolvedLlm {
        val kind = providerKind?.takeIf { it.isNotBlank() } ?: key.providerKind
        val effectiveModel = model?.takeIf { it.isNotBlank() } ?: ModelDefaults.modelFor(kind)
        val cleanModel = cleanModel(effectiveModel)
        val baseUrl = key.baseUrl?.trim()?.ifBlank { null }
            ?: ModelDefaults.baseUrlFor(kind, effectiveModel)
        val provider = if (kind == "gemini") GeminiProvider() else OpenAiCompatibleProvider(kind = kind)
        return ResolvedLlm(
            provider = provider,
            model = cleanModel,
            apiKey = key.apiKey,
            baseUrl = baseUrl
        )
    }
}
