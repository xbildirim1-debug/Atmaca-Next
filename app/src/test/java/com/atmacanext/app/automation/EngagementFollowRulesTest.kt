package com.atmacanext.app.automation

import android.graphics.Rect
import org.junit.Assert.*
import org.junit.Test

class EngagementFollowRulesTest {
    private fun tab(text: String, selected: Boolean) = NodeSnapshot(text, null, null, "TextView", true, true, Rect(), selected = selected)
    @Test fun composeTweetDetailNeedsNoLegacyResourceIds() {
        val nodes = listOf("Geri", "Gönderi", "@target", "24 yanıt", "378 beğeni", "Yanıtını gönder").map { tab(it, false) }
        assertEquals(XScreen.TWEET_DETAIL, ScreenDetector.detect(nodes))
    }
    @Test fun aPostBodyWithoutDetailHeaderIsNotTweetDetail() {
        assertNotEquals(XScreen.TWEET_DETAIL, ScreenDetector.detect(listOf(tab("24 yanıt", false), tab("378 beğeni", false))))
    }
    @Test fun dynamicRepostCountsAreNotHardcoded() {
        for (label in listOf(
            "30 tarafından yeniden gönderildi",
            "1.234 kişi tarafından yeniden gönderildi",
            "0 tarafından yeniden gönderildi",
            "19 tarafından yeniden gönderildi, sekme",
            "19 tarafından yeniden gönderildi, sekme 2/2",
            "19 tarafından yeniden gönderildi, tab 2/2, selected",
            "45 reposts",
            "Reposts 900",
            "Repostlar",
            "12 repostlar",
        )) assertTrue(label, EngagementListEvidence.isReposts(label))
    }
    @Test fun quoteTabAndRepostActionAreNotThePeopleList() {
        for (label in listOf("Alıntılar 5", "Alıntılar 10, sekme, seçili", "Quotes 12, tab 1/2", "Retweet", "Repost", "Yeniden gönder", "35 beğeni"))
            assertFalse(label, EngagementListEvidence.isReposts(label))
    }
    @Test fun countedQuotesSelectedCannotMasqueradeAsRepostSelection() {
        val nodes = listOf(
            tab("Gönderi Etkileşimleri", false),
            tab("Alıntılar 10", true),
            tab("19 tarafından yeniden gönderildi", false),
        )
        assertFalse(EngagementListEvidence.selected(nodes))
    }
    @Test fun countedRepostTabCanBeSelectedWithComposeDecoration() {
        val nodes = listOf(
            tab("Gönderi Etkileşimleri", false),
            tab("Alıntılar 10", false),
            tab("19 tarafından yeniden gönderildi, sekme 2/2", true),
        )
        assertTrue(EngagementListEvidence.selected(nodes))
    }
    @Test fun visibleRepostsAreInsufficientUntilSelected() {
        assertFalse(EngagementListEvidence.selected(listOf(tab("30 tarafından yeniden gönderildi", false))))
        assertTrue(EngagementListEvidence.selected(listOf(tab("31 tarafından yeniden gönderildi", true))))
    }
    @Test fun requestedIsCompletedWithoutWaitingForApproval() {
        assertEquals(VerifiedFollowOutcome.SUCCESS, VerifiedFollowPolicy.outcome(false, false, false, 0, 100, requestedNow = true))
        assertFalse(VerifiedFollowPolicy.isPlainFollow(listOf("Beklemede")))
        assertFalse(VerifiedFollowPolicy.isPlainFollow(listOf("Follow", "Requested")))
        assertTrue(VerifiedFollowPolicy.matchesAction("Beklemede", XUiVocabulary.requestedActions))
        assertTrue(VerifiedFollowPolicy.matchesAction("Requested @private", XUiVocabulary.requestedActions))
    }
    @Test fun contradictoryRequestedAndFollowIsNotSuccess() {
        assertEquals(VerifiedFollowOutcome.WAIT, VerifiedFollowPolicy.outcome(false, false, true, 0, 100, requestedNow = true))
    }
    @Test fun twoHourBoundaryAndUnknownTime() {
        assertFalse(XTweetInspector.eligibleAge(119))
        assertTrue(XTweetInspector.eligibleAge(120))
        assertTrue(XTweetInspector.eligibleAge(720))
        assertFalse(XTweetInspector.eligibleAge(null))
        assertEquals(119L, XTweetInspector.parseAgeMinutes("119 dk"))
        assertEquals(120L, XTweetInspector.parseAgeMinutes("2 sa"))
        assertEquals(180L, XTweetInspector.parseAgeMinutes("3 h"))
        assertNull(XTweetInspector.parseAgeMinutes("Bu iş 2 saat sürdü"))
        assertNull(XTweetInspector.parseAgeMinutes("Yeni gönderi"))
        assertNull(XTweetInspector.parseAgeMinutes("Haber 5 Eylül 2026 tarihinde başladı"))
    }
    @Test fun ageAndCountChangesDoNotCreateANewTweetKey() {
        assertEquals(XTweetInspector.stableTextKey("@target | 2 sa | Haber metni | 30 likes"),
            XTweetInspector.stableTextKey("@target | 3 sa | Haber metni | 31 likes"))
    }
    @Test fun pendingIsAnAcknowledgementAndDoesNotCountAsRevert() {
        val outcome = VerifiedFollowPolicy.outcome(false, false, false, 0, 100, true)
        assertEquals(VerifiedFollowOutcome.SUCCESS, outcome)
        assertFalse(VerifiedFollowHealth().check(mapOf("one" to FollowButton.REQUESTED), setOf("one"), 200))
    }
    @Test fun engagementEntryOpensQuotesViewWithoutReposting() {
        assertTrue(EngagementListEvidence.openLabel("Alıntıları görüntüle"))
        assertFalse(EngagementListEvidence.openLabel("Yeniden gönder"))
    }
}
