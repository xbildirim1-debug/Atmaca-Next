package com.atmacanext.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class XListTransferTest {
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
