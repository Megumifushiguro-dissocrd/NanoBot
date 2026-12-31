package com.nanobot

import android.content.Context
import com.nanobot.ai.KeyTester
import com.nanobot.ai.ModelScanner
import com.nanobot.data.NanoDatabase
import com.nanobot.data.repo.AuthRepository
import com.nanobot.data.repo.BackupManager
import com.nanobot.data.repo.BotRepository
import com.nanobot.data.repo.ChatRepository
import com.nanobot.data.repo.GroupRepository
import com.nanobot.data.repo.KeyVault
import com.nanobot.data.repo.ProviderRepository
import com.nanobot.data.repo.SettingsRepository
import com.nanobot.data.repo.UsageRepository
import com.nanobot.service.AgentEngine

/**
 * Manual dependency container (no DI framework needed for an app this size).
 * Everything is constructed once and shared across the whole app.
 */
class AppContainer(val context: Context) {

    val db: NanoDatabase = NanoDatabase.getInstance(context)

    val settings: SettingsRepository = SettingsRepository(db.settingDao())
    val auth: AuthRepository = AuthRepository(context, db.userDao(), db.botDao(), db.settingDao())
    val bots: BotRepository = BotRepository(db)
    val chats: ChatRepository = ChatRepository(db)
    val groups: GroupRepository = GroupRepository(db)
    val keys: KeyVault = KeyVault(db.apiKeyDao(), db.botDao(), db.settingDao())
    val usage: UsageRepository = UsageRepository(db.usageDao())
    val providers: ProviderRepository = ProviderRepository(context, db.providerDao())
    val modelScanner: ModelScanner = ModelScanner()
    val keyTester: KeyTester = KeyTester()
    val backup: BackupManager = BackupManager(this)

    /** Runs bot tasks, bot-to-bot conversations and terminal commands. */
    val engine: AgentEngine = AgentEngine(this)

    /**
     * Final onboarding step: set the organization name, seed the personal
     * agent "Nano" and open a DM with the greeting.
     */
    suspend fun finishOnboarding(orgName: String): Result<com.nanobot.data.UserEntity> {
        val user = auth.currentUser() ?: return Result.failure(Exception("Not signed in."))
        val result = auth.completeSetup(user.id, orgName)
        result.getOrNull()?.let { u ->
            val nano = bots.getByName(u.id, "Nano")
            if (nano != null) {
                val convId = chats.dmId(nano.id)
                chats.ensureConversation(convId, u.id, "Nano", isGroup = false)
                chats.addMessage(
                    com.nanobot.data.MessageEntity(
                        conversationId = convId,
                        senderType = "bot",
                        senderId = nano.id,
                        senderName = "Nano",
                        text = "Hi! I am your personal agent. Everything I do runs right here on " +
                            "your device — no cloud. What should we build first?"
                    )
                )
            }
        }
        return result
    }
}
