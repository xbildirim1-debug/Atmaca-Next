package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.LinkedPostSearch.Action
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedPostSearch27_84Test {
    private val link = PostLink(null, "2129317303661539668")
    private val flow = LinkedPostEngagement(link, "xhesaplar1", 0)
    private fun node(label: String, y: Int, x: Int = 10, id: String? = null, edit: Boolean = false) =
        NodeSnapshot(label, null, id, if (edit) "EditText" else "TextView", true, true,
            Rect(x, y, x + 90, y + 35), editable = edit)
    private val root = node("", 0).copy(bounds = Rect(0, 0, 540, 1200), clickable = false)
    private val home = listOf(root, node("Sana özel", 70), node("Takip edilenler", 70, 220),
        node("umut @umut · 2 sa", 180), node("Ana akıştaki video", 225, id = "tweet_text"),
        node("FutbolArena @futbolarena · 2 sa", 420), node("Alıntıdaki haber", 470, id = "tweet_text"),
        node("Anasayfa", 1080), node("Ara", 1080, 125), node("Bildirimler", 1080, 360))
    private val query = "include:nativeretweets since_id:2129317303661539667 max_id:2129317303661539668"
    private val field = node("", 25, id = "search_src_text", edit = true)
    private val typed = listOf(root, field.copy(text = query))
    private val results = listOf(root, field.copy(text = query, editable = false), node("Popüler", 100),
        node("En son", 100, 170), node("Haber @ornekyazar · 2 sa", 260),
        node("Sonuçtaki video", 310, id = "tweet_text"),
        node("Alıntı @baska · 1 sa", 590), node("İç gönderi", 635, id = "tweet_text"))
    private fun read(nodes: List<NodeSnapshot>, t: Long, screen: XScreen = XScreen.UNKNOWN) =
        flow.read(nodes, screen, PopupType.NONE, 7, t)
    private fun start() {
        assertEquals(Step.Wait, read(home, 500, XScreen.HOME))
        assertEquals(Step.Search(8, Action.TAB), read(home, 900, XScreen.HOME))
        flow.searchActionResult(Action.TAB, true, 900)
        assertEquals(query, flow.searchQuery)
    }
    private fun submit() {
        start()
        assertEquals(Step.Search(1, Action.ENTRY), read(listOf(root, node("X’te ara", 25)), 2500))
        flow.searchActionResult(Action.ENTRY, true, 2500)
        assertEquals(Step.Search(1, Action.WRITE), read(listOf(root, field), 4100))
        flow.searchActionResult(Action.WRITE, true, 4100)
        assertEquals(Step.Search(1, Action.SUBMIT), read(typed, 5700))
        flow.searchActionResult(Action.SUBMIT, true, 5700)
    }
    private fun openResult() {
        submit()
        val result = results.take(6)
        assertEquals(Step.Search(3, Action.LATEST), read(result, 7400))
        flow.searchActionResult(Action.LATEST, true, 7400)
        assertEquals(Step.Wait, read(result, 7500))
        assertEquals(Step.OpenCard(5), read(result, 8300))
        assertEquals(Step.Wait, read(result, 9000, XScreen.TWEET_DETAIL))
    }

    @Test fun bothHomeHeadersWithQuotedVideoChooseTheBottomSearchTab() {
        assertTrue(HomeTimelineEvidence.matches(home))
        assertEquals(XScreen.HOME, ScreenDetector.detect(home))
        start()
        assertEquals(Step.Wait, read(home, 1250, XScreen.HOME))
    }
    @Test fun searchResultOpensThenTallVideoScrollsToThePrimaryActionRow() {
        openResult()
        val video = listOf(root, node("Video", 185, id = "video_player"), node("Yanıtını gönder", 1120))
        assertEquals(Step.Wait, read(video, 9500, XScreen.TWEET_DETAIL))
        assertEquals(Step.Scroll, read(video, 10300, XScreen.TWEET_DETAIL))
        val toolbar = listOf(root, node("12:17 · 06 Ara 26", 600), node("Beğen", 650),
            node("Kaydet", 650, 180), node("Paylaş", 650, 325), video.last())
        assertEquals(Step.ScrollBack, read(toolbar + node(link.url, 120, id = "post_detail_permalink"), 10900, XScreen.TWEET_DETAIL))
        val header = listOf(node("Gönderi", 30), node("@ornekyazar", 120), node("Takip et", 120, 335))
        assertEquals(Step.Tap(2, "Takip et"), read(header + video, 13000, XScreen.TWEET_DETAIL))
    }
    @Test fun aDifferentDetailPermalinkStopsBeforeAnyEngagement() {
        openResult()
        val detail = listOf(root, node("Gönderi", 30), node("@ornekyazar", 130), node("Takip et", 130, 350),
            node("https://x.com/ornekyazar/status/123", 225, id = "post_detail_permalink"))
        assertTrue(read(detail, 10000, XScreen.TWEET_DETAIL) is Step.Stop)
        assertFalse(flow.reachedPost)
    }
    @Test fun staleSearchResultsWithADifferentQueryCannotBeOpened() {
        submit()
        val stale = results.toMutableList().apply { this[1] = this[1].copy(text = "dünkü arama") }
        assertEquals(Step.Wait, read(stale, 7400))
        assertEquals(Step.Search(3, Action.LATEST), read(results, 8100))
    }
    @Test fun freshSearchEditorAndTypedQueryAdvanceWithoutWaitingForThePreviousControl() {
        start()
        assertEquals(Step.Wait, read(home, 1_000L, XScreen.HOME))
        assertEquals(Step.Search(1, Action.ENTRY), read(listOf(root, node("X’te ara", 25)), 1_050L))
        flow.searchActionResult(Action.ENTRY, true, 1_050L)
        assertEquals(Step.Search(1, Action.WRITE), read(listOf(root, field), 1_200L))
        flow.searchActionResult(Action.WRITE, true, 1_200L)
        assertEquals(Step.Search(1, Action.SUBMIT), read(typed, 1_350L))
    }

    @Test fun writeAndSubmitAreBoundToTheSearchEditor() {
        start()
        assertEquals(Step.Wait, read(listOf(root, field.copy(viewId = "dm_editor")), 3500))
        assertEquals(Step.Wait, read(listOf(root, field), 4500, XScreen.COMPOSER))
        assertEquals(Step.Search(1, Action.WRITE), read(listOf(root, field.copy(text = "önceki sorgu")), 6500))
    }
    @Test fun submitIsRetriedOnlyAfterTheSameQueryRemainsInTheEditor() {
        submit()
        assertEquals(Step.Wait, read(typed, 8000))
        assertEquals(Step.Search(1, Action.SUBMIT), read(typed, 9300))
    }
    @Test fun noResultTriesTheDirectLinkOnceWithoutRestartingTheSearch() {
        submit()
        val empty = results.take(4).mapIndexed { i, n -> if (i == 3) n.copy(selected = true) else n } +
            node("Sonuç bulunamadı", 420)
        assertEquals(Step.Open(PostLink.Route.HTTPS), read(empty, 7400))
        flow.activityResult(PostLink.Route.HTTPS, true, 7400)
        assertEquals(Step.Wait, read(home, 8000, XScreen.HOME))
        assertEquals(Step.Open(PostLink.Route.NATIVE), read(home, 12000, XScreen.HOME))
    }
    @Test fun launcherIsIgnoredAndOnlySustainedHostForegroundCanRequestXOnce() {
        val direct = fromHomeAfterLaunch(link)
        assertEquals(Step.Wait, direct.outsideBeforeArrival(2900, "com.miui.home"))
        assertEquals(Step.Wait, direct.outsideBeforeArrival(3400, "Atmaca", atHost = true))
        assertEquals(Step.Wait, direct.outsideBeforeArrival(4000, "Atmaca", atHost = true))
        assertEquals(Step.RestoreX, direct.outsideBeforeArrival(4700, "Atmaca", atHost = true))
        assertEquals(Step.Wait, direct.outsideBeforeArrival(7000, "Atmaca", atHost = true))
        assertEquals(Step.Search(8, Action.TAB), direct.read(home, XScreen.HOME, PopupType.NONE, 7, 7800))
    }
    @Test fun aSelectedHomeRailAlsoWorksWhenTheTopTabTitlesHaveScrolledAway() {
        val collapsed = home.mapIndexed { index, n -> when (index) {
            1, 2 -> n.copy(visible = false)
            7 -> n.copy(selected = true)
            else -> n
        } }
        assertEquals(Step.Wait, read(collapsed, 500, XScreen.HOME))
        assertEquals(Step.Search(8, Action.TAB), read(collapsed, 900, XScreen.HOME))
    }
    @Test fun exactMediaOnlyResultOpensItsTimestamp() {
        val media = results.take(5) + node("2 sa", 260, 200, "tweet_timestamp") +
            node("Video", 310, id = "video_player")
        assertEquals(5, LinkedFeedCard.find(media, link, exactSearch = true)?.bodyIndex)
    }
    @Test fun namedAndTwentyDigitIdsRetainExactNumericBounds() {
        assertEquals("from:yazar since_id:0 max_id:1", LinkedPostSearch(PostLink("yazar", "1")).query)
        assertEquals("from:yazar since_id:99999999999999999998 max_id:99999999999999999999",
            LinkedPostSearch(PostLink("yazar", "99999999999999999999")).query)
    }
}
