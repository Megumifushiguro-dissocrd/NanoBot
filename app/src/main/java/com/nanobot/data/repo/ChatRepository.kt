package com.nanobot.data.repo

import com.nanobot.data.ConversationDao
import com.nanobot.data.ConversationEntity
import com.nanobot.data.MessageDao
import com.nanobot.data.MessageEntity
import com.nanobot.data.NanoDatabase
import kotlinx.coroutines.flow.Flow

/**
 * All chats stay on the user's device. A conversation id is either
 * "dm:<botId>" (direct message with a bot) or "group:<groupId>".
 */
class ChatRepository(db: NanoDatabase) {

    private val messageDao: MessageDao = db.messageDao()
    private val conversationDao: ConversationDao = db.conversationDao()

    fun dmId(botId: Long) = "dm:$botId"
    fun groupConvId(groupId: Long) = "group:$groupId"

    fun messagesFlow(convId: String): Flow<List<MessageEntity>> = messageDao.flowConversation(convId)

    fun conversationsFlow(ownerId: Long): Flow<List<ConversationEntity>> =
        conversationDao.flowByOwner(ownerId)

    suspend fun conversation(convId: String): ConversationEntity? = conversationDao.getById(convId)

    suspend fun ensureConversation(
        convId: String,
        ownerId: Long,
        title: String,
        isGroup: Boolean
    ) {
        val existing = conversationDao.getById(convId)
        if (existing == null) {
            conversationDao.upsert(
                ConversationEntity(
                    id = convId,
                    ownerId = ownerId,
                    title = title,
                    isGroup = isGroup
                )
            )
        }
    }

    suspend fun addMessage(message: MessageEntity) {
        messageDao.insert(message)
        conversationDao.getById(message.conversationId)?.let { conv ->
            conversationDao.upsert(
                conv.copy(
                    lastMessage = message.text.take(120),
                    updatedAt = message.createdAt
                )
            )
        }
    }

    suspend fun addSystemMessage(convId: String, text: String) {
        addMessage(
            MessageEntity(
                conversationId = convId,
                senderType = "system",
                senderName = "Nano Bot",
                text = text
            )
        )
    }

    suspend fun deleteMessage(messageId: Long) = messageDao.deleteById(messageId)

    /** Clear the messages but keep the conversation row (and its title). */
    suspend fun clearMessages(convId: String) {
        messageDao.deleteConversation(convId)
        conversationDao.getById(convId)?.let { conv ->
            conversationDao.upsert(
                conv.copy(lastMessage = "", updatedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun deleteConversation(convId: String) {
        messageDao.deleteConversation(convId)
        conversationDao.deleteById(convId)
    }
}
