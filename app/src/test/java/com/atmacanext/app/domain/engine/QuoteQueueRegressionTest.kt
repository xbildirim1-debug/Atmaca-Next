package com.atmacanext.app.domain.engine

import com.atmacanext.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class QuoteQueueRegressionTest {
    private fun account(id: String) = Account(id, "@hesap" + id, "Hesap", "0", "0", "0", 100, AccountAccent.BLUE)
    @Test fun legacyQuoteTasksDoNotStartOnEitherAccount() {
        val tasks = (1..2).map { i -> ScheduledTask("q" + i, i.toString(), "@hesap" + i,
            type = TaskType.COMMENT_QUOTE_TARGETS, limit = 1, quoteTargets = "hedef\nhedef2", contentText = "Yorum") }
        val queue = TaskQueuePlanner.build(listOf(account("1"), account("2")), tasks)
        assertTrue(queue.isEmpty())
        assertEquals(-1, TaskQueuePlanner.nextRunnableIndex(queue, -1))
    }
    @Test fun partiallyCompletedRetiredTaskDoesNotResume() {
        val task = ScheduledTask("q", "1", "@hesap1", type = TaskType.COMMENT_QUOTE_TARGETS,
            limit = 1, progress = 1, quoteTargets = "hedef\nhedef2", contentText = "Yorum")
        assertEquals(0, TaskQueuePlanner.build(listOf(account("1")), listOf(task)).size)
    }
}
