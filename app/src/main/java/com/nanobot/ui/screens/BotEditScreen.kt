package com.nanobot.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.nanobot.AppContainer
import com.nanobot.ai.BotTemplates
import com.nanobot.ai.ProviderPresets
import com.nanobot.data.ApiKeyEntity
import com.nanobot.data.BotEntity
import com.nanobot.data.MessageEntity
import com.nanobot.data.UserEntity
import com.nanobot.ui.Routes
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoBorder
import com.nanobot.ui.theme.NanoDanger
import com.nanobot.ui.theme.NanoPrimary
import com.nanobot.ui.theme.NanoPrimaryGlow
import com.nanobot.ui.theme.NanoSurface
import com.nanobot.ui.theme.NanoSurfaceHigh
import com.nanobot.ui.theme.NanoSuccess
import com.nanobot.ui.theme.NanoText
import com.nanobot.ui.theme.NanoTextDim
import kotlinx.coroutines.launch

/**
 * Create or edit a bot: identity (name, description, avatar, personality),
 * permissions, model choice and the API key slot from the vault.
 * [botIdArg] is Routes.BOT_EDIT_NEW ("new") or a numeric bot id.
 */
@Composable
fun BotEditScreen(container: AppContainer, nav: NavHostController, botIdArg: String) {
    val isNew = botIdArg == Routes.BOT_EDIT_NEW
    val botId = botIdArg.toLongOrNull()

    val scope = rememberCoroutineScope()

    var user by remember { mutableStateOf<UserEntity?>(null) }
    var existing by remember { mutableStateOf<BotEntity?>(null) }

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var systemPrompt by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf<String?>(null) }
    var canTerminal by remember { mutableStateOf(false) }
    var canNetwork by remember { mutableStateOf(false) }
    var canTalkToBots by remember { mutableStateOf(true) }
    var providerKind by remember { mutableStateOf<String?>(null) }
    var model by remember { mutableStateOf<String?>(null) }

    /** Key shown in the "API KEY" row (assigned key for existing bots). */
    var selectedKey by remember { mutableStateOf<ApiKeyEntity?>(null) }
    /** True when the bot relies on the vault's default key instead of its own slot. */
    var usesDefaultKey by remember { mutableStateOf(false) }
    /** Key picked before a new bot exists; assigned right after create(). */
    var pendingKeyId by remember { mutableStateOf<Long?>(null) }
    var keyTesting by remember { mutableStateOf(false) }
    var keyTestNote by remember { mutableStateOf<String?>(null) }
    var keyTestOk by remember { mutableStateOf<Boolean?>(null) }

    var nameError by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var detectNote by remember { mutableStateOf<String?>(null) }

    val providers by container.providers.flowAll().collectAsState(initial = emptyList())
    val keys by container.keys.flowKeys().collectAsState(initial = emptyList())
    val liveKey = keys.firstOrNull { it.id == selectedKey?.id } ?: selectedKey

    LaunchedEffect(botIdArg) {
        val u = container.auth.currentUser()
        if (u == null) {
            nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
            return@LaunchedEffect
        }
        user = u
        if (!isNew && botId != null) {
            val bot = container.bots.get(botId)
            if (bot == null) {
                nav.popBackStack()
                return@LaunchedEffect
            }
            existing = bot
            name = bot.name
            description = bot.description
            systemPrompt = bot.systemPrompt
            avatarUri = bot.avatarUri
            canTerminal = bot.canTerminal
            canNetwork = bot.canNetwork
            canTalkToBots = bot.canTalkToBots
            providerKind = bot.providerKind
            model = bot.model
            if (bot.apiKeyId != null) {
                selectedKey = container.keys.get(bot.apiKeyId)
                usesDefaultKey = false
            } else {
                selectedKey = container.keys.defaultKey()
                usesDefaultKey = selectedKey != null
            }
        } else {
            selectedKey = container.keys.defaultKey()
            usesDefaultKey = selectedKey != null
        }
    }

    // Photo picker (system photo picker — no storage permission needed).
    val photoPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) avatarUri = uri.toString()
        }

    fun save() {
        if (name.isBlank()) {
            nameError = true
            return
        }
        scope.launch {
            val u = user ?: container.auth.currentUser()
            if (u == null) {
                nav.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                return@launch
            }
            if (isNew) {
                val uniqueName = container.bots.uniqueName(u.id, name.trim())
                val id = container.bots.create(
                    BotEntity(
                        ownerId = u.id,
                        name = uniqueName,
                        description = description.trim(),
                        avatarUri = avatarUri,
                        systemPrompt = systemPrompt.trim(),
                        providerKind = providerKind,
                        model = model,
                        canTerminal = canTerminal,
                        canNetwork = canNetwork,
                        canTalkToBots = canTalkToBots,
                        apiKeyId = pendingKeyId
                    )
                )
                val keyId = pendingKeyId
                if (keyId != null) container.keys.assignKey(id, keyId)
                val convId = container.chats.dmId(id)
                container.chats.ensureConversation(convId, u.id, uniqueName, isGroup = false)
                container.chats.addMessage(
                    MessageEntity(
                        conversationId = convId,
                        senderType = "bot",
                        senderId = id,
                        senderName = uniqueName,
                        text = "Hi! I am $uniqueName. " +
                            "${description.trim().ifBlank { "Ask me anything." }} How can I help?"
                    )
                )
                nav.navigate(Routes.chat(convId))
            } else {
                existing?.let { bot ->
                    val desired = name.trim()
                    val uniqueName = if (desired == bot.name) {
                        desired
                    } else {
                        container.bots.uniqueName(bot.ownerId, desired)
                    }
                    container.bots.update(
                        bot.copy(
                            name = uniqueName,
                            description = description.trim(),
                            avatarUri = avatarUri,
                            systemPrompt = systemPrompt.trim(),
                            providerKind = providerKind,
                            model = model,
                            canTerminal = canTerminal,
                            canNetwork = canNetwork,
                            canTalkToBots = canTalkToBots
                        )
                    )
                }
                nav.popBackStack()
            }
        }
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
            Text(
                text = if (isNew) "New bot" else "Edit bot",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NanoText
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ------------------------------------------------------------ avatar
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(NanoSurfaceHigh)
                    .border(1.dp, NanoBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                val uri = avatarUri
                if (uri != null) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Bot avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = NanoTextDim,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
            TextButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                }
            ) {
                Text("Choose image", color = NanoPrimaryGlow)
            }

            if (isNew) {
                SectionTitle("TEMPLATES")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BotTemplates.all.forEach { template ->
                        Column(
                            modifier = Modifier
                                .width(132.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NanoSurface)
                                .border(1.dp, NanoBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    name = template.name
                                    description = template.description
                                    systemPrompt = template.systemPrompt
                                    canTerminal = template.canTerminal
                                    canNetwork = template.canNetwork
                                    canTalkToBots = template.canTalkToBots
                                    nameError = false
                                }
                                .padding(10.dp)
                        ) {
                            Text(
                                text = template.emoji,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = template.name,
                                color = NanoText,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = template.description,
                                color = NanoTextDim,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }

            Spacer(Modifier.height(12.dp))

            // ------------------------------------------------------------ fields
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (it.isNotBlank()) nameError = false
                },
                label = { Text("Name") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = nameError,
                supportingText = {
                    if (nameError) Text("Name is required", color = NanoDanger)
                },
                colors = nanoFieldColors()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                colors = nanoFieldColors()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                label = { Text("System prompt / personality") },
                placeholder = {
                    Text(
                        "How should this bot behave? e.g. 'You are a coding assistant…'",
                        color = NanoTextDim
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                colors = nanoFieldColors()
            )

            // ------------------------------------------------------------ permissions
            SectionTitle("PERMISSIONS")
            PermissionRow(
                title = "Terminal",
                description = "Bot may run shell commands on this device",
                checked = canTerminal,
                onCheckedChange = { canTerminal = it }
            )
            PermissionRow(
                title = "Network",
                description = "Bot may use connected providers / internet",
                checked = canNetwork,
                onCheckedChange = { canNetwork = it }
            )
            PermissionRow(
                title = "Talk to other bots",
                description = "Bot may @mention and answer other bots in groups",
                checked = canTalkToBots,
                onCheckedChange = { canTalkToBots = it }
            )

            // ------------------------------------------------------------ model
            SectionTitle("MODEL")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NanoSurface)
                    .border(1.dp, NanoBorder, RoundedCornerShape(12.dp))
                    .clickable { showModelDialog = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val chosen = providerKind
                    val chosenModel = model
                    Text(
                        text = if (chosen != null && chosenModel != null) {
                            "$chosen · $chosenModel"
                        } else {
                            "Not chosen"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (chosen != null && chosenModel != null) NanoText else NanoTextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = NanoTextDim
                )
            }
            TextButton(
                onClick = {
                    scope.launch {
                        val n = container.providers.refreshAutoDetect()
                        detectNote = "$n local models found"
                    }
                }
            ) {
                Text("Refresh auto-detect", color = NanoPrimaryGlow)
            }
            val note = detectNote
            if (note != null) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = NanoSuccess,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            // ------------------------------------------------------------ API key
            SectionTitle("API KEY")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(NanoSurface)
                    .border(1.dp, NanoBorder, RoundedCornerShape(12.dp))
                    .clickable { showKeyDialog = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val key = liveKey
                    if (key != null) {
                        Text(
                            text = key.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = NanoText
                        )
                        Text(
                            text = (if (usesDefaultKey) "default vault key · " else "") +
                                "${ProviderPresets.match(key)?.label ?: key.providerKind} · " +
                                ProviderPresets.maskKey(key.apiKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = NanoTextDim
                        )
                    } else {
                        Text(
                            text = "No key yet — tap to pick one",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NanoDanger
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = NanoTextDim
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                val key = liveKey
                if (key != null) {
                    TextButton(
                        onClick = {
                            if (keyTesting) return@TextButton
                            keyTesting = true
                            keyTestNote = null
                            keyTestOk = null
                            scope.launch {
                                val result = container.keyTester.test(key)
                                container.keys.recordTest(key.id, result.ok, result.message)
                                keyTestOk = result.ok
                                keyTestNote = "${result.message} · ${result.latencyMs} ms"
                                keyTesting = false
                            }
                        },
                        enabled = !keyTesting
                    ) {
                        if (keyTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = NanoPrimaryGlow,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Testing…", color = NanoPrimaryGlow)
                        } else {
                            Text("Test key", color = NanoPrimaryGlow)
                        }
                    }
                    val note = keyTestNote ?: key.lastTestMessage
                    if (note != null && !keyTesting) {
                        val ok = keyTestOk ?: (key.lastTestStatus == "ok")
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (ok) NanoSuccess else NanoDanger,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 6.dp)
                        )
                    }
                }
            }
            Text(
                text = "Every bot gets its own key. Bots can share one key if you pick " +
                    "the same slot, or fall back to the vault default.",
                style = MaterialTheme.typography.bodySmall,
                color = NanoTextDim,
                modifier = Modifier.padding(top = 2.dp)
            )

            Spacer(Modifier.height(24.dp))

            // ------------------------------------------------------------ save
            Button(
                onClick = { save() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NanoPrimary,
                    contentColor = NanoBackground
                )
            ) {
                Text(
                    text = if (isNew) "Create bot" else "Save changes",
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!isNew) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val bot = existing
                            if (bot != null) {
                                scope.launch {
                                    val newId = container.bots.duplicate(bot, "${bot.name} copy")
                                    val owner = user?.id ?: bot.ownerId
                                    val copyName = container.bots.get(newId)?.name ?: "${bot.name} copy"
                                    container.chats.ensureConversation(
                                        container.chats.dmId(newId),
                                        owner,
                                        copyName,
                                        isGroup = false
                                    )
                                    nav.navigate(Routes.botEdit(newId))
                                }
                            }
                        }
                    ) {
                        Text("Duplicate", color = NanoPrimaryGlow)
                    }
                    TextButton(onClick = { showDeleteDialog = true }) {
                        Text("Delete bot", color = NanoDanger)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    // ------------------------------------------------------------ model dialog
    if (showModelDialog) {
        AlertDialog(
            onDismissRequest = { showModelDialog = false },
            confirmButton = {
                TextButton(onClick = { showModelDialog = false }) {
                    Text("Close", color = NanoPrimaryGlow)
                }
            },
            title = {
                Text("Choose a model", color = NanoText, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    providers.forEach { p ->
                        val isSelected = providerKind == p.kind && model == p.name
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    providerKind = p.kind
                                    model = p.name
                                    showModelDialog = false
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    providerKind = p.kind
                                    model = p.name
                                    showModelDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = NanoPrimary,
                                    unselectedColor = NanoTextDim
                                )
                            )
                            Text(
                                text = if (p.autoDetected) {
                                    "[${p.kind}] ${p.name} · on-device"
                                } else {
                                    "[${p.kind}] ${p.name}"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = NanoText,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                    if (providers.isEmpty()) {
                        Text(
                            text = "No models yet — tap \"Refresh auto-detect\" to scan " +
                                "this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NanoTextDim
                        )
                    }
                }
            },
            containerColor = NanoSurface,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // ------------------------------------------------------------ key dialog
    if (showKeyDialog) {
        AlertDialog(
            onDismissRequest = { showKeyDialog = false },
            confirmButton = {
                TextButton(onClick = { showKeyDialog = false }) {
                    Text("Close", color = NanoPrimaryGlow)
                }
            },
            title = {
                Text(
                    "Pick a key from the vault",
                    color = NanoText,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Fall back to the vault's default key (the engine's default behavior).
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                usesDefaultKey = true
                                val bot = existing
                                if (bot != null) {
                                    scope.launch { container.keys.unassignKey(bot.id) }
                                } else {
                                    pendingKeyId = null
                                }
                                scope.launch {
                                    selectedKey = container.keys.defaultKey()
                                    usesDefaultKey = selectedKey != null
                                }
                                showKeyDialog = false
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = usesDefaultKey,
                            onClick = {
                                usesDefaultKey = true
                                val bot = existing
                                if (bot != null) {
                                    scope.launch { container.keys.unassignKey(bot.id) }
                                } else {
                                    pendingKeyId = null
                                }
                                scope.launch {
                                    selectedKey = container.keys.defaultKey()
                                    usesDefaultKey = selectedKey != null
                                }
                                showKeyDialog = false
                            },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = NanoPrimary,
                                unselectedColor = NanoTextDim
                            )
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(
                                text = "Vault default key",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NanoText
                            )
                            Text(
                                text = "Uses whichever key is marked default in the vault",
                                style = MaterialTheme.typography.bodySmall,
                                color = NanoTextDim
                            )
                        }
                    }
                    keys.forEach { key ->
                        val isSelected = !usesDefaultKey && selectedKey?.id == key.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    usesDefaultKey = false
                                    selectedKey = key
                                    val bot = existing
                                    if (bot != null) {
                                        scope.launch {
                                            container.keys.assignKey(bot.id, key.id)
                                        }
                                    } else {
                                        pendingKeyId = key.id
                                    }
                                    showKeyDialog = false
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    usesDefaultKey = false
                                    selectedKey = key
                                    val bot = existing
                                    if (bot != null) {
                                        scope.launch {
                                            container.keys.assignKey(bot.id, key.id)
                                        }
                                    } else {
                                        pendingKeyId = key.id
                                    }
                                    showKeyDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = NanoPrimary,
                                    unselectedColor = NanoTextDim
                                )
                            )
                            Column(modifier = Modifier.padding(start = 8.dp)) {
                                Text(
                                    text = key.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NanoText
                                )
                                Text(
                                    text = "${ProviderPresets.match(key)?.label ?: key.providerKind} · " +
                                        ProviderPresets.maskKey(key.apiKey),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NanoTextDim
                                )
                            }
                        }
                    }
                    if (keys.isEmpty()) {
                        Text(
                            text = "No keys in the vault yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NanoTextDim
                        )
                    }
                    TextButton(
                        onClick = {
                            showKeyDialog = false
                            nav.navigate(Routes.KEYS)
                        }
                    ) {
                        Text("Manage keys…", color = NanoPrimaryGlow)
                    }
                }
            },
            containerColor = NanoSurface,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // ------------------------------------------------------------ delete dialog
    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        scope.launch {
                            val bid = botId
                            if (bid != null) container.bots.delete(bid)
                            nav.navigate(Routes.HOME) {
                                popUpTo(Routes.HOME) { inclusive = true }
                            }
                        }
                    }
                ) {
                    Text("Delete", color = NanoDanger)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel", color = NanoPrimaryGlow)
                }
            },
            title = {
                Text("Delete this bot?", color = NanoText, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "This removes the bot, its DM chat history and its group memberships " +
                        "from this device. Your API keys stay in the vault.",
                    color = NanoTextDim
                )
            },
            containerColor = NanoSurface,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

// ----------------------------------------------------------------------- pieces

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = NanoTextDim,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp)
    )
}

@Composable
private fun PermissionRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = NanoText
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = NanoTextDim
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = NanoPrimary,
                uncheckedTrackColor = NanoSurfaceHigh,
                checkedThumbColor = NanoBackground,
                uncheckedThumbColor = NanoTextDim
            )
        )
    }
}

@Composable
private fun nanoFieldColors() = OutlinedTextFieldDefaults.colors(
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
