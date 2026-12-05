package com.atmacanext.app.automation

/** Feed text is used for opening and continuity. Only a post permalink proves the post number. */
internal data class LinkedFeedCard(val bodyIndex: Int, val prefix: String, val permalink: PostLink?) {
    fun bodyVisible(nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header): Boolean {
        val top = nodes[header.index].bounds.top
        val end = nodes.filter { n -> n.visible && n.bounds.top > top &&
            labels(n).any { TweetContentEvidence.header(it) != null || XUiVocabulary.normalize(it) in replyLabels } }
            .minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
        return nodes.any { n -> n.visible && !n.editable && n.bounds.top >= top && n.bounds.top < end &&
            labels(n).any { normalized(it).startsWith(prefix) } }
    }

    companion object {
        private val replyLabels = setOf("alakalı", "en alakalı", "most relevant", "replies", "yanıtlar")
        private val cardPermalinks = setOf("tweet_permalink", "post_permalink", "status_permalink", "tweet_detail_permalink", "post_detail_permalink")
        fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription)
        private fun normalized(text: String) = text.trim().replace(Regex("\\s+"), " ").lowercase()

        private fun matchesAuthor(row: FeedRowEvidence.Row, author: String) =
            if (row.authorTruncated) row.author.length >= 4 && author.startsWith(row.author) else row.author == author

        fun find(nodes: List<NodeSnapshot>, link: PostLink): LinkedFeedCard? {
            val rows = FeedRowEvidence.rows(nodes, includePinned = true, useIdentityCache = false)
            val matchingHeaders = rows.count { row ->
                link.author == null || matchesAuthor(row, link.author)
            }
            val candidates = rows.mapIndexedNotNull { i, row ->
                val body = row.bodyIndex ?: return@mapIndexedNotNull null
                val top = nodes[row.headerIndex].bounds.top
                val end = rows.getOrNull(i + 1)?.let { nodes[it.headerIndex].bounds.top } ?: Int.MAX_VALUE
                val links = nodes.filter { it.visible && it.bounds.top >= top && it.bounds.bottom <= end &&
                    it.viewId?.substringAfterLast('/') in cardPermalinks }.flatMap(::labels).mapNotNull(PostLink::parse).distinct()
                if (links.any { it.id != link.id }) return@mapIndexedNotNull null
                val target = link.author
                if (target != null && !matchesAuthor(row, target)) return@mapIndexedNotNull null
                if (links.isEmpty() && matchingHeaders != 1) return@mapIndexedNotNull null
                val n = nodes[body]
                val prefix = normalized(n.text ?: n.contentDescription.orEmpty())
                    .substringBefore("daha fazlasını göster").substringBefore("show more").trimEnd(' ', '.', '…').take(60)
                if (prefix.isBlank() || !n.enabled) return@mapIndexedNotNull null
                LinkedFeedCard(body, prefix, links.firstOrNull())
            }
            return candidates.filter { it.permalink?.id == link.id }.singleOrNull() ?: candidates.singleOrNull()
        }
    }
}

internal object LinkSharePreview {
    private val previewIds = setOf("content_preview_text", "content_preview_url", "chooser_text", "share_url", "share_link_preview", "text_preview")
    private val systemPreviewIds = setOf("content_preview_text", "content_preview_url", "chooser_text", "text_preview",
        "content_preview_title", "share_preview_text")
    private val copyLabels = setOf("copy link", "copy link to post", "bağlantıyı kopyala", "gönderi bağlantısını kopyala")
    private val moreLabels = setOf("share via", "share via...", "share via…", "share post via", "share post via...",
        "şununla paylaş", "şununla paylaş...", "şununla paylaş…", "aracılığıyla paylaş", "diğer paylaşım seçenekleri", "diğer", "more",
        "gönderiyi şununla paylaş", "gönderiyi şununla paylaş…", "gönderiyi şununla paylaş...",
        "gönderiyi paylaş", "gönderiyi paylaş…", "gönderiyi paylaş...", "share post via…")
    fun isXSheet(nodes: List<NodeSnapshot>) = nodes.any { n -> n.visible && LinkedFeedCard.labels(n).any { XUiVocabulary.normalize(it) in copyLabels } }
    fun more(nodes: List<NodeSnapshot>): Int? = nodes.indices.firstOrNull { i ->
        val n = nodes[i]
        n.visible && n.enabled && LinkedFeedCard.labels(n).any { XUiVocabulary.normalize(it) in moreLabels }
    }

    fun links(nodes: List<NodeSnapshot>, system: Boolean): Set<String> = nodes.asSequence().filter { n ->
        n.visible && !n.editable && n.viewId?.substringAfterLast('/') in (if (system) systemPreviewIds else previewIds)
    }.flatMap { n -> LinkedFeedCard.labels(n).asSequence() }.flatMap { text ->
        Regex("""https?://[^\s<>"']+""").findAll(text).mapNotNull { match -> PostLink.parse(match.value.trimEnd(')', ','))?.id }
    }.toSet()
}
