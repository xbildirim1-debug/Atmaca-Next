package com.atmacanext.app.automation

import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.SharedFollowPool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One explicitly selected candidate per operation. */
internal object PoolProfileFollow {
    data class State(val active: Boolean = false, val message: String = "")
    private enum class Step { OWNER, PROFILE, CONFIRM }
    private val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    val isActive get() = mutable.value.active
    private var step = Step.OWNER
    private var owner = ""
    private var candidate = ""
    private var deadline = 0L
    private var nextRoute = 0L
    private var attempt = 0
    private var confirmedAt: Long? = null

    @Synchronized
    fun start(account: String, target: String): Boolean {
        val actor = SharedFollowPool.handle(account) ?: return false
        val handle = SharedFollowPool.handle(target) ?: return false
        val service = AtmacaAccessibilityService.peek() ?: return false
        if (actor == handle || isActive || AccountSyncController.isActive ||
            AppServices.orchestrator.state.value.isActive) return false
        owner = actor
        candidate = handle
        confirmedAt = null
        mutable.value = State(true, "@$owner X oturumu doğrulanıyor.")
        begin(service, Step.OWNER)
        return true
    }

    @Synchronized
    fun stop() {
        if (isActive) finish(AtmacaAccessibilityService.peek(), "İşlem durduruldu.")
    }

    @Synchronized
    fun read(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, popup: PopupType) {
        if (!isActive) return
        val now = SystemClock.elapsedRealtime()
        if (popup in setOf(PopupType.RATE_LIMIT, PopupType.PERMISSION_PROMPT)) {
            finish(service, "X işlemi durdurdu. @$candidate havuzda kaldı.")
            return
        }
        if (now >= deadline) {
            val message = when (step) {
                Step.OWNER -> "@$owner oturumu doğrulanamadı. Seçili hesabı X’te aç."
                Step.PROFILE -> "@$candidate profili veya Takip et düğmesi doğrulanamadı."
                Step.CONFIRM -> "@$candidate takip sonucu doğrulanamadı."
            }
            finish(service, message)
            return
        }
        val profile = if (screen == XScreen.PROFILE && popup == PopupType.NONE)
            ProfileSurfaceEvidence.read(AccessibilityTree.snapshots(root))?.handle else null
        when (step) {
            Step.OWNER -> {
                val identity = if (profile == owner) XIdentityDetector.inspectOwnProfile(root, owner) else null
                if (identity?.isOwnProfile == true && identity.expectedAccountVisible) {
                    mutable.value = State(true, "@$candidate profili açılıyor.")
                    begin(service, Step.PROFILE)
                } else if (now >= nextRoute && attempt < 3) openRoute(service, owner)
            }
            Step.PROFILE -> if (profile == candidate) {
                if (XUiActions.isDirectFollowing(root)) record(service, "Zaten takip ediliyor.")
                else if (XUiActions.clickDirectFollow(service, root)) {
                    step = Step.CONFIRM
                    deadline = now + 8_000L
                    mutable.value = State(true, "@$candidate takip sonucu doğrulanıyor.")
                }
            } else if (now >= nextRoute && attempt < 3) openRoute(service, candidate)
            Step.CONFIRM -> {
                if (profile == candidate && XUiActions.isDirectFollowing(root)) {
                    val since = confirmedAt ?: now.also { confirmedAt = it }
                    if (now - since >= 2_000L) record(service, "Takip doğrulandı.")
                } else confirmedAt = null
            }
        }
        if (isActive) service.requestAutomationTickExact(300L)
    }

    private fun begin(service: AtmacaAccessibilityService, stage: Step) {
        step = stage
        deadline = SystemClock.elapsedRealtime() + 14_000L
        attempt = 0
        openRoute(service, if (stage == Step.OWNER) owner else candidate)
    }

    private fun openRoute(service: AtmacaAccessibilityService, handle: String) {
        val launched = service.launchDiscoveryProfile(handle, ++attempt)
        nextRoute = SystemClock.elapsedRealtime() + if (launched) 3_300L else 400L
        service.requestAutomationTickExact(400L)
    }

    private fun record(service: AtmacaAccessibilityService, message: String) {
        val saved = runCatching { SharedFollowPool.mark(service, candidate, owner, returned = false) }.isSuccess
        finish(service, "@$candidate · $message" + if (saved) "" else " Havuz durumu yazılamadı.")
    }

    private fun finish(service: AtmacaAccessibilityService?, message: String) {
        mutable.value = State(message = message)
        OperationLog.i("POOL_FOLLOW", message)
        service?.launchAtmaca()
    }
}
