package com.atmacanext.app.automation

import android.app.KeyguardManager
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.SharedFollowPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.AccountAccent
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference
import java.util.UUID

/** User-started screen navigation only. All state mutations share this object's monitor. */
object AccountSyncController {
    enum class Mode { NONE, IMPORT, SWITCH, FOLLOWER_POOL }
    private enum class Stage { IDLE, HOME, DRAWER, SWITCHER, HARVEST, SELECT, SETTLE, VERIFY_DRAWER, PROFILE_PHOTO, FOLLOWER_LIST, SAVING, RETURN_PROFILE }
    data class State(
        val active: Boolean = false, val mode: Mode = Mode.NONE,
        val message: String = "Hazır", val discovered: Int = 0, val processed: Int = 0,
        val skipped: Int = 0, val target: String? = null, val completed: Boolean = false, val failed: Boolean = false,
        val followerResults: List<String> = emptyList(),
    )
    private val _state = MutableStateFlow(State())
    val state = _state.asStateFlow()
    val isActive get() = _state.value.active
    @Synchronized internal fun recoveryKey(): String = "sync:$generation"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var saveJob: Job? = null
    private var serviceRef: WeakReference<AtmacaAccessibilityService>? = null
    private var stage = Stage.IDLE
    private var stageAt = 0L
    private var startedAt = 0L
    private var generation = 0L
    private var recoveries = 0
    private var nextActionAt = 0L
    private var target: String? = null
    private val discovered = linkedSetOf<String>()
    private val processed = linkedSetOf<String>()
    private val skipped = linkedSetOf<String>()
    private var popupAttempts = 0
    private var popupSince = 0L
    private var selectedAt = 0L
    private var targetStartedAt = 0L
    private var timedTarget: String? = null
    private var lastObserved = ""
    private var lastObservedAt = 0L
    private var harvestSignature: String? = null
    private var stableHarvests = 0
    private var avatarPage: String? = null
    private var avatarBusy = false
    private var searchForward = false
    private var searchSignature: String? = null
    private var harvestDone = false
    private var harvestEndConfirmed = false
    private var harvestHoldUntil = 0L
    private var pendingFollowers: String? = null
    private var pendingFollowing: String? = null
    private var profileTries = 0
    private var profileLeft = false
    private var profileReturnAttempts = 0
    private val navigationGate = AccountNavigationGate()

    @Synchronized fun attach(service: AtmacaAccessibilityService) { serviceRef = WeakReference(service) }
    @Synchronized fun detach(service: AtmacaAccessibilityService) {
        if (serviceRef?.get() === service) {
            serviceRef = null
            if (isActive) finish(false, "Ekran okuma bağlantısı kesildi. Yeniden tarayabilirsin.", returnToApp = false)
        }
    }

    private var followerWindow: FollowerScanWindow? = null
    private var followerPage = emptyList<String>()
    private var stableFollowerPage = emptyList<String>()
    private var followerTabAttempts = 0
    private var followerCheckpoint = emptyList<String>()
    private var followerResumeCursor = emptyList<String>()
    private var followerCandidatesSaved = 0
    private var followerRecordsAdded = 0
    private var followerPageSince = 0L
    private var followerScrollRetries = 0
    private var includeVisibleFollowers = false
    private var resetFollowerCheckpoint = false
    private var followerCountAtScan: String? = null

    @Synchronized
    fun scanFollowers(accounts: List<Account>, includeVisible: Boolean = false, resetCheckpoint: Boolean = false): Boolean {
        val handles = accounts.mapNotNull { SharedFollowPool.handle(it.username) }.distinct().take(10)
        if (handles.isEmpty()) return false
        return start(Mode.FOLLOWER_POOL, handles.first(), handles, includeVisible, resetCheckpoint)
    }

    @Synchronized fun startImport(): Boolean = start(Mode.IMPORT, null)
    @Synchronized fun switchTo(account: Account): Boolean = start(Mode.SWITCH, account.username)
    @Synchronized fun cancel() {
        if (isActive) finish(false, "İşlem durduruldu. Doğrulanan hesaplar korundu.")
    }

    private fun start(mode: Mode, username: String?, selected: List<String> = emptyList(),
                      includeVisible: Boolean = false, resetCheckpoint: Boolean = false): Boolean {
        if (isActive || XListTransfer.isActive || automationBusy()) return false
        val service = serviceRef?.get()
        if (service == null || !AppServices.ready) {
            _state.value = State(mode = mode, failed = true, message = if (service == null)
                "Önce Ayarlar bölümünden ekran okuma iznini aç." else "Uygulama hazırlanıyor; birazdan tekrar dene.")
            return false
        }
        saveJob?.cancel(); generation++
        discovered.clear(); processed.clear(); skipped.clear(); lastObserved = ""
        discovered.addAll(selected)
        includeVisibleFollowers = includeVisible && !resetCheckpoint
        resetFollowerCheckpoint = resetCheckpoint
        followerWindow = null
        popupAttempts = 0; popupSince = 0L
        target = username?.let(XIdentityDetector::normalizeUsername)
        if (mode == Mode.SWITCH && target?.matches(Regex("[A-Za-z0-9_]{1,15}")) != true) return false
        timedTarget = null; targetStartedAt = 0L
        recoveries = 0; harvestDone = false; harvestSignature = null; stableHarvests = 0; avatarPage = null; avatarBusy = false
        harvestEndConfirmed = false; harvestHoldUntil = 0L
        pendingFollowers = null; pendingFollowing = null; profileTries = 0; profileLeft = false; profileReturnAttempts = 0
        navigationGate.clear()
        startedAt = SystemClock.elapsedRealtime()
        _state.value = State(active = true, mode = mode)
        move(Stage.HOME, "X açılıyor")
        if (!service.launchXHome()) {
            finish(false, "X uygulaması açılamadı. Telefonda yüklü olduğunu kontrol et.")
            return false
        }
        service.requestAutomationTick(600L)
        return true
    }

    private fun checkDeadline(service: AtmacaAccessibilityService): Boolean {
        val interactive = service.getSystemService(PowerManager::class.java)?.isInteractive != false
        val locked = service.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        if (!interactive || locked) {
            finish(false, "Ekran kapandı veya kilitlendi. Kilidi açtıktan sonra yeniden başlat.")
            return false
        }
        val totalDeadline = when (_state.value.mode) {
            Mode.IMPORT -> 60_000L + 45_000L * AccountHarvestPolicy.MAX_ACCOUNTS
            Mode.FOLLOWER_POOL -> 60_000L + 240_000L * discovered.size
            else -> 300_000L
        }
        if (SystemClock.elapsedRealtime() - startedAt > totalDeadline) {
            finish(false, "İşlem zaman aşımına uğradı. Kaydedilen hesaplar korundu.")
            return false
        }
        return true
    }

    @Synchronized fun onOutsideX(service: AtmacaAccessibilityService, packageName: String?) {
        if (!isActive || !checkDeadline(service)) return
        if (packageName?.contains("permissioncontroller", true) == true || packageName?.contains("packageinstaller", true) == true) {
            finish(false, "Android izin ekranı açıldı. İzni tamamlayıp yeniden başlat.")
            return
        }
        if (SystemClock.elapsedRealtime() - stageAt > 20_000L) {
            finish(false, "X ekranına ulaşılamadı. X'i açıp yeniden dene.")
            return
        }
        service.requestAutomationTick(500L)
    }

    @Synchronized fun onSnapshot(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, detected: XScreen, popup: PopupType) {
        if (!isActive || !checkDeadline(service)) return
        val now = SystemClock.elapsedRealtime()
        val navigationStage = stage in setOf(Stage.HOME, Stage.DRAWER, Stage.SWITCHER, Stage.RETURN_PROFILE)
        val checkMessages = navigationStage && popup == PopupType.NONE && detected in setOf(XScreen.HOME, XScreen.UNKNOWN, XScreen.EXPLORE)
        val messages = checkMessages && XUiActions.scanMessagesVisible(root)
        val screen = if (messages) XScreen.UNKNOWN else detected
        val followerScan = _state.value.mode == Mode.FOLLOWER_POOL
        val accountDeadline = if (followerScan) 240_000L else 45_000L
        val stageDeadline = when {
            stage == Stage.FOLLOWER_LIST -> 210_000L
            followerScan -> 35_000L
            else -> 20_000L
        }
        if (target != null && target == timedTarget && now - targetStartedAt > accountDeadline && stage !in setOf(Stage.SAVING, Stage.RETURN_PROFILE)) {
            skipTarget(service, timeoutReason(accountDeadline))
            return
        }
        if (now - stageAt > stageDeadline) {
            OperationLog.w("ACCOUNT_SYNC", "Zaman aşımı stage=$stage target=$target screen=$screen")
            if (target != null && stage !in setOf(Stage.SAVING, Stage.RETURN_PROFILE)) {
                skipTarget(service, timeoutReason(stageDeadline))
                return
            }
            if (stage in setOf(Stage.SAVING, Stage.RETURN_PROFILE) || ++recoveries > 3) {
                finish(false, "${_state.value.message}: ekran doğrulanamadı. Kaydedilen hesaplar korundu.")
                return
            }
            move(Stage.HOME, "X ekranı yeniden açılıyor ($recoveries/3)")
            service.launchXHome(); tick(service, 800L); return
        }
        val observed = "$stage/$screen/$popup/${target.orEmpty()}"
        if (observed != lastObserved || now - lastObservedAt >= 5_000L) {
            OperationLog.i("ACCOUNT_SYNC", "stage=$stage screen=$screen popup=$popup target=${target.orEmpty()} saved=${processed.size} skipped=${skipped.size}")
            lastObserved = observed; lastObservedAt = now
        }
        if (now < nextActionAt) { service.requestAutomationTickExact(nextActionAt - now); return }
        if (stage == Stage.SAVING) { tick(service); return }
        if (navigationGate.wait(screen, now)) { tick(service, 300L); return }
        if (popup != PopupType.NONE) {
            if (popupSince == 0L) {
                popupSince = now
                val evidence = AccessibilityTree.snapshots(root, 100).filter {
                    it.clickable || it.className.orEmpty().contains("dialog", true) ||
                        it.viewId.orEmpty().contains("alert", true)
                }.take(16).joinToString(" | ") {
                    "${XDiagnosticSanitizer.sanitizeViewId(it.viewId)}:${XDiagnosticSanitizer.sanitizeLabel(it.text)}:${it.className?.substringAfterLast('.')}"
                }
                OperationLog.w("ACCOUNT_SYNC", "Uyarı @$target tür=$popup stage=$stage controls=$evidence")
            }
            if (popup == PopupType.UNKNOWN_DIALOG &&
                (stage == Stage.SWITCHER || stage == Stage.HARVEST || stage == Stage.SELECT)) {
                if (now - popupSince < 4_000L) tick(service, 500L)
                else skipTarget(service, "X hesap seçicisindeki hesap satırları doğrulanamadı")
                return
            }
            // Wait for the switch animation before dismissing; never approve an unknown dialog.
            if (now - popupSince < 60L) { tick(service, 40L); return }
            if (popupAttempts < 2) {
                popupAttempts++
                val closed = ScanPopupRecovery.dismiss(service, root, popup)
                OperationLog.w("ACCOUNT_SYNC", "Uyarı kapatma @$target deneme=$popupAttempts sonuç=$closed")
                tick(service, 1_000L)
            } else {
                service.pressBack()
                skipTarget(service, "X uyarısı kapatılamadı ($popup)")
            }
            return
        }
        popupSince = 0L
        popupAttempts = 0
        if (messages && recoverHomeTab(service, screen, now)) return
        when (stage) {
            Stage.HOME -> when (screen) {
                XScreen.HOME -> move(Stage.DRAWER, "Hesap menüsü açılıyor")
                XScreen.ACCOUNT_DRAWER -> onDrawerReady(root)
                XScreen.ACCOUNT_SWITCHER -> enterSwitcher()
                else -> { recoverNavigation(service, screen); return }
            }
            Stage.DRAWER -> when (screen) {
                XScreen.ACCOUNT_DRAWER -> onDrawerReady(root)
                XScreen.ACCOUNT_SWITCHER -> enterSwitcher()
                XScreen.HOME -> { openDrawer(service, root); return }
                else -> { recoverNavigation(service, screen); return }
            }
            Stage.SWITCHER -> when (screen) {
                XScreen.ACCOUNT_SWITCHER -> enterSwitcher()
                XScreen.ACCOUNT_DRAWER -> {
                    if (XNavigator.execute(service, root, NavigationCommand.OPEN_ACCOUNT_SWITCHER, target.orEmpty(), null))
                        navigationGate.issued(screen, now, XScreen.ACCOUNT_SWITCHER)
                    tick(service, 1_200L); return
                }
                XScreen.HOME -> move(Stage.DRAWER, "Hesap menüsü yeniden açılıyor")
                else -> { recoverNavigation(service, screen); return }
            }
            Stage.HARVEST -> {
                if (screen != XScreen.ACCOUNT_SWITCHER) { tick(service); return }
                AccountSwitcherInspector.visibleAccountHandles(root).forEach {
                    if (discovered.size < 10) discovered += XIdentityDetector.normalizeUsername(it)
                }
                val signature = ListViewportController.signature(root)
                stableHarvests = if (signature == harvestSignature) stableHarvests + 1 else 0
                harvestSignature = signature
                if (avatarBusy) { tick(service, 400L); return }
                if (stableHarvests >= 1 && signature != avatarPage) {
                    avatarPage = signature
                    shootRowAvatars(service, root)
                    tick(service, 800L)
                    return
                }
                publish("${discovered.size} açık oturum bulundu")
                val nowHarvest = SystemClock.elapsedRealtime()
                if (discovered.size >= 10) { finishHarvest(); return }
                // 27.51 stopped on the second identical paint, before the last row
                // finished scrolling into view. Confirm the bottom once, then stop.
                if (stableHarvests >= 2 && !harvestEndConfirmed) {
                    harvestEndConfirmed = true
                    if (ListViewportController.tryScrollForward(root) == ScrollAttemptResult.SCROLLED) {
                        harvestHoldUntil = nowHarvest + 900L
                        stableHarvests = 0
                        harvestSignature = null
                    }
                }
                if (nowHarvest < harvestHoldUntil) { tick(service, 200L); return }
                if (stableHarvests >= 2 && harvestEndConfirmed) finishHarvest()
                else if (ListViewportController.tryScrollForward(root) != ScrollAttemptResult.SCROLLED) {
                    stableHarvests++
                    if (stableHarvests >= 2 && harvestEndConfirmed) finishHarvest()
                }
            }
            Stage.SELECT -> {
                val wanted = target ?: run { finish(false, "Hedef hesap bulunamadı"); return }
                if (screen != XScreen.ACCOUNT_SWITCHER) { tick(service); return }
                if (XNavigator.clickExactHandle(service, root, wanted)) {
                    selectedAt = now
                    move(Stage.SETTLE, "@$wanted hesabı açılıyor")
                    tick(service, 300L); return
                }
                // Harvest may leave the list at its bottom. Search both directions, with a deadline.
                val signature = ListViewportController.signature(root)
                if (signature == searchSignature && !searchForward) searchForward = true
                searchSignature = signature
                val result = if (searchForward) ListViewportController.tryScrollForward(root)
                    else ListViewportController.tryScrollBackward(root)
                if (result != ScrollAttemptResult.SCROLLED) {
                    if (!searchForward) { searchForward = true; searchSignature = null }
                    else { skipTarget(service, "Açık oturumlar arasında bulunamadı"); return }
                }
            }
            Stage.SETTLE -> {
                val settle = (AutomationTuning.accountSwitchSettleMs / 20L).coerceIn(20L, 200L)
                when (AccountSelectionReturnPolicy.decide(screen, now - selectedAt, settle)) {
                    AccountSelectionReturnPolicy.Decision.WAIT -> { tick(service, 300L); return }
                    AccountSelectionReturnPolicy.Decision.CLOSE_SWITCHER -> {
                        service.closeAccountSwitcher()
                        tick(service, 650L); return
                    }
                    else -> move(Stage.VERIFY_DRAWER, "@${target} hesap menüsünden doğrulanıyor")
                }
            }
            Stage.VERIFY_DRAWER -> when (screen) {
                XScreen.HOME -> { openDrawer(service, root); return }
                XScreen.ACCOUNT_SWITCHER -> { service.closeAccountSwitcher(); tick(service, 650L); return }
                XScreen.ACCOUNT_DRAWER -> {
                    val account = AccountSwitcherInspector.readActiveDrawerAccount(root)
                    if (AccountScanPolicy.canRecord(target, account.username, account.followers, account.following)) {
                        OperationLog.i("ACCOUNT_SYNC", "Doğrulandı @${account.username} takipçi=${account.followers} takip=${account.following}")
                        pendingFollowers = account.followers
                        pendingFollowing = account.following
                        profileTries = 0
                        profileLeft = false
                        profileReturnAttempts = 0
                        val handle = account.username.orEmpty()
                        val avatar = com.atmacanext.app.data.settings.AccountAvatarStore.file(service, handle)
                        if (!followerScan && avatar.isFile && avatar.length() > 0) {
                            save(service, AccountSwitcherInspector.ProfileStats(account.followers, account.following),
                                null, service.resources.displayMetrics, cachedAvatar = true)
                            return
                        }
                        XNavigator.execute(service, root, NavigationCommand.OPEN_PROFILE_FROM_DRAWER, account.username.orEmpty(), null)
                        move(Stage.PROFILE_PHOTO, "@${account.username} profil resmi alınıyor")
                        tick(service, 350L); return
                    } else if (account.username != null && account.username != target) {
                        if (now - selectedAt < (AutomationTuning.accountSwitchSettleMs / 20L).coerceIn(20L, 200L)) {
                            tick(service, 250L); return
                        }
                        OperationLog.w("ACCOUNT_SYNC", "Hedef @$target; menüde @${account.username}. Yeniden seçiliyor.")
                        // Preserve the deadline when a selection did not actually take effect.
                        stage = Stage.SWITCHER
                    }
                }
                else -> { recoverNavigation(service, screen); return }
            }
            Stage.PROFILE_PHOTO -> {
                val followers = pendingFollowers
                val following = pendingFollowing
                if (followers == null || following == null) { move(Stage.VERIFY_DRAWER, "Hesap yeniden doğrulanıyor"); return }
                val waited = now - stageAt
                val metrics = service.resources.displayMetrics
                val nodes = AccessibilityTree.snapshots(root)
                val ownProfile = AccountProfileReturnPolicy.ownProfile(nodes, target)
                if (ownProfile && waited >= 280L) {
                    if (_state.value.mode == Mode.FOLLOWER_POOL) {
                        val handle = target ?: return
                        val checkpoint = if (resetFollowerCheckpoint) emptyList() else SharedFollowPool.checkpoint(service, handle)
                        val profileCount = AccountSwitcherInspector.readProfileStats(root).followers
                            ?.takeIf { AudienceCount.parse(it) != null }
                        val drawerCount = followers.takeIf { AudienceCount.parse(it) != null }
                        val scanCount = profileCount ?: drawerCount
                        if (resetFollowerCheckpoint && scanCount == null) {
                            skipTarget(service, "Takipçi sayısı okunamadı; başlangıç noktası korundu.")
                            return
                        }
                        if (profileCount != null && drawerCount != null &&
                            !AudienceCount.approximatelyEqual(profileCount, drawerCount)) {
                            OperationLog.i("FOLLOWER_POOL", "@$handle sayaç değişti: menü=$drawerCount profil=$profileCount; doğrulanan profil kullanıldı")
                        }
                        if (AudienceCount.parse(scanCount) == 0L) {
                            skipTarget(service, "Henüz karşılaştırılabilir takipçi listesi yok.")
                            return
                        }
                        if (XUiActions.clickProfileFollowers(service, root)) {
                            followerWindow = FollowerScanWindow(checkpoint, includeVisibleFollowers)
                            followerCheckpoint = checkpoint
                            followerCountAtScan = scanCount
                            followerResumeCursor = if (includeVisibleFollowers || resetFollowerCheckpoint) emptyList() else SharedFollowPool.scanCursor(service, handle)
                            followerCandidatesSaved = 0
                            followerRecordsAdded = 0
                            followerPageSince = 0L
                            followerScrollRetries = 0
                            followerPage = emptyList()
                            stableFollowerPage = emptyList()
                            followerTabAttempts = 0
                            move(Stage.FOLLOWER_LIST, "@$handle takipçileri okunuyor")
                            waitForFollowerFrame(service, 850L)
                            return
                        }
                        tick(service, 300L)
                        return
                    }
                    val minPx = (64 * metrics.density).toInt()
                    val maxPx = (160 * metrics.density).toInt()
                    val photo = ProfileAvatarEvidence.bounds(nodes, metrics.widthPixels, minPx, maxPx)
                    OperationLog.i("ACCOUNT_AVATAR", "@$target profil kare=${photo?.let { "${it.left},${it.top} ${it.width()}x${it.height()}" } ?: "yok"} beklenen=${waited}ms")
                    save(service, AccountSwitcherInspector.ProfileStats(followers, following), photo, metrics, profileVerified = true,
                        content = PilotProfileContent.read(nodes, target.orEmpty()))
                    return
                }
                if (screen == XScreen.ACCOUNT_DRAWER && profileTries++ < 2) {
                    XNavigator.execute(service, root, NavigationCommand.OPEN_PROFILE_FROM_DRAWER, target.orEmpty(), null)
                    tick(service, 300L); return
                }
                // The supplied device log opens the profile in 1.9–2.4 seconds.
                // A transient early frame must not save it without its picture.
                if (waited < 3_500L) { tick(service, 150L); return }
                OperationLog.w("ACCOUNT_AVATAR", "@$target profil ${waited}ms içinde açılmadı; fotoğrafsız çıkılıyor")
                if (_state.value.mode == Mode.FOLLOWER_POOL) skipTarget(service, "Kendi profil başlığı doğrulanamadı.")
                else save(service, AccountSwitcherInspector.ProfileStats(followers, following), null, metrics)
            }
            Stage.FOLLOWER_LIST -> { readFollowers(service, root, screen); return }
            Stage.SAVING -> Unit
            Stage.RETURN_PROFILE -> {
                val nodes = AccessibilityTree.snapshots(root)
                if (AccountScanPolicy.relationshipList(screen)) {
                    service.leaveScanList(screen)
                    navigationGate.issued(screen, now)
                    tick(service, 650L)
                    return
                }
                val action = AccountProfileReturnPolicy.decide(screen,
                    AccountProfileReturnPolicy.profilePresent(nodes), HomeTimelineEvidence.matches(nodes))
                if (action == AccountProfileReturnPolicy.Action.READY) {
                    profileLeft = true
                    OperationLog.i("ACCOUNT_PROFILE_RETURN", "@$target profilden çıkış doğrulandı screen=$screen")
                    nextAfterProfileReturn(service, screen)
                    return
                }
                if (action == AccountProfileReturnPolicy.Action.POP_PROFILE) {
                    val accepted = service.popProfile(target, forceSystemBack = profileReturnAttempts > 0)
                    profileReturnAttempts++
                    OperationLog.i("ACCOUNT_PROFILE_RETURN", "@$target deneme=$profileReturnAttempts kabul=$accepted screen=$screen; henüz çıkış sayılmadı")
                } else if (action == AccountProfileReturnPolicy.Action.LEAVE_DETAIL) {
                    // No corner taps: recover a confirmed detail surface within X.
                    service.closeAccountScanDetail()
                }
                // This transition delay is not divided by the user's speed setting.
                nextActionAt = now + 500L
                service.requestAutomationTickExact(500L)
                return
            }
            Stage.IDLE -> Unit
        }
        if (isActive) tick(service, 300L)
    }

    private fun onDrawerReady(root: AccessibilityNodeInfo?) {
        if (_state.value.mode == Mode.FOLLOWER_POOL) {
            val account = AccountSwitcherInspector.readActiveDrawerAccount(root)
            if (AccountScanPolicy.canRecord(target, account.username, account.followers, account.following)) {
                timedTarget = target
                targetStartedAt = SystemClock.elapsedRealtime()
                move(Stage.VERIFY_DRAWER, "@${target} açık oturumdan doğrulanıyor")
                return
            }
        }
        move(Stage.SWITCHER, "Hesap seçici açılıyor")
    }

    private fun timeoutReason(timeout: Long): String =
        if (stage == Stage.FOLLOWER_LIST) "Takipçi listesi önceki tarama noktasına kadar okunamadı. Kayıtlı nokta korundu. Eski takipçi artık listede yoksa başlangıç noktasını sıfırlayabilirsin."
        else "${timeout / 1_000} saniyede hesap doğrulanamadı ($stage)."

    private fun readFollowers(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen) {
        val handle = target ?: return
        val tab = RelationshipTabInspector.selectedTab(root)
        if (screen in setOf(XScreen.VERIFIED_FOLLOWERS_LIST, XScreen.FOLLOWING_LIST) &&
            tab != RelationshipTabInspector.FOLLOWERS && followerTabAttempts < 5) {
            followerTabAttempts++
            if (!XUiActions.clickFollowersTab(service, root)) ListGesture.left(service, root)
            waitForFollowerFrame(service, 850L)
            return
        }
        if (screen != XScreen.FOLLOWERS_LIST || tab != RelationshipTabInspector.FOLLOWERS) {
            waitForFollowerFrame(service, 350L)
            return
        }
        val reading = NonFollowerFollowingInspector.read(root)
        val rows = reading.rows.filter { it.evidence.visible && it.evidence.treeComplete }
        val viewport = root?.let { android.graphics.Rect().also(it::getBoundsInScreen) }
        val handles = VerifiedSourcePolicy.visible(reading.snapshots, handle, emptySet(), viewport)
        if (handles.isNotEmpty() && handles == followerPage) {
            val now = SystemClock.elapsedRealtime()
            if (now - followerPageSince < 1_700L) {
                waitForFollowerFrame(service, 350L)
            } else if (followerScrollRetries >= 2 || !scrollFollowerPage(service, root, rows, reading.snapshots)) {
                skipTarget(service, "Takipçi listesi ilerlemedi. Önceki tarama noktası korundu.")
            } else {
                followerScrollRetries++
                followerPageSince = now
                waitForFollowerFrame(service, 850L)
            }
            return
        }
        if (handles.isEmpty() || handles != stableFollowerPage) {
            stableFollowerPage = handles
            waitForFollowerFrame(service, 350L)
            return
        }
        val window = followerWindow ?: return
        when (val result = window.accept(handles)) {
            is FollowerScanWindow.Result.Invalid -> skipTarget(service, result.reason)
            is FollowerScanWindow.Result.Finished -> {
                val previousCount = SharedFollowPool.checkpointCount(service, handle)
                val added = try {
                    SharedFollowPool.recordScan(service, handle, result.next, result.newFollowers,
                        creditReturns = !includeVisibleFollowers, clearCursor = !includeVisibleFollowers,
                        checkpointCount = followerCountAtScan.takeUnless { includeVisibleFollowers && followerCheckpoint.isNotEmpty() })
                } catch (_: Exception) {
                    skipTarget(service, "Havuz yazılamadı; önceki tarama noktası korundu.")
                    return
                }
                val totalAdded = followerRecordsAdded + added
                processed += handle
                val note = if (includeVisibleFollowers) "${result.newFollowers.size} görünür takipçi okundu · $added yeni havuz kaydı."
                    else if (followerCheckpoint.isEmpty()) "Başlangıç noktası kaydedildi."
                    else "${result.newFollowers.size} yeni takipçi görüldü · $totalAdded yeni havuz kaydı."
                val countNote = followerCountAtScan?.let { current ->
                    when {
                        resetFollowerCheckpoint || previousCount == null -> " Takipçi sayısı: $current."
                        AudienceCount.approximatelyEqual(previousCount, current) -> " Takipçi sayısı yaklaşık aynı ($previousCount → $current)."
                        else -> " Takipçi sayısı: $previousCount → $current."
                    }
                }.orEmpty()
                addFollowerResult("@$handle · $note$countNote")
                target = AccountScanPolicy.next(discovered, processed, skipped)
                if (target == null) finish(skipped.isEmpty(), "${processed.size} hesap tarandı · ${skipped.size} hesap doğrulanamadı.")
                else {
                    move(Stage.HOME, "Sıradaki hesap açılıyor")
                    service.leaveScanList(screen)
                    waitForFollowerFrame(service, 750L)
                }
            }
            FollowerScanWindow.Result.More -> {
                val candidates = window.candidatesBeforeCheckpoint()
                val newlyRead = candidates.drop(followerCandidatesSaved)
                val resumed = followerResumeCursor.isNotEmpty() && handles.toSet().containsAll(followerResumeCursor)
                val cursor = handles.takeLast(2)
                val replaying = followerResumeCursor.isNotEmpty() && !resumed
                if (newlyRead.isNotEmpty() || !replaying) {
                    try {
                        followerRecordsAdded += SharedFollowPool.recordScan(service, handle, followerCheckpoint,
                            newlyRead, creditReturns = false, cursor = cursor.takeUnless { replaying })
                    } catch (_: Exception) {
                        skipTarget(service, "Havuz yazılamadı; önceki tarama noktası korundu.")
                        return
                    }
                    followerCandidatesSaved = candidates.size
                }
                if (resumed) {
                    followerResumeCursor = emptyList()
                    OperationLog.i("FOLLOWER_POOL", "@$handle kayıtlı tarama noktasından devam ediyor")
                }
                val scanStatus = if (replaying) "Kayıtlı tarama noktası aranıyor" else "$followerCandidatesSaved aday okundu"
                publish("@$handle · $scanStatus · $followerRecordsAdded yeni havuz kaydı")
                followerPage = handles
                followerPageSince = SystemClock.elapsedRealtime()
                followerScrollRetries = 0
                if (!scrollFollowerPage(service, root, rows, reading.snapshots))
                    skipTarget(service, "Takipçi listesi kaydırılamadı. Önceki tarama noktası korundu.")
                else waitForFollowerFrame(service, 850L)
            }
        }
    }

    private fun scrollFollowerPage(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?,
                                   rows: List<NonFollowerFollowingInspector.Row>, snapshots: List<NodeSnapshot>): Boolean =
        NonFollowerFollowingScroller.scroll(service, root, rows, true, snapshots, precision = true) ||
            ListViewportController.tryScrollUserRowsForward(root) == ScrollAttemptResult.SCROLLED

    private fun addFollowerResult(message: String) {
        _state.value = _state.value.copy(followerResults = _state.value.followerResults + message)
        OperationLog.i("FOLLOWER_POOL", message)
    }

    private fun waitForFollowerFrame(service: AtmacaAccessibilityService, delay: Long) {
        nextActionAt = SystemClock.elapsedRealtime() + delay
        service.requestAutomationTickExact(delay)
    }

    private fun shootRowAvatars(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?) = Unit

    private fun openDrawer(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?) {
        val clicked = XNavigator.execute(service, root, NavigationCommand.OPEN_ACCOUNT_DRAWER, "", null)
        if (clicked) navigationGate.issued(XScreen.HOME, SystemClock.elapsedRealtime(), XScreen.ACCOUNT_DRAWER)
        OperationLog.i("ACCOUNT_SYNC", "Hesap menüsü açma sonucu=$clicked stage=$stage")
        // Wait for the drawer animation before another click can close it again.
        tick(service, 1_200L)
    }

    private fun recoverHomeTab(service: AtmacaAccessibilityService, screen: XScreen, now: Long): Boolean {
        if (!service.openHomeTabForScan()) return false
        navigationGate.issued(screen, now, XScreen.HOME)
        OperationLog.i("ACCOUNT_SYNC", "X alt menüsünden Ana Sayfa açılıyor; tarama oturumu korunuyor")
        tick(service, 650L)
        return true
    }

    private fun recoverNavigation(service: AtmacaAccessibilityService, screen: XScreen) {
        val now = SystemClock.elapsedRealtime()
        if (AccountScanPolicy.relationshipList(screen)) {
            val accepted = service.leaveScanList(screen)
            navigationGate.issued(screen, now)
            OperationLog.i("ACCOUNT_SYNC", "Liste ekranından çıkış ekran=$screen kabul=$accepted")
            tick(service, 650L)
            return
        }
        if (screen in setOf(XScreen.UNKNOWN, XScreen.EXPLORE) && recoverHomeTab(service, screen, now)) return
        // Leaving a profile flashes an empty window. That is not a dead end.
        if (screen == XScreen.UNKNOWN && now - stageAt < 700L) { tick(service, 250L); return }
        if (++recoveries > 8) {
            finish(false, "Hesap menüsüne ulaşılamadı ($screen). Kaydedilen hesaplar korundu.")
            return
        }
        OperationLog.w("ACCOUNT_SYNC", "Beklenmeyen ekran=$screen stage=$stage; ana ekrana dönüş $recoveries/8")
        if (screen == XScreen.UNKNOWN) {
            if (stage != Stage.HOME) move(Stage.HOME, "Hesap menüsü için ana ekrana dönülüyor")
            service.launchXHomeFresh()
            tick(service, 800L)
            return
        }
        service.pressBack()
        move(Stage.HOME, "Hesap menüsü için ana ekrana dönülüyor")
        tick(service, 1_000L)
    }

    private fun enterSwitcher() {
        if (_state.value.mode == Mode.IMPORT && !harvestDone) move(Stage.HARVEST, "Açık oturumlar okunuyor")
        else beginSelection()
    }
    private fun finishHarvest() {
        if (discovered.isEmpty()) { finish(false, "X hesap seçicisinde okunabilir oturum bulunamadı."); return }
        harvestDone = true
        target = AccountScanPolicy.next(discovered, processed, skipped)
        if (target == null) finish(true, "${processed.size} hesap eklendi") else beginSelection()
    }
    private fun skipTarget(service: AtmacaAccessibilityService, reason: String) {
        val failedHandle = target
        if (_state.value.mode !in setOf(Mode.IMPORT, Mode.FOLLOWER_POOL) || failedHandle == null) {
            finish(false, "${failedHandle?.let { "@$it: " }.orEmpty()}$reason"); return
        }
        skipped += failedHandle
        if (_state.value.mode == Mode.FOLLOWER_POOL) {
            val saved = if (stage == Stage.FOLLOWER_LIST && followerCandidatesSaved > 0)
                " $followerCandidatesSaved aday okundu · $followerRecordsAdded yeni kayıt havuza yazıldı." else ""
            addFollowerResult("@$failedHandle · $reason$saved")
        }
        OperationLog.w("ACCOUNT_SYNC", "@$failedHandle atlandı: $reason")
        target = AccountScanPolicy.next(discovered, processed, skipped)
        if (target == null) {
            finish(false, "${processed.size} hesap kaydedildi; ${skipped.size} hesap okunamadı. Kayıtlara bak.")
        } else {
            move(Stage.HOME, "Sıradaki hesap deneniyor; ${skipped.size} hesap atlandı")
            service.launchXHome(); tick(service, 800L)
        }
    }

    private fun beginSelection() {
        if (timedTarget != target) {
            popupAttempts = 0; popupSince = 0L
            timedTarget = target; targetStartedAt = SystemClock.elapsedRealtime()
        }
        searchForward = false; searchSignature = null
        move(Stage.SELECT, "@${target} hesabı seçiliyor")
    }
    private fun save(
        service: AtmacaAccessibilityService,
        stats: AccountSwitcherInspector.ProfileStats,
        photo: android.graphics.Rect?,
        metrics: android.util.DisplayMetrics,
        profileVerified: Boolean = false,
        content: PilotProfileContent? = null,
        cachedAvatar: Boolean = false,
    ) {
        val handle = target ?: return
        val token = generation
        move(Stage.SAVING, if (cachedAvatar) "@$handle kayıtlı profil resmi korunuyor" else "@$handle profil resmi alınıyor")
        val done = java.util.concurrent.atomic.AtomicBoolean(false)
        fun usable(bitmap: android.graphics.Bitmap?): Boolean {
            if (bitmap == null) return false
            if (com.atmacanext.app.data.settings.AccountAvatarStore.looksLikeText(bitmap)) {
                OperationLog.w("ACCOUNT_AVATAR", "@$handle kesilen yer yazı, fotoğraf değil")
                return false
            }
            if (com.atmacanext.app.data.settings.AccountAvatarStore.matchesOther(service, handle, bitmap)) {
                OperationLog.w("ACCOUNT_SYNC", "@$handle profil resmi başka hesabın kopyasıydı, kaydedilmedi")
                return false
            }
            return true
        }
        fun persist(bitmap: android.graphics.Bitmap?) {
            synchronized(this@AccountSyncController) {
                if (generation != token || !isActive || stage != Stage.SAVING || target != handle || !done.compareAndSet(false, true)) {
                    bitmap?.recycle()
                    return
                }
                if (bitmap != null) {
                    val kept = runCatching { com.atmacanext.app.data.settings.AccountAvatarStore.write(service, handle, bitmap) }.getOrDefault(false)
                    if (!kept) OperationLog.w("ACCOUNT_SYNC", "@$handle profil resmi kaydedilmedi")
                    bitmap.recycle()
                }
                saveJob = scope.launch {
                    try {
                        val existing = AppServices.repository.snapshotAccountDomains().firstOrNull {
                            XIdentityDetector.normalizeUsername(it.username) == handle
                        }
                        ensureActive()
                        val account = existing?.copy(followers = stats.followers!!, following = stats.following!!)
                            ?: Account(UUID.nameUUIDFromBytes("x:$handle".toByteArray()).toString(), "@$handle", "",
                                stats.followers!!, stats.following!!, "—", 100, AccountAccent.BLUE)
                        AppServices.repository.upsertSyncedAccount(account)
                        content?.let { com.atmacanext.app.data.settings.TweetTextPool.rememberProfile(service, account.id, it) }
                        com.atmacanext.app.data.settings.AccountPulse.noteScan(service, handle, stats.followers, stats.following)
                        service.runOnAutomationThread { saved(token, handle, cachedAvatar) }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (error: Exception) {
                        service.runOnAutomationThread {
                            synchronized(this@AccountSyncController) {
                                if (generation == token && isActive) finish(false,
                                    if (error is IllegalArgumentException) error.message ?: "Hesap sınırı doldu"
                                    else "@$handle kaydedilemedi. Yeniden dene.")
                            }
                        }
                    }
                }
            }
        }
        if (!profileVerified) { persist(null); return }
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (generation != token || !isActive || stage != Stage.SAVING || done.get()) return@postDelayed
            if (photo != null) {
                service.captureProfileRegion(handle, photo) { bitmap ->
                    if (usable(bitmap)) persist(bitmap) else { bitmap?.recycle(); persist(null) }
                }
            } else {
                val top = (90 * metrics.density).toInt()
                val bottom = (420 * metrics.density).toInt().coerceAtMost(metrics.heightPixels - 1)
                val header = android.graphics.Rect(0, top, metrics.widthPixels, bottom)
                service.captureProfileRegion(handle, header) { bitmap ->
                    if (bitmap == null) { persist(null); return@captureProfileRegion }
                    val pixels = IntArray(bitmap.width * bitmap.height)
                    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                    val minSize = (56 * metrics.density).toInt()
                    val maxSize = (220 * metrics.density).toInt()
                    val box = AvatarPixels.square(pixels, bitmap.width, bitmap.height, minSize, maxSize)
                    val crop = if (box == null) null else runCatching {
                        android.graphics.Bitmap.createBitmap(bitmap, box[0], box[1], box[2], box[2])
                    }.getOrNull()
                    bitmap.recycle()
                    OperationLog.i("ACCOUNT_AVATAR", "@$handle profil başlığı=${box?.let { "${it[0]},${it[1]} ${it[2]}" } ?: "yok"}")
                    if (crop != null && usable(crop)) persist(crop) else { crop?.recycle(); persist(null) }
                }
            }
        }, 30L)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (done.get()) return@postDelayed
            OperationLog.w("ACCOUNT_AVATAR", "@$handle ekran görüntüsü yetişmedi; hesap fotoğrafsız kaydediliyor")
            persist(null)
        }, 1_400L)
    }
    @Synchronized private fun saved(token: Long, handle: String, cachedAvatar: Boolean) {
        if (token != generation || !isActive || stage != Stage.SAVING) return
        processed += handle
        recoveries = 0
        profileReturnAttempts = 0
        val service = serviceRef?.get() ?: return
        if (cachedAvatar) {
            nextAfterProfileReturn(service, XScreen.ACCOUNT_DRAWER)
        } else {
            move(Stage.RETURN_PROFILE, "@$handle kaydedildi; profilden çıkış doğrulanıyor")
            service.requestAutomationTickExact(40L)
        }
    }
    private fun nextAfterProfileReturn(service: AtmacaAccessibilityService, screen: XScreen) {
        val handle = target ?: return
        if (_state.value.mode == Mode.SWITCH) { finish(true, "@$handle artık X'te etkin"); return }
        target = AccountScanPolicy.next(discovered, processed, skipped)
        if (target == null) { finish(skipped.isEmpty(), "${processed.size} hesap güncellendi, ${skipped.size} hesap okunamadı"); return }
        move(if (screen == XScreen.HOME) Stage.DRAWER else Stage.SWITCHER, "@$target için hesap menüsüne geçiliyor")
        tick(service, 100L)
    }
    private fun move(next: Stage, message: String) {
        stage = next; stageAt = SystemClock.elapsedRealtime(); nextActionAt = 0L; publish(message)
        OperationLog.i("ACCOUNT_SYNC", "$next | $message")
    }
    private fun publish(message: String) {
        _state.value = _state.value.copy(message = message, discovered = discovered.size,
            processed = processed.size, skipped = skipped.size, target = target?.let { "@$it" })
    }
    private fun tick(service: AtmacaAccessibilityService, delay: Long = 450L) {
        val wait = AutomationTuning.scaleDelay(delay).coerceIn(120L, 800L)
        nextActionAt = SystemClock.elapsedRealtime() + wait
        service.requestAutomationTickExact(wait)
    }
    private fun finish(success: Boolean, message: String, returnToApp: Boolean = true) {
        generation++; saveJob?.cancel(); saveJob = null; stage = Stage.IDLE
        _state.value = _state.value.copy(active = false, completed = success, failed = !success,
            message = message, processed = processed.size, discovered = discovered.size, skipped = skipped.size)
        OperationLog.i("SYNC", message)
        if (returnToApp) {
            val token = generation
            serviceRef?.get()?.let { service ->
                service.runOnAutomationThread {
                    synchronized(this@AccountSyncController) {
                        if (token == generation && !isActive) service.launchAtmaca { returned ->
                            synchronized(this@AccountSyncController) {
                                if (!returned && token == generation && !isActive) {
                                    _state.value = _state.value.copy(message = "$message. Android dönüşü engelledi; Atmaca Next'i aç.")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    private fun automationBusy(): Boolean {
        if (AppServices.ready && AppServices.orchestrator.state.value.isActive) return true
        val s = AutomationController.state.value
        return s.taskId != null && s.status !in setOf(RuntimeStatus.IDLE, RuntimeStatus.COMPLETED, RuntimeStatus.FAILED)
    }
}
