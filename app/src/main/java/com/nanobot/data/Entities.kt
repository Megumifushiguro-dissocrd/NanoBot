package com.nanobot.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Every table lives on the user's device. Nano Bot has no backend.
 */

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val email: String,
    val passwordHash: String? = null,
    val salt: String? = null,
    val orgName: String = "",
    val isGoogle: Boolean = false,
    val verified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "bots",
    indices = [Index("ownerId"), Index(value = ["ownerId", "name"], unique = true)]
)
data class BotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: Long,
    val name: String,
    val description: String = "",
    val avatarUri: String? = null,
    val systemPrompt: String = "",
    /** Which [ApiKeyEntity] this bot uses. Null = user must pick one from the vault. */
    val apiKeyId: Long? = null,
    /** "openai" | "gemini" | "local" */
    val providerKind: String? = null,
    val model: String? = null,
    val canTerminal: Boolean = false,
    val canNetwork: Boolean = false,
    val canTalkToBots: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    indices = [Index("conversationId")]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: String,
    /** "user" | "bot" | "system" */
    val senderType: String,
    val senderId: Long? = null,
    val senderName: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val ownerId: Long,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "group_members")
data class GroupMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val groupId: Long,
    /** "bot" | "user" */
    val memberType: String,
    val memberId: Long
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    /** "dm:<botId>" or "group:<groupId>" */
    @PrimaryKey val id: String,
    val ownerId: Long,
    val title: String,
    val isGroup: Boolean,
    val lastMessage: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "api_keys")
data class ApiKeyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    /** "openai" | "gemini" | "custom" | "local" */
    val providerKind: String,
    val apiKey: String,
    /** Optional base URL for OpenAI-compatible endpoints (OpenRouter, Groq, local llama.cpp...). */
    val baseUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    /** Epoch millis of the last connection test; 0 means never tested. */
    @ColumnInfo(defaultValue = "0")
    val lastTestedAt: Long = 0,
    /** "ok" | "failed" | null (never tested). */
    val lastTestStatus: String? = null,
    val lastTestMessage: String? = null
)

/**
 * One LLM call made by a bot. Used by the Usage & costs dashboard so the
 * owner can see exactly what each key/bot spends — BYOK with visibility.
 */
@Entity(
    tableName = "usage_records",
    indices = [Index("keyId"), Index("botId"), Index("createdAt")]
)
data class UsageRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val keyId: Long? = null,
    val botId: Long? = null,
    val conversationId: String? = null,
    val providerKind: String = "",
    val model: String = "",
    val promptTokens: Int = 0,
    val completionTokens: Int = 0,
    val latencyMs: Long = 0,
    val success: Boolean = true,
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "providers")
data class ProviderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** "openai" | "gemini" | "local" */
    val kind: String,
    /** Model name or provider label. */
    val name: String,
    val baseUrl: String? = null,
    val autoDetected: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)