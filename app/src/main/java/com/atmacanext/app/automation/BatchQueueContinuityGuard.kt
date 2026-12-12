package com.atmacanext.app.automation

import com.atmacanext.app.data.repository.AtmacaRepository
import com.atmacanext.app.domain.model.QueueStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

/**
 * Protects unattended multi-item queue continuity.
 *
 * The runtime watchdog only sees a task while an AutomationController session exists.
 * The hand-off after one queue item completes belongs to TaskOrchestrator; if that
 * transition is lost, there may be no live runtime left for the runtime watchdog.
 * The guard can only resume that same queue. It never stops and rebuilds the batch.
 */
class BatchQueueContinuityGuard(
    private val repository: AtmacaRepository,
    private val orchestrator: TaskOrchestrator,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            var previous = ""
            var since = 0L
            var attempts = 0
            while (true) {
                val queue = orchestrator.state.value
                val runtime = AutomationController.state.value
                val move = QueueRecovery.decide(queue, runtime)
                if (move == QueueRecovery.Move.NONE) {
                    previous = ""
                    attempts = 0
                    if (!queue.isActive || queue.items.size < 2) {
                        orchestrator.state.first { it.isActive && it.items.size > 1 }
                    }
                    delay(1_000L)
                    continue
                }
                val signature = "${queue.sessionId}/${queue.currentIndex}/${queue.status}/${runtime.sessionId}/$move"
                val now = android.os.SystemClock.elapsedRealtime()
                if (signature != previous) {
                    previous = signature
                    attempts = 0
                    since = now
                } else if (now - since >= AutomationStallPolicy.TIMEOUT_MS) {
                    since = now
                    if (attempts < 3 && AccessibilityServiceState.health.value.connected) {
                        attempts++
                        repository.log("WARN", "QUEUE_CONTINUITY", queue.currentItem?.taskId, queue.currentItem?.username,
                            "Kuyruk geçişi yeniden kontrol ediliyor", "move=$move attempt=$attempts")
                        orchestrator.recoverTransition(queue, runtime)
                    }
                }
                delay(1_000L)
            }
        }
    }
}
