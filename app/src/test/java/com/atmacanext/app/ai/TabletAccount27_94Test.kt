package com.atmacanext.app.ai

import android.app.Application
import android.graphics.Rect
import com.atmacanext.app.automation.*
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class TabletAccount27_94Test {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun clearingOnePoolDeletesItsSourceAndResetsItsPosition() {
        val text = "Tarihsel bir olay."
        val credit = HistoryCredit("tr", 34)
        for (id in listOf("ilk", "ikinci")) {
            ContentPoolStore.appendCredited(app, ContentPool.TWEET, listOf(text, "Sonraki kayıt."), id, mapOf(text to credit))
            ContentPoolStore.advance(app, ContentPool.TWEET, id)
        }
        ContentPoolStore.replace(app, ContentPool.TWEET, "", "ilk")
        assertEquals(0, TweetTextPool.count(app, "ilk"))
        assertEquals(0, TweetTextPool.cursor(app, "ilk"))
        assertTrue(ContentPoolStore.historyCredits(app, "ilk", listOf(text)).isEmpty())
        assertEquals(2, TweetTextPool.count(app, "ikinci"))
        assertEquals(1, TweetTextPool.cursor(app, "ikinci"))
        assertEquals(credit, ContentPoolStore.historyCredits(app, "ikinci", listOf(text))[text])
    }

    @Test fun clearingCharacterRemovesBothConceptsButPreservesExplicitLanguage() {
        TweetTextPool.setConcept(app, "ilk", "Bilim")
        TweetTextPool.setAutoConcept(app, "ilk", "Eski konu")
        TweetTextPool.setLanguageOverride(app, "ilk", "en")
        TweetTextPool.setConcept(app, "ikinci", "Spor")
        TweetTextPool.clearConcept(app, "ilk")
        assertEquals("", TweetTextPool.activeConcept(app, "ilk"))
        assertEquals("en", TweetTextPool.languageOverride(app, "ilk"))
        assertEquals("Spor", TweetTextPool.activeConcept(app, "ikinci"))
    }

    @Test fun scanCanReturnFromEveryRelationshipListAndSelectItsTenthAccount() {
        for (screen in listOf(XScreen.FOLLOWERS_LIST, XScreen.FOLLOWING_LIST, XScreen.VERIFIED_FOLLOWERS_LIST))
            assertTrue(AccountScanPolicy.relationshipList(screen))
        assertFalse(AccountScanPolicy.relationshipList(XScreen.HOME))
        val handles = (1..11).map { "hesap$it" }
        assertEquals("hesap10", AccountScanPolicy.next(handles, handles.take(9).toSet(), emptySet()))
        assertNull(AccountScanPolicy.next(handles, handles.take(10).toSet(), emptySet()))
    }

    @Test fun skipAdOnBlockingScreenIsRecognizedButAFeedPostIsNot() {
        val n = NodeSnapshot("Reklamı geç", null, null, "Button", true, true, Rect(0, 0, 150, 50))
        assertEquals(PopupType.PROMOTION, PopupClassifier.classify(listOf(n), XScreen.UNKNOWN))
        assertEquals(PopupType.NONE, PopupClassifier.classify(listOf(n), XScreen.HOME))
    }
}
