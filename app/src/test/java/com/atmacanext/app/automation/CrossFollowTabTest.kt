package com.atmacanext.app.automation

import android.graphics.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CrossFollowTabTest {
    private fun rect(x: Int, y: Int, w: Int, h: Int) = Rect().apply {
        left = x
        top = y
        right = x + w
        bottom = y + h
    }

    private fun tab(label: String, x: Int, y: Int) =
        NodeSnapshot(label, null, null, "View", true, true, rect(x, y, 200, 50))

    @Test fun selectsNormalFollowersInHeaderAndIgnoresBodyMatches() {
        val viewport = rect(0, 0, 1080, 2200)
        val prefix = listOf(tab("Onaylanmış takipçiler", 30, 210),
            tab("Tanıdığın takipçiler", 450, 210), tab("Takipçiler", 60, 750))
        assertNull(RelationshipTabInspector.followerTabInHeader(prefix, viewport))
        assertEquals(3, RelationshipTabInspector.followerTabInHeader(
            prefix + tab("Takipçiler", 820, 210), viewport))
    }
}
