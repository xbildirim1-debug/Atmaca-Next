package com.atmacanext.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XListTransferTest {
    @Test fun linkMemberCountDisambiguatesDuplicateTitlesWithoutUsingRowOrder() {
        assertEquals(1, XListTransfer.targetRowIndex(listOf(null, 1), 1))
        assertEquals(0, XListTransfer.targetRowIndex(listOf(2, null), 2))
        assertNull(XListTransfer.targetRowIndex(listOf(1, 1), 1))
        assertNull(XListTransfer.targetRowIndex(listOf(0, 1), null))
        assertNull(XListTransfer.targetRowIndex(listOf(2, 3), 1))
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
