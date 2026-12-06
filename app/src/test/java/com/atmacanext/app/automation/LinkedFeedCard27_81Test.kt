package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import org.junit.Assert.*
import org.junit.Test

class LinkedFeedCard27_81Test {
    private val target = requireNotNull(PostLink.parse("https://x.com/ornekyazar/status/777"))
    private val flow = fromHomeAfterLaunch(target)
    private val body = "Bir kütüphanenin okuma salonu bugün yeniden açıldı."
    private fun n(label: String, top: Int, x: Int = 12, id: String? = null) = NodeSnapshot(label, null, id,
        if (id == "tweet_text") "TextView" else "Button", true, true,
        Rect().apply { left = x; right = x + 100; this.top = top; bottom = top + 35 })
    private fun feed(author: String = "ornek", permalink: String? = null): List<NodeSnapshot> {
        val nodes = mutableListOf(n("Sana özel", 50), n("Haberler @$author… · 10 sa", 150),
            n(body + " Daha fazlasını göster", 200, id = "tweet_text"), n("Video", 370, id = "tweet_video"))
        if (permalink != null) nodes += n(permalink, 166, id = "tweet_permalink")
        return nodes
    }
    private val detail = listOf(n("Gönderi", 10), n("@ornekyazar", 120), n("Takip et", 125, 500), n(body, 230, id = "tweet_text"))
    private val toolbar = listOf(n("13:19 · 05 Ara 26 · 2K Görüntüleme", 600), n("Beğen", 650, 210),
        n("Kaydet", 650, 320), n("Paylaş", 650, 450))
    private fun frame(nodes: List<NodeSnapshot>, screen: XScreen, now: Long, popup: PopupType = PopupType.NONE) =
        flow.read(nodes, screen, popup, 9, now)
    private fun openCandidate() {
        assertEquals(Step.OpenCard(2), frame(feed(), XScreen.HOME, 4200))
        assertEquals(Step.Wait, frame(feed(), XScreen.HOME, 4800))
        assertFalse(flow.reachedPost)
    }

    @Test fun opensTheProminentCardBeforeAttemptingAnotherLinkAndNeverTapsItsMedia() {
        openCandidate()
        assertEquals(Step.Tap(2, "Takip et"), frame(detail + n(target.url, 210, id = "post_detail_permalink"), XScreen.TWEET_DETAIL, 5400))
    }

    @Test fun separateTruncatedHandleAndTimeOnOneLineCanIdentifyAReadOnlyCandidate() {
        val split = listOf(n("Haber", 120), n("@ornek…", 120, 140), n("10 sa", 120, 280), n(body, 200, id = "tweet_text"))
        assertEquals(Step.OpenCard(3), frame(split, XScreen.HOME, 1000))
    }

    @Test fun conflictingCardIdsAmbiguousAuthorsAndOtherAuthorsCannotBeChosen() {
        assertNull(LinkedFeedCard.find(feed(permalink = "https://x.com/ornekyazar/status/888"), target))
        assertNull(LinkedFeedCard.find(feed("other"), target))
        assertNull(LinkedFeedCard.find(feed() + n("@ornekyazar · 1 dk", 500) + n("Başka metin", 550), target))
        assertNull(LinkedFeedCard.find(feed() + n("@baska · 2 sa", 500), PostLink(null, "777")))
    }

    @Test fun idOnlyLinkMayInspectOneCardButStillNeedsItsExactPostNumber() {
        val anonymous = fromHomeAfterLaunch(PostLink(null, "777"))
        assertEquals(Step.OpenCard(2), anonymous.read(feed(), XScreen.HOME, PopupType.NONE, 9, 1100))
        assertTrue(anonymous.read(detail + toolbar, XScreen.TWEET_DETAIL, PopupType.NONE, 9, 2000) is Step.InspectShare)
        assertFalse(anonymous.reachedPost)
        assertTrue(anonymous.systemPreview(listOf(n("https://x.com/i/status/888", 200, id = "content_preview_text")), 2500) is Step.Stop)
    }

    @Test fun recipientLabelsAndEllipsizedNumbersCannotIdentifyThePost() {
        val nodes = listOf(n(target.url, 210, id = "chooser_target_name"), n(target.url + "...", 110, id = "content_preview_text"))
        assertTrue(LinkSharePreview.links(nodes, system = true).isEmpty())
    }

    @Test fun shareSheetProvesExactNumberBeforeAnyEngagementEvenForSameAuthor() {
        openCandidate()
        assertEquals(Step.InspectShare(7), frame(detail + toolbar, XScreen.TWEET_DETAIL, 5500))
        val sheet = listOf(n("Bağlantıyı kopyala", 300), n("Şununla paylaş…", 400))
        assertEquals(Step.MoreShare(1), frame(sheet, XScreen.DIALOG, 6200, PopupType.UNKNOWN_DIALOG))
        assertEquals(Step.Wait, frame(sheet, XScreen.DIALOG, 6800, PopupType.UNKNOWN_DIALOG))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(target.url + "?s=20", 100, id = "android:id/content_preview_text")), 7300))
        assertEquals(Step.Wait, flow.systemPreview(emptyList(), 7500))
        assertEquals(Step.CloseMenu, frame(sheet, XScreen.DIALOG, 8100, PopupType.UNKNOWN_DIALOG))
        assertEquals(Step.Tap(2, "Takip et"), frame(detail + toolbar, XScreen.TWEET_DETAIL, 9000))
    }

    @Test fun tallVideoGetsReadOnlyScrollAndReturnsToTheHeaderAfterProof() {
        openCandidate()
        assertEquals(Step.Scroll, frame(detail, XScreen.TWEET_DETAIL, 5400))
        val lower = listOf(n("Gönderi", 10)) + toolbar
        assertEquals(Step.InspectShare(4), frame(lower, XScreen.TWEET_DETAIL, 6500))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(target.url, 150, id = "content_preview_text")), 7500))
        assertEquals(Step.ScrollBack, frame(lower, XScreen.TWEET_DETAIL, 8500))
        assertEquals(Step.Tap(2, "Takip et"), frame(detail, XScreen.TWEET_DETAIL, 9500))
    }

    @Test fun differentOrMissingShareUrlDoesNotAct() {
        openCandidate()
        assertTrue(frame(detail + toolbar, XScreen.TWEET_DETAIL, 5400) is Step.InspectShare)
        assertEquals(Step.Wait, flow.systemPreview(listOf(n("Gönder · uygulamalar", 150)), 6800))
        assertTrue(flow.systemPreview(listOf(n("https://x.com/ornekyazar/status/888", 150, id = "content_preview_text")), 7500) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun feedProofNeverAuthorizesAnotherBodyOrAnExplicitlyWrongDetail() {
        assertEquals(Step.OpenCard(2), frame(feed(permalink = target.url), XScreen.HOME, 4200))
        assertEquals(Step.Scroll, frame(detail.dropLast(1) + n("Başka metin", 230), XScreen.TWEET_DETAIL, 4800))
        assertFalse(flow.reachedPost)
        assertTrue(frame(detail + n("https://x.com/ornekyazar/status/123", 215, id = "post_detail_permalink"), XScreen.TWEET_DETAIL, 5200) is Step.Stop)
    }

    @Test fun directArrivalStillWorksWithoutAnIntermediateCard() {
        assertEquals(Step.Tap(2, "Takip et"), frame(detail, XScreen.TWEET_DETAIL, 900))
    }
}
