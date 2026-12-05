package com.atmacanext.app.automation

/** The X "Accounts" sheet can share a window with the drawer behind it. */
internal object AccountSheetEvidence {
    data class Row(val handle: String, val index: Int)

    private fun labels(node: NodeSnapshot) = listOfNotNull(node.text, node.contentDescription)

    fun rowHandle(node: NodeSnapshot): String? {
        if (!node.visible || node.editable) return null
        val handles = labels(node).flatMap { it.split('\n', '\r', ',') }
            .mapNotNull(AccountSwitcherInspector::dedicatedHandle).distinct()
        if (handles.isNotEmpty()) return handles.singleOrNull()
        return if (XIdentityDetector.isStrongUsernameId(node.viewId.orEmpty().lowercase()))
            labels(node).mapNotNull(XIdentityDetector::extractBareHandleCandidate).distinct().singleOrNull()
        else null
    }

    fun rows(nodes: List<NodeSnapshot>, dialog: Boolean): List<Row> {
        fun hasLabel(n: NodeSnapshot, vocabulary: Set<String>) = n.visible &&
            labels(n).any { XUiVocabulary.normalize(it) in vocabulary }
        val title = nodes.firstOrNull { hasLabel(it, sheetHeadings) }
            ?: nodes.firstOrNull { hasLabel(it, XUiVocabulary.accountSwitcherLabels) }
        val footer = nodes.lastOrNull { hasLabel(it, XUiVocabulary.accountSwitcherSignals) }
        if (title == null && (footer == null || dialog)) return emptyList()
        // A separate alert may cover a picker whose semantics remain visible.
        if (dialog && nodes.any { n -> n.visible && (n.viewId?.substringAfterLast('/') in
                setOf("message", "dialog_message", "button1", "button2", "button3") ||
                n.enabled && n.clickable && hasLabel(n, alertActions)) }) return emptyList()

        val top = title?.bounds?.takeIf { it.bottom > it.top }?.bottom
        val bottom = footer?.bounds?.takeIf { it.bottom > it.top }?.top
        val rows = nodes.mapIndexedNotNull { index, node ->
            val handle = rowHandle(node) ?: return@mapIndexedNotNull null
            val bounds = node.bounds
            if (bounds.bottom > bounds.top) {
                val y = bounds.top + (bounds.bottom - bounds.top) / 2
                if ((top != null && y < top) || (bottom != null && y >= bottom)) return@mapIndexedNotNull null
            }
            Row(handle, index)
        }.distinctBy { it.handle }
        return if (footer != null || rows.size >= 2) rows else emptyList()
    }

    private val sheetHeadings = setOf("hesaplar", "accounts")
    private val alertActions = setOf("iptal", "cancel", "tamam", "ok", "vazgeç", "tekrar dene",
        "try again", "şimdi değil", "not now")
}
