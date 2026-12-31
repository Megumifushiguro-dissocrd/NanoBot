package com.nanobot.ui

/** Navigation routes for Nano Bot. */
object Routes {
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val VERIFY = "verify/{userId}"
    const val ORG = "org"
    const val HOME = "home"
    const val CHAT = "chat/{convId}"
    const val BOT_EDIT = "bot_edit/{botId}" // "new" or a numeric bot id
    const val GROUP_CREATE = "group_create"
    const val SETTINGS = "settings"
    const val KEYS = "keys"
    const val PROVIDERS = "providers"
    const val TERMINAL = "terminal"
    const val CONNECTIONS = "connections"

    fun verify(userId: Long) = "verify/$userId"
    fun chat(convId: String) = "chat/$convId"
    fun botEdit(botId: Long?) = "bot_edit/${botId?.toString() ?: "new"}"
    const val BOT_EDIT_NEW = "new"
}