package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import org.junit.Assert.*
import org.junit.Test

class LinkedPostViewport27_82Test {
    private val link = PostLink("ornekyazar", "913")
    private val flow = fromHomeAfterLaunch(link)
    private fun rect(x: Int, y: Int, w: Int, h: Int) = Rect().apply {
        left = x; top = y; right = x + w; bottom = y + h
    }
    private fun n(text: String, x: Int, y: Int, w: Int = 54, h: Int = 24, id: String? = null) =
        NodeSnapshot(text, null, id, if (id == "tweet_text") "TextView" else "Button",
            true, true, rect(x, y, w, h))

    private val top = listOf(n("Gönderi", 30, 40), n("@ornekyazar", 35, 120),
        n("Abone ol", 260, 110), n("Bugün şehre kar yağdı", 10, 159, id = "tweet_text"),
        n("Video", 8, 204, 342, 500, "video_player"), n("Yanıtını gönder", 30, 650))
    private val controls = listOf(n("23:49 · 05 Ara 26 · 2K Görüntüleme", 8, 590, 250),
        n("Yeniden gönder", 90, 626), n("Beğen", 160, 626), n("Kaydet", 232, 626), n("Paylaş", 308, 626))
    private val lower = controls + n("Alakalı, düğme", 8, 680) +
        n("Alıntıları görüntüle", 208, 680) + n("Yanıtını gönder", 30, 718)
    private fun read(nodes: List<NodeSnapshot>, now: Long, screen: XScreen = XScreen.TWEET_DETAIL, window: Int = 8) =
        flow.read(nodes, screen, PopupType.NONE, window, now)

    @Test fun longVideoThenCollapsedTitleProcessesOnlyTheMainRow() {
        assertEquals(Step.Scroll, read(top, 1100))
        assertEquals(Step.Tap(3, "Kaydet"), read(lower + n("@yorumcu · 3 sa", 8, 745), 1700, XScreen.UNKNOWN))
        assertEquals(Step.Wait, read(lower, 2000))
    }

    @Test fun detectorKeepsTheCollapsedDetailWithAnEditableInlineComposer() {
        val editor = lower.last().copy(viewId = "reply_composer", editable = true, className = "EditText")
        val frame = lower.dropLast(1) + editor + n("Yanıtla", 5, 626, id = "reply_button")
        val initial = ScreenDetector.detect(top)
        assertEquals(XScreen.TWEET_DETAIL, initial)
        assertEquals(Step.Scroll, read(top, 1000, initial))
        assertEquals(XScreen.TWEET_DETAIL, ScreenDetector.detect(frame))
        assertEquals(Step.Tap(3, "Kaydet"), read(frame, 1650, ScreenDetector.detect(frame)))
        val composing = listOf(editor, n("Gönder", 320, 25, id = "post_button"))
        assertEquals(XScreen.COMPOSER, ScreenDetector.detect(composing))
        assertEquals(Step.Wait, read(composing, 1900, XScreen.COMPOSER))
    }

    @Test fun realHomeOrAnotherWindowNeverUsesCollapsedControls() {
        assertEquals(Step.Scroll, read(top, 1000))
        assertEquals(Step.Wait, read(lower, 1700, XScreen.HOME, 10))
        assertEquals(Step.Wait, read(lower + n("Sana özel", 10, 40) + n("Following", 100, 40), 2000, XScreen.HOME))
        assertEquals(Step.Tap(3, "Kaydet"), read(lower, 2300, XScreen.HOME))
    }

    @Test fun cardWithSubscribeCanStayAtTheMainRowAfterCheckingTheUrl() {
        val feed = listOf(n("Günlük @ornekyazar · 52 dk", 32, 135, 180),
            n("Bugün şehre kar yağdı", 32, 170, 240, id = "tweet_text"))
        assertEquals(Step.OpenCard(1), read(feed, 1000, XScreen.HOME))
        assertEquals(Step.Scroll, read(top, 1650))
        assertEquals(Step.InspectShare(4), read(lower, 2200, XScreen.UNKNOWN))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(link.url, 20, 80, id = "content_preview_text")), 2600))
        assertEquals(Step.Tap(3, "Kaydet"), read(lower, 3000, XScreen.UNKNOWN))
    }

    @Test fun splitCaptionStillRequiresExactUrlBeforeActions() {
        val feed = listOf(n("@ornekyazar · 52 dk", 32, 135), n("Bugün kar yağdı haberi…", 32, 170, id = "tweet_text"))
        assertEquals(Step.OpenCard(1), read(feed, 1000, XScreen.HOME))
        assertEquals(Step.Scroll, read(top, 1650))
        assertEquals(Step.InspectShare(4), read(lower, 2200))
        assertTrue(flow.systemPreview(listOf(n("https://x.com/i/status/999", 20, 80, id = "content_preview_text")), 2600) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun replyOnlyRowsNeverAuthorizeAnotherScrollOrTap() {
        assertEquals(Step.Scroll, read(top, 1000))
        val split = listOf(n("@yorumcu", 10, 400), n("1 sa", 85, 400)) + controls + n("Yanıtını gönder", 12, 690)
        assertEquals(Step.Wait, read(split, 1550))
        assertEquals(Step.Wait, read(listOf(n("Alıntıları görüntüle", 30, 290)) + controls + n("Yanıtını gönder", 20, 710), 1800))
    }

    @Test fun virtualReplyBelowFixedComposerDoesNotPreventTheFirstDrag() {
        assertEquals(Step.Scroll, read(top + n("Alakalı", 10, 801), 1000))
    }

    @Test fun splitTimestampAndCountsIdentifyTheMainToolbar() {
        assertEquals(Step.Scroll, read(top, 1000))
        val split = listOf(n("23:49", 8, 590), n("· 05 Ara 26 ·", 76, 590),
            n("2K", 160, 590), n("Görüntüleme", 200, 590)) + lower.drop(1)
        assertEquals(Step.Tap(6, "Kaydet"), read(split, 1700, XScreen.UNKNOWN))
    }

    @Test fun partlyCoveredToolbarAllowsAShortAdditionalDrag() {
        assertEquals(Step.Scroll, read(top, 1000))
        val partial = controls.toMutableList()
        partial[3] = n("Kaydet", 232, 646)
        assertEquals(Step.Scroll, read(partial + n("Yanıtını gönder", 25, 654), 1500))
        assertEquals(Step.Tap(3, "Kaydet"), read(lower, 2050))
    }

    @Test fun acceptedDragDoesNotRepeatOnVideoEventsBeforeCompletion() {
        assertEquals(Step.Scroll, read(top, 1000))
        flow.dragStarted(1000)
        assertEquals(Step.Wait, read(top, 1150))
        assertEquals(Step.Wait, read(lower, 1280))
        flow.dragFinished()
        assertEquals(Step.Tap(3, "Kaydet"), read(lower, 1550))
    }

    @Test fun shortDragStaysAboveComposerAndGetsSmallerAtTheFooter() {
        val area = rect(0, 0, 360, 800)
        val a = requireNotNull(LinkedPostViewport.drag(area, top, false))
        assertTrue(a.startY < 650 && a.startX in 0f..8f)
        assertEquals(104f, a.startY - a.endY, .1f)
        val b = requireNotNull(LinkedPostViewport.drag(area, lower, false))
        assertTrue(b.startY - b.endY < 60f)
        val back = requireNotNull(LinkedPostViewport.drag(area, top, true))
        assertTrue(back.endY > back.startY)
        assertFalse(LinkedPostViewport.footer(n("Bugün 23:49 buluşalım 5 Ara", 10, 120)))
    }
}
