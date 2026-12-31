package com.nanobot.data.repo

import com.nanobot.data.ApiKeyDao
import com.nanobot.data.ApiKeyEntity
import com.nanobot.data.BotDao
import com.nanobot.data.SettingDao
import kotlinx.coroutines.flow.Flow

/**
 * The API key vault (BYOK — bring your own key).
 *
 * Every bot gets its own key; if a bot has no key assigned the vault falls back
 * to the user's chosen default key, and bots may also share a single key. Keys
 * never leave the device except as credentials sent directly to the provider
 * the user chose for that key.
 */
class KeyVault(
    private val dao: ApiKeyDao,
    private val botDao: BotDao,
    private val settingDao: SettingDao
) {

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

    /**
     * Delete a key and unlink every bot that pointed at it. The default key
     * setting is cleared as well so nothing keeps a dangling reference.
     */
    suspend fun delete(keyId: Long) {
        dao.deleteById(keyId)
        botDao.clearKeyRefs(keyId)
        if (settingDao.get(SettingsRepository.KEY_DEFAULT_KEY) == keyId.toString()) {
            settingDao.remove(SettingsRepository.KEY_DEFAULT_KEY)
        }
    }

    /** The key assigned to a bot, or the default vault key, or null. */
    suspend fun resolveForBot(botId: Long): ApiKeyEntity? {
        val bot = botDao.getById(botId) ?: return null
        val keyId = bot.apiKeyId
        if (keyId != null) {
            val assigned = dao.getById(keyId)
            if (assigned != null) return assigned
        }
        return defaultKey()
    }

    suspend fun defaultKey(): ApiKeyEntity? {
        val id = settingDao.get(SettingsRepository.KEY_DEFAULT_KEY)?.toLongOrNull() ?: return null
        return dao.getById(id)
    }

    suspend fun defaultKeyId(): Long? =
        settingDao.get(SettingsRepository.KEY_DEFAULT_KEY)?.toLongOrNull()

    suspend fun setDefaultKey(keyId: Long?) {
        if (keyId == null) {
            settingDao.remove(SettingsRepository.KEY_DEFAULT_KEY)
        } else {
            settingDao.set(
                com.nanobot.data.SettingEntity(SettingsRepository.KEY_DEFAULT_KEY, keyId.toString())
            )
        }
    }

    suspend fun assignKey(botId: Long, keyId: Long) {
        val bot = botDao.getById(botId) ?: return
        botDao.update(bot.copy(apiKeyId = keyId))
    }

    suspend fun unassignKey(botId: Long) {
        val bot = botDao.getById(botId) ?: return
        botDao.update(bot.copy(apiKeyId = null))
    }

    suspend fun botsUsing(keyId: Long): Int = botDao.countUsingKey(keyId)

    /** Persist the result of a connection test shown in the vault UI. */
    suspend fun recordTest(keyId: Long, ok: Boolean, message: String) {
        val key = dao.getById(keyId) ?: return
        dao.update(
            key.copy(
                lastTestedAt = System.currentTimeMillis(),
                lastTestStatus = if (ok) "ok" else "failed",
                lastTestMessage = message.take(240)
            )
        )
    }
}
