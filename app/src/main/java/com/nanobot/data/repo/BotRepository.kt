package com.nanobot.data.repo

import com.nanobot.data.BotDao
import com.nanobot.data.BotEntity
import kotlinx.coroutines.flow.Flow

class BotRepository(private val dao: BotDao) {

    fun flowBots(ownerId: Long): Flow<List<BotEntity>> = dao.flowByOwner(ownerId)

    suspend fun get(botId: Long): BotEntity? = dao.getById(botId)

    suspend fun getByName(ownerId: Long, name: String): BotEntity? = dao.getByName(ownerId, name)

    suspend fun create(bot: BotEntity): Long = dao.insert(bot)

    suspend fun update(bot: BotEntity) = dao.update(bot)

    suspend fun delete(botId: Long) = dao.deleteById(botId)
}