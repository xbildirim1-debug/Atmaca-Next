package com.atmacanext.app.automation

import android.graphics.Bitmap
import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.TweetEngagementEvidence.Action
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import javax.imageio.ImageIO

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedPostToolbar27_85Test {
    private val area = Rect(0, 1802, 1080, 1942)
    private val link = PostLink("yazar", "2129317303661539668")
    private val flow = fromHomeAfterLaunch(link)
    private val caption = "Bir video gönderisi için açıklama metni"
    private fun n(label: String, x: Int, y: Int, w: Int = 95, h: Int = 42, id: String? = null) =
        NodeSnapshot(label, null, id, if (id == "tweet_text") "TextView" else "Button", true, true, Rect(x, y, x + w, y + h))
    private val root = n("", 0, 0, 1080, 2400).copy(clickable = false)
    private val header = listOf(root, n("Gönderi", 15, 70), n("@yazar", 100, 240), n("Abone ol", 800, 240),
        n(caption, 20, 310, 800, id = "tweet_text"))
    private val footer = n("23:49 · 05 Ara 26 ·", 20, 1745, 300)
    private val composer = n("Yanıtını gönder", 20, 2100, 850, 130)
    private val below = listOf(n("Alakalı", 30, 2000), n("Alıntıları görüntüle", 650, 2000, 380), composer)
    private fun read(nodes: List<NodeSnapshot>, time: Long) =
        flow.read(nodes, XScreen.TWEET_DETAIL, PopupType.NONE, 7, time)
    private fun bitmap(scale: Int = 1, dark: Boolean = false, selected: Set<Action> = emptySet(),
                       omitShare: Boolean = false): Bitmap {
        val src = requireNotNull(javaClass.getResourceAsStream("/post-toolbar-27-85.png")).use(ImageIO::read)
        val w = src.width / scale
        val h = src.height / scale
        val colors = IntArray(w * h) { i ->
            val x = i % w * scale
            val color = src.getRGB(x, i / w * scale)
            val ink = (color and 255) < 175
            when {
                x > 950 && omitShare -> -1
                ink && x in 240..325 && Action.REPOST in selected -> 0xff00ba7c.toInt()
                ink && x in 485..560 && Action.LIKE in selected -> 0xfff91880.toInt()
                ink && x in 725..790 && Action.BOOKMARK in selected -> 0xff1d9bf0.toInt()
                dark -> color xor 0x00ffffff
                else -> color
            }
        }
        return Bitmap.createBitmap(colors, w, h, Bitmap.Config.ARGB_8888)
    }
    private fun icons(selected: Set<Action> = emptySet()) = LinkedToolbarIcons.read(bitmap(selected = selected), area)

    @Test fun readsFiveIconsFromTheRecordedFrameAtNativeAndScaledResolution() {
        for (scale in listOf(1, 2, 3)) for (dark in listOf(false, true)) {
            val list = LinkedToolbarIcons.read(bitmap(scale, dark), area)
            assertEquals("scale=$scale dark=$dark", listOf("Yanıtla","Yeniden gönder","Beğen","Kaydet","Paylaş"),
                list.map { it.contentDescription })
            assertEquals(760, list[3].bounds.centerX(), 5)
        }
    }
    private fun assertEquals(want: Int, actual: Int, tolerance: Int) =
        assertTrue("expected $want ± $tolerance, got $actual", kotlin.math.abs(want - actual) <= tolerance)

    @Test fun filledBookmarkAndHeartAreAlreadySelected() {
        val src = bitmap()
        val frame = src.copy(Bitmap.Config.ARGB_8888, true)
        for ((xs, color) in listOf(495..555 to 0xfff91880.toInt(), 735..786 to 0xff1d9bf0.toInt())) {
            for (y in 0 until frame.height) {
                val outline = xs.filter { x -> (src.getPixel(x, y) and 255) < 175 }
                if (outline.isEmpty()) continue
                val inside = if (xs.first == 495 && y < 63) outline else (outline.first()..outline.last()).toList()
                for (x in inside) frame.setPixel(x, y, color)
            }
        }
        val detected = LinkedToolbarIcons.read(frame, area)
        assertEquals(5, detected.size)
        assertEquals(true, TweetEngagementEvidence.control(detected, Action.BOOKMARK)?.done)
        assertEquals(true, TweetEngagementEvidence.control(detected, Action.LIKE)?.done)
        assertEquals(false, TweetEngagementEvidence.control(detected, Action.REPOST)?.done)
    }
    @Test fun incompleteOrClippedRowsNeverProduceTouchableCoordinates() {
        assertTrue(LinkedToolbarIcons.read(bitmap(omitShare = true), area).isEmpty())
        assertTrue(LinkedToolbarIcons.read(Bitmap.createBitmap(bitmap(), 0, 65, 1080, 45), area).isEmpty())
    }
    @Test fun visibleRowCompletesThreeActionsWithoutScrollingOrRepeatingATap() {
        fun page(states: Set<Action>) = header + footer + below + icons(states)
        fun labels(step: Step, frame: List<NodeSnapshot>): String? {
            assertTrue(step.toString(), step is Step.Tap)
            return frame[(step as Step.Tap).index].contentDescription
        }
        val a = page(emptySet())
        assertEquals("Kaydet", labels(read(a, 900), a))
        assertEquals(Step.Wait, read(a, 1400))
        val b = page(setOf(Action.BOOKMARK))
        assertEquals(Step.Wait, read(b, 2000))
        assertEquals("Beğen", labels(read(b, 2500), b))
        val c = page(setOf(Action.BOOKMARK, Action.LIKE))
        assertEquals(Step.Wait, read(c, 3000))
        assertEquals("Yeniden gönder", labels(read(c, 3500), c))
        val menu = listOf(n("Yeniden gönder", 120, 1400), n("Alıntı", 120, 1470))
        assertEquals(Step.Tap(0, "Yeniden gönder onayı"), flow.read(menu, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, 8, 4100))
        assertEquals(Step.Wait, flow.read(menu, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, 8, 4500))
        assertEquals(Step.Done, read(page(Action.entries.toSet()), 5200))
    }
    @Test fun screenshotCannotBeReusedAcrossScrollWindowOrAction() {
        val cache = LinkedToolbarCapture()
        var token = -1L
        fun frame(a: Rect, win: Int, t: Long) = cache.frame(a, win, t) { token = it }
        assertNull(frame(area, 7, 100))
        val old = token
        val moved = Rect(area).apply { offset(0, -50) }
        assertNull(frame(moved, 7, 160))
        cache.complete(old, icons(), 200)
        assertNull(frame(moved, 7, 240))
        cache.complete(token, icons(), 280)
        assertEquals(5, frame(moved, 7, 330)?.size)
        assertNull(frame(moved, 8, 370))
        val beforeTap = token
        cache.invalidate()
        cache.complete(beforeTap, icons(), 400)
        assertNull(frame(moved, 8, 430))
    }
    @Test fun croppedOrMissingTimestampCanUseOnlyTheRowAboveBothReplyControls() {
        val visual = icons(Action.entries.toSet())
        val frame = header + below + visual
        assertEquals(Step.Wait, read(frame, 900))
        assertEquals(Step.Wait, read(frame, 1400))
        assertEquals(Step.Done, read(frame, 1900))
        val second = fromHomeAfterLaunch(link)
        val replies = header + below + visual.map { it.copy(bounds = Rect(it.bounds).apply { offset(0, 260) }) }
        assertEquals(Step.Wait, second.read(replies, XScreen.TWEET_DETAIL, PopupType.NONE, 7, 1100))
    }
    @Test fun mediaAboveAnAlreadyVisibleToolbarDoesNotRequireAnotherScroll() {
        val media = n("Video", 12, 440, 1040, 1330, id = "video_player")
        val detail = header + media + composer
        assertEquals(Rect(0, 1770, 1080, 2100), flow.toolbarArea(detail, XScreen.TWEET_DETAIL, PopupType.NONE, 7))
        val frame = detail + icons()
        assertEquals(Step.Tap(detail.size + 3, "Kaydet"), read(frame, 1000))
        assertNull(flow.toolbarArea(detail + n("Alakalı", 10, 1200), XScreen.TWEET_DETAIL, PopupType.NONE, 7))
    }
    @Test fun splitFooterCanVerifyTheDateAndMinuteOfTheExactSearchResult() {
        val tz = ZoneId.of("Europe/Istanbul")
        assertTrue(LinkedPostViewport.matchesPostMinute(listOf(footer), 2000, link.id, tz))
        assertFalse(LinkedPostViewport.matchesPostMinute(listOf(footer.copy(text="23:48 · 05 Ara 26 ·")), 2000, link.id, tz))
        assertFalse(LinkedPostViewport.matchesPostMinute(listOf(footer), 1600, link.id, tz))
        val split = listOf(n("23:49", 20, 1745), n("05 Ara 26", 120, 1745), n("5,7K", 300, 1745))
        assertTrue(LinkedPostViewport.matchesPostMinute(split, 2000, link.id, tz))
    }
    private fun openOnlySearchResult(f: LinkedPostEngagement) {
        val home = listOf(root, n("Sana özel", 0, 80), n("Takip edilenler", 300, 80), n("Ara", 180, 2160))
        assertEquals(Step.Search(3, LinkedPostSearch.Action.TAB), f.read(home, XScreen.HOME, PopupType.NONE, 7, 5000))
        f.searchActionResult(LinkedPostSearch.Action.TAB, true, 5000)
        val field = n("", 20, 50, 540, id = "search_src_text").copy(editable = true)
        val typed = listOf(root, field.copy(text = f.searchQuery))
        assertEquals(Step.Search(1, LinkedPostSearch.Action.SUBMIT), f.read(typed, XScreen.UNKNOWN, PopupType.NONE, 7, 6700))
        f.searchActionResult(LinkedPostSearch.Action.SUBMIT, true, 6700)
        val result = typed + n("Popüler", 20, 140) + n("En son", 250, 140).copy(selected = true) +
            n("Haber @yazar · 2 sa", 20, 260, 660) + n(caption, 20, 350, 660, id = "tweet_text")
        assertEquals(Step.OpenCard(5), f.read(result, XScreen.HOME, PopupType.NONE, 7, 8500))
    }
    @Test fun singleExactSearchResultWithSameAuthorCaptionAndMinuteDoesNotOpenShareOrScroll() {
        val old = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Europe/Istanbul"))
            openOnlySearchResult(flow)
            val page = header + footer + below + icons()
            val step = read(page, 9300)
            assertTrue(step.toString(), step is Step.Tap)
            assertEquals("Kaydet", page[(step as Step.Tap).index].contentDescription)
            val wrong = fromHomeAfterLaunch(link)
            openOnlySearchResult(wrong)
            val other = header + footer.copy(text = "23:48 · 05 Ara 26 ·") + below + icons()
            assertTrue(wrong.read(other, XScreen.TWEET_DETAIL, PopupType.NONE, 7, 9300) is Step.InspectShare)
        } finally {
            java.util.TimeZone.setDefault(old)
        }
    }

    @Test fun genuineUnverifiedCardUsesVisibleShareWithoutScrollingOrTouchingTheButtons() {
        val candidates = listOf(n("Haber @yazar · 2 sa", 60, 200, 650), n(caption, 60, 300, 700, id = "tweet_text"))
        assertEquals(Step.OpenCard(1), flow.read(candidates, XScreen.HOME, PopupType.NONE, 7, 1200))
        val detail = header + footer + below + icons()
        val step = read(detail, 1900)
        assertTrue(step.toString(), step is Step.InspectShare)
        assertEquals("Paylaş", detail[(step as Step.InspectShare).index].contentDescription)
        assertTrue(flow.systemPreview(listOf(n("https://x.com/i/status/99", 30, 320, id = "content_preview_url")), 2600) is Step.Stop)
    }
}
