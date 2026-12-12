package com.atmacanext.app.automation

import com.atmacanext.app.automation.TweetEngagementEvidence.Action

/** Owns the departure, post launch and verified actions for a single account. */
internal class LinkedPostEngagement(val link: PostLink, private val actor: String, startedAt: Long) {
    sealed interface Step {
        data class Tap(val index: Int, val label: String) : Step
        data class Stop(val reason: String, val unavailable: Boolean = false) : Step {
            fun skipInBatch(queue: com.atmacanext.app.domain.model.AutomationQueueState, taskId: String?,
                            popup: PopupType, screen: XScreen, pending: Boolean): Boolean {
                val current = queue.currentItem ?: return false
                return unavailable && !pending && popup == PopupType.NONE &&
                    screen in setOf(XScreen.HOME, XScreen.EXPLORE, XScreen.TWEET_DETAIL, XScreen.UNKNOWN) &&
                    queue.status == com.atmacanext.app.domain.model.QueueStatus.RUNNING &&
                    current.taskId == taskId && current.taskType == com.atmacanext.app.domain.model.TaskType.LINK_ENGAGEMENT &&
                    queue.items.any { it.accountId != current.accountId }
            }
        }
        data object CloseAccountDrawer : Step
        data class Open(val route: PostLink.Route) : Step
        data class Search(val index: Int, val action: LinkedPostSearch.Action) : Step
        data object RestoreX : Step
        data class OpenCard(val index: Int, val retry: Boolean = false) : Step
        data object CloseMenu : Step
        data object ScrollBack : Step
        data object Scroll : Step
        data object Wait : Step
        data object Done : Step
    }

    val toolbarCapture = LinkedToolbarCapture()
    private var search: LinkedPostSearch? = null
    private var searchTried = false
    private var outsideHostSince: Long? = null
    private var restoredX = false
    val searchQuery: String? get() = search?.query
    fun searchActionResult(action: LinkedPostSearch.Action, accepted: Boolean, now: Long) {
        search?.accepted(action, accepted, now)
    }

    private var feedCard: LinkedFeedCard? = null
    private var cardSentAt = 0L
    private var cardWindow: Int? = null
    private var retriedCard = false
    private var candidateWindow: Int? = null
    private var candidateAuthor: String? = null
    private var caption = LinkedFeedCard.Caption.UNREADABLE
    private var cardConfirmed = false
    private var firstDetailAt = 0L
    private var blockedIdentitySince: Long? = null
    private var decision: String? = null
    private var loggedDecision: String? = null
    fun nextDecisionLog(outcome: String): String? = decision?.let { "$it karar=$outcome" }
        ?.takeIf { it != loggedDecision }?.also { loggedDecision = it }
    private var headerNeedsNoFollow = false
    private var dragSince: Long? = null
    fun dragStarted(now: Long) { dragSince = now }
    fun dragFinished() { dragSince = null }

    private var lastProbeFrame: Int? = null
    private var identicalProbes = 0
    private var probeCount = 0
    private var headerReturnProbes = 0
    private var detailReopened = false
    val repeatedScroll: Boolean get() = identicalProbes > 0 || unchanged > 0

    private val sequence = listOf(Action.BOOKMARK, Action.LIKE, Action.REPOST)
    private var position = 0
    private var author: String? = null
    private var window: Int? = null
    private var headerChecked = false
    private var absentSince: Long? = null
    private var pending = false
    val awaitingActionResult: Boolean get() = pending
    private var confirmedMenu = false
    private var alreadyReposted = false
    val reachedPost: Boolean get() = author != null
    private var requestedRoute: PostLink.Route? = null
    private var awaitingDispatch = false
    private var dispatchedAt = 0L
    private var launchRejected = false
    val opening: Boolean get() = (requestedRoute != null || search != null) && !reachedPost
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
        awaitingDispatch = true
        deadline = now + OPEN_TIMEOUT
        return Step.Open(route)
    }

    fun activityResult(route: PostLink.Route, accepted: Boolean, now: Long) {
        if (route != requestedRoute || !awaitingDispatch) return
        awaitingDispatch = false
        launchRejected = !accepted
        dispatchedAt = now
        deadline = now + OPEN_TIMEOUT
    }

    private fun waitForPost(now: Long): Step {
        if (awaitingDispatch || reachedPost || feedCard != null || candidateWindow != null) return Step.Wait
        if (requestedRoute == PostLink.Route.NATIVE && launchRejected)
            return Step.Stop("X iki gönderi bağlantısını da açamadı. Gönderi ${link.id}.")
        if (requestedRoute == PostLink.Route.HTTPS && (launchRejected || now - dispatchedAt >= ROUTE_WAIT))
            return requestRoute(PostLink.Route.NATIVE, now)
        return Step.Wait
    }

    private fun timeout(now: Long, surface: String): Step.Stop? {
        if (now < deadline) return null
        val reason = when {
            feedCard != null && !reachedPost -> "Akış kartının gönderi ayrıntısı doğrulanamadı"
            search != null && feedCard == null -> "X aramasında hedef sonuç açılamadı"
            awaitingDispatch -> "Gönderi bağlantısı X’e iletilemedi"
            (requestedRoute == null && search == null) || awaitingDeparture -> "Gönderiyi açmak için hesap menüsünden çıkış doğrulanamadı"
            reachedPost -> "Gönderide işlem sonucu doğrulanamadı"
            else -> "Hedef gönderi açılamadı"
        }
        return Step.Stop("$reason. Gönderi ${link.id}, ekran $surface.",
            unavailable = !awaitingDeparture && !awaitingDispatch && !pending)
    }

    fun outsideBeforeArrival(now: Long, surface: String, atHost: Boolean = false): Step {
        timeout(now, surface)?.let { return it }
        if (!atHost || requestedRoute == null || feedCard != null || candidateWindow != null || search != null || restoredX) {
            outsideHostSince = null
            return Step.Wait
        }
        val since = outsideHostSince ?: now.also { outsideHostSince = it }
        if (now - since < 1200L) return Step.Wait
        restoredX = true
        return Step.RestoreX
    }

    private fun startSearch(nodes: List<NodeSnapshot>, now: Long, screen: XScreen = XScreen.HOME): Step {
        searchTried = true
        val lookup = LinkedPostSearch(link)
        search = lookup
        deadline = now + SEARCH_TIMEOUT
        return lookup.read(nodes, screen, now)
    }

    /** Consume positive states from one current toolbar, stopping at the first command.
     * A dispatched tap always needs a later, independently captured frame. */
    fun readFrame(nodes: List<NodeSnapshot>, screen: XScreen, popup: PopupType, windowId: Int?, now: Long,
                  visualPending: Boolean = false): Step {
        while (true) {
            val before = position
            val step = read(nodes, screen, popup, windowId, now, visualPending)
            if (step != Step.Wait || before == position) return step
        }
    }

    fun read(nodes: List<NodeSnapshot>, screen: XScreen, popup: PopupType, windowId: Int?, now: Long,
             visualPending: Boolean = false): Step {
        decision = null
        outsideHostSince = null
        timeout(now, screen.name)?.let {
            if (search != null && feedCard == null && requestedRoute == null && windowId != null &&
                popup == PopupType.NONE && screen !in setOf(XScreen.ACCOUNT_DRAWER, XScreen.ACCOUNT_SWITCHER, XScreen.COMPOSER, XScreen.DIALOG)) {
                search = null
                return requestRoute(PostLink.Route.HTTPS, now)
            }
            return it
        }
        dragSince?.let { started ->
            return if (now - started < 2500L) Step.Wait else Step.Stop("Gönderi kaydırmasının bittiği doğrulanamadı.")
        }
        val repostPending = position == sequence.lastIndex && pending
        if (popup !in setOf(PopupType.NONE, PopupType.UNKNOWN_DIALOG, PopupType.ACTION_CONFIRMATION))
            return Step.Stop("X bir uyarı gösterdi ($popup). Gönderiyi kontrol et.")
        if (screen == XScreen.ACCOUNT_SWITCHER && popup == PopupType.NONE)
            return Step.Stop("Hesap seçici açıldı. Devam etmek için görev hesabını doğrula.")
        if (awaitingDispatch) {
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
                XScreen.HOME, XScreen.EXPLORE -> true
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
            if (now - clearSince < 120L) return Step.Wait
            awaitingDeparture = false
            if (requestedRoute == null && search == null) {
                if (screen == XScreen.EXPLORE) return startSearch(nodes, now, screen)
                if (screen == XScreen.HOME && DiscoverySearchSelector.searchTab(nodes) != null &&
                    (LinkedPostSearch.onTimeline(nodes) || closeAttempts > 0 && AdaptiveNavigationEvidence.searchIndex(nodes) != null))
                    return startSearch(nodes, now)
                return requestRoute(PostLink.Route.HTTPS, now)
            }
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
        val lookup = search
        if (lookup != null && feedCard == null) {
            val step = lookup.read(nodes, screen, now)
            if (step is Step.Stop && requestedRoute == null) {
                search = null
                return requestRoute(PostLink.Route.HTTPS, now)
            }
            if (step is Step.OpenCard) {
                feedCard = lookup.card
                cardSentAt = now
                cardWindow = windowId
                // A slow first tree read may already contain a usable detail on arrival.
                deadline = now + OPEN_TIMEOUT
            }
            return step
        }
        if (lookup != null && LinkedPostSearch.onResults(nodes)) {
            if (reachedPost || candidateWindow != null)
                return Step.Stop("Gönderi ayrıntısı kapandı. Sonuç ekranında işlem yapılmadı.", unavailable = !pending)
            if (now - cardSentAt >= CARD_TIMEOUT)
                return Step.Stop("X arama kartını açamadı. Gönderi ${link.id} doğrulanmadı.", unavailable = true)
            if (windowId == cardWindow && !retriedCard && now - cardSentAt >= CARD_RETRY &&
                screen in setOf(XScreen.HOME, XScreen.UNKNOWN, XScreen.EXPLORE)) {
                val retry = lookup.read(nodes, screen, now, retry = feedCard)
                if (retry is Step.OpenCard) {
                    retriedCard = true
                    feedCard = lookup.card
                    return retry.copy(retry = true)
                }
            }
            return Step.Wait
        }
        val title = nodes.any { it.visible && labels(it).any(CommentDetailEvidence::isTitle) }
        val inline = LinkedPostViewport.composerTop(nodes) != Int.MAX_VALUE
        val sameDetail = windowId == (window ?: candidateWindow)
        val timeline = HomeTimelineEvidence.matches(nodes) || screen == XScreen.HOME && LinkedPostSearch.onTimeline(nodes)
        // The first detail frame can already have a collapsed app bar. UNKNOWN and
        // HOME still need the inline reply field in the known detail window.
        val detail = screen in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN, XScreen.HOME) &&
            !timeline && (screen != XScreen.HOME || inline) && (title || sameDetail && inline || screen == XScreen.TWEET_DETAIL && (opening || sameDetail))
        if (!detail) {
            if (feedCard == null && candidateWindow == null && opening && !launchRejected && screen == XScreen.HOME) {
                if (!searchTried && timeline && (restoredX || now - dispatchedAt >= 1_500L) && DiscoverySearchSelector.searchTab(nodes) != null)
                    return startSearch(nodes, now)
                val card = LinkedFeedCard.find(nodes, link)?.takeIf { !timeline || it.permalink?.id == link.id }
                if (card != null) {
                    feedCard = card
                    deadline = now + SEARCH_TIMEOUT
                    return Step.OpenCard(card.bodyIndex)
                }
            }
            return if (screen == XScreen.HOME || screen == XScreen.PROFILE) waitForPost(now) else Step.Wait
        }
        if (window != null && window != windowId) return Step.Wait

        val explicitLinks = nodes.asSequence().filter { it.visible &&
            it.viewId?.substringAfterLast('/') in setOf("tweet_detail_permalink", "post_detail_permalink") }
            .flatMap { labels(it).asSequence() }.mapNotNull(PostLink::parse).toList()
        if (explicitLinks.any { it.id != link.id })
            return if (feedCard != null || candidateWindow != null) Step.Stop("Açılan kartın gönderi numarası hedefle eşleşmedi.") else waitForPost(now)
        val header = (if (title) CommentDetailEvidence.header(nodes) else null)
            ?: feedCard?.primaryHeader(nodes)
        val card = feedCard
        val needsProof = searchTried || card != null || candidateWindow != null || header == null || link.author == null && explicitLinks.isEmpty()
        if (!reachedPost && (needsProof || detailReopened)) {
            if (card == null && candidateWindow == null && now - dispatchedAt < 600L) return Step.Wait
            inspectDetail(card, nodes, header, windowId, explicitLinks.isNotEmpty(), now, visualPending)?.let { return it }
        }
        if (headerChecked && header != null && header.handle != author) return Step.Wait
        if (alreadyReposted) return Step.Done
        if (!headerChecked) {
            if (header == null) return waitForPost(now)
            if (link.author != null && link.author != header.handle || author != null && author != header.handle) return waitForPost(now)
            author = header.handle
            window = windowId
            val follow = CommentDetailEvidence.actionIndex(nodes, header, VerifiedFollowPolicy.plainFollowLabels)
                ?.takeIf { VerifiedFollowPolicy.isPlainFollow(labels(nodes[it])) }
            val following = CommentDetailEvidence.actionIndex(nodes, header, XUiVocabulary.followingActions + XUiVocabulary.requestedActions) != null
            if (follow != null && !following) {
                absentSince = null
                if (pending) return Step.Wait
                pending = true
                deadline = now + ACTION_TIMEOUT
                return Step.Tap(follow, "Takip et")
            }
            // X can remove Follow after accepting it. Require a settled author header before proceeding.
            if (!following && CommentDetailEvidence.actionIndex(nodes, header, subscriptionLabels) == null) {
                val since = absentSince ?: now.also { absentSince = it }
                if (now - since < 500L) return Step.Wait
            }
            headerChecked = true
            pending = false
            deadline = now + ROW_TIMEOUT
        }

        val boundary = replyBoundary(nodes, header)
        val row = mainRow(nodes, boundary, header != null)
        val control = row?.control(sequence[position])
        if (control == null) {
            decision = "işlem=${sequence[position]} pencere=$windowId satır=${row != null} " +
                "yorumSınırı=${boundary.takeIf { it != Int.MAX_VALUE }} görselBekleniyor=$visualPending sonuçBekleniyor=$pending"
            if (pending || visualPending || row?.fullyVisibleToolbar == true) return Step.Wait
            // Once the primary post is verified, replies at the top mean its toolbar is above us.
            val scrollBack = position > 0 && boundary != Int.MAX_VALUE && row == null
            if (boundary != Int.MAX_VALUE && !scrollBack) return Step.Wait
            val fingerprint = LinkedPostViewport.position(nodes)
            unchanged = if (lastViewport == fingerprint) unchanged + 1 else 0
            lastViewport = fingerprint
            if (unchanged >= 3 || scrolls >= 12) return Step.Stop("Gönderinin işlem satırına ulaşılamadı. Bağlantıyı kontrol et.", unavailable = true)
            scrolls++
            return if (scrollBack) Step.ScrollBack else Step.Scroll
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

    private fun inspectDetail(card: LinkedFeedCard?, nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header?,
                            windowId: Int, explicit: Boolean, now: Long, visualPending: Boolean): Step? {
        if (candidateWindow != null && candidateWindow != windowId)
            return Step.Stop("Gönderi doğrulanırken X penceresi değişti.")
        if (header != null && (link.author != null && header.handle != link.author ||
                candidateAuthor != null && candidateAuthor != header.handle || card?.matchesOpenedAuthor(header.handle) == false))
            return Step.Stop("Açılan kartın yazarı hedefle eşleşmedi.")
        if (candidateWindow == null) {
            candidateWindow = windowId
            firstDetailAt = now
            deadline = now + ROW_TIMEOUT
        }
        if (header != null) {
            candidateAuthor = header.handle
            headerNeedsNoFollow = CommentDetailEvidence.actionIndex(nodes, header, VerifiedFollowPolicy.plainFollowLabels) == null &&
                CommentDetailEvidence.actionIndex(nodes, header, subscriptionLabels + XUiVocabulary.followingActions + XUiVocabulary.requestedActions) != null
        }
        val boundary = replyBoundary(nodes, header)
        if (!cardConfirmed) {
            if (card != null) {
                val visible = card.caption(nodes, header)
                if (visible != LinkedFeedCard.Caption.UNREADABLE) caption = visible
            }
            val searchCaptionMatched = caption == LinkedFeedCard.Caption.MATCH
            val fromSearch = search != null && card != null
            val single = fromSearch && card?.soleSearchResult == true
            val quoted = fromSearch && card?.primaryWithQuote == true
            val named = fromSearch && link.author != null && link.author == candidateAuthor
            val minute = LinkedPostViewport.postMinuteMatch(nodes, minOf(boundary, LinkedPostViewport.composerTop(nodes)), link.id)
            // A one-ID, author-scoped query and the Snowflake's local date/minute
            // independently bind a clipped or fragmentary caption to the primary detail.
            val byMinute = minute == true && caption != LinkedFeedCard.Caption.DIFFERENT && (named && (single || quoted || searchCaptionMatched) ||
                single && candidateAuthor != null && (card?.timestampOnly == true || searchCaptionMatched))
            val byCaption = single && candidateAuthor != null && searchCaptionMatched && (card?.prefix?.length ?: 0) >= 16
            // X can draw the full handle on screen without exposing a header node.
            // Bind the exact ID search result to the primary timestamp in the detail we just opened.
            val resultAuthor = link.author?.takeIf { fromSearch && card?.matchesOpenedAuthor(it) == true }
            val byOpenedResult = candidateAuthor == null && resultAuthor != null && minute == true &&
                caption != LinkedFeedCard.Caption.DIFFERENT && (single || quoted || searchCaptionMatched)
            decision = "kimlik pencere=$windowId tekSonuç=$single alıntılıKart=$quoted hedefYazar=$named yazarOkundu=${candidateAuthor != null} " +
                "kartYazarı=${resultAuthor != null} metin=$caption dakika=$minute kartVeDakika=$byOpenedResult bağlantı=$explicit yorumSınırı=${boundary.takeIf { it != Int.MAX_VALUE }}"
            if (fromSearch && !explicit && minute == false)
                return Step.Stop("Ana gönderinin tarih ve saati hedef gönderiyle eşleşmedi.")
            cardConfirmed = explicit || card?.permalink?.id == link.id && searchCaptionMatched || byMinute || byCaption || byOpenedResult
            if (byOpenedResult) {
                author = resultAuthor
                window = windowId
                headerChecked = true
            }
        }
        if (cardConfirmed) {
            if (headerNeedsNoFollow && candidateAuthor != null) {
                author = candidateAuthor
                window = windowId
                headerChecked = true
            }
            if (header != null || headerChecked) return null
        } else {
            // Pending screenshots and completed glyph reads alternate. Do not reset
            // the identity deadline each time the same toolbar is re-captured.
            val blocked = blockedIdentitySince != null || boundary != Int.MAX_VALUE ||
                mainRow(nodes, boundary, header != null)?.fullyVisibleToolbar == true
            if (blocked) {
                val since = blockedIdentitySince ?: now.also { blockedIdentitySince = it }
                return if (now - since < 2_300L) Step.Wait
                    else Step.Stop("Ana gönderinin kimliği X ekranında doğrulanamadı. Gönderi ${link.id}.", unavailable = true)
            }
            if (visualPending || search != null && now - firstDetailAt < 350L) return Step.Wait
        }
        // The footer may prove the post just after its author header scrolls away.
        // Give the header a bounded recovery and reopen the exact link once if needed.
        if (cardConfirmed && ++headerReturnProbes > 2) {
            if (card == null || detailReopened) return Step.Stop("Doğrulanan gönderinin yazar başlığı okunamadı.", unavailable = true)
            detailReopened = true
            search = null
            feedCard = null
            candidateWindow = null
            candidateAuthor = null
            caption = LinkedFeedCard.Caption.UNREADABLE
            cardConfirmed = false
            headerNeedsNoFollow = false
            blockedIdentitySince = null
            lastProbeFrame = null
            identicalProbes = 0
            probeCount = 0
            return requestRoute(PostLink.Route.HTTPS, now)
        }
        val frame = LinkedPostViewport.position(nodes)
        identicalProbes = if (frame == lastProbeFrame) identicalProbes + 1 else 0
        lastProbeFrame = frame
        if (++probeCount > 12 || identicalProbes >= 3)
            return Step.Stop("Ana gönderinin yazarı veya metni doğrulanamadı.", unavailable = true)
        return if (cardConfirmed) Step.ScrollBack else Step.Scroll
    }

    private class MainRow(val nodes: List<NodeSnapshot>, val indices: List<Int>, val clipped: Boolean) {
        private val items = indices.map(nodes::get)
        fun control(action: Action): TweetEngagementEvidence.Control? {
            val item = TweetEngagementEvidence.control(items, action) ?: return null
            return item.copy(index = indices[item.index])
        }
        val fullyVisibleToolbar: Boolean get() = !clipped && Action.entries.any { control(it) != null }
    }

    fun toolbarArea(nodes: List<NodeSnapshot>, screen: XScreen, popup: PopupType, windowId: Int?): android.graphics.Rect? {
        if (windowId == null || (window ?: candidateWindow)?.let { it != windowId } == true ||
            !opening && !reachedPost || awaitingDeparture || awaitingDispatch || dragSince != null ||
            search != null && feedCard == null || blockedIdentitySince != null && !cardConfirmed ||
            popup != PopupType.NONE || LinkedPostSearch.onResults(nodes) || HomeTimelineEvidence.matches(nodes)) return null
        if (screen != XScreen.TWEET_DETAIL && !(screen in setOf(XScreen.UNKNOWN, XScreen.HOME) &&
                (window ?: candidateWindow) == windowId && LinkedPostViewport.composerTop(nodes) != Int.MAX_VALUE)) return null
        if (pending && position == sequence.lastIndex && TweetEngagementEvidence.repostSheet(nodes)) return null
        val header = CommentDetailEvidence.header(nodes) ?: feedCard?.primaryHeader(nodes)
        val viewport = AdaptiveNavigationEvidence.viewport(nodes) ?: return null
        val boundary = replyBoundary(nodes, header)
        val composer = LinkedPostViewport.composerTop(nodes)
        val end = minOf(boundary, composer, viewport.bottom)
        val footer = LinkedPostViewport.marker(nodes, end, allowViewsOnly = header != null)
        if (footer == null) {
            val section = LinkedPostViewport.sortAndQuotesTop(nodes)
            if (section != null && end == section)
                return android.graphics.Rect(viewport.left, maxOf(viewport.top, section - viewport.width() / 5), viewport.right, section)
            // On a short detail the composer can immediately follow the toolbar. Look only
            // below this author's wide media, above the composer and before any reply.
            if (header == null && !headerChecked || boundary != Int.MAX_VALUE || end != composer) return null
            val afterHeader = header?.let { nodes[it.index].bounds.bottom } ?: viewport.top
            val mediaBottom = nodes.filter { n -> n.visible && n.bounds.bottom > afterHeader &&
                (header == null || n.bounds.top >= afterHeader) &&
                n.bounds.width() >= viewport.width() * .65 && n.bounds.height() > viewport.width() / 4 &&
                (n.viewId?.substringAfterLast('/') in setOf("tweet_video", "video_player", "tweet_photo", "tweet_image") ||
                    LinkedPostViewport.videoSurface(n)) }
                .maxOfOrNull { it.bounds.bottom } ?: return null
            if (end - mediaBottom !in viewport.width() / 24..viewport.width() / 3) return null
            return android.graphics.Rect(viewport.left, mediaBottom, viewport.right, end)
        }
        val top = footer.bounds.bottom
        val bottom = minOf(end, top + maxOf(footer.bounds.height() * 6, viewport.width() / 7))
        if (bottom - top < viewport.width() / 35) return null
        return android.graphics.Rect(viewport.left, top, viewport.right, bottom)
    }

    private fun mainRow(nodes: List<NodeSnapshot>, boundary: Int, hasHeader: Boolean): MainRow? {
        val composerTop = LinkedPostViewport.composerTop(nodes)
        val marker = LinkedPostViewport.marker(nodes, minOf(boundary, composerTop), allowViewsOnly = hasHeader)
        if (marker == null) {
            val section = LinkedPostViewport.sortAndQuotesTop(nodes)
            if (section != null && section != boundary || section == null && (!hasHeader && !headerChecked || boundary != Int.MAX_VALUE)) return null
            val end = minOf(section ?: composerTop, composerTop)
            val visual = nodes.indices.filter { nodes[it].viewId == LinkedToolbarIcons.ROW_ID && nodes[it].bounds.bottom <= end }
            return if (visual.size >= 3) MainRow(nodes, visual, false) else null
        }
        val height = marker.bounds.bottom - marker.bounds.top
        val rowIndices = nodes.indices.filter {
            val b = nodes[it].bounds
            b.top >= marker.bounds.bottom - height / 3 && b.bottom <= minOf(boundary, composerTop) &&
                (nodes[it].viewId == LinkedToolbarIcons.ROW_ID || b.top - marker.bounds.bottom <= height * 5)
        }
        val clipped = composerTop.toLong() - marker.bounds.bottom < height * 3L
        return MainRow(nodes, rowIndices, clipped && rowIndices.none { nodes[it].viewId == LinkedToolbarIcons.ROW_ID })
    }

    private fun replyBoundary(nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header?): Int {
        val composer = LinkedPostViewport.composerTop(nodes)
        val screenWidth = nodes.asSequence().filter { it.visible }.maxOfOrNull { it.bounds.right } ?: 0
        val separator = nodes.asSequence().filter { LinkedPostViewport.inContent(it, composer) &&
            it.bounds.bottom - it.bounds.top in 1..maxOf(96, screenWidth / 3) &&
            labels(it).any { label -> XUiVocabulary.normalize(label).substringBefore(',').trim() in replySections } }
            .minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        // The timestamp in reply headers precedes each reply's own toolbar.
        val firstReply = nodes.asSequence().filter { n ->
            LinkedPostViewport.inContent(n, composer) && labels(n).any { text ->
                val candidate = TweetContentEvidence.header(text)
                candidate != null && !(candidate.handle == (author ?: candidateAuthor) && header != null &&
                    n.bounds.top <= nodes[header.index].bounds.bottom)
            }
        }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        val splitReply = LinkedPostViewport.splitReplyTop(nodes, header, composer)
        return minOf(separator, firstReply, splitReply)
    }

    private fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription)

    private companion object {
        const val DEPARTURE_TIMEOUT = 10_000L
        const val ROUTE_WAIT = 4_000L
        const val OPEN_TIMEOUT = 15_000L
        const val ACTION_TIMEOUT = 8_000L
        const val SEARCH_TIMEOUT = 18_000L
        const val CARD_RETRY = 1_600L
        const val CARD_TIMEOUT = 6_000L
        const val ROW_TIMEOUT = 10_000L
        val subscriptionLabels = setOf("abone ol", "subscribe")
        val replySections = setOf("alıntıları görüntüle", "view quotes", "alakalı", "en alakalı", "most relevant", "relevant", "en yeni", "latest", "yanıtlar", "replies")

    }
}
