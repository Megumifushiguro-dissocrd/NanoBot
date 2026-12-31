package com.nanobot.service

/**
 * Parsing helpers for the pseudo-tool markers bots write in their replies:
 *   [[RUN:shell command]]          run a terminal command
 *   [[ASK_USER]]question[[/ASK_USER]]   ask the user (Dynamic Island alert)
 *   @Name / @everyone              group mentions
 *
 * Pure Kotlin (no Android types) so it can be unit-tested on the JVM.
 */
object AgentMarkers {

    private val RUN_REGEX = Regex("\\[\\[RUN:([^\\]]+)]]")
    private val ASK_OPEN_REGEX = Regex("\\[\\[ASK_USER]]")
    private val ASK_CLOSE_REGEX = Regex("\\[\\[/ASK_USER]]")
    private val ASK_FULL_REGEX = Regex("\\[\\[ASK_USER]]\\s*([\\s\\S]*?)\\[\\[/ASK_USER]]")
    private val ASK_TAIL_REGEX = Regex("\\[\\[ASK_USER]]\\s*([\\s\\S]*)$")
    private val MENTION_REGEX = Regex("@([\\w.-]+)")

    fun extractRunCommand(reply: String): String? =
        RUN_REGEX.find(reply)?.groupValues?.get(1)?.trim()?.ifBlank { null }

    fun hasRunMarker(text: String): Boolean = RUN_REGEX.containsMatchIn(text)

    /** Replace every [[RUN:cmd]] with the text produced by [transform]. */
    fun replaceRunMarkers(text: String, transform: (String) -> String): String =
        RUN_REGEX.replace(text) { match -> transform(match.groupValues[1].trim()) }

    fun stripRunMarkers(text: String): String = RUN_REGEX.replace(text, "").trim()

    fun extractAskUser(reply: String): String? {
        ASK_FULL_REGEX.find(reply)?.let {
            return it.groupValues[1].trim().ifBlank { null }
        }
        ASK_TAIL_REGEX.find(reply)?.let {
            return it.groupValues[1].trim().ifBlank { null }
        }
        return null
    }

    /** Remove both the opening and closing ASK_USER markers from display text. */
    fun stripAskMarkers(text: String): String =
        ASK_CLOSE_REGEX.replace(ASK_OPEN_REGEX.replace(text, ""), "").trim()

    fun mentionsEveryone(text: String): Boolean =
        text.contains("@everyone", ignoreCase = true)

    fun mentionTokens(text: String): Set<String> =
        MENTION_REGEX.findAll(text).map { it.groupValues[1].lowercase() }.toSet()

    /** "@code" matches a bot named "Code" or "Code Helper". */
    fun tokenMatchesBot(token: String, botName: String): Boolean {
        val name = botName.trim().lowercase()
        if (name.isEmpty()) return false
        val firstWord = name.substringBefore(' ')
        return token == name || token == firstWord ||
            token == name.replace(" ", "") || token == name.replace(" ", "_")
    }

    fun mentionsBot(text: String, botName: String): Boolean {
        if (mentionsEveryone(text)) return true
        return mentionTokens(text).any { tokenMatchesBot(it, botName) }
    }
}
