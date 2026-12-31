package com.nanobot.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): UserEntity?

    @Insert
    suspend fun insert(user: UserEntity): Long

    @Upsert
    suspend fun update(user: UserEntity)
}

@Dao
interface BotDao {
    @Query("SELECT * FROM bots WHERE ownerId = :ownerId ORDER BY createdAt ASC")
    fun flowByOwner(ownerId: Long): Flow<List<BotEntity>>

    @Query("SELECT * FROM bots WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): BotEntity?

    @Query("SELECT * FROM bots WHERE ownerId = :ownerId AND name = :name LIMIT 1")
    suspend fun getByName(ownerId: Long, name: String): BotEntity?

    @Insert
    suspend fun insert(bot: BotEntity): Long

    @Upsert
    suspend fun update(bot: BotEntity)

    @Query("DELETE FROM bots WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE conversationId = :convId ORDER BY createdAt ASC")
    fun flowConversation(convId: String): Flow<List<MessageEntity>>

    @Insert
    suspend fun insert(message: MessageEntity): Long

    @Query("DELETE FROM messages WHERE conversationId = :convId")
    suspend fun deleteConversation(convId: String)
}

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations WHERE ownerId = :ownerId ORDER BY updatedAt DESC")
    fun flowByOwner(ownerId: Long): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ConversationEntity?

    @Upsert
    suspend fun upsert(conversation: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups WHERE ownerId = :ownerId ORDER BY createdAt DESC")
    fun flowByOwner(ownerId: Long): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): GroupEntity?

    @Insert
    suspend fun insert(group: GroupEntity): Long

    @Upsert
    suspend fun update(group: GroupEntity)

    @Query("DELETE FROM groups WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface GroupMemberDao {
    @Query("SELECT * FROM group_members WHERE groupId = :groupId")
    fun flowMembers(groupId: Long): Flow<List<GroupMemberEntity>>

    @Query("SELECT * FROM group_members WHERE groupId = :groupId")
    suspend fun getMembers(groupId: Long): List<GroupMemberEntity>

    @Insert
    suspend fun insert(member: GroupMemberEntity)

    @Query(
        "SELECT COUNT(*) FROM group_members " +
            "WHERE groupId = :groupId AND memberType = :memberType AND memberId = :memberId"
    )
    suspend fun countMember(groupId: Long, memberType: String, memberId: Long): Int

    @Query("DELETE FROM group_members WHERE groupId = :groupId")
    suspend fun deleteForGroup(groupId: Long)
}

@Dao
interface ApiKeyDao {
    @Query("SELECT * FROM api_keys ORDER BY createdAt DESC")
    fun flowAll(): Flow<List<ApiKeyEntity>>

    @Query("SELECT * FROM api_keys WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ApiKeyEntity?

    @Insert
    suspend fun insert(key: ApiKeyEntity): Long

    @Upsert
    suspend fun update(key: ApiKeyEntity)

    @Query("DELETE FROM api_keys WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ProviderDao {
    @Query("SELECT * FROM providers ORDER BY autoDetected ASC, kind ASC, name ASC")
    fun flowAll(): Flow<List<ProviderEntity>>

    @Query("SELECT * FROM providers")
    suspend fun getAll(): List<ProviderEntity>

    @Query("SELECT COUNT(*) FROM providers WHERE kind = :kind AND name = :name")
    suspend fun count(kind: String, name: String): Int

    @Insert
    suspend fun insert(provider: ProviderEntity)

    @Query("DELETE FROM providers WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM providers WHERE autoDetected = 1")
    suspend fun clearDetected()
}

@Dao
interface SettingDao {
    @Query("SELECT value FROM settings WHERE `key` = :key LIMIT 1")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM settings")
    fun flowAll(): Flow<List<SettingEntity>>

    @Upsert
    suspend fun set(setting: SettingEntity)

    @Query("DELETE FROM settings WHERE `key` = :key")
    suspend fun remove(key: String)
}