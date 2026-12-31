package com.nanobot.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        BotEntity::class,
        MessageEntity::class,
        GroupEntity::class,
        GroupMemberEntity::class,
        ConversationEntity::class,
        ApiKeyEntity::class,
        ProviderEntity::class,
        SettingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NanoDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun botDao(): BotDao
    abstract fun messageDao(): MessageDao
    abstract fun conversationDao(): ConversationDao
    abstract fun groupDao(): GroupDao
    abstract fun groupMemberDao(): GroupMemberDao
    abstract fun apiKeyDao(): ApiKeyDao
    abstract fun providerDao(): ProviderDao
    abstract fun settingDao(): SettingDao

    companion object {
        @Volatile
        private var INSTANCE: NanoDatabase? = null

        fun getInstance(context: Context): NanoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NanoDatabase::class.java,
                    "nanobot.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}