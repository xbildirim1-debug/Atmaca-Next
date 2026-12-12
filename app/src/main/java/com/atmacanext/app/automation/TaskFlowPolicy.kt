package com.atmacanext.app.automation

import com.atmacanext.app.domain.model.AutomationQueueState
import com.atmacanext.app.domain.model.QueueItemStatus
import com.atmacanext.app.domain.model.QueueStatus
import com.atmacanext.app.domain.model.TaskType

/** One deadline per accepted row, independent of the age of the verification stage. */
internal class AccountSwitchTransition {
    enum class Decision { READ, WAIT, CLOSE_ONCE, EXPIRED }

    private var selectedAt: Long? = null
    private var closeSent = false

    fun reset() { selectedAt = null; closeSent = false }
    fun selected(now: Long) { selectedAt = now; closeSent = false }

    fun decide(screen: XScreen, popup: PopupType, now: Long): Decision {
        val age = now - (selectedAt ?: return Decision.READ)
        if (popup == PopupType.UNKNOWN_DIALOG)
            return if (age in 0L until 4_500L) Decision.WAIT else Decision.EXPIRED
        if (popup != PopupType.NONE) return Decision.READ
        if (screen == XScreen.UNKNOWN && age in 0L until 600L) return Decision.WAIT
        if (screen != XScreen.ACCOUNT_SWITCHER) return Decision.READ
        if (age !in 0L until 4_500L) return Decision.EXPIRED
        if (age < 600L || closeSent) return Decision.WAIT
        closeSent = true
        return Decision.CLOSE_ONCE
    }
}

internal object TaskFlowPolicy {
    val publications = setOf(TaskType.TEXT_TWEET, TaskType.IMAGE_TWEET, TaskType.QUOTE)

    fun publicationConfirmed(previousNotice: Boolean, sentNotice: Boolean, freshOwnPost: Boolean): Boolean =
        freshOwnPost || sentNotice && !previousNotice


    private val profileUrl = Regex("""https?://(?:(?:www|mobile)[.])?(?:x|twitter)[.]com/([a-z0-9_]{1,15})/?(?:[?#].*)?""",
        RegexOption.IGNORE_CASE)
    fun profileHandle(url: String?): String? =
        profileUrl.matchEntire(url.orEmpty().trim())?.groupValues?.get(1)?.lowercase()

    fun profileButton(frame: List<NodeSnapshot>, handle: String): FollowButton {
        val profile = ProfileSurfaceEvidence.read(frame)?.takeIf { it.handle == handle } ?: return FollowButton.UNKNOWN
        val bottom = NavigationSurfaceEvidence.profileActionEnd(frame, frame[profile.followersIndex].bounds.top)
        val labels = frame.filterIndexed { index, node ->
            index != profile.followersIndex && index != profile.followingIndex && node.visible && node.bounds.bottom <= bottom
        }
            .flatMap { listOfNotNull(it.text, it.contentDescription) }
        val requested = labels.any { VerifiedFollowPolicy.matchesAction(it, XUiVocabulary.requestedActions) }
        val following = labels.any { VerifiedFollowPolicy.matchesAction(it, XUiVocabulary.followingActions) }
        val available = labels.any { VerifiedFollowPolicy.isPlainFollow(listOf(it)) }
        return when {
            listOf(requested, following, available).count { it } != 1 -> FollowButton.UNKNOWN
            requested -> FollowButton.REQUESTED
            following -> FollowButton.FOLLOWING
            else -> FollowButton.AVAILABLE
        }
    }

    fun multiAccount(queue: AutomationQueueState, taskId: String?): Boolean {
        val item = queue.currentItem ?: return false
        return queue.status == QueueStatus.RUNNING && item.taskId == taskId &&
            item.status in setOf(QueueItemStatus.RUNNING, QueueItemStatus.PENDING) &&
            queue.items.any { it.accountId != item.accountId }
    }

    fun readDelay(stage: XFlowStage, deadline: Long, now: Long): Long =
        if (stage == XFlowStage.WAIT_INTERVAL) 0L else (deadline - now).coerceIn(0L, 220L)

    fun needsRows(state: AutomationRuntimeState): Boolean = state.accountVerified && when (state.flowStage) {
        XFlowStage.PROCESS_VERIFIED_FOLLOW -> state.taskType == TaskType.VERIFIED_FOLLOW
        XFlowStage.PROCESS_UNFOLLOW, XFlowStage.SEEK_UNFOLLOW_DEPTH -> state.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS
        XFlowStage.PERFORM_LINK_ACTION -> state.taskType in setOf(TaskType.FOLLOW, TaskType.ACCOUNT_FOLLOW, TaskType.PROFILE_FOLLOW)
        else -> false
    }

    fun mayWaitForSheet(popup: PopupType, age: Long): Boolean =
        popup == PopupType.UNKNOWN_DIALOG && age in 0L until 1_500L

    fun resultWaitMs(age: Long): Long = (10_000L - age).coerceIn(0L, 300L)
}

/** Resume the existing queue without rebuilding it or clearing completed round markers. */
internal object QueueRecovery {
    enum class Move { NONE, ADVANCE, PREPARE, ACCEPT_RESULT }

    fun firstOpen(queue: AutomationQueueState): Int = queue.items.indexOfFirst {
        it.status == QueueItemStatus.PENDING || it.status == QueueItemStatus.RUNNING
    }

    fun decide(queue: AutomationQueueState, runtime: AutomationRuntimeState): Move {
        if (queue.items.size < 2 || queue.sessionId == null) return Move.NONE
        if (queue.status == QueueStatus.BETWEEN_TASKS && runtime.taskId != null && runtime.taskId == queue.currentItem?.taskId &&
            (runtime.discoveryReleased || runtime.flowStage == XFlowStage.WAIT_INTERVAL && runtime.status == RuntimeStatus.WAITING)
        ) return Move.ADVANCE
        if (runtime.status !in setOf(RuntimeStatus.IDLE, RuntimeStatus.COMPLETED, RuntimeStatus.FAILED)) return Move.NONE
        return when (queue.status) {
            QueueStatus.BETWEEN_TASKS -> Move.ADVANCE
            QueueStatus.COMPLETED, QueueStatus.PARTIAL, QueueStatus.FAILED ->
                if (firstOpen(queue) >= 0 && runtime.status == RuntimeStatus.IDLE) Move.PREPARE else Move.NONE
            QueueStatus.PREPARING, QueueStatus.RUNNING -> {
                val row = queue.currentItem ?: return Move.NONE
                when {
                    row.status !in setOf(QueueItemStatus.PENDING, QueueItemStatus.RUNNING) -> Move.NONE
                    queue.status == QueueStatus.RUNNING && runtime.taskId == row.taskId &&
                        runtime.status != RuntimeStatus.IDLE -> Move.ACCEPT_RESULT
                    runtime.status == RuntimeStatus.IDLE -> Move.PREPARE
                    else -> Move.NONE
                }
            }
            else -> Move.NONE
        }
    }
}
