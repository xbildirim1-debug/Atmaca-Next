package com.atmacanext.app.automation

internal object AccountRowSelectionEvidence {
    fun isSelected(nodes: List<NodeSnapshot>, username: String): Boolean {
        val wanted = XIdentityDetector.normalizeUsername(username)
        val handles = nodes.mapNotNull(AccountSheetEvidence::rowHandle).toSet()
        if (handles != setOf(wanted)) return false
        val markers = setOf("selected", "current account", "checked", "checkmark", "seçili",
            "aktif hesap", "işaretli", "onay işareti")
        return nodes.any { it.visible && (it.selected || it.checked ||
            listOfNotNull(it.text, it.contentDescription).any { text ->
                XUiVocabulary.normalize(text) in markers
            }) }
    }
}
