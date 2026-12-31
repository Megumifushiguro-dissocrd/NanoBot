package com.nanobot.ai

import com.nanobot.data.ApiKeyEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** One chat message handed to an LLM provider. role: "system" | "user" | "assistant". */
data class ChatMsg(val role: String, val content: String)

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
    ): Result<String>
}

/**
 * OpenAI-compatible chat completions. Works with OpenAI, OpenRouter, Groq,
 * Together, local llama.cpp / Ollama / LM Studio servers, anything that speaks
 * the same protocol.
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
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = (baseUrl ?: DEFAULT_BASE_URL).trimEnd('/') + "/chat/completions"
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
            val request = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $apiKey")
                .header("Content-Type", "application/json")
                .post(body.toString().toRequestBody(JSON))
                .build()
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw Exception("Provider returned ${resp.code}: ${text.take(300)}")
                }
                JSONObject(text)
                    .getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .trim()
            }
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
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val base = (baseUrl ?: "https://generativelanguage.googleapis.com/v1beta")
                .trimEnd('/')
            val systemPrompt = messages.filter { it.role == "system" }.joinToString("\n") { it.content }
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
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw Exception("Gemini returned ${resp.code}: ${text.take(300)}")
                }
                JSONObject(text)
                    .getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .trim()
            }
        }
    }
}

object LlmFactory {
    fun forKind(kind: String?): LlmProvider = when (kind) {
        "gemini" -> GeminiProvider()
        "local", "openai", else -> OpenAiCompatibleProvider()
    }
}

/** Default model suggestions per provider kind, used by the bot editor. */
object ModelDefaults {
    fun modelFor(kind: String): String = when (kind) {
        "gemini" -> "gemini-1.5-flash"
        else -> "gpt-4o-mini"
    }

    fun baseUrlFor(kind: String, name: String): String? = when {
        kind == "gemini" -> null
        name.startsWith("openrouter:") -> "https://openrouter.ai/api/v1"
        name.startsWith("groq:") -> name.substringAfter("groq:") .let { "https://api.groq.com/openai/v1" }
        name.startsWith("llama.cpp") -> "http://127.0.0.1:8080/v1"
        kind == "local" -> "http://127.0.0.1:8080/v1"
        else -> OpenAiCompatibleProvider.DEFAULT_BASE_URL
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
    fun resolve(key: ApiKeyEntity, model: String?, providerKind: String?): ResolvedLlm {
        val kind = providerKind ?: key.providerKind
        val effectiveModel = model?.ifBlank { null }
            ?: ModelDefaults.modelFor(if (kind == "custom") key.providerKind else kind)
        // Strip pseudo-prefixes like "groq:llama-3.3-70b" down to the real model id.
        val cleanModel = if (effectiveModel.contains(":") && !effectiveModel.startsWith("file:")) {
            effectiveModel.substringAfter(":")
        } else effectiveModel
        val baseUrl = key.baseUrl ?: ModelDefaults.baseUrlFor(kind, effectiveModel)
        val provider = when {
            key.providerKind == "custom" -> OpenAiCompatibleProvider(kind = "openai")
            kind == "gemini" -> GeminiProvider()
            else -> OpenAiCompatibleProvider()
        }
        return ResolvedLlm(provider, cleanModel, key.apiKey, baseUrl)
    }
}