package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBorder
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

/**
 * One conversation: a DM with a single bot ("dm:<botId>") or a group
 * ("group:<groupId>"). The engine persists + answers messages in the
 * background, this screen just renders the flow.
 */
@Composable
fun ChatScreen(container: AppContainer, nav: NavHostController, convId: String) {
    var user by remember { mutableStateOf<UserEntity?>(null) }
    var title by remember { mutableStateOf(convId) }
    var subtitle by remember { mutableStateOf<String?>(null) }
    var isGroup by remember { mutableStateOf(false) }
    var dmBot by remember { mutableStateOf<BotEntity?>(null) }
    var groupBots by remember { mutableStateOf<List<BotEntity>>(emptyList()) }
    var text by remember { mutableStateOf("") }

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

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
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
            Column(modifier = Modifier.weight(1f)) {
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
        }

        // ------------------------------------------------------------ messages
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                MessageRow(
                    msg = msg,
                    isGroup = isGroup,
                    dmBot = dmBot,
                    groupBots = groupBots
                )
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { send() }),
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
}

// ----------------------------------------------------------------------- pieces

@Composable
private fun MessageRow(
    msg: MessageEntity,
    isGroup: Boolean,
    dmBot: BotEntity?,
    groupBots: List<BotEntity>
) {
    when (msg.senderType) {
        "user" -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                modifier = Modifier.fillMaxWidth(),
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
                        modifier = Modifier.padding(top = 2.dp, start = 4.dp)
                    )
                }
            }
        }

        else -> {
            Box(
                modifier = Modifier.fillMaxWidth(),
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
