package com.nanobot.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
        SettingEntity::class,
        UsageRecordEntity::class
    ],
    version = 2,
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
    abstract fun usageDao(): UsageDao

    companion object {
        @Volatile
        private var INSTANCE: NanoDatabase? = null

        /** v1.1 -> v1.2: key test status columns + usage tracking table. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE api_keys ADD COLUMN lastTestedAt INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL("ALTER TABLE api_keys ADD COLUMN lastTestStatus TEXT")
                db.execSQL("ALTER TABLE api_keys ADD COLUMN lastTestMessage TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS usage_records (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        keyId INTEGER,
                        botId INTEGER,
                        conversationId TEXT,
                        providerKind TEXT NOT NULL,
                        model TEXT NOT NULL,
                        promptTokens INTEGER NOT NULL,
                        completionTokens INTEGER NOT NULL,
                        latencyMs INTEGER NOT NULL,
                        success INTEGER NOT NULL,
                        error TEXT,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_usage_records_keyId ON usage_records (keyId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_usage_records_botId ON usage_records (botId)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_usage_records_createdAt " +
                        "ON usage_records (createdAt)"
                )
            }
        }

        fun getInstance(context: Context): NanoDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NanoDatabase::class.java,
                    "nanobot.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}