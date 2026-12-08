package com.atmacanext.app.automation

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XListMembersTest {
    private fun node(label: String?, y: Int, bottom: Int = y + 20): NodeSnapshot =
        NodeSnapshot(label, null, null, "View", true, true,
            Rect().apply { top = y; this.bottom = bottom; right = 100 }, visible = true)

    @Test fun targetsOnlyExactNameUnderOwnLists() {
        val nodes = listOf(node(null, 0, 600), node("X Premium", 99), node("Listelerin", 200),
            node("X Premium Plus", 240), node("X Premium · 73 Üye", 310))
        val heading = XListMembers.ownHeader(nodes)
        assertEquals(4, XListMembers.listRow(nodes, "X PREMIUM", heading))
        assertNull(XListMembers.listRow(nodes, "X PREMIUM", null))
        assertNull(XListMembers.listRow(nodes + node("X Premium", 360), "X PREMIUM", heading))
    }

    @Test fun roundTripsListNameWithoutTreatingOldUrlAsName() {
        assertEquals("X Premium", XListMembers.name(XListMembers.namedTarget(" X Premium ")))
        assertNull(XListMembers.namedTarget("https://x.com/i/lists/42"))
        assertNull(XListMembers.name("https://x.com/i/lists/42"))
    }
}
