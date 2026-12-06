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
class LinkedPostIdentity27_86Test {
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

    @Test fun recordedTruncatedResultAndSplitDetailCaptionGoStraightToBookmark() {
        assertEquals(Step.OpenCard(5), search())
        val page = header + body + row
        assertEquals(Step.Tap(page.lastIndex - 2, "Kaydet"), read(page, 9100))
        assertEquals(Step.Wait, read(page, 9600))
        val saved = page.map { if (it.text == "Kaydet") it.copy(selected = true) else it }
        assertEquals(Step.Wait, read(saved, 10100))
        assertEquals(Step.Tap(saved.lastIndex - 3, "Beğen"), read(saved, 10600))
        val liked = saved.map { if (it.text == "Beğen") it.copy(selected = true) else it }
        assertEquals(Step.Wait, read(liked, 11100))
        assertEquals(Step.Tap(liked.lastIndex - 4, "Yeniden gönder menüsü"), read(liked, 11600))
        val menu = listOf(n("Yeniden gönder", 800), n("Alıntı", 860))
        assertEquals(Step.Tap(0, "Yeniden gönder onayı"), read(menu, 12100, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG))
        val reposted = liked.map { if (it.text == "Yeniden gönder") it.copy(selected = true) else it }
        assertEquals(Step.Done, read(reposted, 12600))
    }

    @Test fun titlelessDetailWithUntaggedSplitCaptionKeepsTheFullAuthor() {
        search()
        val page = header.filterNot { it.text == "Gönderi" } + body.map { it.copy(viewId = null) } + row
        assertEquals(Step.Tap(page.lastIndex - 2, "Kaydet"), read(page, 9100))
    }

    @Test fun tallVideoWithProvenIdentityScrollsOnlyUntilTheMainButtonsAppear() {
        assertEquals(Step.OpenCard(5), search())
        assertEquals(Step.Scroll, read(header + body + n("Video", 280, id = "video_player"), 9100))
        val page = row.toMutableList().apply { this[0] = n("23:49 · 05 Ara 26", 715) }
        assertEquals(Step.Tap(3, "Kaydet"), read(page, 10000))
    }

    @Test fun lateHeaderAndCaptionCanArriveWithoutScrollingAway() {
        assertEquals(Step.OpenCard(5), search())
        assertEquals(Step.Wait, read(listOf(root, n("Gönderi", 20)), 9100))
        assertEquals(Step.Tap(header.size + body.size + 3, "Kaydet"), read(header + body + row, 9400))
    }

    @Test fun anotherAuthorsDetailCannotUseTheCapturedCaption() {
        search()
        val other = header.toMutableList().apply { this[2] = n("@sabriyanlis", 100) }
        assertTrue(read(other + body + row, 9100) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun identicalCaptionBelowReplyBoundaryNeverVerifiesTheMainPost() {
        search()
        val page = header + n("Farklı ana gönderi metni", 170, id = "tweet_text") +
            n("Alakalı", 203) + n(caption, 260, id = "tweet_text") + row
        assertEquals(Step.Wait, read(page, 9100))
        assertTrue(read(page, 12000) is Step.Stop)
        assertFalse(flow.reachedPost)
    }

    @Test fun twoDistinctResultsForTheSameAuthorAreAmbiguous() {
        assertEquals(Step.Wait, search(card + n("@sabriamcaparodi · 2 sa", 610) + n(caption, 672, id = "tweet_text")))
        assertFalse(flow.reachedPost)
    }

    @Test fun aShareOrRecipientSheetHasNoActionEvenWithAMatchingUrl() {
        search()
        val sheet = listOf(n(link.url, 250, id = "content_preview_url"), n("Gönder", 810), n("Bağlantıyı kopyala", 880))
        assertEquals(Step.Wait, read(sheet, 9100, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG))
        assertFalse(flow.reachedPost)
    }

    @Test fun shareWithConflictingActionMetadataIsNeverSelectedAsBookmark() {
        val mixed = listOf(n("Kaydet", 775, id = "toolbar_share"), n("Beğen", 775, 160),
            n("Yeniden gönder", 775, 280), n("Paylaş", 775, 410, "bookmark"))
        assertNull(TweetEngagementEvidence.control(mixed, TweetEngagementEvidence.Action.BOOKMARK))
    }
}
