package com.nanobot.island

import android.content.Context
import android.provider.Settings
import com.nanobot.core.notification.Notifier
import com.nanobot.data.repo.SettingsRepository
import com.nanobot.nanobot

/**
 * Dynamic Island rules:
 *
 * - Island OFF          -> everything goes through normal notifications.
 * - Island ALERT_ONLY   -> when a bot needs an answer, the pill shows
 *                          "{bot} wants to ask you" INSTEAD of a notification.
 *                          Task-done still uses notifications.
 * - Island ALL_TIMES    -> the pill always shows the clock; when a bot needs an
 *                          answer the phone buzzes, the clock goes away and the
 *                          pill shows "{bot} wants to ask you". Task-done shows
 *                          a brief pill flash + notification.
 */
object IslandManager {

    enum class Kind { INFO, QUESTION, TASK_DONE }

    data class IslandEvent(
        val kind: Kind,
        val title: String,
        val subtitle: String,
        val conversationId: String? = null
    )

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** Turn the island service on / off (called from Settings). */
    fun setEnabled(context: Context, enabled: Boolean) {
        if (enabled) {
            if (canDrawOverlays(context)) IslandService.start(context)
        } else {
            IslandService.stop(context)
        }
    }

    /**
     * Route an event to the island (or fall back to notifications).
     * Called from the agent engine on a coroutine.
     */
    suspend fun post(context: Context, event: IslandEvent) {
        val settings = context.nanobot.settings
        val islandOn = settings.getBoolean(SettingsRepository.KEY_ISLAND_ENABLED, false)
        val mode = settings.getString(
            SettingsRepository.KEY_ISLAND_MODE,
            SettingsRepository.MODE_ALERT_ONLY
        )
        val notificationsOn = settings.getBoolean(SettingsRepository.KEY_NOTIFICATIONS, true)
        val overlayOk = islandOn && canDrawOverlays(context)

        when (event.kind) {
            Kind.QUESTION -> {
                if (overlayOk) {
                    IslandService.show(context, event)
                    // In ALL_TIMES mode the user also gets a heads-up notification.
                    if (notificationsOn && mode == SettingsRepository.MODE_ALL_TIMES) {
                        Notifier.botQuestion(context, event.title, event.subtitle, event.conversationId)
                    }
                } else if (notificationsOn) {
                    Notifier.botQuestion(context, event.title, event.subtitle, event.conversationId)
                }
            }

            Kind.TASK_DONE, Kind.INFO -> {
                if (overlayOk && mode == SettingsRepository.MODE_ALL_TIMES) {
                    IslandService.show(context, event)
                }
                // Task-done notifications are posted by the engine itself.
            }
        }
    }
}