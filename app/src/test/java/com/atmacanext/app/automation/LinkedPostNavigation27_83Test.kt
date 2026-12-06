package com.atmacanext.app.automation

import android.content.Intent
import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedPostNavigation27_83Test {
    private val link = PostLink(null, "2129317303661539668")
    private val flow = fromHomeAfterLaunch(link)
    private fun n(text: String, y: Int, x: Int = 12, id: String? = null) = NodeSnapshot(
        text, null, id, if (id == "tweet_text") "TextView" else "Button", true, true, Rect(x, y, x + 90, y + 32))
    private val feed = listOf(n("Haber @ornekyazar · 2 sa", 120), n("Bugünkü video haberi", 175, id = "tweet_text"))
    private val videoOnly = listOf(n("Video", 185, id = "video_player"), n("Yanıtını gönder", 755))
    private val lower = listOf(n("12:17 · 06 Ara 26", 500), n("Beğen", 550), n("Kaydet", 550, 180), n("Paylaş", 550, 320))
    private fun read(nodes: List<NodeSnapshot>, t: Long, screen: XScreen = XScreen.TWEET_DETAIL, window: Int = 7) =
        flow.read(nodes, screen, PopupType.NONE, window, t)

    @Test fun bothLinkRoutesAddressXDirectlyFromTheService() {
        val service = Robolectric.buildService(AtmacaAccessibilityService::class.java).get()
        val app = shadowOf(RuntimeEnvironment.getApplication())
        for (route in PostLink.Route.entries) {
            assertTrue(service.launchLinkedPost(link, route))
            val intent = app.nextStartedActivity
            assertEquals(Intent.ACTION_VIEW, intent.action)
            assertEquals("com.twitter.android", intent.`package`)
            assertEquals(link.uri(route), intent.dataString)
            assertEquals(Intent.FLAG_ACTIVITY_NEW_TASK, intent.flags)
            assertNull(app.nextStartedActivity)
        }
    }

    @Test fun outsideXNeverTriggersAnotherLaunchOrReturnsThroughRecents() {
        assertEquals(Step.Wait, flow.outsideBeforeArrival(4800, "com.miui.home"))
        assertEquals(Step.Wait, flow.outsideBeforeArrival(5200, "com.atmacanext.v258"))
        assertEquals(Step.Open(PostLink.Route.NATIVE), read(emptyList(), 5600, XScreen.HOME))
        flow.activityResult(PostLink.Route.NATIVE, false, 5600)
        assertTrue(read(emptyList(), 5900, XScreen.HOME) is Step.Stop)
    }

    @Test fun anonymousCardScrollsWithNoTitleAuthorOrCaptionAndVerifiesThePrimaryShareUrl() {
        assertEquals(Step.OpenCard(1), read(feed, 4400, XScreen.HOME))
        assertEquals(Step.Scroll, read(videoOnly, 5200))
        assertFalse(flow.reachedPost)
        assertEquals(Step.InspectShare(3), read(lower + videoOnly.last(), 6100))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(link.url, 160, id = "content_preview_text")), 7000))
        assertEquals(Step.ScrollBack, read(lower + videoOnly.last(), 7700))
        val top = listOf(n("Gönderi", 30), n("@ornekyazar", 120), n("Takip et", 120, 330)) + videoOnly
        assertEquals(Step.Tap(2, "Takip et"), read(top, 8400))
    }

    @Test fun splitCaptionAndIdOnlyRouteDoNotBlockTheFirstScroll() {
        assertEquals(Step.OpenCard(1), read(feed, 1000, XScreen.HOME))
        val detail = listOf(n("Gönderi", 20), n("@ornekyazar", 125), n("Farklı görünen kısa başlık", 170)) + videoOnly
        assertEquals(Step.Scroll, read(detail, 1700))
        assertEquals(Step.InspectShare(3), read(lower + videoOnly.last(), 2300))
        assertTrue(flow.systemPreview(listOf(n("https://x.com/i/status/123", 160, id = "content_preview_url")), 2900) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun titlelessTimedAuthorIsBoundToClickedBodyAboveFooter() {
        assertEquals(Step.OpenCard(1), read(feed, 1100, XScreen.HOME))
        assertEquals(Step.Scroll, read(feed + videoOnly, 1700))
        assertEquals(Step.InspectShare(3), read(lower + videoOnly.last(), 2300))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(link.url, 160, id = "content_preview_text")), 2800))
        assertEquals(Step.Tap(2, "Takip et"), read(feed + n("Takip et", 120, 330) + videoOnly, 3400))
    }

    @Test fun detectorAndFlowScrollOnTheFirstFrameWithAMergedTimedAuthorAndSplitCaption() {
        assertEquals(Step.OpenCard(1), read(feed, 1000, XScreen.HOME))
        val first = listOf(n("Haber @ornekyazar · 2 sa", 120), n("Abone ol", 120, 350),
            n("Farklı bölünmüş altyazı", 170, id = "tweet_text")) + videoOnly
        val detail = ScreenDetector.detect(first)
        assertEquals(XScreen.TWEET_DETAIL, detail)
        assertEquals(Step.Scroll, read(first, 1700, detail))
        assertEquals(Step.InspectShare(3), read(lower + videoOnly.last(), 2300))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(link.url, 160, id = "content_preview_text")), 2800))
        assertEquals(Step.Tap(2, "Kaydet"), read(lower + videoOnly.last(), 3400))
    }

    @Test fun stalledSwipeSwitchesLaneAndNeverScrollsInAnotherWindowOrOnTheTimeline() {
        assertEquals(Step.OpenCard(1), read(feed, 1100, XScreen.HOME))
        assertEquals(Step.Scroll, read(videoOnly, 1700))
        assertFalse(flow.repeatedScroll)
        assertEquals(Step.Scroll, read(videoOnly, 2500))
        assertTrue(flow.repeatedScroll)
        val area = Rect(0, 0, 400, 800)
        assertNotEquals(LinkedPostViewport.drag(area, videoOnly, false)?.startX,
            LinkedPostViewport.drag(area, videoOnly, false, true)?.startX)
        assertEquals(Step.Wait, read(videoOnly + n("Sana özel", 15) + n("Following", 15, 200), 3200))
        assertTrue(read(videoOnly, 3900, window = 99) is Step.Stop)
    }

    @Test fun directLandingWithMissingHeaderAlsoAllowsOnlyReadOnlyInspection() {
        assertEquals(Step.Scroll, read(videoOnly, 1200))
        assertEquals(Step.InspectShare(3), read(lower + videoOnly.last(), 1800))
        assertTrue(flow.systemPreview(listOf(n("https://x.com/i/status/555", 200, id = "content_preview_url")), 2300) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun proofFromAShareSheetCannotAuthorizeAnotherDetailWindow() {
        assertEquals(Step.OpenCard(1), read(feed, 1100, XScreen.HOME))
        assertEquals(Step.Scroll, read(videoOnly, 1700))
        assertEquals(Step.InspectShare(3), read(lower + videoOnly.last(), 2300))
        assertEquals(Step.CloseMenu, flow.systemPreview(listOf(n(link.url, 160, id = "content_preview_text")), 2800))
        assertTrue(read(lower + videoOnly.last(), 3400, window = 8) is Step.Stop)
        assertFalse(flow.reachedPost)
    }
}
