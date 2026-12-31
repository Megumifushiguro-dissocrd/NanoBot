package com.nanobot.data.repo

import com.nanobot.data.BotEntity
import com.nanobot.data.NanoDatabase
import kotlinx.coroutines.flow.Flow

class BotRepository(db: NanoDatabase) {

    private val dao = db.botDao()
    private val conversationDao = db.conversationDao()
    private val messageDao = db.messageDao()
    private val memberDao = db.groupMemberDao()

    fun flowBots(ownerId: Long): Flow<List<BotEntity>> = dao.flowByOwner(ownerId)

    suspend fun get(botId: Long): BotEntity? = dao.getById(botId)

    suspend fun getByName(ownerId: Long, name: String): BotEntity? = dao.getByName(ownerId, name)

    suspend fun create(bot: BotEntity): Long = dao.insert(bot)

    /** Save edits and keep the DM conversation title in sync with the bot name. */
    suspend fun update(bot: BotEntity) {
        dao.update(bot)
        val convId = "dm:${bot.id}"
        val conv = conversationDao.getById(convId)
        if (conv != null && conv.title != bot.name) {
            conversationDao.rename(convId, bot.name)
        }
    }

    /**
     * Delete a bot plus its DM chat and group memberships so no orphaned
     * conversations or member rows are left behind.
     */
    suspend fun delete(botId: Long) {
        dao.deleteById(botId)
        memberDao.deleteByMember("bot", botId)
        val convId = "dm:$botId"
        messageDao.deleteConversation(convId)
        conversationDao.deleteById(convId)
    }

    /** Copy a bot (same prompt/permissions/key/model) under a unique name. */
    suspend fun duplicate(bot: BotEntity, newName: String): Long {
        val copy = bot.copy(
            id = 0,
            name = uniqueName(bot.ownerId, newName),
            createdAt = System.currentTimeMillis()
        )
        val id = dao.insert(copy)
        return id
    }

    suspend fun uniqueName(ownerId: Long, desired: String): String {
        val base = desired.trim().ifBlank { "Bot" }
        if (dao.getByName(ownerId, base) == null) return base
        var i = 2
        while (i < 1000) {
            val candidate = "$base $i"
            if (dao.getByName(ownerId, candidate) == null) return candidate
            i++
        }
        return "$base ${System.currentTimeMillis() % 10000}"
    }
}
