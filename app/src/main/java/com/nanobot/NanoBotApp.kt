package com.nanobot

import android.app.Application
import android.content.Context

/**
 * Nano Bot application class.
 *
 * Nano Bot is fully local-first: every chat, bot, key and setting lives on the
 * user's device. There is no NanoBot server. Optional outbound connections
 * (AI provider APIs, GitHub, Gmail) are made directly from the device using
 * keys the user supplies.
 */
class NanoBotApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

/** Convenience: any Context can reach the app container. */
val Context.nanobot: AppContainer
    get() = (applicationContext as NanoBotApp).container