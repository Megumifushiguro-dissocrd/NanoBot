package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.nanobot.AppContainer
import com.nanobot.data.BotEntity
import com.nanobot.data.MessageEntity
import com.nanobot.data.UserEntity
import com.nanobot.ui.Routes
import com.nanobot.ui.markdown.NanoMarkdownText
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoGlowBrush
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryDark
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * One conversation: a DM with a single bot ("dm:<botId>") or a group
 * ("group:<groupId>"). The engine persists + answers messages in the
 * background, this screen renders the flow with markdown, a typing indicator,
 * in-chat search and message management.
 */
@Composable
fun ChatScreen(container: AppContainer, nav: NavHostController, convId: String) {
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf<UserEntity?>(null) }
    var title by remember { mutableStateOf(convId) }
    var subtitle by remember { mutableStateOf<String?>(null) }
    var isGroup by remember { mutableStateOf(false) }
    var dmBot by remember { mutableStateOf<BotEntity?>(null) }
    var groupBots by remember { mutableStateOf<List<BotEntity>>(emptyList()) }
    var text by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selectedMessage by remember { mutableStateOf<MessageEntity?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(convId) {
        val u = container.auth.currentUser()
        if (u == null) {
            nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
            return@LaunchedEffect
        }
        user = u
        if (convId.startsWith("dm:")) {
            val botId = convId.removePrefix("dm:").toLongOrNull()
            val bot = if (botId != null) container.bots.get(botId) else null
            dmBot = bot
            title = bot?.name ?: "Chat"
            subtitle = null
        } else if (convId.startsWith("group:")) {
            val groupId = convId.removePrefix("group:").toLongOrNull()
            val roster = if (groupId != null) container.groups.roster(groupId) else null
            isGroup = true
            title = roster?.group?.name ?: "Group"
            groupBots = roster?.bots ?: emptyList()
            subtitle = roster?.let { "${it.bots.size} bots · ${it.users.size} members" }
        }
    }

    val messages by container.chats.messagesFlow(convId).collectAsState(initial = emptyList())
    val workingMap by container.engine.working.collectAsState()
    val busy = (workingMap[convId] ?: 0) > 0

    val shownMessages = remember(messages, query) {
        val q = query.trim()
        if (q.isEmpty()) messages
        else messages.filter {
            it.text.contains(q, ignoreCase = true) ||
                it.senderName.contains(q, ignoreCase = true)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, busy) {
        if (shownMessages.isNotEmpty()) listState.animateScrollToItem(shownMessages.lastIndex)
    }

    fun send() {
        val t = text.trim()
        if (t.isEmpty()) return
        // Fire and forget: the engine stores the message and runs the bots.
        container.engine.onUserMessage(convId, t)
        text = ""
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NanoBackground)
            .statusBarsPadding()
    ) {
        // ------------------------------------------------------------ top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = NanoText
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (dmBot != null) {
                            Modifier.clickable { dmBot?.let { nav.navigate(Routes.botEdit(it.id)) } }
                        } else Modifier
                    )
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NanoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = subtitle
                if (sub != null) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = NanoTextDim
                    )
                }
            }
            IconButton(onClick = {
                searchOpen = !searchOpen
                if (!searchOpen) query = ""
            }) {
                Icon(
                    imageVector = if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                    contentDescription = if (searchOpen) "Close search" else "Search chat",
                    tint = NanoPrimaryGlow
                )
            }
            if (messages.isNotEmpty()) {
                IconButton(onClick = { showClearDialog = true }) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Clear chat",
                        tint = NanoTextDim
                    )
                }
            }
        }

        if (searchOpen) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search this chat", color = NanoTextDim) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NanoPrimary,
                    unfocusedBorderColor = NanoBorder,
                    focusedTextColor = NanoText,
                    unfocusedTextColor = NanoText,
                    cursorColor = NanoPrimary,
                    focusedContainerColor = NanoSurfaceHigh,
                    unfocusedContainerColor = NanoSurfaceHigh
                )
            )
        }

        // ------------------------------------------------------------ messages
        if (shownMessages.isEmpty() && !busy) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (query.isNotBlank()) "No messages match \"$query\"."
                    else "Say hi to get started.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NanoTextDim
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shownMessages, key = { it.id }) { msg ->
                    MessageRow(
                        msg = msg,
                        isGroup = isGroup,
                        dmBot = dmBot,
                        groupBots = groupBots,
                        onLongPress = { selectedMessage = msg }
                    )
                }
                if (busy) {
                    item(key = "typing-indicator") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = NanoPrimaryGlow,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (isGroup) "Bots are thinking…"
                                else "${dmBot?.name ?: "Bot"} is thinking…",
                                style = MaterialTheme.typography.bodySmall,
                                color = NanoTextDim
                            )
                        }
                    }
                }
            }
        }

        // ------------------------------------------------------------ input bar
        HorizontalDivider(color = NanoBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NanoSurface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp),
                placeholder = {
                    Text(
                        text = if (isGroup) "Message… use @Name or @everyone"
                        else "Message $title…",
                        color = NanoTextDim
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NanoPrimary,
                    unfocusedBorderColor = NanoBorder,
                    focusedLabelColor = NanoPrimaryGlow,
                    unfocusedLabelColor = NanoTextDim,
                    focusedTextColor = NanoText,
                    unfocusedTextColor = NanoText,
                    cursorColor = NanoPrimary,
                    focusedContainerColor = NanoSurfaceHigh,
                    unfocusedContainerColor = NanoSurfaceHigh
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = { send() }, enabled = text.isNotBlank()) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = if (text.isNotBlank()) NanoPrimary else NanoTextDim
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = NanoSurface,
            title = { Text("Clear this chat?", color = NanoText) },
            text = {
                Text(
                    "All messages in \"$title\" will be deleted from this device. The " +
                        "conversation itself stays in your chat list.",
                    color = NanoTextDim
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    scope.launch { container.chats.clearMessages(convId) }
                }) {
                    Text("Clear", color = NanoDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = NanoTextDim)
                }
            }
        )
    }

    selectedMessage?.let { target ->
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            containerColor = NanoSurface,
            title = {
                Text(
                    "Message from ${target.senderName}",
                    color = NanoText,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    target.text.take(400),
                    color = NanoTextDim,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedMessage = null
                    scope.launch { container.chats.deleteMessage(target.id) }
                }) {
                    Text("Delete message", color = NanoDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedMessage = null }) {
                    Text("Cancel", color = NanoTextDim)
                }
            }
        )
    }
}

// ----------------------------------------------------------------------- pieces

@Composable
private fun MessageRow(
    msg: MessageEntity,
    isGroup: Boolean,
    dmBot: BotEntity?,
    groupBots: List<BotEntity>,
    onLongPress: () -> Unit
) {
    val pressModifier = Modifier.pointerInput(msg.id) {
        detectTapGestures(onLongPress = { onLongPress() })
    }

    when (msg.senderType) {
        "user" -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(pressModifier),
                horizontalArrangement = Arrangement.End
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(0.78f),
                    horizontalAlignment = Alignment.End
                ) {
                    Box(
                        modifier = Modifier
                            .clip(
                                RoundedCornerShape(
                                    topStart = 4.dp,
                                    topEnd = 18.dp,
                                    bottomStart = 18.dp,
                                    bottomEnd = 18.dp
                                )
                            )
                            .background(NanoPrimaryDark)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NanoText
                        )
                    }
                    Text(
                        text = formatTime(msg.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = NanoTextDim,
                        modifier = Modifier.padding(top = 2.dp, end = 4.dp)
                    )
                }
            }
        }

        "bot" -> {
            val bot = if (isGroup) {
                groupBots.firstOrNull { it.id == msg.senderId }
            } else {
                dmBot?.takeIf { it.id == msg.senderId }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(pressModifier),
                verticalAlignment = Alignment.Top
            ) {
                if (bot != null) {
                    MiniAvatar(bot)
                    Spacer(Modifier.width(8.dp))
                }
                Column(modifier = Modifier.fillMaxWidth(0.78f)) {
                    if (isGroup) {
                        Text(
                            text = msg.senderName,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = NanoPrimaryGlow,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(NanoSurface)
                            .border(1.dp, NanoBorder, RoundedCornerShape(18.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        NanoMarkdownText(
                            text = msg.text,
                            color = NanoText
                        )
                    }
                    Text(
                        text = formatTime(msg.createdAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = NanoTextDim,
                        modifier = Modifier.padding(top = 2.dp, start = 4.dp)
                    )
                }
            }
        }

        else -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(pressModifier),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = NanoTextDim,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniAvatar(bot: BotEntity) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(NanoGlowBrush),
        contentAlignment = Alignment.Center
    ) {
        val uri = bot.avatarUri
        if (uri != null) {
            AsyncImage(
                model = uri,
                contentDescription = bot.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = bot.name.take(1).uppercase(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = NanoText
            )
        }
    }
}

private fun formatTime(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
