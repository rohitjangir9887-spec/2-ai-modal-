package com.phoneuse.agent

/** Explicit user-selected no-screen mode. No UI navigation, screenshots, sends or destructive tools. */
internal object BackgroundMode {
    private val prefixes = listOf(
        "background:", "background me", "background mein", "background ne",
        "बैकग्राउंड में", "बैकग्राउंड:", "without opening apps", "without touching screen",
    ).sortedByDescending { it.length }

    private fun prefix(text: String): String? {
        val value = text.trimStart().lowercase()
        return prefixes.firstOrNull {
            value.startsWith(it) && (it.endsWith(":") || value.length == it.length ||
                value.getOrNull(it.length)?.isWhitespace() == true)
        }
    }

    fun requested(text: String): Boolean = prefix(text) != null

    fun toggle(text: String): String {
        val clean = text.trimStart()
        val match = prefix(clean)
        return if (match == null) "Background: $clean" else clean.drop(match.length).trimStart()
    }

    val allowed = setOf(
        "list_apps", "list_dir", "search_files", "file_info", "file_hash", "device_status",
        "battery_status", "device_clock", "find_contact", "calendar_list", "next_alarm",
        "get_location", "geocode", "recall", "search_conversations", "notifications_recent",
        "sms_search", "recent_calls", "photos_find", "update_plan", "show_card", "finish", "ask_user"
    ) + LocalUtilityModule.NAMES + PublicResearchModule.NAMES

    fun permits(name: String): Boolean = name in allowed
}
