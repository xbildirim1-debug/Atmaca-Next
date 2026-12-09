package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.VerifiedListPaging.Action
import org.junit.Assert.*
import org.junit.Test

class VerifiedList27_75Test {
    private fun node(label: String?, l: Int, t: Int, r: Int, b: Int, parent: Int? = 0,
                     description: String? = null, clickable: Boolean = false, selected: Boolean = false,
                     visible: Boolean = true, enabled: Boolean = true): NonFollowerFollowingInspector.TreeNode {
        val bounds = Rect().apply { left = l; top = t; right = r; bottom = b }
        return NonFollowerFollowingInspector.TreeNode(NodeSnapshot(label, description, null, "View", clickable,
            enabled, bounds, selected = selected, visible = visible), parent)
    }
    private val window = node(null, 0, 0, 1080, 2350, null)
    private val tab = node("Onaylanmış takipçiler", 0, 100, 490, 220, selected = true)
    private fun frame(vararg children: NonFollowerFollowingInspector.TreeNode) =
        VerifiedListFrame.read(listOf(window, tab) + children)
    private fun handle(name: String, y: Int) = node("@$name", 145, y + 56, 640, y + 86)
    private fun pill(label: String, y: Int, owner: String? = null) =
        node(label, 780, y, 1030, y + 50, description = owner, clickable = true)
    private fun read(name: String, label: String) = frame(handle(name, 350), pill(label, 350))
    private fun target(frame: VerifiedListFrame) = frame.target("own", emptySet(), emptySet())
    private val settled = VerifiedListPaging.SETTLE_MS

    @Test fun flatRowsMatchButtonsAboveHandlesAndPickFirstAvailableUser() {
        val page = frame(handle("first", 350), pill("Takip ediliyor", 350),
            handle("second", 560), pill("Takip et", 560), handle("third", 790), pill("Takip et", 790))
        assertFalse(page.unresolved)
        assertEquals(listOf("first", "second", "third"), page.rows.map { it.handle })
        val row = target(page)!!
        assertEquals("second", row.handle)
        assertEquals(780, row.bounds.left)
        assertEquals(560, row.bounds.top)
        assertEquals("third", page.target("own", setOf("second"), emptySet())?.handle)
    }
    @Test fun mergedParentUsesNarrowPillInsteadOfOpeningProfile() {
        val container = node("Kişi\n@one\nTakip et", 0, 280, 1080, 540, clickable = true)
        val child = node("Takip et", 800, 330, 1030, 390, parent = 2)
        val page = frame(container, child)
        assertFalse(page.unresolved)
        assertEquals("one", target(page)?.handle)
        assertSame(child.snapshot.bounds, target(page)?.bounds)
        assertTrue(frame(container).unresolved)
        assertNull(target(frame(container)))
    }
    @Test fun mergedRowCanUseIdentifiedIconControlButNotAnUnrelatedMenu() {
        val row = node("İsim\n@one\nTakip et", 0, 300, 1080, 500, clickable = true)
        val icon = node(null, 780, 320, 1040, 388, parent = 2, clickable = true)
        fun withId(id: String) = icon.copy(snapshot = icon.snapshot.copy(viewId = "com.twitter.android:id/$id"))
        assertNull(target(frame(row, withId("overflow_menu"))))
        assertEquals("one", target(frame(row, withId("follow_button")))?.handle)
    }
    @Test fun qualifiedActionAndDifferentLocalesWorkWithoutCrossingRows() {
        val page = frame(pill("@One adlı kullanıcıyı takip et", 350), pill("Follow @two", 550),
            pill("Beklemede", 720, "Requested @three"), pill("Follow back", 890, "Follow back @four"))
        assertEquals(listOf("one", "two"), page.rows.filter { it.plain }.map { it.handle })
        assertEquals(FollowButton.REQUESTED, page.rows.single { it.handle == "three" }.state)
        assertEquals(FollowButton.AVAILABLE, page.rows.single { it.handle == "four" }.state)
    }
    @Test fun verifiedListCanFollowBackButRequiresAnEnabledButtonAndUniqueOwner() {
        for (label in listOf("Geri Takip Et", "Follow back")) {
            val page = frame(handle("already", 290), pill("Takip ediliyor", 290),
                handle("yana", 550), pill(label, 550))
            assertEquals("yana", target(page)?.handle)
            assertNull(page.target("own", setOf("yana"), emptySet()))
        }
        val ambiguous = frame(handle("one", 350), handle("two", 360), pill("Geri Takip Et", 350))
        assertTrue(ambiguous.unresolved)
        assertNull(target(ambiguous))
        val disabled = frame(handle("one", 350), node("Geri Takip Et", 780, 350, 1030, 400, enabled = false))
        assertTrue(disabled.unresolved)
        assertNull(target(disabled))
    }
    @Test fun ambiguousAndConflictingOwnersCannotBeClicked() {
        val ambiguous = frame(handle("one", 350), handle("two", 360), pill("Takip et", 350))
        val conflict = frame(handle("one", 350), pill("Follow @two", 350))
        for (p in listOf(ambiguous, conflict)) { assertTrue(p.unresolved); assertNull(target(p)) }
    }
    @Test fun childCannotOverrideMergedParentFollowBackOrFollowingState() {
        for (label in listOf("Geri takip et", "Takip ediliyor")) {
            val row = node("Kişi\n@one\n$label", 0, 280, 1080, 540, clickable = true)
            val child = node("Takip et", 800, 330, 1030, 390, parent = 2)
            val page = frame(row, child)
            assertTrue(page.unresolved)
            assertTrue(page.rows.isEmpty())
        }
    }
    @Test fun sameHandleWithConflictingActionsCannotBeReportedToHealthMonitor() {
        val page = frame(handle("one", 350), pill("Takip et", 350), pill("Beklemede", 350))
        assertTrue(page.unresolved)
        assertTrue(page.rows.isEmpty())
    }
    @Test fun invisibleHeadersDisabledActionsAndOwnAccountAreNotCandidates() {
        val page = frame(pill("Follow @header", 25), node("Takip et", 800, 350, 1040, 410, visible = false),
            node("Follow @disabled", 800, 490, 1040, 555, enabled = false), pill("Follow @own", 660))
        assertNull(target(page))
        assertTrue(page.unresolved)
        assertEquals(listOf("own"), page.rows.map { it.handle })
    }
    @Test fun anEligibleRowWinsOverUnresolvedVisibleAction() {
        val page = frame(pill("Takip et", 350), handle("eligible", 700), pill("Takip et", 700))
        assertTrue(page.unresolved)
        assertEquals(Action.TAP, VerifiedListPaging().decide(page, target(page), 0))
    }
    @Test fun lateEligibleRowAfterScrollWinsOverStationaryPage() {
        val paging = VerifiedListPaging()
        val old = read("one", "Following")
        val late = read("two", "Takip et")
        assertEquals(Action.SCROLL, paging.decide(old, null, 0))
        paging.dispatched(old.signature, 0)
        assertEquals(Action.WAIT, paging.decide(late, target(late), 40))
        assertEquals(Action.TAP, paging.decide(late, target(late), settled))
    }
    @Test fun boundaryRequiresTwoAcceptedSettledStationaryScrollsOnOnePage() {
        val paging = VerifiedListPaging()
        val p = read("one", "Following")
        val next = read("two", "Following")
        repeat(5) { assertEquals(Action.SCROLL, paging.decide(p, null, it.toLong())) }
        paging.dispatched(p.signature, 50)
        assertEquals(Action.SCROLL, paging.decide(next, null, 50 + settled))
        paging.dispatched(next.signature, 1000)
        assertEquals(Action.SCROLL, paging.decide(next, null, 1000 + settled))
        paging.dispatched(next.signature, 2000)
        assertEquals(Action.WAIT, paging.decide(next, null, 2070))
        assertEquals(Action.END, paging.decide(next, null, 2000 + settled))
        paging.reset()
        assertEquals(Action.SCROLL, paging.decide(next, null, 4000))
    }
    @Test fun rowsWithoutFollowButtonsScrollAndNewHandlesProveMovement() {
        val paging = VerifiedListPaging()
        val first = frame(handle("one", 350), handle("two", 580))
        val next = frame(handle("three", 350), handle("four", 580))
        assertNull(target(first))
        assertEquals(Action.SCROLL, paging.decide(first, null, 0))
        paging.dispatched(first.signature, 0)
        assertEquals(Action.WAIT, paging.decide(next, null, settled - 1))
        assertNotEquals(first.signature, next.signature)
        assertEquals(Action.SCROLL, paging.decide(next, null, settled))
    }

    @Test fun unreadableRowsAndLoadingCannotTriggerSourceNavigation() {
        val paging = VerifiedListPaging()
        val noOwner = frame(pill("Takip et", 300))
        val loading = frame(handle("one", 350), pill("Following", 350), node("Yükleniyor…", 70, 600, 400, 680))
        assertTrue(loading.unresolved)
        assertEquals(Action.WAIT, paging.decide(noOwner, null, 0))
        assertEquals(Action.WAIT, paging.decide(loading, null, 4500))
        assertEquals(Action.PAUSE, paging.decide(loading, null, 7000))
        val empty = frame(node("No followers yet", 50, 640, 600, 700))
        assertEquals(Action.WAIT, paging.decide(empty, null, 7500))
        assertEquals(Action.END, paging.decide(empty, null, 9000))
    }
    @Test fun verifiedPagingSkipsUnmatchedPillsAndFollowBackWithoutStalling() {
        val paging = VerifiedListPaging(allowAmbiguousScroll = true, continueAtAmbiguousEnd = true)
        val page = frame(handle("one", 350), pill("Geri takip et", 350), pill("Takip et", 970))
        assertTrue(page.unresolved)
        val target = page.target("own", emptySet(), emptySet(), plainOnly = true)
        assertNull(target)
        assertEquals(Action.SCROLL, paging.decide(page, target, 0))
        paging.dispatched(page.signature, 0)
        assertEquals(Action.SCROLL, paging.decide(page, target, settled))
        paging.dispatched(page.signature, settled)
        assertEquals(Action.END, paging.decide(page, target, settled * 2))
    }

    @Test fun memberPagingRetriesStationaryViewportAndWaitsForLoading() {
        val paging = VerifiedListPaging(allowAmbiguousScroll = true)
        val ambiguous = frame(handle("one", 350), pill("Takip et", 970))
        assertTrue(ambiguous.unresolved)
        assertEquals(Action.SCROLL, paging.decide(ambiguous, null, 0))
        paging.dispatched(ambiguous.signature, 0)
        assertEquals(Action.SCROLL, paging.decide(ambiguous, null, settled))
        assertTrue(paging.retryingStationaryPage)
        paging.dispatched(ambiguous.signature, settled)
        assertEquals(Action.PAUSE, paging.decide(ambiguous, null, settled * 2))
        val loading = frame(handle("one", 350), node("Yükleniyor…", 70, 600, 400, 680))
        assertEquals(Action.WAIT, paging.decide(loading, null, settled * 3))
    }
    @Test fun readableTargetsAndHealthUseSameOwnerAcrossAccountTasks() {
        val follow = read("same", "Following")
        val available = read("same", "Takip et")
        fun buttons(frame: VerifiedListFrame) = frame.rows.associate { it.handle to it.state }
        val guard = VerifiedFollowHealth()
        assertFalse(guard.check(buttons(follow), emptySet(), 0))
        assertTrue(guard.check(buttons(available), emptySet(), 400))
        assertTrue(guard.check(buttons(available), emptySet(), 900))
        assertEquals("same", guard.confirmedReversion)
        assertFalse(VerifiedFollowHealth().check(buttons(available), emptySet(), 1000))
        assertEquals("same", target(available)?.handle)
    }
}
