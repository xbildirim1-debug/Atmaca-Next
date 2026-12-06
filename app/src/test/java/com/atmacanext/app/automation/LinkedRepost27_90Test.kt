package com.atmacanext.app.automation

import android.graphics.Bitmap
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.TweetEngagementEvidence.Action
import javax.imageio.ImageIO
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedRepost27_90Test {
    private val area = Rect(0, 1950, 1080, 2090)
    private fun node(text: String, bounds: Rect) =
        NodeSnapshot(text, null, null, "TextView", false, true, bounds)
    private val menu = listOf(
        node("Yeniden gönder", Rect(126, 1253, 335, 1287)),
        node("Alıntı", Rect(126, 1352, 210, 1386))
    )

    private fun icons(resource: String, scale: Int = 1, greenRepost: Boolean = false): List<NodeSnapshot> {
        val src = requireNotNull(javaClass.getResourceAsStream("/post-toolbar-$resource.png")).use(ImageIO::read)
        val w = src.width / scale
        val h = src.height / scale
        val pixels = IntArray(w * h) { i ->
            val x = i % w * scale
            val color = src.getRGB(x, i / w * scale)
            // The phone recording ends before reposting. Model the active green arrows for the final check.
            if (greenRepost && x in 250..327 && (color and 255) < 180) 0xff00ba7c.toInt() else color
        }
        return LinkedToolbarIcons.read(Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888), area, true)
    }

    @Test fun solidHeartAndBlueBookmarkKeepTheArrowsReadable() {
        val row = icons("27-90-liked")
        assertEquals(5, row.size)
        assertEquals(true, TweetEngagementEvidence.control(row, Action.LIKE)?.done)
        assertEquals(true, TweetEngagementEvidence.control(row, Action.BOOKMARK)?.done)
        assertEquals(TweetEngagementEvidence.Control(1, false), TweetEngagementEvidence.control(row, Action.REPOST))
        assertTrue(row[1].bounds.centerX() in 258..322)
    }

    @Test fun selectedIconsAreReadableAtHalfResolution() {
        val row = icons("27-90-liked", scale = 2)
        assertEquals(true, TweetEngagementEvidence.control(row, Action.LIKE)?.done)
        assertEquals(false, TweetEngagementEvidence.control(row, Action.REPOST)?.done)
    }

    @Test fun savedFrameStillRequiresALike() {
        val row = icons("27-90-saved")
        assertEquals(false, TweetEngagementEvidence.control(row, Action.LIKE)?.done)
        assertEquals(true, TweetEngagementEvidence.control(row, Action.BOOKMARK)?.done)
    }

    @Test fun recordedLikeUnlocksTheArrowsAndOnlyOneConfirmation() {
        val flow = fromHomeAfterLaunch(PostLink("yazar", "2129317303661539668"))
        val header = listOf(node("", Rect(0, 0, 1080, 2400)), node("Gönderi", Rect(15, 70, 170, 120)),
            node("@yazar", Rect(100, 240, 260, 282)), node("Abone ol", Rect(800, 240, 1000, 282)).copy(clickable = true),
            node("Bir video gönderisi için açıklama metni", Rect(20, 310, 880, 395)).copy(viewId = "tweet_text"),
            node("23:49 · 05 Ara 26 ·", Rect(22, 1891, 790, 1950)), node("Yanıtını gönder", Rect(28, 2090, 1050, 2215)))
        fun read(row: List<NodeSnapshot>, t: Long) = flow.read(header + row, XScreen.TWEET_DETAIL, PopupType.NONE, 7, t)
        val before = icons("27-89")
        val saved = icons("27-90-saved")
        val liked = icons("27-90-liked")
        assertEquals(Step.Tap(header.size + 3, "Kaydet"), read(before, 900))
        assertEquals(Step.Wait, read(saved, 1800))
        assertEquals(Step.Tap(header.size + 2, "Beğen"), read(saved, 2500))
        assertEquals(Step.Wait, read(liked, 3200))
        assertEquals(Step.Tap(header.size + 1, "Yeniden gönder menüsü"), read(liked, 3900))
        assertEquals(Step.Wait, read(liked, 4200))
        fun sheet(t: Long) = flow.read(menu, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, 8, t)
        assertEquals(Step.Tap(0, "Yeniden gönder onayı"), sheet(4600))
        assertEquals(Step.Wait, sheet(4900))
        assertEquals(Step.Wait, read(liked, 5400))
        assertEquals(Step.Done, read(icons("27-90-liked", greenRepost = true), 6000))
    }

    @Test fun mixedTextAndRowBoundsIdentifyTheTopMenuItem() {
        val top = menu[0].copy(text = null, contentDescription = "Yeniden gönder, Düğme",
            clickable = true, bounds = Rect(15, 1220, 675, 1320))
        val rows = listOf(menu[1], top)
        assertEquals(1, TweetEngagementEvidence.repostConfirmation(rows))
        val undo = listOf(top.copy(contentDescription = "Yeniden göndermeyi geri al, Düğme"), menu[1])
        assertTrue(TweetEngagementEvidence.undoRepostSheet(undo))
        assertNull(TweetEngagementEvidence.repostConfirmation(undo))
        assertNull(TweetEngagementEvidence.repostConfirmation(listOf(top, menu[1].copy(text = "Paylaş"))))
    }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun nonclickableMenuTextGetsASingleGestureInsideTheRepostOption() {
        val service = Robolectric.buildService(AtmacaAccessibilityService::class.java).get()
        val android = shadowOf(service)
        android.setCanDispatchGestures(true)
        val xRoot = AccessibilityNodeInfo.obtain().apply { packageName = "com.twitter.android" }
        android.setRootInActiveWindow(xRoot)
        val selected = menu[requireNotNull(TweetEngagementEvidence.repostConfirmation(menu))]
        val live = AccessibilityNodeInfo.obtain().apply {
            packageName = "com.twitter.android"
            isEnabled = true
            isVisibleToUser = true
            setBoundsInScreen(selected.bounds)
        }
        assertTrue(service.tapPostControl(xRoot, live, selected))
        val point = android.gesturesDispatched.single().description().getStroke(0).path.approximate(.5f)
        assertTrue(menu[0].bounds.contains(point[1].toInt(), point[2].toInt()))
        assertFalse(menu[1].bounds.contains(point[1].toInt(), point[2].toInt()))
    }
}
