package com.nanobot

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import com.nanobot.core.notification.Notifier
import com.nanobot.ui.NavHostSetup
import com.nanobot.ui.theme.NanoBotTheme

class MainActivity : ComponentActivity() {

    companion object {
        /** Extra used by notification taps to jump straight into a chat. */
        const val EXTRA_OPEN_CONVERSATION = "com.nanobot.OPEN_CONVERSATION"
    }

    private val container by lazy { (application as NanoBotApp).container }
    private val openConversation = mutableStateOf<String?>(null)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* optional */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.ensureChannels(this)
        requestNotificationPermission()

        setContent {
            NanoBotTheme {
                NavHostSetup(container, openConversation)
            }
        }
        handleOpenConversation(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenConversation(intent)
    }

    private fun handleOpenConversation(intent: Intent?) {
        intent?.getStringExtra(EXTRA_OPEN_CONVERSATION)?.let { convId ->
            openConversation.value = convId
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationManagerCompat.from(this).areNotificationsEnabled()
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}