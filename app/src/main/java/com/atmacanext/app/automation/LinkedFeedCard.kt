package com.atmacanext.app.automation

/** Bind an opened detail to the author and caption of the result X displayed. */
internal data class LinkedFeedCard(val bodyIndex: Int, val prefix: String, val permalink: PostLink?,
                                  private val feedAuthor: String, private val truncated: Boolean, val soleSearchResult: Boolean = false,
                                  val timestampOnly: Boolean = false, val primaryWithQuote: Boolean = false,
                                  private val rowKey: String = "") {
    fun samePost(other: LinkedFeedCard): Boolean = rowKey.isNotEmpty() && rowKey == other.rowKey &&
        !timestampOnly && !other.timestampOnly && permalink?.id == other.permalink?.id
    fun matchesOpenedAuthor(handle: String) = if (truncated) handle.startsWith(feedAuthor) else handle == feedAuthor

    enum class Caption { UNREADABLE, MATCH, DIFFERENT }

    fun caption(nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header?): Caption {
        val top = header?.let { nodes[it.index].bounds.top } ?: 0
        if (timestampOnly) return Caption.UNREADABLE
        val end = minOf(LinkedPostViewport.composerTop(nodes), LinkedPostViewport.splitReplyTop(nodes, header, Int.MAX_VALUE),
            nodes.filter { n -> LinkedPostViewport.inContent(n, Int.MAX_VALUE) && n.bounds.top > top && (LinkedPostViewport.footer(n) ||
                labels(n).any { TweetContentEvidence.header(it) != null || XUiVocabulary.normalize(it) in replyLabels } ||
                n.viewId?.substringAfterLast('/') in setOf("quoted_tweet", "quoted_status", "quote_tweet")) }
                .minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE)
        val lines = nodes.filter { LinkedPostViewport.inContent(it, end) && it.bounds.top >= top && it.bounds.bottom <= end }
            .sortedWith(compareBy({ it.bounds.top }, { it.bounds.left }))
        if (lines.any { n -> labels(n).any(::captionStarts) }) return Caption.MATCH
        val parts = lines.filter { n -> n.viewId?.substringAfterLast('/') == "tweet_text" ||
            n.className?.endsWith("TextView") == true }.mapNotNull { n -> (n.text ?: n.contentDescription)?.let(::normalized) }
            .filter(String::isNotBlank).distinct()
        if (parts.indices.any { captionStarts(parts.drop(it).joinToString(" ")) }) return Caption.MATCH
        val tagged = lines.filter { it.viewId?.substringAfterLast('/') == "tweet_text" }
            .mapNotNull { it.text?.let(::normalized) }.filter(String::isNotBlank)
        // Only an independently readable primary text can contradict the clicked card.
        val distinctText = tagged.any { it.length >= 16 && it.split(' ').size >= 3 } &&
            tagged.none { prefix.contains(it) || it.contains(prefix) }
        return if (distinctText) Caption.DIFFERENT else Caption.UNREADABLE
    }

    private fun captionStarts(text: String): Boolean {
        val actual = normalized(text)
        return actual == prefix || actual.startsWith("$prefix ")
    }

    /** Match the clicked author above the first caption or media, before replies.
     * The exact post number is checked separately before the first interaction. */
    fun primaryHeader(nodes: List<NodeSnapshot>): CommentDetailEvidence.Header? {
        val firstWords = prefix.split(' ').take(3).joinToString(" ")
        val bodyTop = nodes.asSequence().filter { n ->
            n.visible && !n.editable && n.bounds.bottom > n.bounds.top &&
                (labels(n).any { raw ->
                    val text = normalized(raw)
                    captionStarts(raw) || firstWords.length >= 8 && (text == firstWords || text.startsWith("$firstWords "))
                } ||
                    n.viewId?.substringAfterLast('/') in primaryContentIds || LinkedPostViewport.videoSurface(n))
        }.minOfOrNull { it.bounds.top } ?: LinkedPostViewport.marker(nodes, LinkedPostViewport.composerTop(nodes),
            allowViewsOnly = false)?.bounds?.top ?: return null
        if (nodes.any { n -> LinkedPostViewport.inContent(n, bodyTop) && (LinkedPostViewport.footer(n) ||
                labels(n).any { XUiVocabulary.normalize(it).substringBefore(',') in replyLabels }) }) return null
        val handles = nodes.indices.filter { i ->
            val n = nodes[i]
            LinkedPostViewport.inContent(n, bodyTop) && n.bounds.bottom <= bodyTop &&
                labels(n).any { '@' in it && TweetContentEvidence.header(it) == null &&
                    CommentDetailEvidence.headerHandle(it) != null }
        }
        val index = handles.minByOrNull { nodes[it].bounds.height() }
        if (index != null && handles.all { i ->
            val a = nodes[index].bounds
            val b = nodes[i].bounds
            b.top < a.bottom && a.top < b.bottom
        }) {
            val handle = labels(nodes[index]).filter { '@' in it }.mapNotNull(CommentDetailEvidence::headerHandle).first()
            return CommentDetailEvidence.Header(handle, index)
        }
        val row = FeedRowEvidence.rows(nodes, includePinned = true, useIdentityCache = false)
            .filter { !it.authorTruncated && matchesOpenedAuthor(it.author) && nodes[it.headerIndex].bounds.top < bodyTop }.singleOrNull() ?: return null
        return CommentDetailEvidence.Header(row.author, row.headerIndex)
    }

    companion object {
        private val primaryContentIds = setOf("tweet_text", "tweet_video", "video_player", "tweet_photo", "tweet_image")
        private val replyLabels = setOf("alakalı", "en alakalı", "most relevant", "replies", "yanıtlar",
            "relevant", "latest", "en yeni", "alıntıları görüntüle", "view quotes")
        private val cardPermalinks = setOf("tweet_permalink", "post_permalink", "status_permalink", "tweet_detail_permalink", "post_detail_permalink")
        fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription)
        private val words = Regex("""[\p{L}\p{N}]+""")
        private fun normalized(text: String) = words.findAll(text.lowercase(java.util.Locale.ROOT)
            .replace("i\u0307", "i")).joinToString(" ") { it.value }

        private fun matchesAuthor(row: FeedRowEvidence.Row, author: String) =
            if (row.authorTruncated) row.author.length >= 4 && author.startsWith(row.author) else row.author == author

        // A media-only search result can expose a timestamp link instead of a caption.
        private fun timestampIndex(nodes: List<NodeSnapshot>, row: FeedRowEvidence.Row): Int? {
            val header = nodes[row.headerIndex].bounds
            return nodes.indices.firstOrNull { j ->
                val n = nodes[j]
                n.visible && n.enabled && !n.editable && n.bounds.left >= header.left &&
                    n.bounds.top < header.bottom && n.bounds.bottom > header.top &&
                    n.viewId?.substringAfterLast('/') in setOf("tweet_timestamp", "tweet_time", "post_timestamp") &&
                    labels(n).any { XTweetInspector.parseAgeMinutes(it.trim()) != null }
            }
        }

        // A quote has its own timed author line. Only the outer text above the inset
        // can open the primary detail. Parallel rows and two target authors stay ambiguous.
        private fun containsQuote(nodes: List<NodeSnapshot>, outer: FeedRowEvidence.Row, inner: FeedRowEvidence.Row): Boolean {
            val text = nodes[outer.bodyIndex ?: return false].bounds
            val nested = nodes[inner.headerIndex].bounds
            if (nested.top < text.bottom || inner.author == outer.author) return false
            if (nodes.any { it.visible && it.bounds.top >= text.bottom && it.bounds.bottom <= nested.top &&
                    (it.viewId.orEmpty().contains("toolbar") || TweetEngagementEvidence.shareControl(it) ||
                        it.viewId?.substringAfterLast('/') in setOf("like_button", "bookmark", "retweet", "reply_button")) }) return false
            if (nodes.any { it.visible && it.viewId?.substringAfterLast('/') in setOf("quoted_tweet", "quoted_status", "quote_tweet") &&
                    it.bounds.top >= text.bottom && it.bounds.contains(nested) }) return true
            val quotedText = nodes[inner.bodyIndex ?: return false].bounds
            val inset = maxOf(1, nested.height() / 3)
            return minOf(nested.left, quotedText.left) >= text.left + inset &&
                nested.top - text.bottom <= 3 * nested.height() && quotedText.top >= nested.bottom &&
                quotedText.top - nested.bottom <= 2 * nested.height()
        }

        fun find(nodes: List<NodeSnapshot>, link: PostLink, exactSearch: Boolean = false): LinkedFeedCard? {
            val rows = FeedRowEvidence.rows(nodes, includePinned = true, useIdentityCache = false)
            val matchingHeaders = rows.count { row ->
                link.author == null || matchesAuthor(row, link.author)
            }
            val candidates = rows.mapIndexedNotNull { i, row ->
                val body = row.bodyIndex ?: (if (exactSearch) timestampIndex(nodes, row) else null)
                    ?: return@mapIndexedNotNull null
                val top = nodes[row.headerIndex].bounds.top
                val end = rows.getOrNull(i + 1)?.let { nodes[it.headerIndex].bounds.top } ?: Int.MAX_VALUE
                val links = nodes.filter { it.visible && it.bounds.top >= top && it.bounds.bottom <= end &&
                    it.viewId?.substringAfterLast('/') in cardPermalinks }.flatMap(::labels).mapNotNull(PostLink::parse).distinct()
                if (links.any { it.id != link.id }) return@mapIndexedNotNull null
                val target = link.author
                if (target != null && !matchesAuthor(row, target)) return@mapIndexedNotNull null
                if (i > 0 && containsQuote(nodes, rows[i - 1], row)) return@mapIndexedNotNull null
                if (!exactSearch && links.isEmpty() && matchingHeaders != 1) return@mapIndexedNotNull null
                val n = nodes[body]
                val prefix = normalized(n.text ?: n.contentDescription.orEmpty())
                    .substringBefore("daha fazlasını göster").substringBefore("show more").trim()
                    .split(' ').take(9).joinToString(" ")
                if (prefix.isBlank() || !n.enabled) return@mapIndexedNotNull null
                val header = nodes[row.headerIndex].bounds
                val singleResult = exactSearch && rows.all { other ->
                    val bounds = nodes[other.headerIndex].bounds
                    bounds.top < header.bottom && header.top < bounds.bottom &&
                        (matchesAuthor(other, row.author) || matchesAuthor(row, other.author))
                }
                val quoted = exactSearch && i == 0 && rows.size == 2 && matchingHeaders == 1 &&
                    target == row.author && !row.authorTruncated && prefix.length >= 16 && containsQuote(nodes, row, rows[1])
                LinkedFeedCard(body, prefix, links.firstOrNull(), row.author, row.authorTruncated,
                    soleSearchResult = singleResult && (!row.authorTruncated || row.author.length >= 4),
                    timestampOnly = row.bodyIndex == null, primaryWithQuote = quoted, rowKey = row.key)
            }
            return candidates.filter { it.permalink?.id == link.id }.singleOrNull() ?: candidates.singleOrNull()
        }
    }
}
