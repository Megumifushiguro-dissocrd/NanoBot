package com.nanobot.data.repo

import com.nanobot.data.BotDao
import com.nanobot.data.BotEntity
import com.nanobot.data.GroupDao
import com.nanobot.data.GroupEntity
import com.nanobot.data.GroupMemberDao
import com.nanobot.data.GroupMemberEntity
import com.nanobot.data.NanoDatabase
import com.nanobot.data.UserDao
import com.nanobot.data.UserEntity
import kotlinx.coroutines.flow.Flow

/** Who is in a group: bots + other device users (added by username). */
data class GroupRoster(
    val group: GroupEntity,
    val bots: List<BotEntity>,
    val users: List<UserEntity>
)

class GroupRepository(private val db: NanoDatabase) {

    private val groupDao: GroupDao = db.groupDao()
    private val memberDao: GroupMemberDao = db.groupMemberDao()
    private val botDao: BotDao = db.botDao()
    private val userDao: UserDao = db.userDao()

    fun flowGroups(ownerId: Long): Flow<List<GroupEntity>> = groupDao.flowByOwner(ownerId)

    suspend fun create(name: String, ownerId: Long): Long =
        groupDao.insert(GroupEntity(name = name.trim(), ownerId = ownerId))

    suspend fun addBot(groupId: Long, botId: Long) {
        if (memberDao.countMember(groupId, "bot", botId) == 0) {
            memberDao.insert(GroupMemberEntity(groupId = groupId, memberType = "bot", memberId = botId))
        }
    }

    suspend fun removeBot(groupId: Long, botId: Long) {
        memberDao.deleteMember(groupId, "bot", botId)
    }

    suspend fun removeUser(groupId: Long, userId: Long) {
        memberDao.deleteMember(groupId, "user", userId)
    }

    /** Add another user to the group by their Nano Bot username (on-device directory). */
    suspend fun addUserByUsername(groupId: Long, username: String): Result<UserEntity> {
        val user = userDao.getByUsername(username.trim())
            ?: return Result.failure(Exception("No user named \"$username\" on this device."))
        if (memberDao.countMember(groupId, "user", user.id) == 0) {
            memberDao.insert(GroupMemberEntity(groupId = groupId, memberType = "user", memberId = user.id))
        }
        return Result.success(user)
    }

    fun membersFlow(groupId: Long): Flow<List<GroupMemberEntity>> = memberDao.flowMembers(groupId)

    suspend fun roster(groupId: Long): GroupRoster? {
        val group = groupDao.getById(groupId) ?: return null
        val members = memberDao.getMembers(groupId)
        val bots = members.filter { it.memberType == "bot" }.mapNotNull { botDao.getById(it.memberId) }
        val users = members.filter { it.memberType == "user" }.mapNotNull { userDao.getById(it.memberId) }
        return GroupRoster(group, bots, users)
    }

    suspend fun botsIn(groupId: Long): List<BotEntity> =
        memberDao.getMembers(groupId)
            .filter { it.memberType == "bot" }
            .mapNotNull { botDao.getById(it.memberId) }

    /** Delete a group, its members and its chat history. */
    suspend fun delete(groupId: Long) {
        memberDao.deleteForGroup(groupId)
        groupDao.deleteById(groupId)
        val convId = "group:$groupId"
        db.messageDao().deleteConversation(convId)
        db.conversationDao().deleteById(convId)
    }
}
