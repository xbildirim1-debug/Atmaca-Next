package com.atmacanext.app.automation

import com.atmacanext.app.domain.engine.BatchCyclePolicy
import com.atmacanext.app.domain.engine.TaskQueuePlanner
import com.atmacanext.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class VerifiedFollowHealth27_74Test {
    @Test fun onlyTheBlockedTaskIsSkippedAcrossAccountsAndTaskTypes() {
        val active = QueueTaskItem("vf", "a", "@one", TaskType.VERIFIED_FOLLOW, QueueItemStatus.RUNNING)
        val items = listOf(active, active.copy(taskId = "nextCycle", status = QueueItemStatus.PAUSED),
            active.copy(taskId = "tweet", taskType = TaskType.TEXT_TWEET, status = QueueItemStatus.PENDING),
            active.copy(taskId = "other", accountId = "b", username = "@two", status = QueueItemStatus.PENDING),
            active.copy(taskId = "past", status = QueueItemStatus.COMPLETED))
        for (type in TaskType.entries) {
            val queue = items.mapIndexed { i, item -> if (i == 0) item.copy(taskType = type) else item }
            val after = TaskQueuePlanner.skipTask(queue, "vf", "Hesap bu görevi yapamıyor")
            assertEquals(QueueItemStatus.SKIPPED, after.first().status)
            assertEquals(queue.drop(1), after.drop(1))
            assertTrue(BatchCyclePolicy.nextRoundIndices(after, setOf("vf")).isEmpty())
            assertEquals(1, TaskQueuePlanner.nextRunnableIndex(after, 0))
        }
    }

    @Test fun confirmedHistoryCanDetectADelayedReturnAfterLeavingTheList() {
        val guard = VerifiedFollowHealth()
        val history = setOf("one")
        assertFalse(guard.check(emptyMap(), history, 100))
        assertFalse(guard.check(mapOf("other" to FollowButton.AVAILABLE), history, 200))
        val visible = mapOf("one" to FollowButton.AVAILABLE)
        assertTrue(guard.check(visible, history, 5000))
        assertNull(guard.confirmedReversion)
        assertTrue(guard.check(visible, history, 5500))
        assertEquals("one", guard.confirmedReversion)
    }

    @Test fun requestedUnknownAndSingleStaleFrameDoNotTriggerAnAlert() {
        val guard = VerifiedFollowHealth()
        val known = setOf("one")
        for ((i, button) in listOf(FollowButton.REQUESTED, FollowButton.AVAILABLE, FollowButton.FOLLOWING,
                FollowButton.AVAILABLE, FollowButton.UNKNOWN).withIndex()) {
            guard.check(mapOf("one" to button), known, i * 1000L)
            assertNull(guard.confirmedReversion)
        }
    }
}
