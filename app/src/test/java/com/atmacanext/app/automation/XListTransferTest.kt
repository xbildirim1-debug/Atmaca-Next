package com.atmacanext.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XListTransferTest {
    @Test fun searchWaitsForProfileAndRetriesResultOnlyOnce() {
        assertEquals(false, XListTransfer.queryStillWaiting(4_999L, 0L, 1, true))
        assertEquals(true, XListTransfer.queryStillWaiting(5_000L, 0L, 1, true))
        assertEquals(false, XListTransfer.queryStillWaiting(10_000L, 0L, 2, true))
        assertEquals(false, XListTransfer.queryStillWaiting(10_000L, 0L, 1, false))
    }
    @Test fun detectsSingleListTitleWithOrWithoutMemberCount() {
        assertEquals(true, XListTransfer.matchesTitle("x premium", "x premium"))
        assertEquals(true, XListTransfer.matchesTitle("x premium · 1 üye", "x premium"))
        assertEquals(true, XListTransfer.matchesTitle("x premium • 2 üye", "x premium"))
        assertEquals(false, XListTransfer.matchesTitle("x premium plus · 1 üye", "x premium"))
    }
    @Test fun confirmsOnlyOneMoreMemberFromTheSameCounter() {
        val before = XListTransfer.countOf(listOf("x premium · 101 üye"))
        assertEquals(101, before)
        assertEquals(true, XListTransfer.singleAddition(before, XListTransfer.countOf(listOf("x premium • 102 üye"))))
        assertEquals(false, XListTransfer.singleAddition(before, 101))
        assertEquals(false, XListTransfer.singleAddition(before, 103))
        assertEquals(false, XListTransfer.singleAddition(before, null))
        assertNull(XListTransfer.countOf(listOf("101 üye", "102 üye")))
    }

    @Test fun onlyExplicitUncheckedEvidenceAllowsAddingMembership() {
        assertNull(XListTransfer.membershipEvidence(false, false, false, emptyList()))
        assertEquals(false, XListTransfer.membershipEvidence(true, false, false, emptyList()))
        assertEquals(false, XListTransfer.membershipEvidence(false, false, false, listOf("seçili değil")))
    }

    @Test fun checkedRowsAndConflictingEvidenceAreNeverToggled() {
        assertEquals(true, XListTransfer.membershipEvidence(true, true, false, emptyList()))
        assertEquals(true, XListTransfer.membershipEvidence(false, false, false, listOf("seçili")))
        assertNull(XListTransfer.membershipEvidence(true, true, false, listOf("seçili değil")))
    }
}
