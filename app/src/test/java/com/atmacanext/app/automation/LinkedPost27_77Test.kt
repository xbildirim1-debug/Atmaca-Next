package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import org.junit.Assert.*
import org.junit.Test

class LinkedPost27_77Test {
    private val link = PostLink.parse("https://x.com/evrenselmerak/status/123")!!
    private val title = n("Gönderi", 100, 40)
    private val header = listOf(title, n("@evrenselmerak", 90, 140))
    private val meta = n("00:00 · 05 Ara 26 · 27,8K Görüntüleme", 10, 700)
    private val following = n("Takip ediliyor", 490, 135)
    private fun n(label: String, x: Int, y: Int, selected: Boolean = false) =
        NodeSnapshot(label, null, null, "Button", true, true, Rect().apply {
            left = x; right = x + 90; top = y; bottom = y + 40
        }, selected = selected)
    private fun bar(y: Int = 750, saved: Boolean = false, liked: Boolean = false, rt: Boolean = false) =
        listOf(n("50 reposts. Repost", 150, y, rt), n("816 beğeni. Beğen", 320, y, liked), n("Kaydet", 490, y, saved))
    private fun LinkedPostEngagement.frame(nodes: List<NodeSnapshot>, time: Long, popup: PopupType = PopupType.NONE, window: Int = 4) =
        read(nodes, if (popup == PopupType.NONE) XScreen.TWEET_DETAIL else XScreen.DIALOG, popup, window, time)
    private fun tap(step: Step, frame: List<NodeSnapshot>, text: String) {
        assertTrue("Beklenen $text, gelen $step", step is Step.Tap)
        assertEquals(text, frame[(step as Step.Tap).index].text)
    }

    @Test fun copiedLinksKeepThePostIdAndDiscardShareParameters() {
        assertEquals(link, PostLink.parse(" https://mobile.twitter.com/EvrenselMerak/status/123?s=20&t=a#x "))
        for (path in listOf("i/status", "i/web/status")) assertEquals("https://x.com/i/status/123", PostLink.parse("https://x.com/$path/123/")?.url)
    }

    @Test fun profilesAndUnrelatedUrlsCannotBeSubmitted() {
        for (url in listOf("https://x.com/user", "https://x.com.evil.test/a/status/3", "https://a@x.com/a/status/3",
            "https://x.com:777/a/status/3", "file://x.com/a/status/3", "https://x.com/a/status/3/photo/1",
            "https://x.com/a/status/3%2F6", "https://x.com/a/status/0", "https://x.com/a/status/name"))
            assertNull(url, PostLink.parse(url))
    }

    @Test fun followsThenSavesLikesRepostsAndSelectsTheExplicitMenuOptionOnce() {
        val f = LinkedPostEngagement(link, 0)
        val initial = header + n("Takip et", 490, 135) + meta + bar()
        tap(f.frame(initial, 100), initial, "Takip et")
        assertEquals(Step.Wait, f.frame(initial, 400))
        val followed = header + following + meta
        val a = followed + bar()
        tap(f.frame(a, 1000), a, "Kaydet")
        assertEquals(Step.Wait, f.frame(a, 1400))
        val b = followed + bar(saved = true)
        assertEquals(Step.Wait, f.frame(b, 1850))
        tap(f.frame(b, 2200), b, "816 beğeni. Beğen")
        val c = followed + bar(saved = true, liked = true)
        assertEquals(Step.Wait, f.frame(c, 2600))
        tap(f.frame(c, 3000), c, "50 reposts. Repost")
        val menu = listOf(n("Yeniden gönder", 100, 900), n("Alıntı", 100, 976))
        tap(f.frame(menu, 3600, PopupType.UNKNOWN_DIALOG, 8), menu, "Yeniden gönder")
        assertEquals(Step.Wait, f.frame(menu, 3900, PopupType.UNKNOWN_DIALOG, 8))
        assertEquals(Step.Done, f.frame(followed + bar(saved = true, liked = true, rt = true), 4550))
    }

    @Test fun longPostScrollsOnlyUntilTheMainToolbarBecomesVisible() {
        val f = LinkedPostEngagement(link, 0)
        assertEquals(Step.Scroll, f.frame(header + following, 100))
        val short = listOf(title, meta) + bar()
        tap(f.frame(short, 1000), short, "Kaydet")
        assertEquals(Step.Wait, f.frame(short, 1550))
    }

    @Test fun absentFollowIsOptionalAndAlreadySelectedActionsAreNeverUndone() {
        val f = LinkedPostEngagement(link, 0)
        val all = header + meta + bar(saved = true, liked = true, rt = true)
        for (t in listOf(100L, 900L, 1300L)) assertEquals(Step.Wait, f.frame(all, t))
        assertEquals(Step.Done, f.frame(all, 1700))
    }

    @Test fun wrongAuthorAndRepliesCannotReceiveActions() {
        val f = LinkedPostEngagement(link, 0)
        val other = listOf(title, n("@baska", 90, 140), following, meta) + bar()
        assertEquals(Step.Wait, f.frame(other, 100))
        val reply = header + following + n("Alakalı", 20, 340) + meta + bar()
        assertEquals(Step.Wait, f.frame(reply, 1000))
        assertTrue(f.frame(reply, 42_000) is Step.Stop)
    }

    @Test fun undoMenuConfirmsExistingRepostWithoutTouchingEitherMenuEntry() {
        val f = LinkedPostEngagement(link, 0)
        val post = header + following + meta + bar(saved = true, liked = true)
        assertEquals(Step.Wait, f.frame(post, 100))
        assertEquals(Step.Wait, f.frame(post, 500))
        tap(f.frame(post, 900), post, "50 reposts. Repost")
        val undo = listOf(n("Undo repost", 100, 900), n("Quote", 100, 976))
        assertEquals(Step.CloseMenu, f.frame(undo, 1450, PopupType.UNKNOWN_DIALOG, 8))
        assertEquals(Step.Wait, f.frame(undo, 1700, PopupType.UNKNOWN_DIALOG, 8))
        assertEquals(Step.Done, f.frame(post, 2100))
    }

    @Test fun changedPostInSameWindowAndToolbarBehindComposerCannotBeClicked() {
        val f = LinkedPostEngagement(link, 0)
        assertEquals(Step.Scroll, f.frame(header + following, 100))
        val other = listOf(title, n("@baska", 90, 140), meta) + bar()
        assertEquals(Step.Wait, f.frame(other, 900))
        val wrongId = n("https://x.com/evrenselmerak/status/999", 40, 120).copy(viewId = "tweet_detail_permalink")
        assertEquals(Step.Wait, f.frame(header + wrongId + meta + bar(), 1350))
        assertEquals(Step.Scroll, f.frame(header + n("Yanıtını gönder", 10, 748) + meta + bar(), 1800))
    }

    @Test fun unchangedViewportStopsAndUnverifiedTapIsNeverRepeated() {
        val f = LinkedPostEngagement(link, 0)
        val large = header + following
        repeat(3) { assertEquals(Step.Scroll, f.frame(large, 100L + 1000 * it)) }
        assertTrue(f.frame(large, 3400) is Step.Stop)
        val other = LinkedPostEngagement(link, 0)
        val ready = large + meta + bar()
        tap(other.frame(ready, 100), ready, "Kaydet")
        assertEquals(Step.Wait, other.frame(ready, 1200))
        assertTrue(other.frame(ready, 9000) is Step.Stop)
    }

    @Test fun rateLimitWindowChangeAndMissingPostDoNotAct() {
        val f = LinkedPostEngagement(link, 0)
        assertEquals(Step.Scroll, f.frame(header + following, 100))
        assertEquals(Step.Wait, f.frame(header + following + meta + bar(), 1200, window = 9))
        assertTrue(f.frame(header, 1700, PopupType.RATE_LIMIT) is Step.Stop)
        assertTrue(LinkedPostEngagement(link, 0).frame(emptyList(), 16_000) is Step.Stop)
    }
}
