package com.nanobot.ai

import com.nanobot.data.ApiKeyEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class KeyTestResult(
    val ok: Boolean,
    val message: String,
    val latencyMs: Long,
    val modelCount: Int = 0
)

/**
 * Tests a vault key against the real provider endpoint without spending
 * tokens where possible (GET /models). Falls back to a 1-token completion only
 * for endpoints that don't expose /models.
 */
class KeyTester(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {

    suspend fun test(key: ApiKeyEntity): KeyTestResult = withContext(Dispatchers.IO) {
        val started = System.nanoTime()
        fun elapsed() = (System.nanoTime() - started) / 1_000_000L
        try {
            val result = if (key.providerKind == ProviderPresets.KIND_GEMINI) {
                testGemini(key)
            } else {
                testOpenAiCompatible(key)
            }
            result.copy(latencyMs = elapsed().coerceAtLeast(1))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            KeyTestResult(
                ok = false,
                message = e.message?.take(220) ?: "Connection failed",
                latencyMs = elapsed().coerceAtLeast(1)
            )
        }
    }

    private fun testGemini(key: ApiKeyEntity): KeyTestResult {
        if (key.apiKey.isBlank()) {
            return KeyTestResult(false, "Gemini needs an API key.", 0)
        }
        val base = (key.baseUrl?.trim()?.trimEnd('/')?.ifBlank { null }
            ?: "https://generativelanguage.googleapis.com/v1beta")
        val request = Request.Builder()
            .url("$base/models?key=${key.apiKey}")
            .get()
            .build()
        client.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return KeyTestResult(false, friendlyHttpError("Gemini", resp.code, body), 0)
            }
            val arr = JSONObject(body).optJSONArray("models")
            val count = arr?.length() ?: 0
            return KeyTestResult(true, "Key works — $count models available", 0, count)
        }
    }

    private fun testOpenAiCompatible(key: ApiKeyEntity): KeyTestResult {
        val preset = ProviderPresets.match(key)
        val base = ProviderPresets.resolvedBaseUrl(key)
            ?: preset?.baseUrl
            ?: OpenAiCompatibleProvider.DEFAULT_BASE_URL
        val needsKey = preset?.needsKey ?: (key.providerKind != ProviderPresets.KIND_LOCAL)
        if (needsKey && key.apiKey.isBlank()) {
            return KeyTestResult(false, "This provider needs an API key.", 0)
        }

        // 1) Cheap GET /models check.
        val modelsRequest = Request.Builder()
            .url("$base/models")
            .apply { if (key.apiKey.isNotBlank()) header("Authorization", "Bearer ${key.apiKey}") }
            .get()
            .build()
        client.newCall(modelsRequest).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.isSuccessful) {
                val arr = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull()
                val count = arr?.length() ?: 0
                return if (count > 0) {
                    KeyTestResult(true, "Key works — $count models available", 0, count)
                } else {
                    KeyTestResult(true, "Endpoint reachable", 0, 0)
                }
            }
            // Auth errors are decisive: don't retry with a paid completion.
            if (resp.code == 401 || resp.code == 403) {
                return KeyTestResult(false, friendlyHttpError("Provider", resp.code, body), 0)
            }
            // 404/405/400 on /models: fall through to a tiny completion probe.
            if (resp.code != 404 && resp.code != 405 && resp.code != 400 && resp.code != 429) {
                return KeyTestResult(false, friendlyHttpError("Provider", resp.code, body), 0)
            }
            if (resp.code == 429) {
                // Rate limited but the key is recognised.
                return KeyTestResult(true, "Key accepted (rate-limited right now)", 0)
            }
        }

        // 2) Tiny chat completion probe for endpoints without /models.
        val payload = JSONObject()
            .put("model", preset?.defaultModel ?: "gpt-4o-mini")
            .put("max_tokens", 1)
            .put(
                "messages",
                org.json.JSONArray().put(
                    JSONObject().put("role", "user").put("content", "ping")
                )
            )
        val chatRequest = Request.Builder()
            .url("$base/chat/completions")
            .apply { if (key.apiKey.isNotBlank()) header("Authorization", "Bearer ${key.apiKey}") }
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(OpenAiCompatibleProvider.JSON))
            .build()
        client.newCall(chatRequest).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            return if (resp.isSuccessful) {
                KeyTestResult(true, "Key works (chat probe succeeded)", 0)
            } else {
                KeyTestResult(false, friendlyHttpError("Provider", resp.code, body), 0)
            }
        }
    }

    companion object {
        /** Turn raw provider failures into short, actionable messages. */
        fun friendlyHttpError(provider: String, code: Int, body: String): String {
            val detail = extractApiError(body)
            return when (code) {
                401 -> "$provider: invalid API key (401). Check you pasted the full key."
                403 -> "$provider: key has no permission for this endpoint (403). $detail"
                404 -> "$provider: endpoint or model not found (404). Check the base URL and model name."
                429 -> "$provider: rate limit or quota exceeded (429). Try again later or check billing."
                400 -> "$provider: bad request (400). $detail"
                in 500..599 -> "$provider is having trouble (HTTP $code). Try again shortly."
                else -> "$provider returned HTTP $code. $detail"
            }.trim().take(260)
        }

        fun extractApiError(body: String): String {
            if (body.isBlank()) return ""
            val parsed = runCatching {
                val json = JSONObject(body)
                when {
                    json.optJSONObject("error") != null -> {
                        val err = json.optJSONObject("error")!!
                        err.optString("message").ifBlank { err.toString() }
                    }
                    json.optString("error").isNotBlank() -> json.optString("error")
                    json.optString("message").isNotBlank() -> json.optString("message")
                    else -> ""
                }
            }.getOrNull()
            return (parsed?.takeIf { it.isNotBlank() } ?: body.take(160))
                .replace("\n", " ")
                .take(180)
        }
    }
}
