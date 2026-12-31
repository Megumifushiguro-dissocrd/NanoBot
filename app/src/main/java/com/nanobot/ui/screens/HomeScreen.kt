package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.nanobot.AppContainer
import com.nanobot.data.BotEntity
import com.nanobot.data.ConversationEntity
import com.nanobot.data.UserEntity
import com.nanobot.ui.Routes
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBackgroundBrush
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoGlowBrush
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim

/**
 * Home: the user's bots on top, all chats below. Everything is local.
 */
@Composable
fun HomeScreen(container: AppContainer, nav: NavHostController) {
    var user by remember { mutableStateOf<UserEntity?>(null) }

    LaunchedEffect(Unit) {
        val u = container.auth.currentUser()
        if (u == null) {
            nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
        } else {
            user = u
            container.providers.ensureSeeded()
        }
    }

    val bots by container.bots.flowBots(user?.id ?: 0L).collectAsState(initial = emptyList())
    val chats by container.chats.conversationsFlow(user?.id ?: 0L)
        .collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val shownBots = remember(bots, trimmedQuery) {
        if (trimmedQuery.isEmpty()) bots
        else bots.filter {
            it.name.contains(trimmedQuery, ignoreCase = true) ||
                it.description.contains(trimmedQuery, ignoreCase = true)
        }
    }
    val shownChats = remember(chats, trimmedQuery) {
        if (trimmedQuery.isEmpty()) chats
        else chats.filter {
            it.title.contains(trimmedQuery, ignoreCase = true) ||
                it.lastMessage.contains(trimmedQuery, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NanoBackgroundBrush)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // ------------------------------------------------------------ top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nano Bot",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = NanoText
                    )
                    val org = user?.orgName
                    if (!org.isNullOrBlank()) {
                        Text(
                            text = org,
                            style = MaterialTheme.typography.bodySmall,
                            color = NanoPrimaryGlow
                        )
                    }
                }
                IconButton(onClick = { nav.navigate(Routes.GROUP_CREATE) }) {
                    Icon(
                        imageVector = Icons.Filled.Group,
                        contentDescription = "New group",
                        tint = NanoPrimaryGlow
                    )
                }
                IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = NanoPrimaryGlow
                    )
                }
            }

            // ------------------------------------------------------------ search
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                placeholder = { Text("Search bots & chats", color = NanoTextDim) },
                leadingIcon = {
                    Icon(
                        Icons.Filled.Search,
                        contentDescription = null,
                        tint = NanoTextDim
                    )
                },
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

            // ------------------------------------------------------------ your bots
            Text(
                text = "YOUR BOTS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = NanoTextDim,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp)
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(shownBots, key = { it.id }) { bot ->
                    BotCard(bot = bot, onClick = { nav.navigate(Routes.botEdit(bot.id)) })
                }
                item {
                    AddBotCard(onClick = { nav.navigate(Routes.botEdit(null)) })
                }
            }

            Spacer(Modifier.height(20.dp))

            // ------------------------------------------------------------ chats
            Text(
                text = "CHATS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = NanoTextDim,
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
            if (shownChats.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (chats.isEmpty()) {
                            "No chats yet — tap + to create your first bot."
                        } else {
                            "No chats match \"$trimmedQuery\"."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = NanoTextDim
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(shownChats, key = { it.id }) { conv ->
                        ConversationCard(
                            conv = conv,
                            onClick = { nav.navigate(Routes.chat(conv.id)) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { nav.navigate(Routes.botEdit(null)) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            containerColor = NanoPrimary,
            contentColor = NanoBackground
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = "New bot")
        }
    }
}

// ----------------------------------------------------------------------- pieces

@Composable
private fun BotCard(bot: BotEntity, onClick: () -> Unit) {
    val uri = bot.avatarUri
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .then(
                    if (uri != null) Modifier.background(NanoSurfaceHigh)
                    else Modifier.background(NanoGlowBrush)
                )
                .border(1.dp, NanoBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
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
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = NanoText
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = bot.name,
            style = MaterialTheme.typography.bodySmall,
            color = NanoText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AddBotCard(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(80.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(NanoSurface)
                .border(1.dp, NanoBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "New bot",
                tint = NanoPrimaryGlow
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "New",
            style = MaterialTheme.typography.bodySmall,
            color = NanoTextDim
        )
    }
}

@Composable
private fun ConversationCard(conv: ConversationEntity, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NanoSurface)
            .border(1.dp, NanoBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = (if (conv.isGroup) "👥 " else "") + conv.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = NanoText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = conv.lastMessage,
                style = MaterialTheme.typography.bodySmall,
                color = NanoTextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = relativeTime(conv.updatedAt),
            style = MaterialTheme.typography.bodySmall,
            color = NanoTextDim
        )
    }
}

private fun relativeTime(ts: Long): String {
    val minutes = (System.currentTimeMillis() - ts) / 60_000
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m ago"
        minutes < 24 * 60 -> "${minutes / 60}h ago"
        else -> "${minutes / (24 * 60)}d ago"
    }
}
