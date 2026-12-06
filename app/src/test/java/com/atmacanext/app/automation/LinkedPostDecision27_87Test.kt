package com.atmacanext.app.automation

import android.graphics.Bitmap
import android.graphics.Rect
import com.atmacanext.app.ai.PilotDuty
import com.atmacanext.app.domain.model.TaskType
import javax.imageio.ImageIO
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.LinkedPostSearch.Action
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedPostDecision27_87Test {
    private val link = PostLink("sabriamcaparodi", "2129317303661539668")
    private val caption = "🟥 “Her bir kar tanesini bir Melek ile indiren Allah’a hamd olsun”"
    private val flow = fromHomeAfterLaunch(link)
    private fun n(text: String, y: Int, x: Int = 10, id: String? = null) =
        NodeSnapshot(text, null, id, if (id == "tweet_text") "TextView" else "Button",
            true, true, Rect(x, y, x + 92, y + 32))
    private val root = n("", 0).copy(bounds = Rect(0, 0, 540, 1200), clickable = false)
    private val card = listOf(n("Sabri Amca (caps) @sabri... · 17 sa", 240), n(caption, 300, id = "tweet_text"))
    private val header = listOf(root, n("Gönderi", 20), n("@sabriamcaparodi", 100), n("Abone ol", 98, 390))
    private val body = listOf(n("\"Her bir kar tanesini", 175, id = "tweet_text"),
        n("bir Melek ile indiren Allah'a hamd olsun\"", 214, id = "tweet_text"))
    private val row = listOf(n("5,8K Görüntüleme", 715), n("Yeniden gönder", 775),
        n("Beğen", 775, 160), n("Kaydet", 775, 280), n("Paylaş", 775, 410), n("Yanıtını gönder", 1040))

    private fun read(nodes: List<NodeSnapshot>, now: Long, screen: XScreen = XScreen.TWEET_DETAIL,
                     popup: PopupType = PopupType.NONE) = flow.read(nodes, screen, popup, 7, now)
    private fun search(results: List<NodeSnapshot> = card): Step {
        val home = listOf(root, n("Sana özel", 80), n("Takip edilenler", 80, 200), n("Ara", 1080, 180))
        assertEquals(Step.Search(3, Action.TAB), read(home, 5000, XScreen.HOME))
        flow.searchActionResult(Action.TAB, true, 5000)
        val typed = listOf(root, n(requireNotNull(flow.searchQuery), 40, id = "search_src_text").copy(editable = true))
        assertEquals(Step.Search(1, Action.SUBMIT), read(typed, 6750, XScreen.UNKNOWN))
        flow.searchActionResult(Action.SUBMIT, true, 6750)
        return read(typed + n("Popüler", 100) + n("En son", 100, 200).copy(selected = true) + results, 8500, XScreen.HOME)
    }

    private fun withIstanbul(block: () -> Unit) {
        val previous = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Istanbul"))
            block()
        } finally { java.util.TimeZone.setDefault(previous) }
    }

    private val footer = n("23:49 · 05 Ara 26 · 5,9K Görüntüleme", 715)
    private val toolbar = listOf(footer) + row.drop(1)
    private val hiddenReply = n("Yanıtlayan @other · 2 sa", 0).copy(bounds = Rect())
    private val video = n("Video", 275, id = "video_player")
    private val clippedText = n("🟥", 170, id = "tweet_text")

    @Test fun exactNamedResultRecoversFromUnreadableCaptionUsingThePrimaryTimestamp() = withIstanbul {
        assertEquals(Step.OpenCard(5), search())
        assertEquals(Step.Wait, read(header + clippedText + video, 9000))
        assertEquals(Step.Scroll, read(header + clippedText + video, 9750))
        val lower = listOf(root, hiddenReply) + toolbar
        assertEquals(Step.Tap(5, "Kaydet"), read(lower, 11900))
    }

    @Test fun aZeroAreaReplyMustNotHideTheMainActionRowAfterVerification() {
        assertEquals(Step.OpenCard(5), search())
        val top = header + body + video
        assertEquals(Step.Scroll, read(top, 9100))
        val page = listOf(root, hiddenReply) + toolbar
        assertEquals(Step.Tap(5, "Kaydet"), read(page, 9950))
    }

    @Test fun unseenReplyMustNotBlockScrollingToTheFirstToolbar() {
        search()
        val page = header + body + video + hiddenReply + row.last()
        assertEquals(Step.Scroll, read(page, 9100))
    }

    @Test fun otherAuthorsAndDifferentPublicationMinutesStillStopBeforeTapping() = withIstanbul {
        search()
        val page = header + clippedText + toolbar.map { if (it == footer) it.copy(text = "23:48 · 05 Ara 26") else it }
        assertTrue(read(page, 9100) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun actualReplyFooterCannotProvideTheMissingTimestamp() = withIstanbul {
        search()
        val lower = header + clippedText + n("@other · 2 sa", 550) + toolbar
        assertEquals(Step.Wait, read(lower, 9100))
        assertTrue(read(lower, 19000) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun verifiedDetailUsesTheFiveGlyphsInTheRecordedVideoWithAnUntaggedPlayer() {
        search()
        assertEquals(Step.Scroll, read(header + body + video, 9100))
        val full = root.copy(bounds = Rect(0, 0, 1080, 2400))
        val media = video.copy(viewId = null, className = "android.view.TextureView", bounds = Rect(20, 220, 1040, 1863))
        val composer = row.last().copy(bounds = Rect(25, 2090, 1050, 2240))
        val lower = listOf(full, media, composer, hiddenReply)
        val area = requireNotNull(flow.toolbarArea(lower, XScreen.TWEET_DETAIL, PopupType.NONE, 7))
        assertEquals(Rect(0, 1863, 1080, 2090), area)
        val frame = requireNotNull(javaClass.getResourceAsStream("/post-toolbar-27-87.png")).use(ImageIO::read)
        val w = frame.width
        val h = frame.height
        val pixels = frame.getRGB(0, 0, w, h, null, 0, w)
        val icons = LinkedToolbarIcons.read(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888), area)
        assertEquals(listOf("Yanıtla", "Yeniden gönder", "Beğen", "Kaydet", "Paylaş"), icons.map { it.contentDescription })
        assertEquals(Step.Tap(lower.size + 3, "Kaydet"), read(lower + icons, 10100))
        assertTrue(icons[3].bounds.centerX() in 750..770 && icons[3].bounds.centerY() in 2010..2040)
    }

    @Test fun readableBookmarkDoesNotWaitForAnAsynchronousScreenshot() {
        search()
        val page = header + body + row
        assertEquals(Step.Tap(page.lastIndex - 2, "Kaydet"), flow.read(page, XScreen.TWEET_DETAIL,
            PopupType.NONE, 7, 9100, visualPending = true))
        assertEquals(Step.Wait, read(page, 9800))
    }

    @Test fun identityPauseDoesNotTriggerThePilotsTwoSecondHomeRestart() {
        val state = AutomationRuntimeState(taskType = TaskType.LINK_ENGAGEMENT, status = RuntimeStatus.PAUSED,
            flowStage = XFlowStage.OPEN_TARGET_LINK, activeScreen = XScreen.TWEET_DETAIL)
        val reason = "Ana gönderinin kimliği X ekranında doğrulanamadı."
        assertFalse(PilotDuty.shouldAutoResume(reason, state))
        assertFalse(PilotDuty.shouldAutoResume(reason, state.copy(flowStage = XFlowStage.PERFORM_LINK_ACTION)))
        assertTrue(PilotDuty.shouldAutoResume("Geçici gezinme sorunu", state.copy(taskType = TaskType.VERIFIED_FOLLOW)))
    }

    @Test fun namedAuthorResultWithoutReadableCaptionCannotUseAnotherAuthorsMinute() = withIstanbul {
        search()
        val wrong = header.map { if (it.text == "@sabriamcaparodi") it.copy(text = "@farkli") else it }
        assertTrue(read(wrong + clippedText + toolbar, 9100) is Step.Stop)
    }

    @Test fun anotherReadablePostByTheSameAuthorInTheSameMinuteCannotBeBookmarked() = withIstanbul {
        search()
        val page = header + n("Burada tamamen başka bir gönderi var", 165, id = "tweet_text") + toolbar
        assertEquals(Step.Wait, read(page, 9100))
        assertTrue(read(page, 12100) is Step.Stop)
        assertFalse(flow.reachedPost)
    }
}
