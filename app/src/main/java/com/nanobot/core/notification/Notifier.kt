package com.nanobot.core.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.nanobot.MainActivity
import com.nanobot.R

/**
 * Task-completion and bot-question notifications.
 * These fire even when the app is in the background, killed or the phone sleeps.
 */
object Notifier {

    const val CHANNEL_TASKS = "nanobot_tasks"
    const val CHANNEL_ISLAND = "nanobot_island"

    private val taskIdSeq = java.util.concurrent.atomic.AtomicInteger(1001)
    private val questionIdSeq = java.util.concurrent.atomic.AtomicInteger(2001)
    private const val ID_SERVICE = 1003

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        val tasks = NotificationChannel(
            CHANNEL_TASKS,
            context.getString(R.string.agent_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        )
        val island = NotificationChannel(
            CHANNEL_ISLAND,
            context.getString(R.string.island_channel_name),
            NotificationManager.IMPORTANCE_LOW
        )
        island.lockscreenVisibility = Notification.VISIBILITY_SECRET
        manager.createNotificationChannel(tasks)
        manager.createNotificationChannel(island)
    }

    fun openChatIntent(context: Context, conversationId: String?): Intent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_CONVERSATION, conversationId)
        }
        return intent
    }

    /** "Task done" — works in background / on sleep. */
    fun taskDone(context: Context, title: String, text: String, conversationId: String? = null) {
        post(
            context,
            id = taskIdSeq.getAndIncrement(),
            channelId = CHANNEL_TASKS,
            title = title,
            text = text,
            conversationId = conversationId
        )
    }

    /**
     * "Bot wants to ask you" notification (island off / fallback). [title] is
     * used verbatim — callers pass "{bot} wants to ask you".
     */
    fun botQuestion(context: Context, title: String, question: String, conversationId: String? = null) {
        post(
            context,
            id = questionIdSeq.getAndIncrement(),
            channelId = CHANNEL_TASKS,
            title = title,
            text = question,
            conversationId = conversationId
        )
    }

    /** Persistent low-priority notification for the agent/island foreground service. */
    fun serviceNotification(context: Context, title: String, text: String): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        return NotificationCompat.Builder(context, CHANNEL_ISLAND)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(
                PendingIntent.getActivity(context, 0, openChatIntent(context, null), flags)
            )
            .build()
    }

    private fun post(
        context: Context,
        id: Int,
        channelId: String,
        title: String,
        text: String,
        conversationId: String?
    ) {
        if (!isEnabled(context)) return
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text.take(200))
            .setStyle(NotificationCompat.BigTextStyle().bigText(text.take(600)))
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(context, id, openChatIntent(context, conversationId), flags)
            )
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    private fun isEnabled(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()
}