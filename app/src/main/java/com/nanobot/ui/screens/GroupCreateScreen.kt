package com.nanobot.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.nanobot.AppContainer
import com.nanobot.data.UserEntity
import com.nanobot.ui.Routes
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import kotlinx.coroutines.launch

/**
 * Create a group chat: pick which of your bots join, optionally add other
 * Nano Bot users on this device by username, then open the group chat.
 */
@Composable
fun GroupCreateScreen(container: AppContainer, nav: NavHostController) {
    val scope = rememberCoroutineScope()

    var user by remember { mutableStateOf<UserEntity?>(null) }
    var name by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }
    var username by remember { mutableStateOf("") }
    var addUserError by remember { mutableStateOf<String?>(null) }
    var pendingUsernames by remember { mutableStateOf<List<String>>(emptyList()) }
    var checkedBots by remember { mutableStateOf(setOf<Long>()) }

    LaunchedEffect(Unit) {
        val u = container.auth.currentUser()
        if (u == null) {
            nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
        } else {
            user = u
        }
    }

    val bots by container.bots.flowBots(user?.id ?: 0L).collectAsState(initial = emptyList())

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
            Text(
                text = "New group",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NanoText
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(8.dp))

            // ------------------------------------------------------------ name
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                label = { Text("Group name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = nameError,
                supportingText = {
                    if (nameError) Text("Group name is required", color = NanoDanger)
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
                )
            )

            // ------------------------------------------------------------ bots
            Text(
                text = "BOTS",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = NanoTextDim,
                modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
            )
            if (bots.isEmpty()) {
                Text(
                    text = "Create a bot first — tap + on the home screen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NanoTextDim,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                bots.forEach { bot ->
                    val checked = bot.id in checkedBots
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                checkedBots =
                                    if (checked) checkedBots - bot.id else checkedBots + bot.id
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { isChecked ->
                                checkedBots =
                                    if (isChecked) checkedBots + bot.id else checkedBots - bot.id
                            },
                            colors = CheckboxDefaults.colors(
                                checkedColor = NanoPrimary,
                                uncheckedColor = NanoTextDim,
                                checkmarkColor = NanoBackground
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bot.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = NanoText
                            )
                            if (bot.description.isNotBlank()) {
                                Text(
                                    text = bot.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NanoTextDim,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // ------------------------------------------------------------ people
            Text(
                text = "ADD PEOPLE",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = NanoTextDim,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
            )
            Text(
                text = "Other Nano Bot users on this device can join groups by username.",
                style = MaterialTheme.typography.bodySmall,
                color = NanoTextDim
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        addUserError = null
                    },
                    label = { Text("Username") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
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
                    )
                )
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val handle = username.trim()
                        if (handle.isNotEmpty()) {
                            scope.launch {
                                val found = container.auth.findByUsername(handle)
                                if (found == null) {
                                    addUserError = "No user named $handle on this device."
                                } else if (found.id == user?.id) {
                                    addUserError =
                                        "That's you — you are automatically in every group you create."
                                } else if (found.username !in pendingUsernames) {
                                    pendingUsernames = pendingUsernames + found.username
                                    username = ""
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NanoPrimary,
                        contentColor = NanoBackground
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Add")
                }
            }
            val err = addUserError
            if (err != null) {
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = NanoDanger,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (pendingUsernames.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(pendingUsernames) { handle ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(percent = 50))
                                .background(NanoSurfaceHigh)
                                .border(
                                    width = 1.dp,
                                    color = NanoBorder,
                                    shape = RoundedCornerShape(percent = 50)
                                )
                                .padding(
                                    start = 12.dp,
                                    top = 4.dp,
                                    bottom = 4.dp,
                                    end = 4.dp
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = handle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NanoText
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "×",
                                style = MaterialTheme.typography.titleMedium,
                                color = NanoTextDim,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        pendingUsernames = pendingUsernames - handle
                                    }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(28.dp))

            // ------------------------------------------------------------ create
            Button(
                onClick = {
                    val groupName = name.trim()
                    if (groupName.isEmpty()) {
                        nameError = true
                    } else {
                        scope.launch {
                            val u = user
                            if (u == null) return@launch
                            val selectedBots = checkedBots
                            val usersToAdd = pendingUsernames
                            val gid = container.groups.create(groupName, u.id)
                            selectedBots.forEach { container.groups.addBot(gid, it) }
                            usersToAdd.forEach { container.groups.addUserByUsername(gid, it) }
                            val convId = container.chats.groupConvId(gid)
                            container.chats.ensureConversation(convId, u.id, groupName, isGroup = true)
                            container.chats.addSystemMessage(
                                convId,
                                "Group created! Mention a bot with @Name, or @everyone to " +
                                    "reach all bots. Bots can talk to each other when they " +
                                    "have permission."
                            )
                            nav.navigate(Routes.chat(convId))
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NanoPrimary,
                    contentColor = NanoBackground
                )
            ) {
                Text("Create group", fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
