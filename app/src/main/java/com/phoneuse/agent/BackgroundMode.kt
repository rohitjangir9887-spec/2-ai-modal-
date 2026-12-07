package com.phoneuse.agent

/** Explicit user-selected no-screen mode. No UI navigation, screenshots, sends or destructive tools. */
internal object BackgroundMode {
    fun requested(text: String): Boolean {
        val value = text.trimStart().lowercase()
        return listOf("background:", "background me", "background mein", "background ne", "बैकग्राउंड में", "बैकग्राउंड:", "without opening apps", "without touching screen").any { value.startsWith(it) }
    }

    val allowed = setOf(
        "list_apps", "list_dir", "search_files", "file_info", "device_status",
        "battery_status", "device_clock", "find_contact", "calendar_list", "next_alarm",
        "get_location", "geocode", "recall", "search_conversations", "notifications_recent",
        "sms_search", "recent_calls", "photos_find", "update_plan", "show_card", "finish", "ask_user"
    )

    fun permits(name: String): Boolean = name in allowed
}
