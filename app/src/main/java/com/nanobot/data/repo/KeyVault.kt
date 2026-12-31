package com.nanobot.data.repo

import com.nanobot.data.ApiKeyDao
import com.nanobot.data.ApiKeyEntity
import com.nanobot.data.BotDao
import kotlinx.coroutines.flow.Flow

/**
 * The API key vault. Every bot gets its own key; if a bot has no key assigned
 * the app asks the user to pick one from the vault slots — several bots can
 * share a single key. Keys never leave the device except as Bearer tokens to
 * the provider the user chose for that key.
 */
class KeyVault(private val dao: ApiKeyDao, private val botDao: BotDao) {

    fun flowKeys(): Flow<List<ApiKeyEntity>> = dao.flowAll()

    suspend fun get(keyId: Long): ApiKeyEntity? = dao.getById(keyId)

    suspend fun add(label: String, providerKind: String, apiKey: String, baseUrl: String?): Long =
        dao.insert(
            ApiKeyEntity(
                label = label.trim(),
                providerKind = providerKind,
                apiKey = apiKey.trim(),
                baseUrl = baseUrl?.trim()?.ifBlank { null }
            )
        )

    suspend fun update(key: ApiKeyEntity) = dao.update(key)

    suspend fun delete(keyId: Long) = dao.deleteById(keyId)

    /** The key assigned to a bot, or null when the user still needs to pick one. */
    suspend fun resolveForBot(botId: Long): ApiKeyEntity? {
        val bot = botDao.getById(botId) ?: return null
        val keyId = bot.apiKeyId ?: return null
        return dao.getById(keyId)
    }

    suspend fun assignKey(botId: Long, keyId: Long) {
        val bot = botDao.getById(botId) ?: return
        botDao.update(bot.copy(apiKeyId = keyId))
    }

    suspend fun unassignKey(botId: Long) {
        val bot = botDao.getById(botId) ?: return
        botDao.update(bot.copy(apiKeyId = null))
    }
}