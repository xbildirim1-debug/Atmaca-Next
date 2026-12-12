package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.LinkedPostEngagement.Step
import com.atmacanext.app.automation.LinkedPostSearch.Action
import com.atmacanext.app.domain.engine.QueueResultPolicy
import com.atmacanext.app.domain.engine.TaskQueuePlanner
import com.atmacanext.app.domain.model.*
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = android.app.Application::class)
class LinkedPostBatch28_38Test {
    private val previousZone = TimeZone.getDefault()
    @Before fun deviceZone() { TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul")) }
    @After fun restoreZone() { TimeZone.setDefault(previousZone) }

    private val link = PostLink("notifnews1", "2131601904090161318")
    private fun n(text: String, x: Int, y: Int, w: Int, h: Int = 32, id: String? = null) =
        NodeSnapshot(text, null, id, "TextView", true, true, Rect(x, y, x + w, y + h))
    private val root = n("", 0, 0, 691, 1536).copy(clickable = false)
    private val home = listOf(root, n("Sana özel", 0, 140, 180), n("Takip edilenler", 320, 140, 270),
        n("Ara", 165, 1390, 80, 48))
    private val field = n(LinkedPostSearch(link).query, 96, 90, 520, 50, "search_src_text").copy(editable = true)
    private fun results(inset: Int = 134) = listOf(root, field, n("Popüler", 30, 199, 110),
        n("En son", 245, 199, 100).copy(selected = true),
        n("Notif News @NotifNews1 · 50 dk", 113, 279, 455, 30),
        n("Serbia: huge explosions light up the night at the plant outside Belgrade", 113, 314, 551, 166, "tweet_text"),
        n("Mario Nawfal @MarioNawfal · 1 sa", inset, 520, 495),
        n("Several explosions have been reported in Barič", inset, 569, 504, 164, "tweet_text"),
        n("Video", 134, 765, 319, 510, "video_player"))
    private val base = listOf(root, n("07:07 · 12 Ara 26 · 742 Görüntüleme", 20, 1150, 530, 40),
        n("Yanıtını gönder", 20, 1450, 630, 66).copy(editable = true))
    private fun toolbar(vararg selected: Int) = base +
        listOf("Yanıtla", "Yeniden gönder", "Beğen", "Kaydet", "Paylaş").mapIndexed { i, label ->
            n(label, 20 + i * 130, 1220, 90, 40, LinkedToolbarIcons.ROW_ID).copy(selected = i in selected)
        }
    private fun opened(cards: List<NodeSnapshot> = results(), account: String = "actor"): LinkedPostEngagement {
        val flow = LinkedPostEngagement(link, account, 0)
        assertEquals(Step.Wait, flow.readFrame(home, XScreen.HOME, PopupType.NONE, 7, 100))
        assertEquals(Step.Search(3, Action.TAB), flow.readFrame(home, XScreen.HOME, PopupType.NONE, 7, 500))
        flow.searchActionResult(Action.TAB, true, 500)
        assertEquals(Step.Search(1, Action.SUBMIT), flow.readFrame(listOf(root, field), XScreen.UNKNOWN, PopupType.NONE, 7, 700))
        flow.searchActionResult(Action.SUBMIT, true, 700)
        assertEquals(Step.OpenCard(5), flow.readFrame(cards, XScreen.HOME, PopupType.NONE, 7, 1300))
        return flow
    }
    private fun LinkedPostEngagement.detail(nodes: List<NodeSnapshot>, now: Long, waiting: Boolean = false) =
        readFrame(nodes, XScreen.TWEET_DETAIL, PopupType.NONE, 7, now, waiting)

    @Test fun quoteIsNotASecondResultAndCannotBeOpenedAsTheTarget() {
        val card = requireNotNull(LinkedFeedCard.find(results(), link, true))
        assertTrue(card.primaryWithQuote)
        assertFalse(card.soleSearchResult)
        assertNull(LinkedFeedCard.find(results(), PostLink("marionawfal", link.id), true))
        val separate = results() + n("Paylaş", 560, 482, 60)
        assertFalse(requireNotNull(LinkedFeedCard.find(separate, link, true)).primaryWithQuote)
    }

    @Test fun eachAcceptedTapNeedsANewPositiveObservationBeforeAdvancing() {
        val flow = opened()
        assertEquals(Step.Wait, flow.detail(base, 1900, waiting = true))
        assertEquals(Step.Tap(6, "Kaydet"), flow.detail(toolbar(), 2100))
        assertEquals(Step.Wait, flow.detail(toolbar(), 2500))
        assertEquals(Step.Tap(5, "Beğen"), flow.detail(toolbar(3), 2800))
        assertEquals(Step.Wait, flow.detail(toolbar(3), 3100))
        assertEquals(Step.Tap(4, "Yeniden gönder menüsü"), flow.detail(toolbar(3, 2), 3400))
        val menu = listOf(n("Yeniden gönder", 90, 1100, 420, 55), n("Alıntı", 90, 1170, 420, 55))
        assertEquals(Step.Tap(0, "Yeniden gönder onayı"), flow.readFrame(menu, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, 8, 3700))
        assertEquals(Step.Wait, flow.readFrame(menu, XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, 8, 3900))
        assertEquals(Step.Done, flow.detail(toolbar(3, 2, 1), 4100))
    }

    @Test fun aRetryNeedsTheSameWindowQueryAndBodyAndIsBounded() {
        val flow = opened()
        fun read(t: Long, items: List<NodeSnapshot> = results(), window: Int = 7) =
            flow.readFrame(items, XScreen.HOME, PopupType.NONE, window, t)
        assertEquals(Step.Wait, read(2800))
        assertEquals(Step.Wait, read(2900, window = 8))
        assertEquals(Step.Wait, read(3200, results().mapIndexed { i, n -> if (i == 1) n.copy(text = "other") else n }))
        assertEquals(Step.Wait, read(3500, results().mapIndexed { i, n -> if (i == 5) n.copy(text = n.text + " changed") else n }))
        assertEquals(Step.OpenCard(5, retry = true), read(3800))
        assertEquals(Step.Wait, read(5800))
        assertTrue((read(7300) as Step.Stop).unavailable)
    }

    @Test fun slowDetailIsStillInspectedBeforeRejectingTheCard() {
        assertEquals(Step.Done, opened().detail(toolbar(1, 2, 3), 14900))
    }

    @Test fun wrongTimeAuthorOrReplyDoNotAuthorizeAnInteraction() {
        val wrongTime = toolbar().mapIndexed { i, n -> if (i == 1) n.copy(text = "07:06 · 12 Ara 26") else n }
        assertTrue(opened().detail(wrongTime, 1900) is Step.Stop)
        assertTrue(opened().detail(toolbar() + n("@other", 30, 165, 250), 1900) is Step.Stop)
        assertFalse(opened().detail(toolbar() + n("Alakalı", 12, 600, 120), 1900) is Step.Tap)
        assertFalse(opened().detail(toolbar() + n("A different caption entirely", 5, 150, 500, 90, "tweet_text"), 1900) is Step.Tap)
    }

    @Test fun tenAccountsAndOneUnresolvedPostFinishInOrderWithPartialStatus() {
        var items = (1..10).map { QueueTaskItem("t$it", "a$it", "actor$it", TaskType.LINK_ENGAGEMENT) }
        var previous = -1
        repeat(10) { turn ->
            val i = TaskQueuePlanner.nextRunnableIndex(items, previous)
            assertEquals(turn, i)
            previous = i
            val item = items[i]
            val flow = opened(if (i == 5) results(113) else results(), item.username)
            if (i == 5) {
                assertEquals(Step.Wait, flow.detail(toolbar(), 2000))
                assertEquals(Step.Wait, flow.detail(base, 3400, waiting = true))
                val stop = flow.detail(toolbar(), 4400) as Step.Stop
                val queue = AutomationQueueState(status = QueueStatus.RUNNING, items = items, currentIndex = i)
                fun skip(q: AutomationQueueState = queue, id: String = item.taskId,
                         popup: PopupType = PopupType.NONE, pending: Boolean = false) =
                    stop.skipInBatch(q, id, popup, XScreen.TWEET_DETAIL, pending)
                assertTrue(skip())
                assertFalse(skip(queue.copy(items = listOf(item), currentIndex = 0)))
                assertFalse(skip(queue.copy(status = QueueStatus.STOPPED)))
                assertFalse(skip(id = "old"))
                assertFalse(skip(pending = true))
                assertFalse(skip(popup = PopupType.RATE_LIMIT))
                items = TaskQueuePlanner.skipTask(items, item.taskId, stop.reason)
            } else {
                assertEquals(Step.Done, flow.detail(toolbar(1, 2, 3), 2000))
                items = items.map { if (it == item) it.copy(status = QueueItemStatus.COMPLETED) else it }
            }
        }
        assertEquals(-1, TaskQueuePlanner.nextRunnableIndex(items, previous))
        assertEquals(9, items.count { it.status == QueueItemStatus.COMPLETED })
        assertEquals("a6", items.single { it.status == QueueItemStatus.SKIPPED }.accountId)
        assertEquals(QueueStatus.PARTIAL, QueueResultPolicy.finalStatus(items))
    }

    @Test fun pendingActionCannotBecomeASkippedOrCompletedTask() {
        val flow = opened()
        assertTrue(flow.detail(toolbar(), 2000) is Step.Tap)
        assertFalse((flow.detail(toolbar(), 10100) as Step.Stop).unavailable)
    }

    @Test fun acceptedWriteWaitsForItsEditorAndNeverRewritesWhileSubmitting() {
        val lookup = LinkedPostSearch(link)
        val blank = listOf(root, field.copy(text = ""))
        assertEquals(Step.Search(1, Action.WRITE), lookup.read(blank, XScreen.UNKNOWN, 0))
        lookup.accepted(Action.WRITE, true, 10)
        assertEquals(Step.Wait, lookup.read(blank, XScreen.UNKNOWN, 2000))
        assertEquals(Step.Search(1, Action.SUBMIT), lookup.read(listOf(root, field), XScreen.UNKNOWN, 2200))
        lookup.accepted(Action.SUBMIT, true, 2200)
        assertEquals(Step.Wait, lookup.read(blank, XScreen.UNKNOWN, 3000))
    }

    @Test fun passiveRereadsDoNotMoveTheWatchdogButRealStepsDo() {
        val state = AutomationRuntimeState(taskId = "t", flowStage = XFlowStage.OPEN_TARGET_LINK)
        val start = AutomationStallPolicy.signature(state)
        assertEquals(start, AutomationStallPolicy.signature(state.copy(message = "bekle")))
        assertNotEquals(start, AutomationStallPolicy.signature(state.copy(linkProgress = 1)))
    }
}
