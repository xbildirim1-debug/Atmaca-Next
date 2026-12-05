package com.atmacanext.app.automation

import com.atmacanext.app.automation.TweetEngagementEvidence.Action

/** One instance per opened link and acting account. A tap is issued once and verified on a later frame. */
internal class LinkedPostEngagement(val link: PostLink, startedAt: Long) {
    sealed interface Step {
        data class Tap(val index: Int, val label: String) : Step
        data class Stop(val reason: String) : Step
        data object OpenHttps : Step
        data object CloseMenu : Step
        data object Scroll : Step
        data object Wait : Step
        data object Done : Step
    }

    private val sequence = listOf(Action.BOOKMARK, Action.LIKE, Action.REPOST)
    private var position = 0
    private var author: String? = null
    private var window: Int? = null
    private var headerChecked = false
    private var absentSince: Long? = null
    private var pending = false
    private var confirmedMenu = false
    private var alreadyReposted = false
    val reachedPost: Boolean get() = author != null
    private var fallbackUsed = false
    private val fallbackAt = startedAt + NATIVE_WAIT
    private var deadline = startedAt + OPEN_TIMEOUT
    private var scrolls = 0
    private var lastViewport: Int? = null
    private var unchanged = 0

    fun openHttps(now: Long): Step {
        if (fallbackUsed || reachedPost) return Step.Wait
        fallbackUsed = true
        deadline = now + OPEN_TIMEOUT
        return Step.OpenHttps
    }

    private fun waitForPost(now: Long): Step =
        if (!reachedPost && !fallbackUsed && now >= fallbackAt) openHttps(now) else Step.Wait

    fun read(nodes: List<NodeSnapshot>, screen: XScreen, popup: PopupType, windowId: Int?, now: Long): Step {
        if (now >= deadline) {
            val reason = if (reachedPost) "Gönderide işlem sonucu doğrulanamadı" else "Hedef gönderi açılamadı"
            return Step.Stop("$reason. Gönderi ${link.id}, ekran $screen. X ekranını kontrol et.")
        }
        val repostPending = position == sequence.lastIndex && pending
        if (popup !in setOf(PopupType.NONE, PopupType.UNKNOWN_DIALOG, PopupType.ACTION_CONFIRMATION))
            return Step.Stop("X bir uyarı gösterdi ($popup). Gönderiyi kontrol et.")
        if (repostPending && TweetEngagementEvidence.repostSheet(nodes)) {
            if (confirmedMenu) return Step.Wait
            if (TweetEngagementEvidence.undoRepostSheet(nodes)) {
                alreadyReposted = true
                confirmedMenu = true
                return Step.CloseMenu
            }
            val index = TweetEngagementEvidence.repostConfirmation(nodes) ?: return Step.Wait
            confirmedMenu = true
            deadline = now + ACTION_TIMEOUT
            return Step.Tap(index, "Yeniden gönder onayı")
        }
        if (popup != PopupType.NONE || screen in setOf(XScreen.ACCOUNT_SWITCHER, XScreen.DIALOG) || windowId == null) return Step.Wait
        if (screen !in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN)) return waitForPost(now)
        if (nodes.none { it.visible && labels(it).any(CommentDetailEvidence::isTitle) }) return waitForPost(now)
        if (window != null && window != windowId) return Step.Wait

        val explicitLinks = nodes.asSequence().filter { it.visible &&
            it.viewId?.substringAfterLast('/') in setOf("tweet_detail_permalink", "post_detail_permalink") }
            .flatMap { labels(it).asSequence() }.mapNotNull(PostLink::parse)
        if (explicitLinks.any { it.id != link.id }) return waitForPost(now)
        val header = CommentDetailEvidence.header(nodes)
        if (headerChecked && header != null && header.handle != author) return Step.Wait
        if (alreadyReposted) return Step.Done
        if (!headerChecked) {
            if (header == null) return waitForPost(now)
            if (link.author != null && link.author != header.handle || author != null && author != header.handle) return waitForPost(now)
            author = header.handle
            window = windowId
            val follow = CommentDetailEvidence.actionIndex(nodes, header.handle, VerifiedFollowPolicy.plainFollowLabels)
                ?.takeIf { VerifiedFollowPolicy.isPlainFollow(labels(nodes[it])) }
            val following = CommentDetailEvidence.has(nodes, header.handle, XUiVocabulary.followingActions + XUiVocabulary.requestedActions)
            if (follow != null && !following) {
                absentSince = null
                if (pending) return Step.Wait
                pending = true
                deadline = now + ACTION_TIMEOUT
                return Step.Tap(follow, "Takip et")
            }
            // X can remove Follow after accepting it. Require a settled author header before proceeding.
            if (!following) {
                val since = absentSince ?: now.also { absentSince = it }
                if (now - since < 700L) return Step.Wait
            }
            headerChecked = true
            pending = false
            deadline = now + SEARCH_TIMEOUT
        }

        val boundary = replyBoundary(nodes, header)
        val control = mainControl(nodes, sequence[position], boundary)
        if (control == null) {
            if (pending) return Step.Wait
            if (boundary != Int.MAX_VALUE) return Step.Wait
            val fingerprint = nodes.filter { it.visible }.map { listOf(it.bounds.top, it.bounds.bottom, it.text, it.contentDescription) }.hashCode()
            unchanged = if (lastViewport == fingerprint) unchanged + 1 else 0
            lastViewport = fingerprint
            if (unchanged >= 3 || scrolls >= 30) return Step.Stop("Gönderinin işlem satırına ulaşılamadı. Bağlantıyı kontrol et.")
            scrolls++
            return Step.Scroll
        }
        if (control.done) {
            position++
            pending = false
            deadline = now + ACTION_TIMEOUT
            return if (position == sequence.size) Step.Done else Step.Wait
        }
        if (pending) return Step.Wait
        pending = true
        deadline = now + ACTION_TIMEOUT
        val label = when (sequence[position]) {
            Action.BOOKMARK -> "Kaydet"
            Action.LIKE -> "Beğen"
            Action.REPOST -> "Yeniden gönder menüsü"
        }
        return Step.Tap(control.index, label)
    }

    private fun mainControl(nodes: List<NodeSnapshot>, action: Action, boundary: Int): TweetEngagementEvidence.Control? {
        // The opened post has a date/views line directly above its toolbar. Reply and inline quote rows do not.
        val marker = nodes.asSequence().filter { it.visible && !it.editable && it.bounds.bottom > it.bounds.top && it.bounds.top < boundary }
            .filter { n -> labels(n).any { views.matches(it) || clock.containsMatchIn(it) && shortDate.containsMatchIn(it) } ||
                n.viewId?.substringAfterLast('/') in setOf("tweet_detail_time", "tweet_detail_timestamp") }
            .minByOrNull { it.bounds.bottom } ?: return null
        val height = marker.bounds.bottom - marker.bounds.top
        val composerTop = nodes.asSequence().filter { n -> n.visible && labels(n).any(ReplyComposerEvidence::isEntry) }
            .minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        val rowIndices = nodes.indices.filter {
            val b = nodes[it].bounds
            b.top >= marker.bounds.bottom - height / 3 && b.bottom <= minOf(boundary, composerTop) &&
                b.top - marker.bounds.bottom <= height * 5
        }
        val result = TweetEngagementEvidence.control(rowIndices.map(nodes::get), action) ?: return null
        return result.copy(index = rowIndices[result.index])
    }

    private fun replyBoundary(nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header?): Int {
        val separator = nodes.asSequence().filter { it.visible && labels(it).any { label -> XUiVocabulary.normalize(label) in replySections } }
            .minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        // The timestamp in reply headers precedes each reply's own toolbar.
        val firstReply = nodes.asSequence().filter { n ->
            n.visible && !n.editable && labels(n).any { text ->
                val candidate = TweetContentEvidence.header(text)
                candidate != null && !(candidate.handle == author && header != null &&
                    n.bounds.top <= nodes[header.index].bounds.bottom)
            }
        }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        return minOf(separator, firstReply)
    }

    private fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription)

    private companion object {
        const val NATIVE_WAIT = 4_000L
        const val OPEN_TIMEOUT = 15_000L
        const val ACTION_TIMEOUT = 8_000L
        const val SEARCH_TIMEOUT = 40_000L
        val replySections = setOf("alakalı", "en alakalı", "most relevant", "relevant", "en yeni", "latest", "yanıtlar", "replies")
        val views = Regex("""(?i)^(?:.{0,85}[·•,]\s*)?[\d.,\s]+[bkmt]?\s+(görüntülenme|görüntüleme|views?)\b[.\s]*$""")
        val clock = Regex("""\b\d{1,2}:\d{2}\b""")
        val shortDate = Regex("""(?i)\b(?:oca|şub|mar|nis|may|haz|tem|ağu|eyl|eki|kas|ara|jan|feb|apr|jun|jul|aug|sep|oct|nov|dec)[\p{L}]*\b""")
    }
}
