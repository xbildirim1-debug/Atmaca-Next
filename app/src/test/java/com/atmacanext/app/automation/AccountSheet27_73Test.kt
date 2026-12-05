package com.atmacanext.app.automation

import android.graphics.Rect
import org.junit.Assert.*
import org.junit.Test

class AccountSheet27_73Test {
    private fun node(text: String? = null, y: Int = 0, desc: String? = null, click: Boolean = false) =
        NodeSnapshot(text, desc, null, "View", click, true, Rect().apply { top = y; bottom = y + 20 })

    private val picker = listOf(
        node("@four", 80), // same account in the drawer behind the sheet
        node("Hesaplar", 400), node(desc = "Kapat", y = 400, click = true),
        node("@one", 450), node(desc = "İkinci hesap, @Two", y = 500, click = true),
        node(desc = "Haber\n@three", y = 550), node("@four", 600), node("@five", 650),
        node("Hesap ekle", 700, click = true),
    )

    @Test fun closeButtonInRecordedLayoutDoesNotTriggerPopupRecovery() {
        assertEquals(XScreen.ACCOUNT_SWITCHER, ScreenDetector.detect(picker))
        assertEquals(PopupType.NONE, PopupClassifier.classify(picker))
        val gate = AccountNavigationGate()
        gate.issued(XScreen.ACCOUNT_DRAWER, 1000, XScreen.ACCOUNT_SWITCHER)
        assertTrue(gate.wait(XScreen.PROFILE, 2200))
        assertFalse(gate.wait(ScreenDetector.detect(picker), 2300))
    }

    @Test fun harvestAndSelectionUseOnlyFiveSheetRowsEvenInBreadthFirstOrder() {
        val scrambled = listOf(picker[0], picker[3], picker[7], picker[1], picker[2], picker[4],
            picker[5], picker[6], picker[8], node("@afterFooter", 800))
        val rows = AccountSheetEvidence.rows(scrambled, dialog = true)
        assertEquals(setOf("one", "two", "three", "four", "five"), rows.map { it.handle }.toSet())
        assertEquals(5, rows.size)
        assertEquals(600, scrambled[rows.single { it.handle == "four" }.index].bounds.top)
    }

    @Test fun singleEnglishAccountAndAndroidDialogContainer() {
        val nodes = listOf(node().copy(className = "Dialog"), node("Accounts", 100), node("@only", 200),
            node("Add account", 300, click = true))
        assertEquals(XScreen.ACCOUNT_SWITCHER, ScreenDetector.detect(nodes))
        assertEquals(PopupType.NONE, PopupClassifier.classify(nodes))
    }

    @Test fun anUnloadedSheetWithOnlyBackgroundOrHiddenHandlesIsNotActionable() {
        val nodes = picker.filterIndexed { i, _ -> i in 0..2 || i == 8 } +
            node("@hidden", 500).copy(visible = false)
        assertTrue(AccountSheetEvidence.rows(nodes, dialog = true).isEmpty())
        assertEquals(XScreen.DIALOG, ScreenDetector.detect(nodes))
        assertEquals(PopupType.UNKNOWN_DIALOG, PopupClassifier.classify(nodes))
    }

    @Test fun unrelatedAlertOverPickerRetainsControl() {
        val nodes = picker + node("İptal", 530, click = true)
        assertEquals(XScreen.DIALOG, ScreenDetector.detect(nodes))
        assertEquals(PopupType.UNKNOWN_DIALOG, PopupClassifier.classify(nodes))
        assertEquals(PopupType.RATE_LIMIT, PopupClassifier.classify(nodes + node("Daha sonra tekrar dene")))
    }

    @Test fun mentionsInProseAndAmbiguousRowsAreNotAccountRows() {
        assertNull(AccountSheetEvidence.rowHandle(node("Bizi @one takip ediyor")))
        assertNull(AccountSheetEvidence.rowHandle(node(desc = "Hesaplar, @one, @two")))
        assertNull(AccountSheetEvidence.rowHandle(node("Hesap ekle")))
        assertEquals("one", AccountSheetEvidence.rowHandle(node("ONE").copy(viewId = "x:id/screen_name")))
        assertEquals("one", AccountSheetEvidence.rowHandle(node("@ONE", desc = "Bildirim, @one")))
    }
}
