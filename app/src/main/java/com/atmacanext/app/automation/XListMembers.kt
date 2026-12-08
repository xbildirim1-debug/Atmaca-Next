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
