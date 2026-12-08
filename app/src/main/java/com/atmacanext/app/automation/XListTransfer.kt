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
    private enum class Step { VERIFY_OWNER, SEARCH, MENU, PICKER, CONFIRM, RETURN_SEARCH, AUDIT_HOME, AUDIT_LISTS, AUDIT_DETAIL, AUDIT_MEMBERS, AUDIT_RETURN }
    private val mutable = MutableStateFlow(State())
    val state = mutable.asStateFlow()
    val isActive get() = mutable.value.active
    private var step = Step.VERIFY_OWNER
    private var deadline = 0L
    private var readyAt = 0L
    private var owner = ""
    private var title = ""
    private var pending = ArrayDeque<String>()
    private var navigationAt = 0L
    private var ownerSelected = false
    private var auditSignature: List<String> = emptyList()
    private var auditStationary = 0
    private var ownSectionSeen = false
    private var searchStep = 0
    private var resultAttempts = 0
    private var searchSubmitted = false
    private var queryWrittenAt = 0L
    private var pickerEvidence = ""
    private var resultAt = 0L
    private var tappedRow: Rect? = null
    private data class PickerFrame(val window: Int, val candidate: String, val step: Step, val row: Rect)
    private var visualFrame: PickerFrame? = null
    private var visualMembership: Boolean? = null
    private var capturePending = false
    private var captureAfter = 0L
    private var captureGeneration = 0L
    private val countPattern = Regex("""(?:^|[ ·,])(\d+)\s+(?:üye(?:ler)?|members?)(?:$|[ ·,])""")

    @Synchronized
    fun start(manager: String, listTitle: String, id: String, candidates: List<String>): Boolean {
        val service = AtmacaAccessibilityService.peek() ?: return false
        if (isActive || AccountSyncController.isActive || AppServices.orchestrator.state.value.isActive) return false
        owner = SharedFollowPool.handle(manager) ?: return false
        title = XUiVocabulary.normalize(listTitle).takeIf(String::isNotBlank) ?: return false
        if (!id.matches(Regex("[0-9]{1,24}"))) return false
        tappedRow = null
        ownerSelected = false
        val done = runCatching { SharedFollowPool.verifiedTransfers(service) }.getOrElse {
            mutable.value = State(message = "Aktarım geçmişi okunamadı.")
            return true
        }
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
                Step.VERIFY_OWNER -> "X’te liste sahibinin açık oturumu doğrulanamadı."
                Step.AUDIT_HOME, Step.AUDIT_LISTS, Step.AUDIT_DETAIL, Step.AUDIT_MEMBERS ->
                    "Üyeler ekranında üyelik doğrulanamadı. Aktarım durdu; aday havuzda kaldı."
                else -> "X ekranı doğrulanamadı (${step.name})."
            }
            finish(if (step in setOf(Step.PICKER, Step.CONFIRM)) null else service, "$detail Bekleyen aday: ${candidate?.let { "@$it" } ?: "—"}.")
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
        if (popup != PopupType.NONE && step !in setOf(Step.MENU, Step.PICKER, Step.CONFIRM)) {
            service.requestAutomationTickExact(350L)
            return
        }
        val nodes = AccessibilityTree.nodes(root).filter { it.isVisibleToUser && it.isEnabled }
        when (step) {
            Step.VERIFY_OWNER -> {
                if (screen == XScreen.ACCOUNT_DRAWER) {
                    val active = AccountSwitcherInspector.visibleDrawerHandle(AccessibilityTree.snapshots(root))
                        ?: AccountSwitcherInspector.readActiveDrawerAccount(root).username
                    if (active == owner && service.dismissOverlay(expectedDrawerActor = owner)) {
                        OperationLog.i("LIST_TRANSFER", "Liste sahibi @$owner doğrulandı; aday aramasına geçiliyor.")
                        next(service)
                    } else if (active != null && active != owner && now >= navigationAt && !ownerSelected) {
                        navigationAt = now + 1_000L
                        XUiActions.clickAccountSwitcher(service, root, owner)
                    }
                } else if (now >= navigationAt) {
                    navigationAt = now + 1_000L
                    when (screen) {
                        XScreen.ACCOUNT_SWITCHER -> if (!ownerSelected && XUiActions.clickExactHandle(service, root, owner)) {
                            ownerSelected = true
                            navigationAt = now + 1_200L
                            mutable.value = mutable.value.copy(message = "@$owner seçildi; açık X hesabı doğrulanıyor.")
                        } else if (ownerSelected) service.closeAccountSwitcher()
                        XScreen.HOME -> XUiActions.clickDrawer(service, root)
                        XScreen.EXPLORE -> XNavigator.clickExploreAccountMenu(service, root)
                        else -> service.openDiscoveryHome()
                    }
                }
            }
            Step.SEARCH -> if (candidate != null) search(service, root, screen, now, candidate)
            Step.MENU -> {
                val action = nodes.singleOrNull { labels(it).any(::pickerText) }
                if (action != null && GestureClick.click(service, action)) move(service, Step.PICKER, 400L)
            }
            Step.PICKER, Step.CONFIRM -> {
                if (nodes.none { labels(it).any(::pickerText) }) {
                    reportPickerEvidence("liste seçicisi başlığı bekleniyor")
                    service.requestAutomationTickExact(300L)
                    return
                }
                val matches = nodes.filter { labels(it).any { label -> matchesTitle(label, title) } }
                    .map { node ->
                        clickableRow(node)?.takeIf { ListPickerCheckmark.indicatorArea(boundsOf(root), boundsOf(it)) != null } ?: node
                    }.distinctBy(::boundsOf)
                if (matches.size > 1) {
                    if (deadline - now < 9_000L)
                        finish(null, "Aynı adlı listeler görünüyor. X liste seçicisi açık bırakıldı.")
                    else service.requestAutomationTickExact(300L)
                    return
                }
                val row = matches.singleOrNull()?.takeIf { step != Step.CONFIRM || boundsOf(it) == tappedRow }
                if (row != null && candidate != null) {
                    val bounds = boundsOf(row)
                    val checked = membership(row, title) ?: visualState(service, root, row, candidate, now)
                    reportPickerEvidence("satır=${bounds.toShortString()} üyelik=$checked")
                    if (checked == true) {
                        mutable.value = mutable.value.copy(
                            message = "@$candidate tikli görünüyor; Üyeler ekranında doğrulanıyor.",
                        )
                        auditSignature = emptyList()
                        auditStationary = 0
                        ownSectionSeen = false
                        if (service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)) {
                            move(service, Step.AUDIT_HOME, 650L)
                        } else finish(null, "Liste seçicisi kapanmadı. @$candidate havuzda kaldı.")
                    } else if (step == Step.PICKER && checked == false) {
                        val clicked = GestureClick.clickNodeOnly(service, row) ||
                            GestureClick.gestureTap(service, row)
                        if (clicked) {
                            OperationLog.i("LIST_TRANSFER", "@$candidate hedef liste satırına dokunuldu; tik bekleniyor.")
                            tappedRow = bounds
                            move(service, Step.CONFIRM, 400L)
                        }
                    }
                } else reportPickerEvidence("liste satırı eşleşmedi; görünür eşleşme=${matches.size}")
            }
            Step.AUDIT_HOME, Step.AUDIT_LISTS, Step.AUDIT_DETAIL, Step.AUDIT_MEMBERS, Step.AUDIT_RETURN -> {
                if (candidate != null) audit(service, root, screen, now, candidate)
            }
            Step.RETURN_SEARCH -> {
                val snapshots = AccessibilityTree.snapshots(root)
                if (screen in setOf(XScreen.EXPLORE, XScreen.HOME) ||
                    DiscoverySearchSelector.searchField(snapshots) != null || searchResultEntry(snapshots) != null) {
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

    private fun audit(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo,
                      screen: XScreen, now: Long, candidate: String) {
        if (now < navigationAt) return
        navigationAt = now + 850L
        val nodes = AccessibilityTree.nodes(root)
        val snapshots = nodes.map { it.toSnapshot() }
        when (step) {
            Step.AUDIT_HOME -> when (screen) {
                XScreen.HOME -> XUiActions.clickDrawer(service, root)
                XScreen.EXPLORE -> XNavigator.clickExploreAccountMenu(service, root)
                XScreen.ACCOUNT_DRAWER -> {
                    val active = AccountSwitcherInspector.visibleDrawerHandle(snapshots)
                        ?: AccountSwitcherInspector.readActiveDrawerAccount(root).username
                    if (active != null && active != owner) {
                        finish(service, "X oturumu değişti. @$candidate havuzda kaldı.")
                    } else if (active == owner) {
                        val entry = XListMembers.drawerEntry(snapshots)
                        if (entry != null && GestureClick.click(service, nodes[entry]))
                            move(service, Step.AUDIT_LISTS, 850L)
                    }
                }
                else -> service.openDiscoveryHome()
            }
            Step.AUDIT_LISTS -> {
                val heading = XListMembers.ownHeader(snapshots)
                val hub = XListMembers.isListHub(snapshots)
                if (heading != null) ownSectionSeen = true
                val row = XListMembers.listRow(snapshots, title, heading, ownSectionSeen && hub)
                if (row != null && GestureClick.click(service, nodes[row])) {
                    move(service, Step.AUDIT_DETAIL, 850L)
                } else if (hub || heading != null) {
                    ListGesture.steady(service, root, true)
                }
            }
            Step.AUDIT_DETAIL -> {
                val counter = XListMembers.counter(snapshots)
                if (counter != null && XListMembers.hasTitle(snapshots, title) &&
                    GestureClick.click(service, nodes[counter])) move(service, Step.AUDIT_MEMBERS, 950L)
            }
            Step.AUDIT_MEMBERS -> {
                val header = XListMembers.header(snapshots) ?: return
                val frame = VerifiedListFrame.read(NonFollowerFollowingInspector.capture(root), header.bounds.bottom)
                if (candidate in frame.handles) {
                    if (runCatching { SharedFollowPool.recordVerifiedTransfer(service, candidate) }.isFailure) {
                        finish(null, "@$candidate Üyeler ekranında görüldü ancak kayıt yazılamadı.")
                        return
                    }
                    mutable.value = mutable.value.copy(message = "@$candidate Üyeler ekranında doğrulandı.",
                        completed = mutable.value.completed + candidate)
                    OperationLog.i("LIST_TRANSFER", "@$candidate hedef listenin Üyeler ekranında doğrulandı.")
                    if (pending.size == 1) {
                        pending.removeFirst()
                        next(service)
                    } else move(service, Step.AUDIT_RETURN, 350L)
                } else if (!frame.loading && frame.handles.isNotEmpty()) {
                    auditStationary = if (frame.handles == auditSignature) auditStationary + 1 else 0
                    auditSignature = frame.handles
                    if (auditStationary >= 2) {
                        finish(service, "@$candidate Üyeler ekranında doğrulanamadı. Aktarım durdu; aday havuzda kaldı.")
                    } else {
                        ListGesture.membersForward(service, root, header.bounds.bottom, auditStationary != 0)
                        navigationAt = now + 1_150L
                    }
                }
            }
            Step.AUDIT_RETURN -> if (screen in setOf(XScreen.HOME, XScreen.EXPLORE)) {
                pending.removeFirst()
                next(service)
            } else service.openDiscoveryHome()
            else -> Unit
        }
    }

    private fun visualState(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo,
                            row: AccessibilityNodeInfo, candidate: String, now: Long): Boolean? {
        if (android.os.Build.VERSION.SDK_INT < 30) return null
        val viewport = boundsOf(root)
        val bounds = boundsOf(row)
        val area = ListPickerCheckmark.indicatorArea(viewport, bounds) ?: return null
        val frame = PickerFrame(root.windowId, candidate, step, bounds)
        if (visualFrame == frame && visualMembership != null && now <= captureAfter) return visualMembership
        if (capturePending || now < captureAfter) return null
        capturePending = true
        val generation = ++captureGeneration
        service.captureRegion(area, screenCoordinates = true) { bitmap ->
            val result = runCatching {
                bitmap?.let { image ->
                    val pixels = IntArray(image.width * image.height)
                    image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
                    ListPickerCheckmark.read(pixels, image.width, image.height, viewport.width())
                }
            }.getOrNull()
            bitmap?.recycle()
            synchronized(this) {
                if (generation != captureGeneration) return@synchronized
                capturePending = false
                visualFrame = frame
                visualMembership = result
                if (result != null) OperationLog.i("LIST_TRANSFER", "@$candidate sağdaki tik=$result")
                captureAfter = SystemClock.elapsedRealtime() + 350L
                if (isActive) service.requestAutomationTickExact(50L)
            }
        }
        return null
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
        queryWrittenAt = 0L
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
            0 -> if (field != null || screen == XScreen.EXPLORE || searchResultEntry(snapshots) != null) searchStep = 1
                else if (screen == XScreen.HOME) DiscoverySearchSelector.searchTab(snapshots)?.let {
                    if (GestureClick.gestureTap(service, nodes[it])) searchStep = 1
                }
            1 -> if (field != null) {
                if (service.performPostSearch(nodes[field], LinkedPostSearch.Action.WRITE, query)) {
                    queryWrittenAt = now
                    searchStep = 2
                }
            } else (searchResultEntry(snapshots) ?: DiscoverySearchSelector.searchEntry(snapshots))
                ?.let { GestureClick.gestureTap(service, nodes[it]) }
            2 -> if (field != null && queryMatches) {
                val people = if (searchSubmitted) DiscoverySearchSelector.peopleTab(snapshots) else null
                if (people != null && !snapshots[people].selected) GestureClick.gestureTap(service, nodes[people])
                else {
                    val result = DiscoverySearchSelector.result(snapshots, target, field)
                        ?: snapshots.indices.firstOrNull { index ->
                            val node = snapshots[index]
                            node.visible && node.enabled && !node.editable && !node.bounds.isEmpty &&
                                node.bounds.top >= snapshots[field].bounds.bottom && labels(nodes[index]).any { suggestion ->
                                    suggestion in setOf("git: $query", "git: ${query.drop(1)}", "go to $query", "go to: $query")
                                }
                        }
                    if (result != null && GestureClick.gestureTap(service, nodes[result])) {
                        resultAttempts++
                        resultAt = now
                        searchStep = 3
                    } else if (!searchSubmitted && now - queryWrittenAt >= 7_000L) {
                        searchSubmitted = service.performPostSearch(nodes[field], LinkedPostSearch.Action.SUBMIT, query)
                    }
                }
            }
            3 -> if (queryStillWaiting(now, resultAt, resultAttempts, queryMatches)) searchStep = 2
        }
        readyAt = now + 500L
    }

    private fun searchResultEntry(nodes: List<NodeSnapshot>): Int? {
        val tab = DiscoverySearchSelector.peopleTab(nodes) ?: return null
        val queryPattern = Regex("@[a-zA-Z0-9_]{1,15}")
        return nodes.indices.firstOrNull { index ->
            val node = nodes[index]
            node.visible && node.enabled && !node.bounds.isEmpty && node.bounds.bottom <= nodes[tab].bounds.top &&
                listOfNotNull(node.text, node.contentDescription).any { queryPattern.matches(it.trim()) }
        }
    }

    internal fun queryStillWaiting(now: Long, tappedAt: Long, attempts: Int, sameQueryVisible: Boolean): Boolean =
        sameQueryVisible && attempts == 1 && now - tappedAt >= 5_000L

    private fun reportPickerEvidence(message: String) {
        if (pickerEvidence == message) return
        pickerEvidence = message
        OperationLog.i("LIST_TRANSFER", message)
    }

    private fun move(service: AtmacaAccessibilityService, to: Step, delay: Long) {
        step = to
        captureGeneration++
        capturePending = false
        visualFrame = null
        visualMembership = null
        captureAfter = 0L
        pickerEvidence = ""
        val now = SystemClock.elapsedRealtime()
        deadline = now + when (to) {
            Step.SEARCH -> 28_000L
            Step.VERIFY_OWNER, Step.AUDIT_MEMBERS -> 20_000L
            else -> 12_000L
        }
        navigationAt = now + delay
        readyAt = now + delay
        service.requestAutomationTickExact(delay)
    }

    private fun finish(service: AtmacaAccessibilityService?, message: String) {
        captureGeneration++
        capturePending = false
        mutable.value = mutable.value.copy(active = false, message = message)
        OperationLog.i("LIST_TRANSFER", message)
        service?.launchAtmaca()
    }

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
        label == expected || label.removePrefix(expected).takeIf { it != label }?.trimStart()?.let { suffix ->
            suffix.firstOrNull() in setOf('·', '•', ',') &&
                countOf(listOf(suffix.replace('•', '·'))) != null
        } == true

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
