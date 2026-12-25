package com.ouroboros.app

private val CHAT_WORDS = setOf("direct", "dm", "chat", "message", "messages", "messaging", "inbox", "conversation")

// Splits "direct_thread_list" and "ChatListView" into words, so "redirect" or "admin" never match.
private val WORD_BREAK = Regex("[^A-Za-z]+|(?<=[a-z])(?=[A-Z])")

/**
 * True when the scrolled view looks like a DM/chat screen, judged only by developer-given names.
 * ponytail: Instagram's rule comes from one phone's log, so any other bare Compose screen there is
 * skipped too. Facebook strips its view ids, so its chats cannot be told apart by name.
 */
fun isChatScreen(app: String, className: String?, viewId: String?): Boolean =
    (app == "com.instagram.android" && className == "android.view.View" && viewId == null) ||
        listOfNotNull(className, viewId?.substringAfter('/'))
        .flatMap { it.split(WORD_BREAK) }
        .any { it.lowercase() in CHAT_WORDS }
