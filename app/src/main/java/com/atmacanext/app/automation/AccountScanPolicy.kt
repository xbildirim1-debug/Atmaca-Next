package com.atmacanext.app.automation

object AccountScanPolicy {
    fun relationshipList(screen: XScreen) = screen in setOf(XScreen.FOLLOWING_LIST, XScreen.FOLLOWERS_LIST,
        XScreen.VERIFIED_FOLLOWERS_LIST, XScreen.ENGAGEMENT_LIST)

    internal fun messagesLabel(raw: String, selected: Boolean, title: Boolean): Boolean {
        val label = XUiVocabulary.normalize(raw)
        val messages = setOf("mesajlar", "messages", "sohbetler", "chats", "chat")
        return messages.any { name ->
            (label == name && (selected || title)) ||
                (label.startsWith("$name,") && (selected || label.contains("seçili") || label.contains("selected")))
        }
    }

    fun next(handles: Collection<String>, saved: Set<String>, skipped: Set<String>): String? =
        handles.distinct().take(10).firstOrNull { it !in saved && it !in skipped }

    fun canRecord(expected: String?, actual: String?, followers: String?, following: String?): Boolean =
        !expected.isNullOrBlank() && expected == actual && !followers.isNullOrBlank() && !following.isNullOrBlank()

    /** A stream of accessibility events may bring a tick forward, but cannot postpone it. */
    fun replaceTick(existingDue: Long?, requestedDue: Long): Boolean = existingDue == null || requestedDue < existingDue
}
