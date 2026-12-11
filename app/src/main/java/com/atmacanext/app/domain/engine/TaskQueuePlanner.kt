package com.atmacanext.app.domain.engine

import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.QueueItemStatus
import com.atmacanext.app.domain.model.QueueStatus
import com.atmacanext.app.domain.model.QueueTaskItem
import com.atmacanext.app.domain.model.ScheduledTask
import com.atmacanext.app.domain.model.TaskStatus
import com.atmacanext.app.domain.model.TaskType

object TaskQueuePlanner {
    internal fun skipVerifiedFollows(items: List<QueueTaskItem>, accountId: String, reason: String): List<QueueTaskItem> =
        items.map { item ->
            if (item.accountId == accountId && item.taskType == TaskType.VERIFIED_FOLLOW &&
                item.status in setOf(QueueItemStatus.PENDING, QueueItemStatus.RUNNING, QueueItemStatus.PAUSED))
                item.copy(status = QueueItemStatus.SKIPPED, note = reason)
            else item
        }

    const val MAX_ACCOUNTS = 10
    private val supportedTypes = setOf(
        TaskType.TEXT_TWEET,
        TaskType.IMAGE_TWEET,
        TaskType.FOLLOW,
        TaskType.ACCOUNT_FOLLOW,
        TaskType.PROFILE_FOLLOW,
        TaskType.LIKE,
        TaskType.RETWEET,
        TaskType.BOOKMARK,
        TaskType.QUOTE,
        TaskType.VERIFIED_FOLLOW,
        TaskType.UNFOLLOW,
        TaskType.UNFOLLOW_NON_FOLLOWERS,
        TaskType.QUOTER_FOLLOW,
        TaskType.ACCOUNT_ENGAGEMENT,
        TaskType.LINK_ENGAGEMENT,
    )

    /**
     * Account-major deterministic queue.
     * At most 10 active X accounts are accepted for one run.
     * Work for one account finishes before the next account starts.
     */
    fun build(accounts: List<Account>, tasks: List<ScheduledTask>): List<QueueTaskItem> {
        val activeAccounts = accounts
            .asSequence()
            .filter { it.active }
            .distinctBy { it.username.trim().lowercase() }
            .sortedWith(compareBy<Account> { it.id.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.id })
            .take(MAX_ACCOUNTS)
            .toList()

        val allowedIds = activeAccounts.mapTo(hashSetOf()) { it.id }

        val byAccount = tasks
            .asSequence()
            .filter { it.accountId in allowedIds }
            .filter { it.type in supportedTypes }
            .filter { it.status != TaskStatus.COMPLETED }
            .filter { it.progress < it.totalLimit }
            .groupBy { it.accountId }

        val ordered = buildList {
            activeAccounts.forEach { account ->
                byAccount[account.id]
                    .orEmpty()
                    .sortedWith(compareBy<ScheduledTask> { it.type.ordinal }.thenBy { it.id })
                    .forEach { task ->
                        add(
                            QueueTaskItem(
                                taskId = task.id,
                                accountId = task.accountId,
                                username = task.username,
                                taskType = task.type,
                                status = QueueItemStatus.PENDING,
                            )
                        )
                    }
            }
        }
        // Posts from every selected account finish before cross-account engagement begins.
        // All existing task types retain their account-major order.
        return ordered.filter { it.taskType != TaskType.ACCOUNT_ENGAGEMENT } +
            ordered.filter { it.taskType == TaskType.ACCOUNT_ENGAGEMENT }
    }

    fun nextRunnableIndex(items: List<QueueTaskItem>, afterIndex: Int): Int =
        ((afterIndex + 1) until items.size).firstOrNull { index ->
            items[index].status in setOf(QueueItemStatus.PENDING, QueueItemStatus.PAUSED)
        } ?: -1
}

/** A queue is never reported as fully successful while selected rows remain unfinished. */
object QueueResultPolicy {
    fun finalStatus(items: List<QueueTaskItem>): QueueStatus {
        val completed = items.count { it.status == QueueItemStatus.COMPLETED }
        val failed = items.count { it.status == QueueItemStatus.FAILED }
        val skipped = items.count { it.status == QueueItemStatus.SKIPPED }
        val unfinished = items.count {
            it.status in setOf(QueueItemStatus.PENDING, QueueItemStatus.PAUSED, QueueItemStatus.RUNNING)
        }
        return when {
            failed > 0 && completed == 0 -> QueueStatus.FAILED
            failed > 0 || skipped > 0 || unfinished > 0 -> QueueStatus.PARTIAL
            else -> QueueStatus.COMPLETED
        }
    }
}
