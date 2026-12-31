package com.nanobot.data.repo

import android.content.Context
import com.nanobot.ai.ModelScanner
import com.nanobot.data.ProviderDao
import com.nanobot.data.ProviderEntity
import kotlinx.coroutines.flow.Flow

/**
 * Model / provider catalog. Built-in API providers are seeded on first run and
 * local models (.gguf files found on the device) are auto-detected by scanning
 * shared storage. Everything is listed for the user to pick from.
 */
class ProviderRepository(
    private val context: Context,
    private val dao: ProviderDao
) {

    private val scanner = ModelScanner()

    fun flowAll(): Flow<List<ProviderEntity>> = dao.flowAll()

    suspend fun add(kind: String, name: String, baseUrl: String? = null, autoDetected: Boolean = false) {
        if (dao.count(kind, name) > 0) return
        dao.insert(ProviderEntity(kind = kind, name = name, baseUrl = baseUrl, autoDetected = autoDetected))
    }

    suspend fun remove(id: Long) = dao.deleteById(id)

    /**
     * Seed the built-in catalog (if empty) then re-scan the device for local
     * models. Returns the number of locally detected models.
     */
    suspend fun refreshAutoDetect(): Int {
        seedBuiltIn()
        dao.clearDetected()
        val found = scanner.scan()
        found.forEach { model ->
            dao.insert(
                ProviderEntity(
                    kind = "local",
                    name = model.displayName,
                    baseUrl = "file://${model.path}",
                    autoDetected = true
                )
            )
        }
        return found.size
    }

    private suspend fun seedBuiltIn() {
        val builtIns = listOf(
            Triple("openai", "gpt-4o-mini", "https://api.openai.com/v1"),
            Triple("openai", "gpt-4o", "https://api.openai.com/v1"),
            Triple("openai", "openrouter:auto-router", "https://openrouter.ai/api/v1"),
            Triple("openai", "groq:llama-3.3-70b", "https://api.groq.com/openai/v1"),
            Triple("gemini", "gemini-1.5-flash", null),
            Triple("gemini", "gemini-1.5-pro", null),
            Triple("local", "llama.cpp server (127.0.0.1:8080)", "http://127.0.0.1:8080/v1")
        )
        builtIns.forEach { (kind, name, url) -> add(kind, name, url) }
    }
}