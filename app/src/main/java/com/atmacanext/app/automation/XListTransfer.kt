package com.atmacanext.app.automation

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.SharedFollowPool
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Explicitly requested list membership changes. Follow controls are outside this flow. */
internal object XListTransfer {
    data class State(val active: Boolean = false, val message: String = "",
                     val completed: Set<String> = emptySet(), val unreachable: Set<String> = emptySet())
    private enum class Step { VERIFY_OWNER, VERIFY_LIST, LEAVE_LIST, SEARCH, MENU, PICKER, CONFIRM, BACK, RETURN_SEARCH }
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
    private var navigationAt = 0L
    private var searchStep = 0
    private var resultAttempts = 0
    private var searchSubmitted = false
    private var resultAt = 0L
    private var memberCount: Int? = null
    private var tappedRow: Rect? = null
    private val countPattern = Regex("""(?:^|[ ·,])(\d+)\s+(?:üye(?:ler)?|members?)(?:$|[ ·,])""")
    private val editListLabels = setOf("listeyi düzenle", "edit list")

    @Synchronized
    fun start(manager: String, listTitle: String, id: String, candidates: List<String>): Boolean {
        val service = AtmacaAccessibilityService.peek() ?: return false
        if (isActive || AccountSyncController.isActive || AppServices.orchestrator.state.value.isActive) return false
        owner = SharedFollowPool.handle(manager) ?: return false
        title = XUiVocabulary.normalize(listTitle).takeIf(String::isNotBlank) ?: return false
        listId = id.takeIf { it.matches(Regex("[0-9]{1,24}")) } ?: return false
        memberCount = null
        tappedRow = null
        val done = confirmed(service)
        pending = ArrayDeque(candidates.mapNotNull(SharedFollowPool::handle).filter { it != owner && it !in done }.distinct())
        if (pending.isEmpty()) {
            mutable.value = State(message = "Bu listeye aktarılacak aday kalmadı.")
            return true
        }
        mutable.value = State(active = true, message = "X liste sahibi doğrulanıyor.")
        move(service, Step.VERIFY_OWNER, 500L)
        if (!service.launchXHome()) finish(service, "X ana ekranı açılamadı.")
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
            if (step == Step.SEARCH && candidate != null) {
                mutable.value = mutable.value.copy(unreachable = mutable.value.unreachable + candidate)
                move(service, Step.RETURN_SEARCH, 350L)
                return
            }
            val detail = when (step) {
                Step.PICKER -> "Hedef liste satırı veya üyelik durumu okunamadı."
                Step.CONFIRM -> "Listeye dokunuldu, ancak üyelik tiki doğrulanamadı."
                Step.VERIFY_LIST -> "Bağlantıdaki listenin adı veya düzenleme yetkisi doğrulanamadı."
                Step.VERIFY_OWNER -> "X’te liste sahibinin açık oturumu doğrulanamadı."
                else -> "X ekranı doğrulanamadı (${step.name})."
            }
            finish(if (step in setOf(Step.PICKER, Step.CONFIRM, Step.BACK)) null else service, "$detail Bekleyen aday: ${candidate?.let { "@$it" } ?: "—"}.")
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
        if (popup != PopupType.NONE && step in setOf(Step.VERIFY_OWNER, Step.SEARCH, Step.RETURN_SEARCH)) {
            service.requestAutomationTickExact(350L)
            return
        }
        val nodes = AccessibilityTree.nodes(root).filter { it.isVisibleToUser && it.isEnabled }
        when (step) {
            Step.VERIFY_OWNER -> {
                if (screen == XScreen.ACCOUNT_DRAWER) {
                    val active = AccountSwitcherInspector.visibleDrawerHandle(AccessibilityTree.snapshots(root))
                    if (active != null && active != owner) {
                        finish(service, "X’te @$owner liste sahibi açık olmalı. Açık hesap: @$active.")
                        return
                    }
                    if (active == owner && service.dismissOverlay(expectedDrawerActor = owner)) {
                        move(service, Step.VERIFY_LIST, 700L)
                        if (!service.launchXWebUrl("https://x.com/i/lists/$listId", "list-transfer"))
                            finish(service, "Hedef listenin bağlantısı açılamadı.")
                    }
                } else if (now >= navigationAt) {
                    navigationAt = now + 1_000L
                    if (screen == XScreen.HOME) XUiActions.clickDrawer(service, root)
                    else if (screen == XScreen.EXPLORE) XNavigator.clickExploreAccountMenu(service, root)
                    else service.openDiscoveryHome()
                }
            }
            Step.VERIFY_LIST -> {
                val listLabels = nodes.flatMap(::labels)
                if (title in listLabels && listLabels.any { it in editListLabels }) {
                    val count = countOf(listLabels)
                    if (count != null || deadline - now < 7_000L) {
                        memberCount = count
                        move(service, Step.LEAVE_LIST, 300L)
                    }
                }
            }
            Step.LEAVE_LIST -> {
                if (screen == XScreen.HOME || screen == XScreen.EXPLORE) next(service)
                else if (now >= navigationAt) {
                    navigationAt = now + 1_000L
                    if (!XUiActions.clickBottomHome(service, root)) service.openDiscoveryHome()
                }
            }
            Step.SEARCH -> if (candidate != null) search(service, root, screen, now, candidate)
            Step.MENU -> {
                val action = nodes.singleOrNull { labels(it).any(::pickerText) }
                if (action != null && GestureClick.click(service, action)) move(service, Step.PICKER, 400L)
            }
            Step.PICKER, Step.CONFIRM -> {
                if (nodes.none { labels(it).any(::pickerText) }) {
                    service.requestAutomationTickExact(300L)
                    return
                }
                val matches = nodes.filter { labels(it).any { label -> matchesTitle(label, title) } }
                    .mapNotNull(::clickableRow).distinct()
                val rowCounts = matches.map { row -> countOf(AccessibilityTree.nodes(row, maxNodes = 24).flatMap(::labels)) }
                val picked = if (step == Step.CONFIRM) {
                    matches.indices.singleOrNull { boundsOf(matches[it]) == tappedRow &&
                        (rowCounts[it] == null || memberCount == null || rowCounts[it] in setOf(memberCount, memberCount?.plus(1))) }
                } else targetRowIndex(rowCounts, memberCount)
                if (picked == null && matches.size > 1 && step == Step.PICKER && deadline - now < 9_000L) {
                    finish(null, "Aynı adlı listeler ayırt edilemedi. X liste seçicisi açık bırakıldı.")
                    return
                }
                val row = picked?.let(matches::get)
                if (row != null) {
                    val checked = membership(row, title)
                    if (checked == true && candidate != null) {
                        val rowCount = picked?.let(rowCounts::get)
                        memberCount = if (step == Step.CONFIRM && rowCount == memberCount) memberCount?.plus(1)
                            else rowCount ?: memberCount
                        val saved = confirmed(service) + candidate
                        if (!service.getSharedPreferences("x_list_transfer", 0).edit().putStringSet(listId, saved).commit()) {
                            finish(null, "Üyelik onaylandı. Yerel ilerleme kaydedilemedi.")
                            return
                        }
                        mutable.value = mutable.value.copy(
                            message = "@$candidate için liste tiki doğrulandı.",
                            completed = mutable.value.completed + candidate,
                        )
                        move(service, Step.BACK, 350L)
                        if (!service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)) {
                            finish(null, "Üyelik kaydedildi. Liste seçicisinden geri çıkılamadı.")
                        }
                    } else if (step == Step.PICKER && checked == false) {
                        val bounds = boundsOf(row)
                        if (GestureClick.clickNodeOnly(service, row)) {
                            tappedRow = bounds
                            move(service, Step.CONFIRM, 400L)
                        }
                    }
                }
            }
            Step.BACK -> if (nodes.none { labels(it).any(::pickerText) } && screen == XScreen.PROFILE) {
                move(service, Step.RETURN_SEARCH, 300L)
            }
            Step.RETURN_SEARCH -> {
                val snapshots = AccessibilityTree.snapshots(root)
                if (screen in setOf(XScreen.EXPLORE, XScreen.HOME) || DiscoverySearchSelector.searchField(snapshots) != null) {
                    pending.removeFirstOrNull()
                    next(service)
                } else if (screen == XScreen.PROFILE && now >= navigationAt) {
                    navigationAt = now + 1_200L
                    if (!XUiActions.clickToolbarUp(service, root)) service.pressBack()
                }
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
        mutable.value = mutable.value.copy(message = "@$candidate X aramasında aranıyor.")
        searchStep = 0
        resultAttempts = 0
        searchSubmitted = false
        resultAt = 0L
        tappedRow = null
        move(service, Step.SEARCH, 500L)
    }

    private fun search(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo, screen: XScreen, now: Long, target: String) {
        val nodes = AccessibilityTree.nodes(root)
        val snapshots = nodes.map { it.toSnapshot() }
        if (searchStep == 3 && screen == XScreen.PROFILE) {
            if (ProfileSurfaceEvidence.read(snapshots)?.handle != target) return
            val overflow = nodes.singleOrNull { node ->
                node.isVisibleToUser && node.isEnabled && (
                    labels(node).any { it in setOf("daha fazla seçenek", "more options", "diğer seçenekler", "more") } ||
                        node.viewIdResourceName?.substringAfterLast('/') in setOf("overflow", "profile_overflow"))
            }
            if (overflow != null && GestureClick.clickNodeOnly(service, overflow)) move(service, Step.MENU, 350L)
            return
        }
        val field = DiscoverySearchSelector.searchField(snapshots)
        val query = "@$target"
        val queryMatches = field?.let { snapshots[it].text?.trim().equals(query, ignoreCase = true) } == true
        when (searchStep) {
            0 -> if (field != null || screen == XScreen.EXPLORE) searchStep = 1
                else if (screen == XScreen.HOME) DiscoverySearchSelector.searchTab(snapshots)?.let {
                    if (GestureClick.gestureTap(service, nodes[it])) searchStep = 1
                }
            1 -> if (field != null) {
                if (service.performPostSearch(nodes[field], LinkedPostSearch.Action.WRITE, query)) searchStep = 2
            } else DiscoverySearchSelector.searchEntry(snapshots)?.let { GestureClick.gestureTap(service, nodes[it]) }
            2 -> if (field != null && queryMatches) {
                val people = if (searchSubmitted) DiscoverySearchSelector.peopleTab(snapshots) else null
                if (people != null && !snapshots[people].selected) GestureClick.gestureTap(service, nodes[people])
                else {
                    val result = DiscoverySearchSelector.result(snapshots, target, field)
                    if (result != null && GestureClick.gestureTap(service, nodes[result])) {
                        resultAttempts++
                        resultAt = now
                        searchStep = 3
                    } else if (!searchSubmitted && deadline - now < 15_000L) {
                        searchSubmitted = service.performPostSearch(nodes[field], LinkedPostSearch.Action.SUBMIT, query)
                    }
                }
            }
            3 -> if (DiscoverySearchRecovery.decide(now - resultAt, resultAttempts, queryMatches) == SearchRecovery.RETRY_RESULT) searchStep = 2
        }
        readyAt = now + 500L
    }

    private fun move(service: AtmacaAccessibilityService, to: Step, delay: Long) {
        step = to
        val now = SystemClock.elapsedRealtime()
        deadline = now + if (to == Step.SEARCH) 20_000L else 12_000L
        navigationAt = now + delay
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
        listOfNotNull(node.text?.toString(), node.contentDescription?.toString(),
            if (android.os.Build.VERSION.SDK_INT >= 30) node.stateDescription?.toString() else null)
            .flatMap { it.lineSequence().map(XUiVocabulary::normalize).toList() }

    private fun pickerText(label: String): Boolean = label in setOf(
        "listelere ekle / listelerden kaldır", "add/remove from lists", "add to/remove from lists",
    )

    private fun boundsOf(node: AccessibilityNodeInfo): Rect = Rect().also(node::getBoundsInScreen)

    private fun countOf(labels: List<String>): Int? =
        labels.flatMap { label -> countPattern.findAll(label).mapNotNull { it.groupValues[1].toIntOrNull() }.toList() }
            .distinct().singleOrNull()

    internal fun matchesTitle(label: String, expected: String): Boolean =
        label == expected || (label.startsWith("$expected ·") && countOf(listOf(label.removePrefix(expected))) != null)

    internal fun targetRowIndex(counts: List<Int?>, expected: Int?): Int? {
        if (counts.size == 1) return 0.takeIf { expected == null || counts[0] == null || counts[0] == expected }
        return expected?.let { count -> counts.indices.singleOrNull { counts[it] == count } }
    }

    private fun clickableRow(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var anchor = node
        repeat(4) {
            if (anchor.isClickable && anchor.isEnabled) return anchor
            anchor = anchor.parent ?: return null
        }
        return null
    }

    /** Unknown accessibility state stays pending, since this row also removes members. */
    private fun membership(row: AccessibilityNodeInfo, title: String): Boolean? {
        val controls = AccessibilityTree.nodes(row, maxNodes = 24)
        if (controls.none { labels(it).any { label -> matchesTitle(label, title) } } || controls.size >= 24) return null
        val visible = controls.filter { it.isVisibleToUser }
        return membershipEvidence(
            visible.any { it.isCheckable },
            visible.any { it.isChecked },
            visible.any { it.isSelected },
            visible.flatMap(::labels),
        )
    }

    internal fun membershipEvidence(checkable: Boolean, checked: Boolean, selected: Boolean, labels: List<String>): Boolean? {
        val positive = checked || selected || labels.any { it in setOf("seçili", "checked", "selected") }
        val negative = labels.any { it in setOf("seçili değil", "unchecked", "not selected") }
        return when {
            positive && negative -> null
            positive -> true
            negative || checkable -> false
            else -> null
        }
    }
}
