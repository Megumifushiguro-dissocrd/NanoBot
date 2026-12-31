package com.nanobot.data.repo

import com.nanobot.data.SettingDao
import com.nanobot.data.SettingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Key/value settings, stored on-device in Room.
 */
class SettingsRepository(private val dao: SettingDao) {

    companion object {
        const val KEY_CURRENT_USER = "current_user_id"
        const val KEY_ISLAND_ENABLED = "island_enabled"
        const val KEY_ISLAND_MODE = "island_mode" // "alert_only" | "all_times"
        const val KEY_NOTIFICATIONS = "notifications_enabled"
        const val KEY_TERMINAL = "terminal_enabled"
        const val KEY_GITHUB_TOKEN = "github_token"
        const val KEY_GITHUB_USER = "github_user"
        const val KEY_GMAIL_TOKEN = "gmail_token"
        const val KEY_GMAIL_USER = "gmail_user"
        const val KEY_DEFAULT_KEY = "default_api_key_id"
        const val KEY_TERMINAL_HISTORY = "terminal_history"

        const val MODE_ALERT_ONLY = "alert_only"
        const val MODE_ALL_TIMES = "all_times"
    }

    val all: Flow<Map<String, String>> =
        dao.flowAll().map { rows -> rows.associate { it.key to it.value } }

    suspend fun getString(key: String, default: String = ""): String =
        dao.get(key) ?: default

    suspend fun getBoolean(key: String, default: Boolean = false): Boolean =
        dao.get(key)?.toBooleanStrictOrNull() ?: default

    suspend fun set(key: String, value: String) = dao.set(SettingEntity(key, value))

    suspend fun setBoolean(key: String, value: Boolean) = set(key, value.toString())

    suspend fun remove(key: String) = dao.remove(key)

    val islandEnabled: Flow<Boolean> =
        all.map { it[KEY_ISLAND_ENABLED]?.toBooleanStrictOrNull() ?: false }

    val islandMode: Flow<String> =
        all.map { it[KEY_ISLAND_MODE] ?: MODE_ALERT_ONLY }
}