package com.atmacanext.app.automation

import com.atmacanext.app.automation.TweetEngagementEvidence.Action

/** Owns the departure, post launch and verified actions for a single account. */
internal class LinkedPostEngagement(val link: PostLink, private val actor: String, startedAt: Long) {
    sealed interface Step {
        data class Tap(val index: Int, val label: String) : Step
        data class Stop(val reason: String) : Step
        data object CloseAccountDrawer : Step
        data class Open(val route: PostLink.Route) : Step
        data class OpenCard(val index: Int) : Step
        data class InspectShare(val index: Int) : Step
        data class MoreShare(val index: Int) : Step
        data object CloseMenu : Step
        data object ScrollBack : Step
        data object Scroll : Step
        data object Wait : Step
        data object Done : Step
    }

    private var feedCard: LinkedFeedCard? = null
    private var candidateWindow: Int? = null
    private var candidateAuthor: String? = null
    private var cardConfirmed = false
    private var awaitingPreview = false
    private var moreIssued = false
    private var previewBackIssued = false
    private var confirmedInSystemPreview = false
    private var closedXShareAfterSystem = false
    private var lastProbeFrame: Int? = null
    private var identicalProbes = 0
    private var probeCount = 0

    val inspectingPreview: Boolean get() = awaitingPreview

    fun systemPreview(nodes: List<NodeSnapshot>, now: Long): Step {
        timeout(now, "Android paylaşım önizlemesi")?.let { return it }
        return readPreview(nodes, system = true)
    }

    private fun readPreview(nodes: List<NodeSnapshot>, system: Boolean): Step {
        if (!awaitingPreview || previewBackIssued) return Step.Wait
        val ids = LinkSharePreview.links(nodes, system)
        if (ids.isNotEmpty()) {
            if (ids != setOf(link.id)) return Step.Stop("Kartın paylaşım bağlantısı görevdeki gönderiyle eşleşmedi.")
            cardConfirmed = true
            confirmedInSystemPreview = system
            previewBackIssued = true
            return Step.CloseMenu
        }
        if (!system && !moreIssued) LinkSharePreview.more(nodes)?.let {
            moreIssued = true
            return Step.MoreShare(it)
        }
        return Step.Wait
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
    private var requestedRoute: PostLink.Route? = null
    private var waitingForActivity = false
    private var dispatchedAt = 0L
    private var launchRejected = false
    val opening: Boolean get() = requestedRoute != null && !reachedPost
    private var awaitingDeparture = true
    private var clearSurface: Pair<XScreen, Int>? = null
    private var clearSince = 0L
    private var closeAttempts = 0
    private var nextCloseAt = 0L
    private var deadline = startedAt + DEPARTURE_TIMEOUT
    private var scrolls = 0
    private var lastViewport: Int? = null
    private var unchanged = 0

    private fun requestRoute(route: PostLink.Route, now: Long): Step.Open {
        requestedRoute = route
        waitingForActivity = true
        deadline = now + FOREGROUND_TIMEOUT
        return Step.Open(route)
    }

    fun activityResult(route: PostLink.Route, accepted: Boolean, now: Long) {
        if (route != requestedRoute || !waitingForActivity) return
        waitingForActivity = false
        launchRejected = !accepted
        dispatchedAt = now
        deadline = now + OPEN_TIMEOUT
    }

    private fun waitForPost(now: Long): Step {
        if (waitingForActivity || reachedPost || feedCard != null) return Step.Wait
        if (requestedRoute == PostLink.Route.NATIVE && launchRejected)
            return Step.Stop("X iki gönderi bağlantısını da açamadı. Gönderi ${link.id}.")
        if (requestedRoute == PostLink.Route.HTTPS && (launchRejected || now - dispatchedAt >= ROUTE_WAIT))
            return requestRoute(PostLink.Route.NATIVE, now)
        return Step.Wait
    }

    private fun timeout(now: Long, surface: String): Step.Stop? {
        if (now < deadline) return null
        val reason = when {
            awaitingPreview && !cardConfirmed -> "Paylaşım önizlemesinde gönderi numarası okunamadı"
            feedCard != null && !reachedPost -> "Akış kartının gönderi ayrıntısı doğrulanamadı"
            waitingForActivity -> "Bağlantıyı açmak için Atmaca penceresi hazır olmadı"
            requestedRoute == null || awaitingDeparture -> "Gönderiyi açmak için hesap menüsünden çıkış doğrulanamadı"
            reachedPost -> "Gönderide işlem sonucu doğrulanamadı"
            else -> "Hedef gönderi açılamadı"
        }
        return Step.Stop("$reason. Gönderi ${link.id}, ekran $surface.")
    }

    /** The foreground Activity and the Android task switch are expected during link navigation. */
    fun outsideBeforeArrival(now: Long, surface: String, atHost: Boolean): Step {
        timeout(now, surface)?.let { return it }
        return if (atHost && feedCard == null) waitForPost(now) else Step.Wait
    }

    fun read(nodes: List<NodeSnapshot>, screen: XScreen, popup: PopupType, windowId: Int?, now: Long): Step {
        timeout(now, screen.name)?.let { return it }
        val repostPending = position == sequence.lastIndex && pending
        if (popup !in setOf(PopupType.NONE, PopupType.UNKNOWN_DIALOG, PopupType.ACTION_CONFIRMATION))
            return Step.Stop("X bir uyarı gösterdi ($popup). Gönderiyi kontrol et.")
        if (awaitingPreview && LinkSharePreview.isXSheet(nodes)) {
            // Android's chooser can return to X's share menu first.
            if (confirmedInSystemPreview && !closedXShareAfterSystem) {
                closedXShareAfterSystem = true
                return Step.CloseMenu
            }
            return readPreview(nodes, system = false)
        }
        if (screen == XScreen.ACCOUNT_SWITCHER && popup == PopupType.NONE)
            return Step.Stop("Hesap seçici açıldı. Devam etmek için görev hesabını doğrula.")
        if (waitingForActivity) {
            if (screen == XScreen.ACCOUNT_DRAWER) {
                val handle = AccountSwitcherInspector.visibleDrawerHandle(nodes)
                if (handle != null && handle != actor)
                    return Step.Stop("Görev hesabı @$actor, açık hesap @$handle. Görev duraklatıldı.")
            }
            return Step.Wait
        }
        if (popup != PopupType.NONE || windowId == null) clearSurface = null
        if (screen == XScreen.ACCOUNT_DRAWER) {
            clearSurface = null
            if (reachedPost) return Step.Stop("Gönderi işlemi sırasında hesap menüsü açıldı. Görev duraklatıldı.")
            awaitingDeparture = true
            if (popup != PopupType.NONE || windowId == null) return Step.Wait
            val handle = AccountSwitcherInspector.visibleDrawerHandle(nodes) ?: return Step.Wait
            if (handle != actor) return Step.Stop("Görev hesabı @$actor, açık hesap @$handle. Görev duraklatıldı.")
            if (closeAttempts >= 2 || now < nextCloseAt) return Step.Wait
            closeAttempts++
            nextCloseAt = now + 1_500L
            return Step.CloseAccountDrawer
        }
        if (awaitingDeparture) {
            val ready = when (screen) {
                XScreen.HOME -> true
                XScreen.PROFILE -> nodes.any { it.visible && labels(it).any { label ->
                    XUiVocabulary.normalize(label) in XUiVocabulary.ownProfileSignals
                } } && ProfileSurfaceEvidence.read(nodes)?.handle == actor
                XScreen.TWEET_DETAIL -> requestedRoute != null
                else -> false
            }
            if (!ready || popup != PopupType.NONE || windowId == null) {
                clearSurface = null
                return Step.Wait
            }
            val surface = screen to windowId
            if (clearSurface != surface) {
                clearSurface = surface
                clearSince = now
                return Step.Wait
            }
            if (now - clearSince < 300L) return Step.Wait
            awaitingDeparture = false
            if (requestedRoute == null) return requestRoute(PostLink.Route.HTTPS, now)
        }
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
        if (feedCard == null && opening && !launchRejected && screen == XScreen.HOME) {
            val card = LinkedFeedCard.find(nodes, link)
            if (card != null) {
                feedCard = card
                deadline = now + SEARCH_TIMEOUT
                return Step.OpenCard(card.bodyIndex)
            }
        }
        if (feedCard != null && !reachedPost && screen !in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN)) return Step.Wait
        if (screen !in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN)) {
            return if (screen == XScreen.HOME || screen == XScreen.PROFILE) waitForPost(now) else Step.Wait
        }
        if (nodes.none { it.visible && labels(it).any(CommentDetailEvidence::isTitle) }) return Step.Wait
        if (window != null && window != windowId) return Step.Wait

        val explicitLinks = nodes.asSequence().filter { it.visible &&
            it.viewId?.substringAfterLast('/') in setOf("tweet_detail_permalink", "post_detail_permalink") }
            .flatMap { labels(it).asSequence() }.mapNotNull(PostLink::parse).toList()
        if (explicitLinks.any { it.id != link.id })
            return if (feedCard != null) Step.Stop("Açılan kartın gönderi numarası hedefle eşleşmedi.") else waitForPost(now)
        val header = CommentDetailEvidence.header(nodes)
        val card = feedCard
        if (card != null && !reachedPost) {
            inspectCard(card, nodes, header, windowId, explicitLinks.isNotEmpty(), now)?.let { return it }
        }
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

    private fun inspectCard(card: LinkedFeedCard, nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header?,
                            windowId: Int, explicit: Boolean, now: Long): Step? {
        if (candidateWindow != null && candidateWindow != windowId && !awaitingPreview)
            return Step.Stop("Gönderi doğrulanırken X penceresi değişti.")
        if (header != null && (link.author != null && header.handle != link.author ||
                candidateAuthor != null && candidateAuthor != header.handle))
            return Step.Stop("Açılan kartın yazarı hedefle eşleşmedi.")
        if (candidateAuthor == null) {
            if (header == null || !card.bodyVisible(nodes, header)) return Step.Wait
            candidateWindow = windowId
            candidateAuthor = header.handle
            cardConfirmed = explicit || card.permalink?.id == link.id
        }
        if (explicit) cardConfirmed = true
        if (awaitingPreview) {
            if (!cardConfirmed) return Step.Wait
            awaitingPreview = false
            candidateWindow = windowId
            deadline = now + SEARCH_TIMEOUT
            lastProbeFrame = null
            identicalProbes = 0
            probeCount = 0
        }
        if (cardConfirmed && header != null && card.bodyVisible(nodes, header)) return null
        if (!cardConfirmed) {
            val boundary = replyBoundary(nodes, header)
            val like = mainControl(nodes, Action.LIKE, boundary)
            if (like != null) {
                val row = nodes[like.index].bounds
                val share = nodes.indices.firstOrNull { i ->
                    val n = nodes[i]
                    n.visible && n.enabled && n.bounds.top < row.bottom && n.bounds.bottom > row.top &&
                        (n.viewId?.substringAfterLast('/') in setOf("share", "share_button", "toolbar_share", "tweet_share") ||
                            labels(n).any { XUiVocabulary.normalize(it) in shareLabels })
                }
                if (share != null) {
                    awaitingPreview = true
                    deadline = now + OPEN_TIMEOUT
                    return Step.InspectShare(share)
                }
            }
            if (boundary != Int.MAX_VALUE) return Step.Wait
        }
        val frame = nodes.filter { it.visible }.map { listOf(it.bounds.top, it.bounds.bottom, it.text, it.contentDescription) }.hashCode()
        identicalProbes = if (frame == lastProbeFrame) identicalProbes + 1 else 0
        lastProbeFrame = frame
        if (++probeCount > 30 || identicalProbes >= 3)
            return Step.Stop("Kartın gönderi başlığı veya paylaşım düğmesi bulunamadı.")
        return if (cardConfirmed) Step.ScrollBack else Step.Scroll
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
                candidate != null && !(candidate.handle == (author ?: candidateAuthor) && header != null &&
                    n.bounds.top <= nodes[header.index].bounds.bottom)
            }
        }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        return minOf(separator, firstReply)
    }

    private fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription)

    private companion object {
        const val DEPARTURE_TIMEOUT = 10_000L
        const val FOREGROUND_TIMEOUT = 12_000L
        const val ROUTE_WAIT = 4_000L
        const val OPEN_TIMEOUT = 15_000L
        const val ACTION_TIMEOUT = 8_000L
        const val SEARCH_TIMEOUT = 40_000L
        val shareLabels = setOf("share", "share post", "share tweet", "paylaş", "gönderiyi paylaş", "gönderi paylaş", "tweeti paylaş")
        val replySections = setOf("alakalı", "en alakalı", "most relevant", "relevant", "en yeni", "latest", "yanıtlar", "replies")
        val views = Regex("""(?i)^(?:.{0,85}[·•,]\s*)?[\d.,\s]+[bkmt]?\s+(görüntülenme|görüntüleme|views?)\b[.\s]*$""")
        val clock = Regex("""\b\d{1,2}:\d{2}\b""")
        val shortDate = Regex("""(?i)\b(?:oca|şub|mar|nis|may|haz|tem|ağu|eyl|eki|kas|ara|jan|feb|apr|jun|jul|aug|sep|oct|nov|dec)[\p{L}]*\b""")
    }
}
