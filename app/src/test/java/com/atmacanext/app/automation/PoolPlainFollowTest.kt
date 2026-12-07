package com.atmacanext.app.automation

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PoolPlainFollowTest {
    @Test fun onlyPlainFollowIsAllowedForPoolCandidates() {
        assertTrue(XUiActions.isPoolPlainFollowLabel(listOf("Takip Et")))
        assertTrue(XUiActions.isPoolPlainFollowLabel(listOf("Follow")))
        for (label in listOf("Geri Takip Et", "Follow back", "Takip ediliyor", "Beklemede", "Mesaj gönder", "Takip et @other")) {
            assertFalse(label, XUiActions.isPoolPlainFollowLabel(listOf(label)))
        }
        assertFalse(XUiActions.isPoolPlainFollowLabel(listOf("Takip et", "Follow back @someone")))
    }
}
