package com.atmacanext.app.automation

import android.graphics.Rect
import com.atmacanext.app.automation.AccountSwitchTransition.Decision
import com.atmacanext.app.automation.QueueRecovery.Move
import com.atmacanext.app.domain.engine.QueueResultPolicy
import com.atmacanext.app.domain.engine.TaskQueuePlanner
import com.atmacanext.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class TaskFlow28_39Test {
    private val accounts = (1..10).map { Account("$it", "@u$it", "u$it", "", "", "", 100, AccountAccent.BLUE) }
    private val runtime = AutomationRuntimeState()
    private fun batch(type: TaskType = TaskType.VERIFIED_FOLLOW): AutomationQueueState {
        val tasks = accounts.map { ScheduledTask("t${it.id}", it.id, it.username, type = type) }
        return AutomationQueueState(sessionId = "batch", status = QueueStatus.RUNNING,
            items = TaskQueuePlanner.build(accounts, tasks), currentIndex = 0)
    }

    @Test fun noReopeningSkippedRowsForAllFifteenTaskTypes() {
        val supported = TaskType.entries.map(::batch).filter { it.items.isNotEmpty() }
        assertEquals(15, supported.size)
        for (initial in supported) {
            var rows = initial.items
            assertEquals(10, rows.size)
            for (i in rows.indices) {
                assertEquals(i, TaskQueuePlanner.nextRunnableIndex(rows, i - 1))
                val selected = initial.copy(items = rows, currentIndex = i)
                assertTrue(TaskFlowPolicy.multiAccount(selected, rows[i].taskId))
                rows = if (i == 3) TaskQueuePlanner.skipTask(rows, rows[i].taskId, "engelli")
                    else rows.mapIndexed { n, r -> if (n == i) r.copy(status = QueueItemStatus.COMPLETED) else r }
                if (i == 3) {
                    assertEquals(4, QueueRecovery.firstOpen(selected.copy(items = rows)))
                    assertEquals(Move.ADVANCE, QueueRecovery.decide(selected.copy(status = QueueStatus.BETWEEN_TASKS, items = rows), runtime))
                }
            }
            assertEquals(9, rows.count { it.status == QueueItemStatus.COMPLETED })
            assertEquals(QueueStatus.PARTIAL, QueueResultPolicy.finalStatus(rows))
            assertEquals(Move.NONE, QueueRecovery.decide(initial.copy(status = QueueStatus.PARTIAL, items = rows), runtime))
        }
    }

    @Test fun recoveryPreservesFailedSkippedAndDeferredRows() {
        val q = batch()
        val states = listOf(QueueItemStatus.COMPLETED, QueueItemStatus.SKIPPED, QueueItemStatus.FAILED, QueueItemStatus.PAUSED)
        val interrupted = q.copy(status = QueueStatus.PARTIAL, items = q.items.mapIndexed { i, r ->
            r.copy(status = states.getOrNull(i) ?: QueueItemStatus.PENDING)
        })
        assertEquals(4, QueueRecovery.firstOpen(interrupted))
        assertEquals(Move.PREPARE, QueueRecovery.decide(interrupted, runtime))
        assertEquals(Move.NONE, QueueRecovery.decide(interrupted.copy(items = interrupted.items.take(4)), runtime))
    }

    @Test fun stopPauseAndScheduledWaitHavePriorityOverRecovery() {
        for (status in listOf(QueueStatus.PAUSED, QueueStatus.STOPPED, QueueStatus.WAITING_INTERVAL, QueueStatus.IDLE)) {
            val q = batch().copy(status = status)
            assertEquals(Move.NONE, QueueRecovery.decide(q, runtime))
            assertFalse(TaskFlowPolicy.multiAccount(q, "t1"))
        }
    }

    @Test fun liveTaskAndPendingResultNeverGetRestartedByQueueGuard() {
        val q = batch()
        for (status in listOf(RuntimeStatus.VERIFYING, RuntimeStatus.NAVIGATING, RuntimeStatus.PAUSED, RuntimeStatus.RUNNING)) {
            assertEquals(Move.NONE, QueueRecovery.decide(q, runtime.copy(taskId = "t1", status = status)))
        }
        assertEquals(Move.ACCEPT_RESULT, QueueRecovery.decide(q, runtime.copy(taskId = "t1", status = RuntimeStatus.FAILED)))
        assertEquals(Move.NONE, QueueRecovery.decide(q, runtime.copy(taskId = "old", status = RuntimeStatus.COMPLETED)))
        assertEquals(Move.PREPARE, QueueRecovery.decide(q, runtime))
    }

    @Test fun onlyCurrentTaskInMultiAccountBatchCanBeReleased() {
        val q = batch()
        assertFalse(TaskFlowPolicy.multiAccount(q, "t2"))
        assertFalse(TaskFlowPolicy.multiAccount(q.copy(items = q.items.map { it.copy(accountId = "1") }), "t1"))
        assertFalse(TaskFlowPolicy.multiAccount(q.copy(items = TaskQueuePlanner.skipTask(q.items, "t1", "test")), "t1"))
        assertFalse(TaskFlowPolicy.multiAccount(q.copy(currentIndex = -1), "t1"))
    }

    @Test fun selectedAccountCanPassThroughTransientDialogWithoutDismissal() {
        val t = AccountSwitchTransition()
        fun dialog(at: Long) = t.decide(XScreen.DIALOG, PopupType.UNKNOWN_DIALOG, at)
        assertEquals(Decision.READ, dialog(99_000))
        t.selected(100_000)
        assertEquals(Decision.WAIT, dialog(101_662))
        assertEquals(Decision.READ, t.decide(XScreen.HOME, PopupType.NONE, 103_211))
        assertEquals(Decision.EXPIRED, dialog(104_500))
        t.reset()
        assertEquals(Decision.READ, dialog(104_501))
    }

    @Test fun persistentSwitcherMayCloseOnceAndCannotRestartItsTimer() {
        val t = AccountSwitchTransition()
        t.selected(0)
        val readings = (0L..5_000L step 20L).map { t.decide(XScreen.ACCOUNT_SWITCHER, PopupType.NONE, it) }
        assertTrue(readings.take(30).all { it == Decision.WAIT })
        assertEquals(1, readings.count { it == Decision.CLOSE_ONCE })
        assertEquals(Decision.EXPIRED, readings.last())
        t.selected(8_000)
        assertEquals(Decision.WAIT, t.decide(XScreen.UNKNOWN, PopupType.NONE, 8_080))
        assertEquals(Decision.READ, t.decide(XScreen.ACCOUNT_DRAWER, PopupType.NONE, 8_090))
    }

    @Test fun noDialogGraceForLimitOrPermissions() {
        val t = AccountSwitchTransition()
        t.selected(0)
        for (p in listOf(PopupType.RATE_LIMIT, PopupType.PERMISSION_PROMPT, PopupType.ACTION_CONFIRMATION)) {
            assertEquals(Decision.READ, t.decide(XScreen.DIALOG, p, 80))
            assertFalse(TaskFlowPolicy.mayWaitForSheet(p, 80))
        }
        assertTrue(TaskFlowPolicy.mayWaitForSheet(PopupType.UNKNOWN_DIALOG, 100))
        assertFalse(TaskFlowPolicy.mayWaitForSheet(PopupType.UNKNOWN_DIALOG, 1_500))
    }

    @Test fun firstFreshReadingIsNotDelayedAfterTheActionGap() {
        for (stage in XFlowStage.entries) {
            assertEquals(0L, TaskFlowPolicy.readDelay(stage, 10_000, 10_000))
            if (stage == XFlowStage.WAIT_INTERVAL) assertEquals(0L, TaskFlowPolicy.readDelay(stage, 10_000, 500))
            else {
                assertEquals(220L, TaskFlowPolicy.readDelay(stage, 10_000, 500))
                assertEquals(23L, TaskFlowPolicy.readDelay(stage, 10_000, 9_977))
            }
        }
    }

    @Test fun loadingCannotKeepExtendingTheResultDeadline() {
        assertEquals(300L, TaskFlowPolicy.resultWaitMs(1_800))
        assertEquals(15L, TaskFlowPolicy.resultWaitMs(9_985))
        assertEquals(0L, TaskFlowPolicy.resultWaitMs(10_000))
        assertEquals(0L, TaskFlowPolicy.resultWaitMs(30_000))
    }

    @Test fun actionProgressResetsWatchdogButRepeatedMessagesDoNot() {
        val q = runtime.copy(flowStage = XFlowStage.ENGAGE_PEER_POST, taskId = "t1", status = RuntimeStatus.VERIFYING)
        assertEquals(AutomationStallPolicy.signature(q), AutomationStallPolicy.signature(q.copy(message = "okunuyor", lastActionAt = 12)))
        assertNotEquals(AutomationStallPolicy.signature(q), AutomationStallPolicy.signature(q.copy(actionProgress = 1)))
    }

    @Test fun structuralFrameIsOnlyBuiltOnApplicableListsAfterVerification() {
        for ((task, stage) in listOf(TaskType.FOLLOW to XFlowStage.PERFORM_LINK_ACTION,
                TaskType.ACCOUNT_FOLLOW to XFlowStage.PERFORM_LINK_ACTION, TaskType.PROFILE_FOLLOW to XFlowStage.PERFORM_LINK_ACTION,
                TaskType.VERIFIED_FOLLOW to XFlowStage.PROCESS_VERIFIED_FOLLOW,
                TaskType.UNFOLLOW_NON_FOLLOWERS to XFlowStage.PROCESS_UNFOLLOW)) {
            val state = runtime.copy(taskType = task, flowStage = stage)
            assertFalse(TaskFlowPolicy.needsRows(state))
            assertTrue(TaskFlowPolicy.needsRows(state.copy(accountVerified = true)))
        }
        assertFalse(TaskFlowPolicy.needsRows(runtime.copy(taskType = TaskType.LINK_ENGAGEMENT, accountVerified = true,
            flowStage = XFlowStage.PERFORM_LINK_ACTION)))
    }

    @Test fun directFollowRejectsLookalikePathsAndPostLinks() {
        assertEquals("example", TaskFlowPolicy.profileHandle("https://x.com/Example/?s=1"))
        assertEquals("example", TaskFlowPolicy.profileHandle("https://mobile.twitter.com/Example"))
        assertNull(TaskFlowPolicy.profileHandle("https://x.com.fake/example"))
        assertNull(TaskFlowPolicy.profileHandle("https://x.com/example/status/123"))
        assertNull(TaskFlowPolicy.profileHandle("https://x.com/i/lists/1234"))
    }

    @Test fun followButtonIsBoundToTheExpectedHeader() {
        fun n(t: String, x: Int, y: Int) = NodeSnapshot(t, null, null, "TextView", true, true,
            Rect().apply { left = x; right = x + 120; top = y; bottom = y + 25 })
        val profile = listOf(n("@source", 10, 100), n("3.201 Takip ediliyor", 10, 300), n("81,2 B Takipçi", 250, 300),
            n("Takip et", 180, 490))
        assertEquals(FollowButton.UNKNOWN, TaskFlowPolicy.profileButton(profile, "source"))
        val row = profile + n("Takip et", 230, 140)
        assertEquals(FollowButton.UNKNOWN, TaskFlowPolicy.profileButton(row, "other"))
        assertEquals(FollowButton.AVAILABLE, TaskFlowPolicy.profileButton(row, "source"))
        assertEquals(FollowButton.UNKNOWN, TaskFlowPolicy.profileButton(row + n("Following", 200, 120), "source"))
        assertEquals(FollowButton.REQUESTED, TaskFlowPolicy.profileButton(profile + n("Beklemede", 230, 120), "source"))
    }

    @Test fun counterLabelsAreNeverFollowButtons() {
        fun n(t: String, x: Int, y: Int) = NodeSnapshot(t, null, null, "TextView", true, true,
            Rect().apply { left = x; right = x + 120; top = y; bottom = y + 25 })
        val frame = listOf(n("@user", 10, 50), n("213", 10, 300), n("Following", 135, 300),
            n("105 Followers", 300, 300), n("Posts", 10, 400))
        assertNotNull(ProfileSurfaceEvidence.read(frame))
        assertEquals(FollowButton.UNKNOWN, TaskFlowPolicy.profileButton(frame, "user"))
        assertEquals(FollowButton.AVAILABLE, TaskFlowPolicy.profileButton(frame + n("Follow", 260, 90), "user"))
    }

    @Test fun recoveryOnlyAdvancesReleasedOrDeferredWorkInTheSameBatch() {
        val q = batch().copy(status = QueueStatus.BETWEEN_TASKS)
        val released = runtime.copy(taskId = "t1", status = RuntimeStatus.PAUSED, discoveryReleased = true)
        val deferred = runtime.copy(taskId = "t1", status = RuntimeStatus.WAITING, flowStage = XFlowStage.WAIT_INTERVAL)
        for (r in listOf(released, deferred)) {
            assertEquals(Move.ADVANCE, QueueRecovery.decide(q, r))
            assertEquals(Move.NONE, QueueRecovery.decide(q.copy(status = QueueStatus.PAUSED), r))
            assertEquals(Move.NONE, QueueRecovery.decide(q, r.copy(taskId = "other")))
        }
        assertEquals(Move.NONE, QueueRecovery.decide(q, released.copy(discoveryReleased = false)))
        assertEquals(Move.NONE, QueueRecovery.decide(q, deferred.copy(flowStage = XFlowStage.VERIFY_ACCOUNT)))
    }

    @Test fun pilotRespectsLimitsAndUnconfirmedResults() {
        val pilot = com.atmacanext.app.ai.PilotDuty
        for (reason in listOf("X işlem limiti gösterdi", "Günlük takip limiti doldu", "İşlem sınırına ulaşıldı",
                "Takip sonucu doğrulanamadı", "Sonuç doğrulanamadı", "Güvenli otomatik karar verilemedi",
                "Tekrar tıklanmadı")) assertFalse(reason, pilot.shouldAutoResume(reason, runtime))
        assertFalse(pilot.shouldAutoResume("Hesap geçişi", runtime.copy(discoveryReleased = true)))
        assertFalse(pilot.shouldAutoResume("Hesap geçişi", runtime.copy(accountTaskBlocked = true)))
        assertTrue(pilot.shouldAutoResume("Liste geç yükleniyor", runtime))
    }

    @Test fun missingUnfollowConfirmationHasAHardEndEvenOnChangingRows() {
        val policy = UnfollowRecoveryPolicy
        assertEquals(UnfollowRecoveryPolicy.Next.READ, policy.unconfirmed(false, false, 11_999, 0))
        assertEquals(UnfollowRecoveryPolicy.Next.RESTART, policy.unconfirmed(false, true, 10_000, 1_000))
        for ((follow, following) in listOf(false to false, true to true, true to false, false to true)) {
            assertEquals(UnfollowRecoveryPolicy.Next.REVIEW, policy.unconfirmed(follow, following, 12_000, 980))
        }
    }

    @Test fun pendingResultOverridesGenericRecoveryMessageForEveryTask() {
        for (type in TaskType.entries) {
            val paused = runtime.copy(taskType = type, status = RuntimeStatus.PAUSED, resultNeedsReview = true)
            assertFalse(com.atmacanext.app.ai.PilotDuty.shouldAutoResume("Ekran yeniden okunacak", paused))
        }
    }

    @Test fun shortReversionAndUnrelatedRowDoNotStopFollowTask() {
        val guard = VerifiedFollowHealth()
        fun read(id: String, b: FollowButton, at: Long) = guard.check(mapOf(id to b), emptySet(), at)
        assertFalse(read("same", FollowButton.FOLLOWING, 10))
        assertTrue(read("same", FollowButton.AVAILABLE, 20))
        assertNull(guard.confirmedReversion)
        assertFalse(read("other", FollowButton.AVAILABLE, 590))
        assertTrue(read("same", FollowButton.AVAILABLE, 600))
        assertTrue(read("same", FollowButton.AVAILABLE, 1099))
        assertNull(guard.confirmedReversion)
        assertTrue(read("same", FollowButton.AVAILABLE, 1100))
        assertEquals("same", guard.confirmedReversion)
    }

    @Test fun returningHomeAndOldNoticesDoNotConfirmPublication() {
        assertEquals(setOf(TaskType.TEXT_TWEET, TaskType.IMAGE_TWEET, TaskType.QUOTE), TaskFlowPolicy.publications)
        assertFalse(TaskFlowPolicy.publicationConfirmed(false, false, false))
        assertFalse(TaskFlowPolicy.publicationConfirmed(true, true, false))
        assertTrue(TaskFlowPolicy.publicationConfirmed(false, true, false))
        assertTrue(TaskFlowPolicy.publicationConfirmed(true, false, true))
    }
}
