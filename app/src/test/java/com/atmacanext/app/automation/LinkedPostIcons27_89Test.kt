package com.atmacanext.app.automation

import android.graphics.Bitmap
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.LinkedPostSearch.Action
import java.util.TimeZone
import javax.imageio.ImageIO
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedPostIcons27_89Test {
    private val previousZone = TimeZone.getDefault()
    @Before fun enterDeviceZone() { TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul")) }
    @After fun restoreZone() { TimeZone.setDefault(previousZone) }

    private val link = PostLink("sabriamcaparodi", "2129317303661539668")
    private val flow = fromHomeAfterLaunch(link)
    private val caption = "🟥 \"Her bir kar tanesini bir Melek ile indiren Allah'a hamd olsun\""
    private fun n(label: String, x: Int, y: Int, w: Int, h: Int, id: String? = null) =
        NodeSnapshot(label, null, id, "TextView", true, true, Rect(x, y, x + w, y + h))
    private val root = n("", 0, 0, 1080, 2400).copy(clickable = false)
    private val editor = n("Yanıtını gönder", 28, 2090, 1020, 125).copy(editable = true)
    private val footer = n("23:49 · 05 Ara 26 · 6,1K Görüntüleme", 22, 1891, 770, 59)
    private val area = Rect(0, 1950, 1080, 2090)
    private fun frame(): Bitmap {
        val src = requireNotNull(javaClass.getResourceAsStream("/post-toolbar-27-89.png")).use(ImageIO::read)
        val pixels = src.getRGB(0, 0, src.width, src.height, null, 0, src.width)
        return Bitmap.createBitmap(pixels, src.width, src.height, Bitmap.Config.ARGB_8888)
    }
    private fun icons(at: Rect = area) = LinkedToolbarIcons.read(frame(), at, allowActionTrio = true)
    private val startingPage = listOf(root, n("Gönderi", 80, 110, 250, 60), editor)
    private fun search(extra: List<NodeSnapshot> = emptyList()) {
        val home = listOf(root, n("Sana özel", 0, 140, 180, 50), n("Takip edilenler", 380, 140, 270, 50), n("Ara", 250, 2220, 125, 100))
        assertEquals(Step.Search(3, Action.TAB), flow.read(home, XScreen.HOME, PopupType.NONE, 7, 5000))
        flow.searchActionResult(Action.TAB, true, 5000)
        val field = n(requireNotNull(flow.searchQuery), 110, 97, 560, 82, "search_src_text").copy(editable = true)
        val typed = listOf(root, field)
        assertEquals(Step.Search(1, Action.SUBMIT), flow.read(typed, XScreen.UNKNOWN, PopupType.NONE, 7, 6750))
        flow.searchActionResult(Action.SUBMIT, true, 6750)
        val results = typed + n("Popüler", 0, 222, 200, 65) + n("En son", 255, 222, 200, 65).copy(selected = true) +
            n("Sabri Amca (caps) @sabri... · 18 sa", 85, 380, 650, 64) + n(caption, 90, 450, 720, 96, "tweet_text") + extra
        assertEquals(Step.OpenCard(5), flow.read(results, XScreen.HOME, PopupType.NONE, 7, 8500))
    }

    private fun read(nodes: List<NodeSnapshot>, t: Long) = flow.read(nodes, XScreen.TWEET_DETAIL, PopupType.NONE, 7, t)

    @Test fun oneScrollThenTapTheThreeRecordedIconsEvenWhenDetailHeaderIsUnreadable() {
        search()
        assertEquals(Step.Wait, read(startingPage, 9000))
        assertEquals(Step.Scroll, read(startingPage, 9750))
        flow.dragStarted(9750)
        flow.dragFinished()
        val base = listOf(root, footer, editor)
        assertEquals(area, flow.toolbarArea(base, XScreen.TWEET_DETAIL, PopupType.NONE, 7))
        val glyphs = icons()
        assertEquals(listOf("Yanıtla", "Yeniden gönder", "Beğen", "Kaydet", "Paylaş"), glyphs.map { it.contentDescription })
        fun page(vararg selected: Int) = base + glyphs.mapIndexed { i, g -> g.copy(selected = i in selected) }
        fun tap(step: Step, label: String, index: Int) {
            assertEquals(Step.Tap(base.size + index, label), step)
            val x = glyphs[index].bounds.centerX()
            assertTrue(when(index) { 1 -> x in 254..326; 2 -> x in 489..562; 3 -> x in 731..793; else -> false })
            assertTrue(glyphs[index].bounds.centerY() in 1980..2060)
        }
        tap(read(page(), 10900), "Kaydet", 3)
        assertEquals(Step.Wait, read(page(), 11400))
        assertEquals(Step.Wait, read(page(3), 12000))
        tap(read(page(3), 12600), "Beğen", 2)
        assertEquals(Step.Wait, read(page(3,2), 13200))
        tap(read(page(3,2), 13800), "Yeniden gönder menüsü", 1)
        val menu = listOf(n("Yeniden gönder", 90, 1500, 620, 75), n("Alıntı", 90, 1610, 620, 75))
        assertEquals(Step.Tap(0, "Yeniden gönder onayı"), flow.read(menu, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, 8, 14400))
        assertEquals(Step.Done, read(page(3,2,1), 15300))
    }

    @Test fun shortPostUsesTheVisibleRowAtItsCurrentHeightImmediately() {
        search()
        val at = Rect(area).apply { offset(0, -870) }
        val nodes = listOf(root, n(caption, 32, 240, 990, 155, "tweet_text"),
            footer.copy(bounds = Rect(22, 1021, 792, 1080)), editor) + icons(at)
        assertEquals(Step.Tap(7, "Kaydet"), read(nodes, 9450))
    }

    @Test fun contradictoryPrimaryCaptionWithMatchingMinuteCannotStartAnAction() {
        search()
        val nodes = listOf(root, n("Bütünüyle farklı bir gönderinin okunabilen metni", 30, 240, 950, 125, "tweet_text"), footer, editor) + icons()
        assertFalse(read(nodes, 9450) is Step.Tap)
        assertFalse(flow.reachedPost)
    }

    @Test fun matchingMinuteInsideAReplyCannotAuthorizeTheRecordedRow() {
        search()
        val nodes = listOf(root, n("Alakalı", 18, 1050, 210, 62), n("@other · 2 sa", 68, 1150, 360, 60), footer, editor) + icons()
        assertFalse(read(nodes, 9450) is Step.Tap)
        assertFalse(flow.reachedPost)
    }

    @Test fun aFinishedCaptureSurvivesASlowFirstAccessibilityReadAtIdenticalBounds() {
        val cache = LinkedToolbarCapture()
        var token = 0L
        assertNull(cache.frame(area, 7, 100) { token = it })
        cache.complete(token, icons(), 250)
        assertEquals(5, cache.frame(area, 7, 1480) { token = it }?.size)
        assertNull(cache.frame(Rect(area).apply { offset(0,-200) }, 7, 1580) { token = it })
    }

    @Test fun maskedOuterButtonsLeaveThreeDistinctPositiveGlyphs() {
        val src = frame()
        val image = src.copy(Bitmap.Config.ARGB_8888, true)
        for (y in 0 until image.height) for (x in 0 until image.width) {
            if (x < 160 || x > 910) image.setPixel(x, y, android.graphics.Color.WHITE)
        }
        val at = Rect(0, 535, 1080, 675)
        val glyphs = LinkedToolbarIcons.read(image, at, allowActionTrio = true)
        assertEquals(listOf("Yeniden gönder", "Beğen", "Kaydet"), glyphs.map { it.contentDescription })
        val expected = icons(at)[3].bounds
        assertEquals(expected.exactCenterX(), glyphs[2].bounds.exactCenterX(), 1f)
        assertEquals(expected.exactCenterY(), glyphs[2].bounds.exactCenterY(), 1f)
        for (y in 0 until image.height) for (x in 480..565) image.setPixel(x, y, android.graphics.Color.WHITE)
        assertTrue(LinkedToolbarIcons.read(image, at, allowActionTrio = true).isEmpty())
    }

    @Test fun unobstructedWrongAuthorAboveTheVideoCannotBorrowTheResultsMinute() {
        search()
        val nodes = listOf(root, n("@baskabiri", 85, 100, 360, 58),
            n(caption, 30, 235, 1000, 142, "tweet_text"), footer, editor) + icons()
        assertTrue(read(nodes, 9450) is Step.Stop)
    }

    @Test fun wrongDateOrMinuteWithoutAnAccessibleAuthorStopsBeforeAnyTap() {
        search()
        val nodes = listOf(root, footer.copy(text = "23:48 · 05 Ara 26"), editor) + icons()
        assertTrue(read(nodes, 9500) is Step.Stop)
    }

    @Test fun afterAnActionThePrimaryRowCanBeRecoveredFromAboveReplies() {
        search()
        val base = listOf(root, footer, editor)
        val glyphs = icons()
        assertEquals(Step.Tap(6, "Kaydet"), read(base + glyphs, 9500))
        assertEquals(Step.Wait, read(base + glyphs.mapIndexed { i, g -> g.copy(selected = i == 3) }, 10300))
        val replies = listOf(root, n("Alakalı", 10, 265, 270, 60), n("@yorumcu · 2 sa", 70, 320, 410, 68), editor) + glyphs
        assertEquals(Step.ScrollBack, read(replies, 11500))
        assertEquals(Step.Tap(5, "Beğen"), read(base + glyphs, 12500))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun androidServiceDispatchesTheThreeGesturesAndRejectsShareAndAnotherApp() {
        val service = Robolectric.buildService(AtmacaAccessibilityService::class.java).get()
        val android = shadowOf(service)
        android.setCanDispatchGestures(true)
        val xRoot = AccessibilityNodeInfo.obtain().apply { packageName = "com.twitter.android" }
        android.setRootInActiveWindow(xRoot)
        val glyphs = icons()
        for (i in listOf(3, 2, 1)) {
            assertTrue(service.tapPostControl(xRoot, null, glyphs[i]))
            val stroke = android.gesturesDispatched.last().description().getStroke(0)
            val points = stroke.path.approximate(.5f)
            assertTrue(points.size >= 3)
            assertEquals(glyphs[i].bounds.exactCenterX(), points[1], .5f)
            assertEquals(glyphs[i].bounds.exactCenterY(), points[2], .5f)
        }
        assertFalse(service.tapPostControl(xRoot, null, glyphs[4]))
        android.setRootInActiveWindow(AccessibilityNodeInfo.obtain().apply { packageName = "com.miui.home" })
        assertFalse(service.tapPostControl(xRoot, null, glyphs[3]))
        assertEquals(3, android.gesturesDispatched.size)
    }
}
