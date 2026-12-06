package com.atmacanext.app.automation

import android.graphics.Rect

/** Geometry of the opened post between X's toolbar and the fixed reply composer. */
internal object LinkedPostViewport {
    private val views = Regex("""(?i)^[\d.,\s]+[bkmt]?\s+(?:görüntülenme|görüntüleme|views?)[.\s]*$""")
    private val clock = Regex("""(?i)^\d{1,2}:\d{2}(?:\s*[ap]m)?$""")
    private val date = Regex("""(?i)^(?:\d{1,2}\s+)?(?:oca|şub|mar|nis|may|haz|tem|ağu|eyl|eki|kas|ara|jan|feb|apr|jun|jul|aug|sep|oct|nov|dec)[\p{L}]*\s+\d{1,4}(?:,?\s+\d{2,4})?$""")

    private val formatCharacters = Regex("""[\p{Cf}]""")
    private fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription).map {
        it.replace('\u00a0', ' ').replace('\u202f', ' ').replace(formatCharacters, "")
    }

    fun videoSurface(n: NodeSnapshot) = n.className?.substringAfterLast('.') in setOf("TextureView", "SurfaceView")

    fun inContent(n: NodeSnapshot, bottom: Int): Boolean = n.visible && !n.editable &&
        n.bounds.right > n.bounds.left && n.bounds.bottom > n.bounds.top && n.bounds.bottom > 0 && n.bounds.top < bottom
    fun footer(n: NodeSnapshot): Boolean {
        if (!n.visible || n.editable) return false
        if (n.viewId?.substringAfterLast('/') in setOf("tweet_detail_time", "tweet_detail_timestamp")) return true
        return labels(n).any { raw ->
            val parts = raw.trim().split('·', '•').map(String::trim).filter(String::isNotEmpty)
            parts.size == 1 && views.matches(parts[0]) ||
                parts.size in 2..3 && clock.matches(parts[0]) && date.matches(parts[1]) &&
                (parts.size == 2 || views.matches(parts[2]) || parts[2].matches(Regex("""[\d.,\s]+[bBkKmMtT]?""")))
        }
    }

    fun marker(nodes: List<NodeSnapshot>, boundary: Int, allowViewsOnly: Boolean = true): NodeSnapshot? {
        val eligible = nodes.filter { it.visible && !it.editable && it.bounds.bottom > it.bounds.top && it.bounds.bottom <= boundary }
        val joined = eligible.filter { n -> footer(n) && (allowViewsOnly ||
            n.viewId?.substringAfterLast('/') in setOf("tweet_detail_time", "tweet_detail_timestamp") ||
            labels(n).any { it.contains('·') || it.contains('•') }) }.minByOrNull { it.bounds.bottom }
        if (joined != null) return joined
        // X also renders the time, date and bold view count as sibling text nodes.
        return eligible.filter { n -> labels(n).any { clock.matches(it.trim(' ', '·', '•')) } }
            .firstOrNull { time -> eligible.any { n ->
                n.bounds.left >= time.bounds.right && n.bounds.top < time.bounds.bottom && n.bounds.bottom > time.bounds.top &&
                    labels(n).any { date.matches(it.trim(' ', '·', '•')) }
            } }
    }

    // The sort and quotes controls share a line below the original post and above its replies.
    fun sortAndQuotesTop(nodes: List<NodeSnapshot>): Int? {
        val sort = setOf("alakalı", "en alakalı", "most relevant", "relevant", "en yeni", "latest")
        val quotes = setOf("alıntıları görüntüle", "view quotes")
        fun named(n: NodeSnapshot, names: Set<String>) = n.visible && n.bounds.bottom > n.bounds.top &&
            labels(n).any { XUiVocabulary.normalize(it).substringBefore(',').trim() in names }
        return nodes.filter { named(it, sort) }.firstNotNullOfOrNull { a ->
            nodes.firstOrNull { b -> named(b, quotes) && a.bounds.left < b.bounds.left &&
                maxOf(a.bounds.top, b.bounds.top) < minOf(a.bounds.bottom, b.bounds.bottom) }
                ?.let { minOf(a.bounds.top, it.bounds.top) }
        }
    }

    /** A secondary check on the sole result of an exact-ID query, in the device's time zone. */
    fun matchesPostMinute(nodes: List<NodeSnapshot>, bottom: Int, id: String,
                          zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Boolean = postMinuteMatch(nodes, bottom, id, zone) == true

    fun postMinuteMatch(nodes: List<NodeSnapshot>, bottom: Int, id: String,
                        zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Boolean? {
        val number = id.toLongOrNull()?.takeIf { it > 0 } ?: return null
        val published = java.time.Instant.ofEpochMilli((number ushr 22) + 1288834974657L).atZone(zone)
        val footer = marker(nodes, bottom, allowViewsOnly = false) ?: return null
        val sameLine = nodes.filter { n -> n.visible && !n.editable && n.bounds.bottom <= bottom &&
            n.bounds.top < footer.bounds.bottom && footer.bounds.top < n.bounds.bottom }
        val terms = sameLine.flatMap(::labels).flatMap { it.split('·', '•') }
            .map { XUiVocabulary.normalize(it).trim() }.toSet()
        if (terms.none(clock::matches) || terms.none(date::matches)) return null
        val locales = listOf(java.util.Locale.forLanguageTag("tr-TR"), java.util.Locale.ENGLISH)
        val timeMatches = listOf("H:mm", "HH:mm", "h:mm a").any {
            XUiVocabulary.normalize(java.time.format.DateTimeFormatter.ofPattern(it, java.util.Locale.ENGLISH).format(published)) in terms
        }
        return timeMatches && locales.any { locale -> listOf("d MMM yy", "dd MMM yy", "d MMM yyyy", "MMM d, yyyy").any {
            XUiVocabulary.normalize(java.time.format.DateTimeFormatter.ofPattern(it, locale).format(published)) in terms
        } }
    }

    fun composerTop(nodes: List<NodeSnapshot>): Int = nodes.asSequence().filter { n ->
        n.visible && n.bounds.bottom > n.bounds.top && n.bounds.right > n.bounds.left &&
            (labels(n).any(ReplyComposerEvidence::isEntry) || n.viewId?.substringAfterLast('/') in
                setOf("post-detail-reply", "reply-text-field"))
    }.minByOrNull { it.bounds.bottom - it.bounds.top }?.bounds?.top ?: Int.MAX_VALUE

    fun collapsedDetail(nodes: List<NodeSnapshot>): Boolean {
        val footer = marker(nodes, composerTop(nodes), allowViewsOnly = false) ?: return false
        return nodes.none { n -> n.visible && n.bounds.top < footer.bounds.top &&
            n.viewId?.substringAfterLast('/') in setOf("tweet_button", "post_button", "reply_button") &&
            labels(n).any { XUiVocabulary.normalize(it) in setOf("gönder", "post", "reply", "yanıtla") } }
    }

    fun splitReplyTop(nodes: List<NodeSnapshot>, header: CommentDetailEvidence.Header?, bottom: Int): Int =
        nodes.asSequence().filter { n ->
            inContent(n, bottom) &&
                (header == null || n.bounds.top > nodes[header.index].bounds.bottom) &&
                labels(n).any { it.trimStart().startsWith("@") && AccountSwitcherInspector.dedicatedHandle(it) != null } &&
                nodes.any { time ->
                    inContent(time, bottom) && time.bounds.left >= n.bounds.right &&
                        maxOf(time.bounds.top, n.bounds.top) < minOf(time.bounds.bottom, n.bounds.bottom) &&
                        labels(time).any { XTweetInspector.parseAgeMinutes(it.trim().trimStart('·', '•').trim()) != null }
                }
        }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE

    // Autoplay changes time labels even when the page has not moved.
    fun position(nodes: List<NodeSnapshot>) = nodes.filter { it.visible }.fold(1) { hash, n ->
        31 * hash + 31 * n.bounds.top + n.bounds.bottom
    }

    fun drag(area: Rect, nodes: List<NodeSnapshot>, backward: Boolean, alternate: Boolean = false): ListGestureGeometry.Stroke? {
        val bottom = minOf(area.bottom, composerTop(nodes))
        val height = bottom - area.top
        val width = area.right - area.left
        if (height < 2 || width < 2) return null
        val start = area.top + height * 0.60f
        val nearFooter = marker(nodes, bottom)?.bounds?.bottom?.let { it > area.top } == true
        val end = start - height * (if (nearFooter && !backward) 0.08f else 0.16f)
        val media = nodes.filter { n ->
            n.visible && n.bounds.top < start && n.bounds.bottom > end &&
                n.bounds.right - n.bounds.left >= width * .65f &&
                n.bounds.bottom - n.bounds.top >= height * .25f &&
                (n.className.orEmpty().contains("TextureView", true) ||
                    n.className.orEmpty().contains("SurfaceView", true) ||
                    listOf("video","media","player","photo").any { n.viewId.orEmpty().contains(it, true) })
        }
        val gutter = media.minOfOrNull { it.bounds.left }?.takeIf { it > area.left + 4 && it < area.left + width * .18f }
        val preferred = when {
            alternate -> area.left + width * .85f
            gutter != null -> (area.left + gutter) / 2f
            else -> area.left + width * .06f
        }
        val x = DiscoveryScrollGesturePolicy.safeX(area, nodes, preferred, start, end)
        return ListGestureGeometry.Stroke(x, if (backward) end else start, x, if (backward) start else end)
    }
}
