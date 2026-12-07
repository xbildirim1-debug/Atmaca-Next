package com.atmacanext.app.automation

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.atmacanext.app.core.AppServices
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicitly requested list membership changes. Follow controls are outside this flow. */
internal object XListTransfer {
    data class State(val active: Boolean = false, val message: String = "",
                     val completed: Set<String> = emptySet(), val unreachable: Set<String> = emptySet())
    private enum class Step { VERIFY_OWNER, PROFILE, MENU, PICKER, CONFIRM, BACK }
    private val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    val isActive get() = mutable.value.active
    private var step = Step.VERIFY_OWNER
    private var deadline = 0L
    private var readyAt = 0L
    private var owner = ""
    private var title = ""
    private var listId = ""
    private var pending = ArrayDeque<String>()
    private var profileAttempt = 0
    private var routeRetryAt = 0L

    @Synchronized
    fun start(manager: String, listTitle: String, id: String, candidates: List<String>): Boolean {
        val service = AtmacaAccessibilityService.peek() ?: return false
        if (isActive || AccountSyncController.isActive || AppServices.orchestrator.state.value.isActive) return false
        owner = manager.trim().removePrefix("@").lowercase()
        title = XUiVocabulary.normalize(listTitle)
        listId = id
        val done = confirmed(service)
        pending = ArrayDeque(candidates.filter { it != owner && it !in done }.distinct())
        if (pending.isEmpty()) {
            mutable.value = State(message = "Bu listeye aktarılacak aday kalmadı.")
            return true
        }
        mutable.value = State(active = true, message = "X liste sahibi doğrulanıyor.")
        move(service, Step.VERIFY_OWNER, 500L)
        if (!service.launchXProfile(owner)) finish(service, "Liste sahibinin profili açılamadı.")
        return true
    }

    @Synchronized
    fun stop() {
        if (isActive) finish(AtmacaAccessibilityService.peek(), "Aktarım durduruldu. Onaylanan üyelikler kaydedildi.")
    }

    @Synchronized
    fun read(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, popup: PopupType) {
        if (!isActive) return
        val now = SystemClock.elapsedRealtime()
        val candidate = pending.firstOrNull()
        if (now >= deadline) {
            finish(service, "X ekranı doğrulanamadı (${step.name}). Bekleyen aday: ${candidate?.let { "@$it" } ?: "—"}.")
            return
        }
        if (root == null || now < readyAt) {
            service.requestAutomationTickExact(300L)
            return
        }
        if (popup in setOf(PopupType.RATE_LIMIT, PopupType.PERMISSION_PROMPT)) {
            finish(service, "X işlemi duraklattı. Bekleyen aday havuzda kaldı.")
            return
        }
        val nodes = AccessibilityTree.nodes(root).filter { it.isVisibleToUser && it.isEnabled }
        when (step) {
            Step.VERIFY_OWNER -> {
                val identity = XIdentityDetector.inspectOwnProfile(root, owner)
                if (screen == XScreen.PROFILE && identity.isOwnProfile && identity.expectedAccountVisible) next(service)
            }
            Step.PROFILE -> {
                val currentProfile = if (screen == XScreen.PROFILE)
                    ProfileSurfaceEvidence.read(nodes.map { it.toSnapshot() })?.handle else null
                if (candidate != null && currentProfile == candidate) {
                    val overflow = nodes.filter { node ->
                        labels(node).any { it in setOf("daha fazla seçenek", "more options", "diğer seçenekler", "more") } ||
                            node.viewIdResourceName?.substringAfterLast('/') in setOf("overflow", "profile_overflow")
                    }.singleOrNull()
                    if (overflow != null && GestureClick.clickNodeOnly(service, overflow)) move(service, Step.MENU, 350L)
                } else if (candidate != null && now >= routeRetryAt) {
                    if (profileAttempt < 3) openCandidate(service, candidate)
                    else {
                        OperationLog.w("LIST_TRANSFER", "@$candidate profili doğrulanamadı; ekleme yapılmadı, aday havuzda.")
                        mutable.value = mutable.value.copy(unreachable = mutable.value.unreachable + candidate)
                        pending.removeFirstOrNull()
                        next(service)
                    }
                }
            }
            Step.MENU -> {
                val action = nodes.singleOrNull { labels(it).any(::pickerText) }
                if (action != null && GestureClick.click(service, action)) move(service, Step.PICKER, 400L)
            }
            Step.PICKER, Step.CONFIRM -> {
                if (nodes.none { labels(it).any(::pickerText) }) {
                    service.requestAutomationTickExact(300L)
                    return
                }
                val matches = nodes.filter { labels(it).any { label -> label == title } }
                if (matches.size > 1) {
                    finish(service, "X’te aynı adlı birden fazla liste var. Liste sahibindeki hedefe benzersiz bir ad ver.")
                    return
                }
                val row = matches.singleOrNull()?.let(::clickableRow)
                if (row != null) {
                    val checked = membership(row)
                    if (checked == true && candidate != null) {
                        val saved = confirmed(service) + candidate
                        if (!service.getSharedPreferences("x_list_transfer", 0).edit().putStringSet(listId, saved).commit()) {
                            finish(service, "Üyelik onaylandı. Yerel ilerleme kaydedilemedi.")
                            return
                        }
                        mutable.value = mutable.value.copy(
                            message = "@$candidate için liste tiki doğrulandı.",
                            completed = mutable.value.completed + candidate,
                        )
                        move(service, Step.BACK, 350L)
                        if (!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)) {
                            finish(service, "Üyelik kaydedildi. Liste seçicisinden geri çıkılamadı.")
                        }
                    } else if (step == Step.PICKER && checked == false) {
                        if (GestureClick.clickNodeOnly(service, row)) move(service, Step.CONFIRM, 400L)
                    }
                }
            }
            Step.BACK -> if (nodes.none { labels(it).any(::pickerText) } && screen == XScreen.PROFILE) {
                pending.removeFirstOrNull()
                next(service)
            }
        }
        if (isActive) service.requestAutomationTickExact(300L)
    }

    private fun next(service: AtmacaAccessibilityService) {
        val candidate = pending.firstOrNull()
        if (candidate == null) {
            val result = mutable.value
            val missed = result.unreachable.takeIf { it.isNotEmpty() }?.joinToString { "@$it" }
            finish(service, "${result.completed.size} adayın liste üyeliği onaylandı." +
                if (missed == null) "" else " Profili açılamayan ${result.unreachable.size} aday havuzda kaldı: $missed")
            return
        }
        mutable.value = mutable.value.copy(message = "@$candidate profili açılıyor.")
        profileAttempt = 0
        move(service, Step.PROFILE, 400L)
        openCandidate(service, candidate)
    }

    private fun openCandidate(service: AtmacaAccessibilityService, candidate: String) {
        val attempt = ++profileAttempt
        val accepted = service.launchDiscoveryProfile(candidate, attempt)
        routeRetryAt = SystemClock.elapsedRealtime() + if (accepted) 3_200L else 350L
        OperationLog.i("LIST_TRANSFER", "@$candidate profil açma yolu=$attempt kabul=$accepted")
        service.requestAutomationTickExact(400L)
    }

    private fun move(service: AtmacaAccessibilityService, to: Step, delay: Long) {
        step = to
        val now = SystemClock.elapsedRealtime()
        deadline = now + 12_000L
        readyAt = now + delay
        service.requestAutomationTickExact(delay)
    }

    private fun finish(service: AtmacaAccessibilityService?, message: String) {
        mutable.value = mutable.value.copy(active = false, message = message)
        service?.launchAtmaca()
    }

    private fun confirmed(service: AtmacaAccessibilityService): Set<String> =
        service.getSharedPreferences("x_list_transfer", 0).getStringSet(listId, emptySet()).orEmpty().toSet()

    private fun labels(node: AccessibilityNodeInfo): List<String> =
        listOfNotNull(node.text?.toString(), node.contentDescription?.toString()).map(XUiVocabulary::normalize)

    private fun pickerText(label: String): Boolean = label in setOf(
        "listelere ekle / listelerden kaldır", "add/remove from lists", "add to/remove from lists",
    )

    private fun clickableRow(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var anchor = node
        repeat(4) {
            if (anchor.isClickable && anchor.isEnabled) return anchor
            anchor = anchor.parent ?: return null
        }
        return null
    }

    /** Unknown accessibility state stays pending, since this row also removes members. */
    private fun membership(row: AccessibilityNodeInfo): Boolean? {
        val controls = AccessibilityTree.nodes(row, maxNodes = 24)
        if (controls.any { it.isChecked || it.isSelected ||
                labels(it).any { label -> label in setOf("seçili", "checked", "selected") } }) return true
        if (controls.any { it.isCheckable ||
                labels(it).any { label -> label in setOf("seçili değil", "unchecked", "not selected") } }) return false
        return null
    }
}
