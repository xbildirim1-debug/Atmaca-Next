package com.atmacanext.app.automation

import kotlin.math.abs

/** The landing page has a centered search control above a horizontal strip of topic tabs. */
internal data class ExploreSurface(val searchIndex: Int, val avatarIndex: Int?, val avatarX: Float?, val toolbarY: Float) {
    companion object {
        private val topics = setOf("keşfet", "gündemdekiler", "gündem", "haberler", "spor", "eğlence",
            "explore", "for you", "trending", "news", "sports", "entertainment")

        private val gearLabels = setOf("ayarlar", "keşfet ayarları", "arama ayarları", "settings", "explore settings", "search settings")

        private fun labels(n: NodeSnapshot) = listOfNotNull(n.text, n.contentDescription).map {
            XUiVocabulary.normalize(it).substringBefore(',').removeSuffix(" sekmesi").removeSuffix(" tab").trim()
        }

        fun read(nodes: List<NodeSnapshot>): ExploreSurface? {
            if (nodes.none { it.visible && labels(it).any(topics::contains) }) return null
            val area = AdaptiveNavigationEvidence.viewport(nodes) ?: return null
            val width = area.right - area.left
            val height = area.bottom - area.top
            if (width <= 0 || height <= 0) return null
            val upper = nodes.indices.filter { i ->
                val n = nodes[i]
                val b = n.bounds
                n.visible && n.enabled && b.right > b.left && b.left >= area.left && b.right <= area.right &&
                    b.bottom > b.top && b.top >= area.top && b.bottom <= area.top + height * 0.23f
            }
            fun isEntry(n: NodeSnapshot) = LinkedPostSearch.searchId(n) || LinkedPostSearch.searchLabel(n)
            val candidates = upper.filter { i ->
                val n = nodes[i]
                val b = n.bounds
                val cx = (b.left + b.right) / 2f
                b.bottom <= area.top + height * 0.16f && cx in (area.left + width * 0.25f)..(area.left + width * 0.75f) &&
                    b.left >= area.left + 0.09f * width && b.right <= area.right - 0.04f * width
            }
            val settings = upper.filter { i -> labels(nodes[i]).any(gearLabels::contains) }
            val search = candidates.filter { isEntry(nodes[it]) }.maxByOrNull { nodes[it].bounds.right - nodes[it].bounds.left }
                ?: candidates.singleOrNull { i ->
                    val n = nodes[i]
                    val b = n.bounds
                    n.clickable && !n.editable && labels(n).all(String::isBlank) && b.right - b.left >= 0.4f * width &&
                        settings.any { val gear = nodes[it].bounds
                            gear.left >= b.right && minOf(b.bottom, gear.bottom) > maxOf(b.top, gear.top) }
                } ?: return null
            if (nodes.indices.any { i -> i != search && nodes[i].visible &&
                    (nodes[i].editable || nodes[i].className.orEmpty().endsWith("EditText")) }) return null
            val header = nodes[search].bounds
            val tabs = upper.mapNotNull { i ->
                val b = nodes[i].bounds
                if (b.top < header.bottom || b.top - header.bottom > 0.09f * height) return@mapNotNull null
                labels(nodes[i]).firstOrNull { it in topics }?.let { it to b }
            }
            if (tabs.none { (label, b) -> tabs.any { (other, next) ->
                    label != other && next.left >= b.right &&
                        minOf(b.bottom, next.bottom) > maxOf(b.top, next.top)
                } }) return null

            val y = (header.top + header.bottom) / 2f
            val neighbours = upper.filter { i ->
                val b = nodes[i].bounds
                b.right - b.left <= 0.21f * width && b.bottom - b.top <= 0.13f * height && y in b.top.toFloat()..b.bottom.toFloat()
            }
            val left = neighbours.filter { nodes[it].bounds.right <= header.left &&
                (nodes[it].bounds.left + nodes[it].bounds.right) / 2f < area.left + width * 0.17f }
            // A back/close affordance in place of the avatar belongs to another surface.
            if (left.any { i -> labels(nodes[i]).any { it in XUiVocabulary.backSignals || it in setOf("kapat", "close", "iptal", "cancel") } ||
                    nodes[i].viewId.orEmpty().substringAfterLast('/') in setOf("back", "toolbar_back", "navigate_up") }) return null
            val avatar = left.firstOrNull { i ->
                val n = nodes[i]
                labels(n).any { it in XUiVocabulary.accountMenuLabels } ||
                    listOf("avatar", "navigation_drawer", "drawer_menu").any { n.viewId.orEmpty().contains(it, true) }
            } ?: left.firstOrNull { i ->
                val n = nodes[i]
                val b = n.bounds
                labels(n).all { it.isBlank() } && (n.className.orEmpty().contains("Image") || n.clickable) &&
                    abs((b.right - b.left) - (b.bottom - b.top)) <= (b.bottom - b.top) * 0.45f
            }
            // Some Compose headers only expose the search and settings controls. Mirror the
            // live settings center in a portrait toolbar when the avatar has no accessible node.
            val gear = neighbours.firstOrNull { i -> nodes[i].bounds.left >= header.right &&
                labels(nodes[i]).any(gearLabels::contains) }
            val mirrored = gear?.let { (area.left + area.right) - (nodes[it].bounds.left + nodes[it].bounds.right) / 2f }
                ?.takeIf { left.isEmpty() && height > width && it in (area.left + width * 0.03f)..(area.left + width * 0.15f) && it < header.left }
            return ExploreSurface(search, avatar, mirrored, y)
        }
    }
}
