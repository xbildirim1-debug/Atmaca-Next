package com.atmacanext.app.automation

import android.graphics.Rect
import org.junit.Assert.*
import org.junit.Test

class DiscoverySearchSelectorTest {
    private fun n(
        text: String?,
        top: Int,
        bottom: Int = top + 40,
        editable: Boolean = false,
        left: Int = 10,
        right: Int = 250,
        viewId: String? = null,
        className: String = "TextView",
        clickable: Boolean = true,
        description: String? = null,
    ) = NodeSnapshot(
        text, description, viewId, className, clickable, true,
        Rect().apply { this.left = left; this.right = right; this.top = top; this.bottom = bottom }, editable = editable)

    @Test fun ownProfileMagnifierIsNotGlobalSearch() {
        assertNull(DiscoverySearchSelector.searchTab(listOf(n("Ara", 40), n("@own", 300), n("Post", 900))))
    }

    @Test fun bottomSearchLabelsWorkInBothLanguagesAndScaledScreens() {
        for (label in listOf("Search and Explore", "Ara ve Keşfet", "Ara, sekme 2 / 5", "Search")) {
            for (scale in listOf(1, 2, 3)) {
                val nodes = listOf(n("Home", 10 * scale), n(label, 900 * scale, 940 * scale))
                assertEquals(1, DiscoverySearchSelector.searchTab(nodes))
            }
        }
    }

    @Test fun bottomSearchResourceIdWorksWhenThirdAccountOmitsAccessibilityLabel() {
        val nodes = listOf(
            n("Anasayfa", 900, 960, left = 20, right = 180),
            n(null, 900, 960, left = 200, right = 360, viewId = "com.twitter.android:id/navigation_search", className = "android.view.View"),
            n("Bildirimler", 900, 960, left = 600, right = 760),
        )
        assertEquals(1, DiscoverySearchSelector.searchTab(nodes))
    }

    @Test fun verifiedHomeGeometryFindsUnlabeledSecondTabWithoutFixedPixels() {
        for (scale in listOf(1, 2, 3)) {
            val nodes = listOf(
                n("Ana akış", 20 * scale, 200 * scale, left = 0, right = 1000 * scale),
                n("Anasayfa", 900 * scale, 980 * scale, left = 20 * scale, right = 180 * scale),
                n(null, 900 * scale, 980 * scale, left = 210 * scale, right = 370 * scale,
                    className = "android.view.View", clickable = false),
                n("Grok", 900 * scale, 980 * scale, left = 410 * scale, right = 570 * scale),
                n("Bildirimler", 900 * scale, 980 * scale, left = 610 * scale, right = 770 * scale),
                n("Mesajlar", 900 * scale, 980 * scale, left = 810 * scale, right = 970 * scale),
            )
            assertEquals(2, DiscoverySearchSelector.searchTab(nodes))
        }
    }

    @Test fun unlabeledBottomNodeIsNeverGuessedWithoutHomeAnchor() {
        val nodes = listOf(
            n("@own", 100),
            n(null, 900, 960, left = 200, right = 360, className = "android.view.View", clickable = false),
        )
        assertNull(DiscoverySearchSelector.searchTab(nodes))
    }

    @Test fun queryIsNeverClickedAsResult() {
        val nodes = listOf(n("@pusholder", 50, editable = true))
        assertEquals(0, DiscoverySearchSelector.searchField(nodes))
        assertNull(DiscoverySearchSelector.result(nodes, "pusholder", 0))
    }

    @Test fun exactSuggestionBelowQueryIsSelectedCaseInsensitively() {
        val nodes = listOf(n("@pusholder", 50, editable = true), n("@Pusholder", 200), n("Follow", 210))
        assertEquals(1, DiscoverySearchSelector.result(nodes, "pusholder", 0))
    }

    @Test fun otherHandlesMentionsAndFollowRowsAreRejected() {
        val field = n("@pusholder", 50, editable = true)
        for (label in listOf("@pusholder1", "News by @pusholder", "Follow @pusholder", "@pusholder, Follow")) {
            assertNull(DiscoverySearchSelector.result(listOf(field, n(label, 200)), "pusholder", 0))
        }
    }

    @Test fun hiddenDisabledAndAboveQueryMatchesAreRejected() {
        val nodes = listOf(n("@pusholder", 100, editable = true), n("@pusholder", 20),
            n("@pusholder", 200).copy(visible = false), n("@pusholder", 300).copy(enabled = false))
        assertNull(DiscoverySearchSelector.result(nodes, "pusholder", 0))
    }

    @Test fun profileSearchSkipsNearMatchesAndAcceptsMergedExactSuggestion() {
        val nodes = listOf(n("@beril323222", 50, editable = true), n("@Beril324222", 150),
            n(null, 220, description = "Beril\n@Beril323222"))
        assertEquals(2, DiscoverySearchSelector.profileResult(nodes, "beril323222", 0, null))
        assertNull(DiscoverySearchSelector.profileResult(nodes.take(2), "beril323222", 0, null))
    }

    @Test fun selectedPeopleTabAnchorsExactResultsWithoutAnEditableQuery() {
        val nodes = listOf(n("@pusholder", 50), n("Kişiler", 150).copy(selected = true), n("@Pusholder", 220))
        assertEquals(2, DiscoverySearchSelector.profileResult(nodes, "pusholder", null, 1))
        assertNull(DiscoverySearchSelector.profileResult(nodes, "pusholder", null, null))
        assertNull(DiscoverySearchSelector.profileResult(
            nodes.map { it.copy(selected = false) }, "pusholder", null, 1))
    }

    @Test fun autocompleteCancelUsesTheControlAlignedWithTheSearchEditor() {
        val editor = n("@example", 50, editable = true, viewId = "search_src_text")
        val elsewhere = n("İptal et", 300, left = 300, right = 390)
        val cancel = elsewhere.copy(bounds = n("İptal et", 52, left = 300, right = 390).bounds)
        assertEquals(2, DiscoverySearchSelector.autocompleteCancel(listOf(editor, elsewhere, cancel)))
        assertEquals(1, DiscoverySearchSelector.autocompleteCancel(listOf(editor, cancel.copy(text = "Cancel"))))
        assertNull(DiscoverySearchSelector.autocompleteCancel(listOf(elsewhere, cancel)))
        assertNull(DiscoverySearchSelector.autocompleteCancel(listOf(editor, elsewhere)))
    }

    @Test fun multipleUnidentifiedEditorsAreNotGuessed() {
        assertNull(DiscoverySearchSelector.searchField(listOf(n("one", 50, editable = true), n("two", 150, editable = true))))
    }
}
