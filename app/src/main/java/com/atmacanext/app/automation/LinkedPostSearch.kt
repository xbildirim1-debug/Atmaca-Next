package com.atmacanext.app.automation

import com.atmacanext.app.automation.LinkedPostEngagement.Step
import java.math.BigInteger

/** Navigate inside X when Android leaves the verified account on its home timeline. */
internal class LinkedPostSearch(private val link: PostLink) {
    enum class Action(val label: String) {
        TAB("Arama sekmesi"), ENTRY("Arama alanı"), WRITE("Sorguyu yaz"), SUBMIT("Aramayı başlat"),
        SUGGESTION("Arama önerisi"), LATEST("En son sonuçlar")
    }

    val query = buildString {
        append(link.author?.let { "from:$it" } ?: "include:nativeretweets")
        append(" since_id:").append(link.id.toBigInteger() - BigInteger.ONE)
        append(" max_id:").append(link.id)
    }
    var card: LinkedFeedCard? = null
        private set
    private var submittedAt: Long? = null
    private val submitted get() = submittedAt != null
    private var entryOpened = false
    private var writtenAt: Long? = null
    private var latestAt: Long? = null
    private val nextAttempt = mutableMapOf<Action, Long>()
    private val attempts = mutableMapOf<Action, Int>()

    fun accepted(action: Action, accepted: Boolean, now: Long) {
        if (!accepted) return
        when (action) {
            Action.ENTRY -> entryOpened = true
            Action.WRITE -> writtenAt = now
            Action.SUBMIT, Action.SUGGESTION -> submittedAt = now
            Action.LATEST -> latestAt = now
            else -> Unit
        }
    }

    private fun issue(action: Action, index: Int, now: Long): Step {
        if (now < nextAttempt.getOrDefault(action, 0L)) return Step.Wait
        val count = attempts.getOrDefault(action, 0)
        if (count >= 2) return Step.Stop("X aramasında “${action.label}” adımı doğrulanamadı. Gönderi ${link.id}.")
        attempts[action] = count + 1
        nextAttempt[action] = now + if (action == Action.SUBMIT) 500L else 1_500L
        return Step.Search(index, action)
    }

    fun read(nodes: List<NodeSnapshot>, screen: XScreen, now: Long, retry: LinkedFeedCard? = null): Step {
        val viewport = AdaptiveNavigationEvidence.viewport(nodes) ?: return Step.Wait
        fun upper(n: NodeSnapshot) = n.visible && n.enabled && n.bounds.bottom > n.bounds.top &&
            n.bounds.bottom <= viewport.top + (viewport.bottom - viewport.top) * .36
        if (!submitted && !entryOpened && screen == XScreen.HOME && onTimeline(nodes)) {
            DiscoverySearchSelector.searchTab(nodes)?.let { return issue(Action.TAB, it, now) }
            return Step.Wait
        }
        if (!submitted && screen == XScreen.EXPLORE && nodes.none { it.visible && it.editable && searchId(it) }) {
            val header = ExploreSurface.read(nodes) ?: return Step.Wait
            return issue(Action.ENTRY, header.searchIndex, now)
        }
        val field = DiscoverySearchSelector.searchField(nodes)?.takeIf { i ->
            val n = nodes[i]
            upper(n) && (searchId(n) || searchLabel(n) || entryOpened && n.viewId.isNullOrBlank())
        }
        val latest = nodes.indices.firstOrNull { upper(nodes[it]) && tabLabel(nodes[it]) in latestLabels }
        val resultTabs = latest != null && nodes.any { upper(it) && tabLabel(it) in otherTabs }

        if (submitted && resultTabs) {
            val queryNode = nodes.firstOrNull { upper(it) && (it.editable || searchId(it)) && !it.text.isNullOrBlank() }
            val shown = queryNode?.text?.trim()
            if (shown != null && shown != query && !(shown.endsWith('…') && shown.length > 8 && query.startsWith(shown.dropLast(1))))
                return Step.Wait
            if (latestAt == null && !nodes[latest].selected && !nodes[latest].checked && retry == null)
                return issue(Action.LATEST, latest, now)
            // During the tab animation the old card can still consume the first tap.
            if (latestAt?.let { now - it < 350L } == true) return Step.Wait
            val candidate = LinkedFeedCard.find(nodes, link, exactSearch = true)
            if (candidate != null) {
                if (retry != null && (!retry.samePost(candidate) || shown != query ||
                        !nodes[latest].selected && !nodes[latest].checked && latestAt == null)) return Step.Wait
                card = candidate
                return Step.OpenCard(candidate.bodyIndex)
            }
            if (nodes.any { it.visible && LinkedFeedCard.labels(it).any { raw ->
                    val label = XUiVocabulary.normalize(raw)
                    emptyResults.any { label == it || label.startsWith("$it ") }
                } }) return Step.Stop("X araması gönderi ${link.id} için sonuç göstermedi.")
            return Step.Wait
        }
        if (retry != null || screen in setOf(XScreen.COMPOSER, XScreen.TWEET_DETAIL, XScreen.ACCOUNT_DRAWER, XScreen.ACCOUNT_SWITCHER, XScreen.DIALOG))
            return Step.Wait
        if (field != null) {
            val text = nodes[field].text.orEmpty().trim()
            if (text != query) return if (!submitted && writtenAt?.let { now - it < 2_500L } != true)
                issue(Action.WRITE, field, now) else Step.Wait
            if (submittedAt?.let { now - it < 3500L } == true) return Step.Wait
            val suggestion = nodes.indices.firstOrNull { i ->
                val n = nodes[i]
                n.visible && n.enabled && !n.editable && n.bounds.top >= nodes[field].bounds.bottom &&
                    LinkedFeedCard.labels(n).any { raw ->
                        val label = XUiVocabulary.normalize(raw)
                        label.contains(query) && (label.startsWith("search for") || label.startsWith("ara:") ||
                            label.endsWith("için ara") || label.endsWith("araması yap"))
                    }
            }
            if (suggestion != null) return issue(Action.SUGGESTION, suggestion, now)
            return issue(Action.SUBMIT, field, now)
        }
        if (submitted) return Step.Wait
        val entry = nodes.indices.firstOrNull { i ->
            val n = nodes[i]
            upper(n) && !n.editable && (searchLabel(n) || searchId(n))
        }
        if (entry != null) return issue(Action.ENTRY, entry, now)
        if (screen == XScreen.HOME) DiscoverySearchSelector.searchTab(nodes)?.let { return issue(Action.TAB, it, now) }
        return Step.Wait
    }

    companion object {
        fun onTimeline(nodes: List<NodeSnapshot>): Boolean {
            if (HomeTimelineEvidence.matches(nodes)) return true
            if (LinkedPostViewport.composerTop(nodes) != Int.MAX_VALUE ||
                nodes.any { it.visible && LinkedFeedCard.labels(it).any(CommentDetailEvidence::isTitle) }) return false
            val viewport = AdaptiveNavigationEvidence.viewport(nodes) ?: return false
            val rail = AdaptiveNavigationEvidence.rail(nodes, viewport) ?: return false
            val home = nodes[rail.homeIndex]
            return (home.selected || home.checked) && FeedRowEvidence.rows(nodes, useIdentityCache = false).isNotEmpty()
        }

        fun onResults(nodes: List<NodeSnapshot>): Boolean {
            val area = AdaptiveNavigationEvidence.viewport(nodes) ?: return false
            val tabs = nodes.asSequence().filter { it.visible && it.bounds.bottom <= area.top + (area.bottom - area.top) * .36 }
                .mapNotNull(::tabLabel).toSet()
            return tabs.any { it in latestLabels } && tabs.any { it in otherTabs }
        }

        private val latestLabels = setOf("en son", "en yeni", "son", "sonuncu", "latest", "recent")
        private val otherTabs = setOf("popüler", "en popüler", "öne çıkanlar", "başlıca", "top", "kişiler", "people", "medya", "media")
        private val emptyResults = setOf("sonuç bulunamadı", "hiç sonuç bulunamadı", "no results", "no results for")
        private val searchIds = setOf("query", "search_src_text", "search_query", "search_edit_text", "search_box",
            "search_bar", "query_view", "search_bar_text", "search_hint", "search_text")
        internal fun searchId(n: NodeSnapshot) = n.viewId?.substringAfterLast('/') in searchIds
        private fun tabLabel(n: NodeSnapshot) = LinkedFeedCard.labels(n).map { XUiVocabulary.normalize(it).substringBefore(',').trim() }
            .firstOrNull { it in latestLabels || it in otherTabs }
        internal fun searchLabel(n: NodeSnapshot) = LinkedFeedCard.labels(n).any {
            XUiVocabulary.normalize(it).substringBefore(',') in setOf("ara", "search", "x'te ara", "x’te ara", "search x", "search twitter", "x'te arama yap")
        }
    }
}
