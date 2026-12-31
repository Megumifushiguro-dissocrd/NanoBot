package com.nanobot.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.nanobot.AppContainer
import com.nanobot.ui.screens.BotEditScreen
import com.nanobot.ui.screens.ChatScreen
import com.nanobot.ui.screens.ConnectionsScreen
import com.nanobot.ui.screens.GroupCreateScreen
import com.nanobot.ui.screens.HomeScreen
import com.nanobot.ui.screens.KeysScreen
import com.nanobot.ui.screens.LoginScreen
import com.nanobot.ui.screens.OrgScreen
import com.nanobot.ui.screens.ProvidersScreen
import com.nanobot.ui.screens.SettingsScreen
import com.nanobot.ui.screens.SignupScreen
import com.nanobot.ui.screens.TerminalScreen
import com.nanobot.ui.screens.VerifyScreen
import com.nanobot.ui.theme.NanoBackground
import com.nanobot.ui.theme.NanoPrimary

/**
 * Top-level navigation. Start destination depends on whether a user is signed
 * in on this device.
 */
@Composable
fun NavHostSetup(container: AppContainer, openConversation: MutableState<String?>) {
    var startDestination by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val user = container.auth.currentUser()
        startDestination = if (user != null && user.orgName.isNotBlank()) {
            Routes.HOME
        } else {
            Routes.LOGIN
        }
    }

    val dest = startDestination
    if (dest == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = NanoPrimary)
        }
        return
    }

    val nav: NavHostController = rememberNavController()

    NavHost(navController = nav, startDestination = dest) {
        composable(Routes.LOGIN) { LoginScreen(container, nav) }
        composable(Routes.SIGNUP) { SignupScreen(container, nav) }
        composable(
            route = Routes.VERIFY,
            arguments = listOf(navArgument("userId") { type = NavType.LongType })
        ) { entry ->
            VerifyScreen(container, nav, entry.arguments?.getLong("userId") ?: 0L)
        }
        composable(Routes.ORG) { OrgScreen(container, nav) }
        composable(Routes.HOME) { HomeScreen(container, nav) }
        composable(
            route = Routes.CHAT,
            arguments = listOf(navArgument("convId") { type = NavType.StringType })
        ) { entry ->
            ChatScreen(container, nav, entry.arguments?.getString("convId").orEmpty())
        }
        composable(
            route = Routes.BOT_EDIT,
            arguments = listOf(navArgument("botId") { type = NavType.StringType })
        ) { entry ->
            BotEditScreen(container, nav, entry.arguments?.getString("botId").orEmpty())
        }
        composable(Routes.GROUP_CREATE) { GroupCreateScreen(container, nav) }
        composable(Routes.SETTINGS) { SettingsScreen(container, nav) }
        composable(Routes.KEYS) { KeysScreen(container, nav) }
        composable(Routes.PROVIDERS) { ProvidersScreen(container, nav) }
        composable(Routes.TERMINAL) { TerminalScreen(container, nav) }
        composable(Routes.CONNECTIONS) { ConnectionsScreen(container, nav) }
    }

    // Notification taps / island taps land here.
    LaunchedEffect(openConversation.value) {
        val convId = openConversation.value
        if (convId != null) {
            openConversation.value = null
            nav.navigate(Routes.chat(convId)) { launchSingleTop = true }
        }
    }
}