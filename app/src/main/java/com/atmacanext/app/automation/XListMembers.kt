package com.atmacanext.app.automation

internal object XListMembers {
    private val link = Regex("""https?://(?:www\.)?(?:x\.com|twitter\.com)/i/lists/([0-9]{1,24})(?:/members)?/?(?:[?#].*)?""", RegexOption.IGNORE_CASE)
    private val count = Regex("""[0-9][0-9.,\s]*\s+(?:üye(?:ler)?|members?)""")
    private val number = Regex("""[0-9][0-9.,]*""")
    private val memberLabels = setOf("üye", "üyeler", "member", "members")
    private val titles = setOf("üyeler", "members")

    fun url(raw: String?): String? = link.matchEntire(raw.orEmpty().trim())
        ?.groupValues?.get(1)?.let { "https://x.com/i/lists/$it" }

    private fun labels(node: NodeSnapshot) = listOfNotNull(node.text, node.contentDescription).map(XUiVocabulary::normalize)

    private const val NAME_PREFIX = "atmaca-x-list:"
    private val ownLists = setOf("listelerin", "your lists", "listeleriniz")
    private val countSuffix = Regex("""\s*(?:[·•]\s*)?[0-9][0-9.,]*\s+(?:üye(?:ler)?|members?)$""")

    fun namedTarget(raw: String): String? = raw.trim().takeIf { it.isNotBlank() && !it.contains("://") }
        ?.let { NAME_PREFIX + it }

    fun name(target: String?): String? = target?.takeIf { it.startsWith(NAME_PREFIX) }
        ?.removePrefix(NAME_PREFIX)?.trim()?.takeIf(String::isNotBlank)

    fun isTarget(target: String?): Boolean = name(target) != null || url(target) != null

    fun drawerEntry(nodes: List<NodeSnapshot>): Int? =
        unique(nodes) { labels(it).any { label -> label == "listeler" || label == "lists" } }

    fun ownHeader(nodes: List<NodeSnapshot>): Int? =
        unique(nodes) { labels(it).any(ownLists::contains) }

    fun isListHub(nodes: List<NodeSnapshot>): Boolean =
        nodes.any { node -> node.visible && labels(node).any {
            it in setOf("liste ara", "listeleri ara", "search lists", "yeni listeleri keşfet", "discover new lists")
        } }

    fun listRow(nodes: List<NodeSnapshot>, title: String, ownHeader: Int?, belowOwnHeader: Boolean = false): Int? {
        val minY = ownHeader?.let { nodes[it].bounds.bottom }
            ?: if (belowOwnHeader) nodes.firstOrNull()?.bounds?.top ?: return null else return null
        val expected = XUiVocabulary.normalize(title)
        return unique(nodes) { node ->
            node.bounds.top >= minY && labels(node).any { label ->
                label == expected || countSuffix.replace(label, "").trim() == expected
            }
        }
    }

    fun hasTitle(nodes: List<NodeSnapshot>, title: String): Boolean {
        val viewport = nodes.firstOrNull()?.bounds ?: return false
        val expected = XUiVocabulary.normalize(title)
        return nodes.any { node ->
            node.visible && node.bounds.top < viewport.top + viewport.height() * .55 &&
                labels(node).any { it == expected }
        }
    }

    private fun unique(nodes: List<NodeSnapshot>, predicate: (NodeSnapshot) -> Boolean): Int? =
        nodes.indices.filter { index ->
            val node = nodes[index]
            node.visible && node.enabled && !node.editable && !node.bounds.isEmpty && predicate(node)
        }.distinctBy { nodes[it].bounds }.singleOrNull()

    fun header(nodes: List<NodeSnapshot>): NodeSnapshot? {
        val viewport = nodes.firstOrNull()?.bounds ?: return null
        return nodes.firstOrNull { node ->
            node.visible && node.bounds.top < viewport.top + viewport.height() * 0.2 &&
                !node.bounds.isEmpty && labels(node).any { it in titles }
        }
    }

    fun counter(nodes: List<NodeSnapshot>): Int? {
        val viewport = nodes.firstOrNull()?.bounds ?: return null
        val eligible = nodes.indices.filter { index ->
            val node = nodes[index]
            node.visible && node.enabled && !node.editable && !node.bounds.isEmpty &&
                node.bounds.bottom <= viewport.top + viewport.height() * 0.55
        }
        val combined = eligible.filter { labels(nodes[it]).any(count::matches) }
        if (combined.isNotEmpty()) return combined.distinctBy { nodes[it].bounds }.singleOrNull()
        val numbers = eligible.filter { labels(nodes[it]).any(number::matches) }
        return eligible.filter { index ->
            val label = nodes[index]
            labels(label).any { it in memberLabels } && numbers.any { numberIndex ->
                val digit = nodes[numberIndex].bounds
                digit.right <= label.bounds.left &&
                    label.bounds.left - digit.right <= label.bounds.height() &&
                    kotlin.math.abs(digit.centerY() - label.bounds.centerY()) <= label.bounds.height() / 2
            }
        }.distinctBy { nodes[it].bounds }.singleOrNull()
    }
}
