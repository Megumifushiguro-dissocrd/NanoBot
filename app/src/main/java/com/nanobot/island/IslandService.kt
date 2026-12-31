package com.nanobot.island

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import com.nanobot.NanoBotApp
import com.nanobot.core.notification.Notifier
import com.nanobot.data.repo.SettingsRepository
import com.nanobot.nanobot
import com.nanobot.ui.island.IslandPill
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * The Dynamic Island overlay: a black pill with a blue glow that lives above
 * other apps, shows the clock (ALL_TIMES mode) and pops up when a bot needs
 * an answer or finishes a task.
 */
class IslandService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val currentEvent = MutableStateFlow<IslandManager.IslandEvent?>(null)
    private val allTimes = MutableStateFlow(false)
    private val expanded = MutableStateFlow(false)
    private var collapseJob: Job? = null
    private var windowManager: WindowManager? = null
    private var pillView: ComposeView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        Notifier.ensureChannels(this)
        val notification = Notifier.serviceNotification(
            this,
            "Nano Bot island",
            "Dynamic Island overlay is active"
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        scope.launch {
            val settings = (applicationContext as NanoBotApp).container.settings
            settings.all.collect { map ->
                val mode = map[SettingsRepository.KEY_ISLAND_MODE]
                    ?: SettingsRepository.MODE_ALERT_ONLY
                allTimes.value = mode == SettingsRepository.MODE_ALL_TIMES
                // If the user switched the island off elsewhere, shut down.
                if (map[SettingsRepository.KEY_ISLAND_ENABLED] == "false") {
                    stopSelf()
                }
            }
        }
        addPill()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!IslandManager.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_START -> {
                // Just bring up the pill (clock in ALL_TIMES mode); no event.
                expanded.value = allTimes.value
            }

            ACTION_SHOW -> {
                val kind = runCatching {
                    IslandManager.Kind.valueOf(intent.getStringExtra(EXTRA_KIND) ?: IslandManager.Kind.INFO.name)
                }.getOrDefault(IslandManager.Kind.INFO)
                val event = IslandManager.IslandEvent(
                    kind = kind,
                    title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                    subtitle = intent.getStringExtra(EXTRA_SUBTITLE).orEmpty(),
                    conversationId = intent.getStringExtra(EXTRA_CONV)
                )
                currentEvent.value = event
                expanded.value = true
                if (kind == IslandManager.Kind.QUESTION) vibrate()
                scheduleCollapse(event)
            }

            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_NOT_STICKY
    }

    private fun scheduleCollapse(event: IslandManager.IslandEvent) {
        collapseJob?.cancel()
        collapseJob = scope.launch {
            delay(if (event.kind == IslandManager.Kind.QUESTION) 30_000L else 6_000L)
            expanded.value = false
            currentEvent.value = null // pill returns to the clock (ALL_TIMES) or a dot
        }
    }

    private fun onPillTap() {
        val event = currentEvent.value
        if (event != null && event.conversationId != null) {
            startActivity(
                Notifier.openChatIntent(this, event.conversationId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            expanded.value = false
            currentEvent.value = null
        } else {
            expanded.value = !expanded.value
        }
    }

    private fun vibrate() {
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(
                VibrationEffect.createWaveform(longArrayOf(0, 120, 90, 120), -1)
            )
        }
    }

    private fun addPill() {
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        if (!IslandManager.canDrawOverlays(this)) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        params.y = statusBarHeightPx() + 12

        val view = ComposeView(this)
        view.setContent {
            IslandPill(
                event = currentEvent.collectAsState().value,
                allTimesMode = allTimes.collectAsState().value,
                expanded = expanded.collectAsState().value,
                onTap = { onPillTap() }
            )
        }
        pillView = view
        val added = runCatching { windowManager?.addView(view, params) }.isSuccess
        if (!added) stopSelf()
    }

    private fun statusBarHeightPx(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else (24 * resources.displayMetrics.density).toInt()
    }

    override fun onDestroy() {
        collapseJob?.cancel()
        scope.cancel()
        runCatching { pillView?.let { windowManager?.removeView(it) } }
        pillView = null
        isRunning = false
        @Suppress("DEPRECATION")
        stopForeground(true)
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.nanobot.island.action.START"
        const val ACTION_SHOW = "com.nanobot.island.action.SHOW"
        const val ACTION_STOP = "com.nanobot.island.action.STOP"
        const val EXTRA_KIND = "kind"
        const val EXTRA_TITLE = "title"
        const val EXTRA_SUBTITLE = "subtitle"
        const val EXTRA_CONV = "conv"
        private const val NOTIF_ID = 42

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            if (!isRunning) {
                ContextCompat.startForegroundService(
                    context,
                    Intent(context, IslandService::class.java).setAction(ACTION_START)
                )
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandService::class.java))
        }

        fun show(context: Context, event: IslandManager.IslandEvent) {
            val intent = Intent(context, IslandService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_KIND, event.kind.name)
                putExtra(EXTRA_TITLE, event.title)
                putExtra(EXTRA_SUBTITLE, event.subtitle)
                putExtra(EXTRA_CONV, event.conversationId)
            }
            if (isRunning) {
                context.startService(intent)
            } else {
                ContextCompat.startForegroundService(context, intent)
            }
        }
    }
}