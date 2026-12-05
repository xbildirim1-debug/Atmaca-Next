package com.atmacanext.app.automation

import android.content.Context

enum class FollowButton { FOLLOWING, REQUESTED, AVAILABLE, UNKNOWN }

/** Compare only actions attributed to a single visible handle on the verified list. */
internal class VerifiedFollowHealth {
    private val seenFollowing = linkedSetOf<String>()
    private var suspect: String? = null
    private var since = 0L
    var confirmedReversion: String? = null
        private set

    fun check(rows: Map<String, FollowButton>, confirmed: Set<String>, now: Long): Boolean {
        for ((handle, button) in rows) {
            if (button == FollowButton.FOLLOWING) seenFollowing.add(handle)
        }
        while (seenFollowing.size > 512) seenFollowing.remove(seenFollowing.first())
        fun reverted(handle: String) = rows[handle] == FollowButton.AVAILABLE &&
            (handle in seenFollowing || handle in confirmed)
        val next = suspect?.takeIf(::reverted) ?: rows.keys.firstOrNull(::reverted)
        confirmedReversion = null
        if (next != suspect) {
            suspect = next
            since = now
        } else if (next != null && now - since >= 500L) {
            confirmedReversion = next
        }
        return next != null
    }
}

/** Per-account history of follows the app confirmed. Data is local and bounded. */
internal object ConfirmedVerifiedFollows {
    private fun prefs(context: Context) = context.getSharedPreferences("verified_follow_history", Context.MODE_PRIVATE)
    private data class Entry(val owner: String, val handles: LinkedHashSet<String>)
    private var cached: Entry? = null

    private fun entry(context: Context, account: String): Entry {
        val owner = XIdentityDetector.normalizeUsername(account)
        return cached?.takeIf { it.owner == owner } ?: Entry(owner,
            prefs(context).getString(owner, "").orEmpty().lineSequence().filter { it.isNotEmpty() }
                .toCollection(linkedSetOf())).also { cached = it }
    }

    @Synchronized fun known(context: Context, account: String): Set<String> = entry(context, account).handles.toSet()

    @Synchronized fun update(context: Context, account: String, username: String, following: Boolean) {
        val item = entry(context, account)
        val handle = XIdentityDetector.normalizeUsername(username)
        if (item.owner.isBlank() || !NonFollowerPolicy.validHandle(handle)) return
        val changed = if (following) item.handles.add(handle) else item.handles.remove(handle)
        if (!changed) return
        if (item.handles.size > 512) item.handles.remove(item.handles.first())
        prefs(context).edit().putString(item.owner, item.handles.joinToString("\n")).apply()
    }
}
