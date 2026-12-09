package com.atmacanext.app.automation

import android.graphics.Rect

/** A button and its owner are read together from the same X list frame. */
internal data class VerifiedListRow(val handle: String, val state: FollowButton, val plain: Boolean, val bounds: Rect)

internal data class VerifiedListFrame(
    val rows: List<VerifiedListRow>, val unresolved: Boolean, val empty: Boolean, val handles: List<String>,
    val loading: Boolean = false,
) {
    fun target(own: String, processed: Set<String>, skipped: Set<String>, plainOnly: Boolean = false) =
        rows.firstOrNull {
            it.state == FollowButton.AVAILABLE && (!plainOnly || it.plain) &&
                it.handle != own && it.handle !in processed && it.handle !in skipped
        }

    val signature = handles.joinToString(",") + "/" + rows.joinToString("|") { row ->
        val step = ((row.bounds.bottom - row.bounds.top) / 3).coerceAtLeast(1)
        "${row.handle}:${row.state}:${row.bounds.top / step}"
    }

    companion object {
        private val mention = Regex("""@[A-Za-z0-9_]{1,15}(?![A-Za-z0-9_])""")
        private val ownerPrefix = Regex("""^(?:@[a-z0-9_]{1,15})(?: adlı kullanıcıyı| kullanıcısını)?\s+""")
        private val ownerSuffix = Regex("""\s+@[a-z0-9_]{1,15}$""")
        private val actions = XUiVocabulary.followActions + XUiVocabulary.followingActions + XUiVocabulary.requestedActions
        private fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription)
        private fun actionParts(n: NodeSnapshot): Set<String> = labels(n).asSequence()
            .flatMap { it.splitToSequence('\n', ',', '·') }
            .map { XUiVocabulary.normalize(it).replace('\uFFFC', ' ').trim().replace(ownerPrefix, "").replace(ownerSuffix, "") }
            .filter { it in actions }.toSet()

        fun read(tree: List<NonFollowerFollowingInspector.TreeNode>, membersHeaderBottom: Int? = null): VerifiedListFrame {
            if (tree.isEmpty() || tree.size >= 2000) return VerifiedListFrame(emptyList(), true, false, emptyList())
            val nodes = tree.map { it.snapshot }
            val viewport = nodes.first().bounds
            val top = membersHeaderBottom ?: nodes.filter { n -> n.visible && n.bounds.top < viewport.top + (viewport.bottom - viewport.top) / 3 &&
                RelationshipTabInspector.classifySelectedLabels(labels(n)) == RelationshipTabInspector.VERIFIED
            }.maxOfOrNull { it.bounds.bottom } ?: viewport.top
            val middle = viewport.left + (viewport.right - viewport.left) / 2
            fun inList(n: NodeSnapshot): Boolean = n.visible && !n.editable && n.bounds.let { b ->
                b.right > b.left && b.bottom > b.top && b.left < viewport.right && b.right > viewport.left &&
                    b.top + (b.bottom - b.top) / 2 in top until viewport.bottom
            }
            val anchors = nodes.indices.mapNotNull { i ->
                val n = nodes[i]
                if (!inList(n) || n.scrollable || n.bounds.left >= middle ||
                    n.bounds.bottom - n.bounds.top > (viewport.bottom - top) / 2) return@mapNotNull null
                AccountSheetEvidence.rowHandle(n)?.let { i to it }
            }.toMap()
            val owners = Array(nodes.size) { mutableSetOf<String>() }
            for ((i, name) in anchors) owners[i].add(name)
            for (i in nodes.indices.reversed()) tree[i].parentIndex?.let { owners[it].addAll(owners[i]) }
            val found = mutableListOf<VerifiedListRow>()
            val merged = mutableMapOf<String, MutableSet<String>>()
            val conflicting = mutableSetOf<String>()
            var unresolved = false
            var explicitEmpty = false
            var loading = false
            for ((i, n) in nodes.withIndex()) {
                if (!inList(n)) continue
                if (labels(n).any { XUiVocabulary.normalize(it) in XUiVocabulary.emptyListSignals }) explicitEmpty = true
                if (n.className.orEmpty().endsWith("ProgressBar") ||
                    labels(n).any { XUiVocabulary.normalize(it).trimEnd('.', '…') in setOf("loading", "yükleniyor") }) {
                    loading = true
                    unresolved = true
                }
                val id = n.viewId.orEmpty().substringAfterLast('/').lowercase()
                if (id in setOf("bio", "user_bio", "user_description")) continue
                val parts = actionParts(n).ifEmpty {
                    // Some Compose rows announce the state on the parent and leave only
                    // a specifically identified follow button on the trailing edge.
                    val parent = tree[i].parentIndex
                    if (id in setOf("follow_button", "user_follow_button", "relationship_button") &&
                        n.clickable && parent != null && owners[parent].size == 1) actionParts(nodes[parent])
                    else emptySet()
                }
                if (parts.isEmpty() || id.startsWith("tab", true) ||
                    labels(n).any { it.contains("sekme", true) || it.contains(" tab", true) }) continue
                val plain = parts.any { it in VerifiedFollowPolicy.plainFollowLabels }
                val available = parts.any { it in XUiVocabulary.followActions }
                val b = n.bounds
                // A merged row can announce the action. Its centre opens the profile.
                if (b.left < middle || b.right > viewport.right) {
                    val handle = owners[i].singleOrNull()
                    if (handle != null && !n.scrollable)
                        merged.getOrPut(handle) { mutableSetOf() }.addAll(parts)
                    else if (available && n.clickable) unresolved = true
                    continue
                }
                val direct = labels(n).flatMap { label -> mention.findAll(label).map { it.value.drop(1).lowercase() }.toList() }.toSet()
                var parent = tree[i].parentIndex
                var structural: String? = null
                while (parent != null && parent > 0) {
                    if (owners[parent].size > 1) break
                    val height = nodes[parent].bounds.bottom - nodes[parent].bounds.top
                    if (height > (viewport.bottom - top) / 2) break
                    structural = owners[parent].singleOrNull()
                    if (structural != null) break
                    parent = tree[parent].parentIndex
                }
                // In X's flat layout the pill aligns to the display name. Its owner's
                // @handle may be on the next line, just below the bottom of the pill.
                val nearby = anchors.filterKeys { key ->
                    val h = nodes[key].bounds
                    val gap = maxOf(h.top - b.bottom, b.top - h.bottom, 0)
                    h.left < b.left && gap <= minOf(b.bottom - b.top, h.bottom - h.top) &&
                        h.top < b.bottom + (b.bottom - b.top) && h.bottom > b.top - (b.bottom - b.top)
                }.values.toSet()
                val owner = when {
                    direct.size > 1 -> null
                    structural != null && direct.isNotEmpty() && structural !in direct -> null
                    structural != null -> structural
                    direct.isNotEmpty() && nearby.isNotEmpty() && direct.single() !in nearby -> null
                    direct.isNotEmpty() -> direct.single()
                    else -> nearby.singleOrNull()
                }
                val states = parts.map { when (it) {
                    in XUiVocabulary.followingActions -> FollowButton.FOLLOWING
                    in XUiVocabulary.requestedActions -> FollowButton.REQUESTED
                    else -> FollowButton.AVAILABLE
                } }.toSet()
                if (owner == null || states.size != 1 || (available && !n.enabled) ||
                    (plain && parts.any { it in XUiVocabulary.followActions && it !in VerifiedFollowPolicy.plainFollowLabels })) {
                    if (owner != null && (available || states.size != 1)) conflicting.add(owner)
                    if (available) unresolved = true
                    continue
                }
                found += VerifiedListRow(owner, states.single(), plain, b)
            }
            val rows = found.groupBy { it.handle }.mapNotNull { (handle, group) ->
                val expected = when (group.first().state) {
                    FollowButton.FOLLOWING -> XUiVocabulary.followingActions
                    FollowButton.REQUESTED -> XUiVocabulary.requestedActions
                    FollowButton.AVAILABLE -> if (group.first().plain) VerifiedFollowPolicy.plainFollowLabels
                        else XUiVocabulary.followActions - VerifiedFollowPolicy.plainFollowLabels
                    FollowButton.UNKNOWN -> emptySet()
                }
                if (handle in conflicting || merged[handle].orEmpty().any { it !in expected } ||
                    group.map { it.state to it.plain }.distinct().size != 1) { unresolved = true; null }
                else group.minBy { it.bounds.bottom - it.bounds.top }
            }.sortedBy { it.bounds.top }
            val announcedFollows = merged.filterValues { parts -> parts.any { it in XUiVocabulary.followActions } }
            if (!rows.filter { it.state == FollowButton.AVAILABLE }.map { it.handle }.containsAll(announcedFollows.keys)) unresolved = true
            return VerifiedListFrame(rows, unresolved, explicitEmpty && rows.isEmpty() && anchors.isEmpty(),
                (anchors.values + rows.map { it.handle }).distinct(), loading)
        }
    }
}

/** Count settled, accepted movements rather than accessibility events during a swipe. */
internal class VerifiedListPaging(
    private val allowAmbiguousScroll: Boolean = false,
    private val continueAtAmbiguousEnd: Boolean = false,
) {
    companion object { const val SETTLE_MS = 750L }
    private var emptySince: Long? = null
    private var scrolledAt: Long? = null
    private var before = ""
    private var stationary = 0
    private var unreadableSince: Long? = null
    private var dispatchFailedSince: Long? = null

    fun failedDispatch(now: Long): Boolean {
        val since = dispatchFailedSince ?: now.also { dispatchFailedSince = it }
        return now - since >= 4_000L
    }
    val retryingStationaryPage: Boolean get() = stationary > 0

    enum class Action { WAIT, TAP, SCROLL, END, PAUSE }

    fun decide(frame: VerifiedListFrame, target: VerifiedListRow?, now: Long): Action {
        val sent = scrolledAt
        if (sent != null && now - sent < SETTLE_MS) return Action.WAIT
        if (target != null) { reset(); return Action.TAP }
        val canScrollAmbiguous = allowAmbiguousScroll && !frame.loading && frame.handles.isNotEmpty()
        if (frame.unresolved && !canScrollAmbiguous || frame.handles.isEmpty() && frame.rows.isEmpty() && !frame.empty) {
            emptySince = null
            scrolledAt = null; stationary = 0
            val since = unreadableSince ?: now.also { unreadableSince = it }
            return if (now - since >= 7_000L) Action.PAUSE else Action.WAIT
        }
        unreadableSince = null
        if (frame.empty) {
            stationary = 0
            scrolledAt = null
            val since = emptySince ?: now.also { emptySince = it }
            return if (now - since >= 1_500L) Action.END else Action.WAIT
        }
        emptySince = null
        if (sent != null) {
            stationary = if (frame.signature == before) stationary + 1 else 0
            scrolledAt = null
        }
        if (stationary < 2) return Action.SCROLL
        return if (frame.unresolved && !continueAtAmbiguousEnd) Action.PAUSE else Action.END
    }

    fun dispatched(signature: String, now: Long) { before = signature; scrolledAt = now; dispatchFailedSince = null }
    fun reset() { scrolledAt = null; stationary = 0; unreadableSince = null; dispatchFailedSince = null; emptySince = null; before = "" }
}
