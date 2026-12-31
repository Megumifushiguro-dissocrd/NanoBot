package com.nanobot.data.repo

import com.nanobot.AppContainer
import com.nanobot.data.BotEntity
import com.nanobot.data.MessageEntity
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class ImportSummary(
    val keys: Int,
    val bots: Int,
    val groups: Int,
    val messages: Int
)

/**
 * Local backup / restore as a single JSON file the user picks via the system
 * file picker. Nothing is uploaded anywhere.
 *
 * The export contains bots (prompts, permissions, model choices), groups,
 * chat history, vault keys (so restored bots keep working), and the main
 * behavior settings. Passwords and the user account itself are NOT exported.
 */
class BackupManager(private val container: AppContainer) {

    private val db get() = container.db
    private val exportedSettings = listOf(
        SettingsRepository.KEY_ISLAND_ENABLED,
        SettingsRepository.KEY_ISLAND_MODE,
        SettingsRepository.KEY_NOTIFICATIONS,
        SettingsRepository.KEY_TERMINAL
    )

    suspend fun exportJson(): Result<String> = runCatching {
        val user = container.auth.currentUser() ?: error("Sign in first.")
        val keys = db.apiKeyDao().flowAll().first()
        val keyLabelById = keys.associate { it.id to it.label }
        val bots = db.botDao().flowByOwner(user.id).first()
        val groups = db.groupDao().flowByOwner(user.id).first()
        val conversations = db.conversationDao().flowByOwner(user.id).first()

        val root = JSONObject()
            .put("app", "NanoBot")
            .put("format", 1)
            .put("exportedAt", System.currentTimeMillis())
            .put("username", user.username)

        val keyArr = JSONArray()
        keys.forEach { k ->
            keyArr.put(
                JSONObject()
                    .put("label", k.label)
                    .put("providerKind", k.providerKind)
                    .put("apiKey", k.apiKey)
                    .putOpt("baseUrl", k.baseUrl)
            )
        }
        root.put("keys", keyArr)

        val botArr = JSONArray()
        bots.forEach { b ->
            botArr.put(
                JSONObject()
                    .put("exportId", b.id)
                    .put("name", b.name)
                    .put("description", b.description)
                    .put("systemPrompt", b.systemPrompt)
                    .putOpt("providerKind", b.providerKind)
                    .putOpt("model", b.model)
                    .put("canTerminal", b.canTerminal)
                    .put("canNetwork", b.canNetwork)
                    .put("canTalkToBots", b.canTalkToBots)
                    .putOpt("keyLabel", b.apiKeyId?.let { keyLabelById[it] })
            )
        }
        root.put("bots", botArr)

        val groupArr = JSONArray()
        groups.forEach { g ->
            val members = db.groupMemberDao().getMembers(g.id)
            val botIds = JSONArray()
            members.filter { it.memberType == "bot" }.forEach { botIds.put(it.memberId) }
            val usernames = JSONArray()
            members.filter { it.memberType == "user" }.forEach { m ->
                db.userDao().getById(m.memberId)?.let { usernames.put(it.username) }
            }
            groupArr.put(
                JSONObject()
                    .put("exportId", g.id)
                    .put("name", g.name)
                    .put("botExportIds", botIds)
                    .put("usernames", usernames)
            )
        }
        root.put("groups", groupArr)

        val chatArr = JSONArray()
        conversations.forEach { c ->
            val messages = db.messageDao().flowConversation(c.id).first()
            val msgArr = JSONArray()
            messages.forEach { m ->
                msgArr.put(
                    JSONObject()
                        .put("senderType", m.senderType)
                        .putOpt("senderId", m.senderId)
                        .put("senderName", m.senderName)
                        .put("text", m.text)
                        .put("createdAt", m.createdAt)
                )
            }
            chatArr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("title", c.title)
                    .put("isGroup", c.isGroup)
                    .put("messages", msgArr)
            )
        }
        root.put("chats", chatArr)

        val settingsObj = JSONObject()
        exportedSettings.forEach { key ->
            val value = container.settings.getString(key, "")
            if (value.isNotEmpty()) settingsObj.put(key, value)
        }
        root.put("settings", settingsObj)
        root.toString(2)
    }

    suspend fun importJson(json: String): Result<ImportSummary> = runCatching {
        val user = container.auth.currentUser() ?: error("Sign in first.")
        val root = JSONObject(json)
        require(root.optString("app") == "NanoBot") { "That file is not a Nano Bot backup." }

        // ---- 1. keys ------------------------------------------------------
        val existingKeys = db.apiKeyDao().flowAll().first()
        val keyIdByLabel = mutableMapOf<String, Long>()
        var importedKeys = 0
        val keyArr = root.optJSONArray("keys") ?: JSONArray()
        for (i in 0 until keyArr.length()) {
            val o = keyArr.optJSONObject(i) ?: continue
            val label = o.optString("label").ifBlank { "Imported key" }
            val apiKey = o.optString("apiKey")
            val kind = o.optString("providerKind").ifBlank { "openai" }
            val baseUrl = o.optString("baseUrl").takeIf { it.isNotBlank() && it != "null" }
            val existing = existingKeys.firstOrNull { it.label == label && it.apiKey == apiKey }
            val id = if (existing != null) {
                existing.id
            } else {
                importedKeys++
                container.keys.add(label, kind, apiKey, baseUrl)
            }
            keyIdByLabel[label] = id
        }

        // ---- 2. bots ------------------------------------------------------
        val botIdMap = mutableMapOf<Long, Long>()
        var importedBots = 0
        val botsArr = root.optJSONArray("bots") ?: JSONArray()
        for (i in 0 until botsArr.length()) {
            val o = botsArr.optJSONObject(i) ?: continue
            val oldId = o.optLong("exportId", i.toLong() + 1)
            val desiredName = o.optString("name").ifBlank { "Imported bot" }
            val name = container.bots.uniqueName(user.id, desiredName)
            val keyLabel = o.optString("keyLabel").takeIf { it.isNotBlank() && it != "null" }
            val newId = container.bots.create(
                BotEntity(
                    ownerId = user.id,
                    name = name,
                    description = o.optString("description"),
                    systemPrompt = o.optString("systemPrompt"),
                    providerKind = o.optString("providerKind").takeIf { it.isNotBlank() && it != "null" },
                    model = o.optString("model").takeIf { it.isNotBlank() && it != "null" },
                    canTerminal = o.optBoolean("canTerminal", false),
                    canNetwork = o.optBoolean("canNetwork", false),
                    canTalkToBots = o.optBoolean("canTalkToBots", true),
                    apiKeyId = keyLabel?.let { keyIdByLabel[it] }
                )
            )
            botIdMap[oldId] = newId
            importedBots++
            container.chats.ensureConversation(
                container.chats.dmId(newId),
                user.id,
                name,
                isGroup = false
            )
        }

        // ---- 3. groups ----------------------------------------------------
        val groupIdMap = mutableMapOf<Long, Long>()
        var importedGroups = 0
        val groupsArr = root.optJSONArray("groups") ?: JSONArray()
        for (i in 0 until groupsArr.length()) {
            val o = groupsArr.optJSONObject(i) ?: continue
            val oldId = o.optLong("exportId", i.toLong() + 10_000)
            val groupName = o.optString("name").ifBlank { "Imported group" }
            val newGroupId = container.groups.create(groupName, user.id)
            groupIdMap[oldId] = newGroupId
            o.optJSONArray("botExportIds")?.let { ids ->
                for (j in 0 until ids.length()) {
                    val mapped = botIdMap[ids.optLong(j)]
                    if (mapped != null) container.groups.addBot(newGroupId, mapped)
                }
            }
            o.optJSONArray("usernames")?.let { users ->
                for (j in 0 until users.length()) {
                    val handle = users.optString(j)
                    if (handle.isNotBlank()) {
                        container.groups.addUserByUsername(newGroupId, handle)
                    }
                }
            }
            val convId = container.chats.groupConvId(newGroupId)
            container.chats.ensureConversation(convId, user.id, groupName, isGroup = true)
            container.chats.addSystemMessage(convId, "Group restored from backup.")
            importedGroups++
        }

        // ---- 4. chats -----------------------------------------------------
        var importedMessages = 0
        val chatsArr = root.optJSONArray("chats") ?: JSONArray()
        for (i in 0 until chatsArr.length()) {
            val c = chatsArr.optJSONObject(i) ?: continue
            val oldConvId = c.optString("id")
            val isGroup = c.optBoolean("isGroup", false)
            val newConvId: String? = if (isGroup) {
                oldConvId.removePrefix("group:").toLongOrNull()
                    ?.let { groupIdMap[it] }
                    ?.let { container.chats.groupConvId(it) }
            } else {
                oldConvId.removePrefix("dm:").toLongOrNull()
                    ?.let { botIdMap[it] }
                    ?.let { container.chats.dmId(it) }
            }
            if (newConvId == null) continue
            container.chats.ensureConversation(
                newConvId,
                user.id,
                c.optString("title", "Imported chat"),
                isGroup
            )
            val msgs = c.optJSONArray("messages") ?: continue
            for (j in 0 until msgs.length()) {
                val m = msgs.optJSONObject(j) ?: continue
                val senderType = m.optString("senderType", "system")
                val oldSender: Long? = if (m.isNull("senderId")) null else m.optLong("senderId")
                val newSender: Long? = when (senderType) {
                    "bot" -> oldSender?.let { botIdMap[it] } ?: oldSender
                    "user" -> user.id
                    else -> null
                }
                container.chats.addMessage(
                    MessageEntity(
                        conversationId = newConvId,
                        senderType = senderType,
                        senderId = newSender,
                        senderName = m.optString("senderName", "Nano Bot"),
                        text = m.optString("text"),
                        createdAt = m.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                importedMessages++
            }
        }

        // ---- 5. settings --------------------------------------------------
        root.optJSONObject("settings")?.let { s ->
            exportedSettings.forEach { key ->
                if (s.has(key) && !s.isNull(key)) {
                    container.settings.set(key, s.optString(key))
                }
            }
        }

        ImportSummary(
            keys = importedKeys,
            bots = importedBots,
            groups = importedGroups,
            messages = importedMessages
        )
    }
}
