package com.atmacanext.app.automation

import com.atmacanext.app.data.settings.SharedFollowPool
import android.view.accessibility.AccessibilityNodeInfo
import com.atmacanext.app.ai.EditorialText
import com.atmacanext.app.ai.PublicationProfile
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.ScheduledTask
import com.atmacanext.app.domain.engine.ProfileFollowTarget
import com.atmacanext.app.domain.model.TaskType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.UUID
import kotlin.math.min

enum class RuntimeStatus {
    IDLE, PREPARING, NAVIGATING, SWITCHING_ACCOUNT, RUNNING, VERIFYING, WAITING,
    RECOVERING, COOLDOWN, PAUSED, COMPLETED, FAILED,
}

enum class XFlowStage {
    VERIFY_ACCOUNT,
    OPEN_REQUIRED_SURFACE,
    SEEK_UNFOLLOW_DEPTH,
    PROCESS_UNFOLLOW,
    OPEN_VERIFIED_OWN_PROFILE,
    OPEN_MY_FOLLOWERS,
    FIND_RECENT_FOLLOWER,
    LOCATE_SOURCE_ROW,
    RETURN_VERIFIED_SOURCE,
    RETURN_DISCOVERY_TARGET,
    OPEN_SOURCE_PROFILE,
    OPEN_SOURCE_FOLLOWERS,
    OPEN_VERIFIED_TAB,
    PROCESS_VERIFIED_FOLLOW,
    OPEN_TARGET_LINK,
    OPEN_OWN_LISTS,
    SELECT_OWN_LIST,
    PERFORM_LINK_ACTION,
    OPEN_COMPOSER,
    FILL_COMPOSER,
    SUBMIT_COMPOSER,
    OPEN_DISCOVERY_TARGET,
    SEARCH_DISCOVERY_TARGET,
    SCAN_LATEST_TWEETS,
    OPEN_ENGAGEMENT,
    PROCESS_ENGAGEMENT,
    OPEN_ENGAGER_PROFILE,
    RETURN_ENGAGEMENT,
    WAIT_INTERVAL,
    LIKE_SENT_REPLY,
    OPEN_PEER_PROFILE,
    SCAN_PEER_POST,
    OPEN_PEER_POST,
    ENGAGE_PEER_POST,
}

data class AutomationRuntimeState(
    val sessionId: String? = null,
    val taskId: String? = null,
    val username: String? = null,
    val taskType: TaskType? = null,
    val action: AutomationAction? = null,
    val status: RuntimeStatus = RuntimeStatus.IDLE,
    val verifiedCount: Int = 0,
    /** Total verified target for all cycles. */
    val limit: Int = 1,
    val repeatCount: Int = 1,
    val perCycleLimit: Int = 1,
    val intervalMinutes: Int = 1,
    val cycleIndex: Int = 0,
    val cycleWaitUntil: Long? = null,
    val message: String = "Motor hazır",
    val lastTarget: String? = null,
    val lastActionAt: Long? = null,
    val activeScreen: XScreen = XScreen.UNKNOWN,
    val detectedAccount: String? = null,
    val accountVerified: Boolean = false,
    val navigationRecoveries: Int = 0,
    val popupRecoveries: Int = 0,
    val listScrolls: Int = 0,
    val listRecoveries: Int = 0,
    val cooldownUntil: Long? = null,
    val rateLimitRetries: Int = 0,
    val flowStage: XFlowStage = XFlowStage.VERIFY_ACCOUNT,
    val depthUniqueUsers: Int = 0,
    val sourceIndex: Int = 0,
    val sourceHandle: String? = null,
    val unfollowRevertCount: Int = 0,
    val accountTaskBlocked: Boolean = false,
    val resultNeedsReview: Boolean = false,
    val linkProgress: Int = 0,
    val actionProgress: Int = 0,
    /** This account has no more usable targets. The batch must move on; the task stays resumable. */
    val discoveryReleased: Boolean = false,
    val quotePostedKeys: String? = null,
    val quotePendingKey: String? = null,
)

/**
 * Atmaca V24 task motoru. Eski görev state-machine'ini kullanmaz.
 *
 * Kurallar:
 * - Aynı anda tek session.
 * - Her görevden önce foreground paket + aktif @handle doğrulanır.
 * - Her node her event'te yeniden bulunur; node cache yoktur.
 * - Sayaç yalnız görünür postcondition doğrulanınca artar.
 * - Stop session kimliğini geçersiz kılar; gecikmiş callback tıklayamaz.
 * - Sabit ekran koordinatı kullanılmaz.
 */
object AutomationController {
    private const val TICK_MS = 250L
    private const val UI_TIMEOUT_MS = 6_000L
    private const val ACTION_TIMEOUT_MS = 5_000L
    private const val MAX_NAV_RECOVERIES = 4
    private const val MAX_STAGE_ATTEMPTS = 12
    private const val FOLLOWING_DEPTH_TARGET = 100
    private const val MAX_DEPTH_SCROLLS = 250
    private const val END_STABLE_COUNT = 2
    private val PREVIOUS_ACCOUNT_LISTS = setOf(
        XScreen.PROFILE,
        XScreen.FOLLOWERS_LIST,
        XScreen.FOLLOWING_LIST,
        XScreen.VERIFIED_FOLLOWERS_LIST,
    )
    private val DISCOVERY_HANDOFF_SCREENS = PREVIOUS_ACCOUNT_LISTS + setOf(
        XScreen.TWEET_DETAIL,
        XScreen.ENGAGEMENT_LIST,
    )
    private const val UNFOLLOW_END_STABLE_COUNT = 6
    private const val UNFOLLOW_SCROLL_SETTLE_MS = 900L
    private const val UNFOLLOW_RESULT_STABLE_MS = 650L
    private const val MIN_DISCOVERY_AGE_MINUTES = 90L
    private const val DISCOVERY_TWEET_LIMIT = 5

    private enum class PendingKind { UNFOLLOW, FOLLOW, ENGAGER_FOLLOW, DIRECT_FOLLOW, LIKE, RETWEET, BOOKMARK, POST }
    private data class PendingAction(
        val kind: PendingKind,
        val target: String?,
        val startedAt: Long = System.currentTimeMillis(),
        val confirmationClicked: Boolean = false,
        val postText: String? = null,
        val inlineReply: Boolean = false,
        val ownRepliesBefore: Set<String> = emptySet(),
        val sentNoticeWasVisible: Boolean = false,
        val formClearedAt: Long? = null,
        val unchangedFollowSince: Long? = null,
        val poolAlreadyFollower: Boolean = false,
    )

    private val _state = MutableStateFlow(AutomationRuntimeState())
    val state = _state.asStateFlow()
    @Volatile var pilotObservation: com.atmacanext.app.ai.PilotScreenObservation? = null
        private set

    internal fun observeForPilot(root: AccessibilityNodeInfo?, screen: XScreen, popup: PopupType,
                                 nodes: List<NodeSnapshot>) {
        pilotObservation = pilotReading(root, screen, popup, nodes)
    }

    private fun pilotReading(root: AccessibilityNodeInfo?, screen: XScreen, popup: PopupType,
                             nodes: List<NodeSnapshot>): com.atmacanext.app.ai.PilotScreenObservation? {
        if (root?.packageName?.toString() != AtmacaAccessibilityService.X_PACKAGE) return null
        val current = _state.value.copy(activeScreen = screen)
        val labels = nodes.filter { it.visible && !it.editable }
            .mapNotNull { it.text ?: it.contentDescription }.filter(String::isNotBlank).take(40).map { it.take(100) }
        val fingerprint = (screen.name + popup.name + nodes.filter { it.visible && !it.editable }.take(160)
            .joinToString("|") { "${it.text}:${it.contentDescription}:${it.bounds.top}:${it.bounds.bottom}" }).hashCode().toString()
        return com.atmacanext.app.ai.PilotScreenObservation(current, AutomationStallPolicy.signature(current),
            fingerprint, System.currentTimeMillis(), popup, pendingAction != null || quoteSubmitIssued || quoteMenuAt != 0L || linkedPost?.awaitingActionResult == true,
            settling = System.currentTimeMillis() < nextActionNotBefore || navigationRecoveryReturning || unfollowRecoveryReturning,
            moving = nonFollowerViewportGate.pending || discoveryPagination.pending,
            loading = NavigationSurfaceEvidence.loading(nodes),
            ownProfile = AccountProfileReturnPolicy.ownProfile(nodes, current.username), labels = labels)
    }

    fun requestPilotRead() {
        serviceRef?.get()?.requestAutomationTickExact(0L)
    }

    fun applyPilotMove(expected: com.atmacanext.app.ai.PilotScreenObservation,
                       move: com.atmacanext.app.ai.PilotMove, source: String): Boolean {
        val service = serviceRef?.get() ?: return false
        return service.runOnAutomationThread {
            val current = _state.value
            if (linkedPost != null || !isSessionActive(current) || current.status == RuntimeStatus.PAUSED ||
                AccountSyncController.isActive || !com.atmacanext.app.core.AppServices.pilotEnabled ||
                !appServicesQueueRunning(current)) return@runOnAutomationThread
            val root = service.freshPilotRoot() ?: return@runOnAutomationThread
            val nodes = AccessibilityTree.snapshots(root)
            val screen = ScreenDetector.detect(root, nodes)
            val popup = PopupClassifier.classify(nodes)
            val fresh = pilotReading(root, screen, popup, nodes) ?: return@runOnAutomationThread
            if (!com.atmacanext.app.ai.FastPilotPolicy.matches(expected, fresh) ||
                move !in com.atmacanext.app.ai.FastPilotPolicy.allowed(fresh, System.currentTimeMillis())) return@runOnAutomationThread
            val acted = when (move) {
                com.atmacanext.app.ai.PilotMove.REFRESH -> { service.requestAutomationTickExact(40L); true }
                com.atmacanext.app.ai.PilotMove.DISMISS -> PopupHandler.handle(root, popup).type in
                    setOf(PopupResolutionType.DISMISSED, PopupResolutionType.RETRIED)
                com.atmacanext.app.ai.PilotMove.BACK -> XUiActions.clickVisibleBack(service, root)
                com.atmacanext.app.ai.PilotMove.OPEN_FOLLOWING -> XUiActions.clickProfileFollowing(service, root)
                com.atmacanext.app.ai.PilotMove.NONE -> false
            }
            if (acted) {
                val note = "$source: ${move.name}; aynı görev ve ilerleme korunuyor"
                com.atmacanext.app.ai.PilotBoard.lastMove = note
                OperationLog.i("PILOT_FAST", note)
                if (move != com.atmacanext.app.ai.PilotMove.REFRESH) {
                    nextActionNotBefore = System.currentTimeMillis() + 500L
                    service.requestAutomationTickExact(500L)
                }
            }
        }
    }

    private fun appServicesQueueRunning(current: AutomationRuntimeState): Boolean = runCatching {
        val queue = com.atmacanext.app.core.AppServices.orchestrator.state.value
        queue.status == com.atmacanext.app.domain.model.QueueStatus.RUNNING && queue.currentItem?.taskId == current.taskId
    }.getOrDefault(false)

    private var serviceRef: WeakReference<AtmacaAccessibilityService>? = null
    private var peerPost: DiscoveryTweetOpenRecovery.Attempt? = null
    private var peerHandle = ""
    private var peerAction = 0
    private var peerScrolls = 0
    private var peerAtTop = false
    private var peerBest: AccountEngagementTweetPolicy.Post? = null
    private var peerCandidateSince = 0L
    private var peerCandidateKey: String? = null
    private var activeTask: ScheduledTask? = null
    private var preparedContents: List<String> = emptyList()
    private var engagerHandle: String? = null
    private var engagerReplyKey: String? = null
    private var engagerParentSignature = ""
    private var engagerParentKeys = emptyList<String>()
    private var engagerParentAuthor: String? = null
    private var engagementOpenAttempts = 0
    private var engagementRestoreAttempts = 0
    private var commenterAdvanceRequired = false
    private val skippedReplyKeys = LinkedHashSet<String>()
    private val replyOpenAttempts = LinkedHashMap<String, Int>()
    private var discoveryReturnLastBackAt = 0L
    private var engagerReturnLastBackAt = 0L
    private var loadingSince = 0L
    private var loadingRecoveries = 0
    private var lastLoadingBackAt = 0L
    private var discoveryCandidateKey: String? = null
    private var discoveryCandidateSince = 0L
    private var discoveryOpenAttempt: DiscoveryTweetOpenRecovery.Attempt? = null
    private var quoteReplyPost: DiscoveryTweetOpenRecovery.Attempt? = null
    private var quoteEditorScrolls = 0
    private var quoteResultScrolls = 0
    private var quoteSubmitIssued = false
    private var quoteSendNoticeBefore = false
    private var quoteSendNoticeReset = true
    private val quotePostedKeys = LinkedHashSet<String>()
    private val quoteCheckpointScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var quoteCheckpointToken: String? = null
    @Volatile private var quoteCheckpointSaving: String? = null
    private var discoveryTargets: List<String> = emptyList()
    private var activeSessionToken: String? = null
    private var pendingAction: PendingAction? = null
    private var ownListSectionSeen = false
    private var crossFollowSources: List<String> = emptyList()
    private var crossFollowSource = 0
    private var memberFollowStopAt = Int.MAX_VALUE
    private var stageStartedAt = 0L
    private var stageAttempts = 0
    private var linkedPost: LinkedPostEngagement? = null
    internal val readingLinkedPost: Boolean get() = linkedPost != null
    internal fun postReadDelay(now: Long): Long =
        TaskFlowPolicy.readDelay(_state.value.flowStage, nextActionNotBefore, now)
    @Volatile private var nextActionNotBefore = 0L
    private var quoteMenuAt = 0L
    private var tweetFabAt = 0L
    private var tweetHomeAt = 0L
    private val switchTransition = AccountSwitchTransition()
    private var accountSettleUntil = 0L
    private var accountSelectionMade = false
    private var accountReturnStartedAt = 0L
    private var accountReturnLastBackAt = 0L
    private var accountReturnAttempts = 0
    private val accountNavigationGate = AccountNavigationGate()
    private val verifiedSourceCandidates = LinkedHashSet<String>()
    private var verifiedFollowingObservedAt = 0L
    private var verifiedFollowingStableAt = 0L
    private val verifiedPaging = VerifiedListPaging(allowAmbiguousScroll = true, continueAtAmbiguousEnd = true)
    private val memberPaging = VerifiedListPaging(allowAmbiguousScroll = true)
    private var followHealth = VerifiedFollowHealth()
    private var knownVerifiedFollows: Set<String>? = null
    private var cycleStartProgress = 0
    private var unfollowIssuedCount = 0
    private var navRecoveries = 0
    private var popupRecoveries = 0
    private var listScrolls = 0
    private var listEndStable = 0
    private var lastListSignature = ""
    private var unfollowScrollArmedAt = 0L
    private var unfollowScrollBase = ""
    private var discoveryReopenAttempts = 0
    private var discoveryHandoffEscapes = 0
    /** True after this run has actually landed on the discovery target. Search must not back off it. */
    private var discoveryReachedTarget = false
    private var replyComposerOpened = false
    private var stallRecoverySignature = ""
    private var stallRecoveryAttempts = 0
    private val loopGuard = LoopGuard()

    // Use concrete constructors here. This source is also compiled by the
    // APK patch pipeline, where Kotlin inline-only zero-argument helpers must
    // never survive as runtime calls.
    private val processedHandles = LinkedHashSet<String>()
    private val skippedHandles = LinkedHashSet<String>()
    private val depthHandles = LinkedHashSet<String>()
    private val unfollowBeforeAnchorHandles = LinkedHashSet<String>()
    private val sourceHandles = LinkedHashSet<String>()
    private var navigationRecoveryReturning = false
    private var navigationRecoveryStartedAt = 0L
    private var navigationRecoveryGeneration = 0L
    private var navigationRestartAttempts = 0
    private var unfollowRecoveryReturning = false
    private var unfollowNoConfirmationSince = 0L
    private var queueOwnsCycleWait = false
    private var sourceHandle: String? = null
    private var exhaustedSourceHandle: String? = null
    private var parentSourceHandle: String? = null
    private var fallbackFollowersOpened = false
    private var unfollowProfileStatClickIssued = false
    private var unfollowAnchorPending = false
    private var unfollowNeedForwardScroll = false
    private var unfollowReverseMode = false
    private var unfollowFollowObservedAt = 0L

    private var nonFollowerFollowingRun = NonFollowerFollowingRun()
    private val nonFollowerViewportGate = NonFollowerViewportGate()
    private val nonFollowerScrollBoundary = NonFollowerScrollBoundary()
    private var nonFollowerAtTop = false
    private var nonFollowerViewport = ""
    private var nonFollowerProbeHandle: String? = null
    private var nonFollowerProbeSince = 0L
    private var nonFollowerProbeSignature = ""
    private var nonFollowerUnknownViewports = 0
    private var nonFollowerScrollMisses = 0
    private var nonFollowerScrollGeneration = 0L
    private var nonFollowerSeekingOverlap = false
    private var nonFollowerOverlapAttempts = 0
    private var nonFollowerSurfaceReturnAt = 0L

    private var poolLines: List<String> = emptyList()
    private var poolCursor = 0
    private var tweetLines: List<String> = emptyList()
    private var tweetCursor = 0
    private var publicationProfile: PublicationProfile? = null
    private var discoverySearchStep = 0
    private var discoverySearchSubmitted = false
    private var discoveryQueryWrittenAt = 0L
    private var discoveryResultAttempts = 0
    private var discoveryResultTappedAt = 0L
    private var lastDiscoveryDiagnosticAt = 0L
    private var discoveryTargetIndex = 0
    private var discoveryTweetKey: String? = null
    private val discoveryPagination = DiscoveryPaginationPace()
    private var discoveryPageResult: Boolean? = null
    private var discoveryPageGeneration = 0L
    private var discoveryPageFailures = 0
    private var repostListWindow: Int? = null

    private fun pacedEngagementTask(): Boolean = _state.value.taskType in setOf(TaskType.COMMENTER_FOLLOW, TaskType.RETWEETER_FOLLOW)

    private fun readDiscoveryPage(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, now: Long): Boolean {
        if (!pacedEngagementTask() || !discoveryPagination.pending) return false
        when (discoveryPagination.read(DiscoveryPaginationPace.signature(AccessibilityTree.snapshots(root)), now)) {
            DiscoveryPaginationPace.Reading.WAIT -> { service.requestAutomationTickExact(120L); return true }
            DiscoveryPaginationPace.Reading.MOVED -> {
                discoveryPageFailures = 0
                listScrolls++; listEndStable = 0; discoveryPageResult = true
                _state.value = _state.value.copy(listScrolls = listScrolls)
                stageStartedAt = now
            }
            DiscoveryPaginationPace.Reading.STILL -> { discoveryPageFailures = 0; discoveryPageResult = false }
            else -> {
                discoveryPageResult = null
                if (++discoveryPageFailures >= 3) {
                    discoveryPageFailures = 0
                    retryNavigationWithDeadline(service, "Liste hareketi üç denemede tamamlanamadı; aynı ilerlemeden kurtarılıyor", now)
                } else service.requestAutomationTickExact(120L)
                return true
            }
        }
        return false
    }

    private fun pacedDiscoveryScroll(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, forward: Boolean): Boolean {
        discoveryPageResult?.let { discoveryPageResult = null; return it }
        if (discoveryPagination.pending) return true
        val current = _state.value
        val token = ++discoveryPageGeneration
        discoveryPagination.arm(DiscoveryPaginationPace.signature(AccessibilityTree.snapshots(root)), System.currentTimeMillis())
        val accepted = ListGesture.discoveryStep(service, root, forward, listEndStable) { completed ->
            service.runOnAutomationThread {
                val live = _state.value
                if (token == discoveryPageGeneration && live.taskId == current.taskId && live.sessionId == current.sessionId) {
                    discoveryPagination.finished(completed, System.currentTimeMillis())
                    service.requestAutomationTickExact(DiscoveryPaginationPace.READ_MS)
                }
            }
        }
        if (!accepted) discoveryPagination.reset()
        nextActionNotBefore = System.currentTimeMillis() + if (accepted) 440L else 120L
        service.requestAutomationTickExact(if (accepted) 440L else 120L)
        return accepted
    }

    private val discoverySeenTweets = LinkedHashMap<String, LinkedHashMap<String, Long?>>()
    private val discoveryProcessedTweets = LinkedHashSet<String>()
    private var replyLikeAttempts = 0
    private var afterReplyLike = AfterReplyLike.NEXT_TWEET
    private var afterReplyLikeReason = ""

    private enum class AfterReplyLike { NEXT_TWEET, NEXT_TARGET, FINISH_CYCLE }

    fun attach(service: AtmacaAccessibilityService) {
        serviceRef = WeakReference(service)
    }

    fun detach(service: AtmacaAccessibilityService) {
        if (serviceRef?.get() === service) serviceRef = null
    }

    @Synchronized
    fun start(
        task: ScheduledTask,
        targets: List<String> = emptyList(),
        contents: List<String> = listOfNotNull(task.contentText),
        initialUnfollowReverts: Int = 0,
        delegateCycleWait: Boolean = false,
        publicationAccount: Account? = null,
        memberFollowBudget: Int = Int.MAX_VALUE,
    ): Boolean {
        val current = _state.value
        if (current.taskId != null && current.status !in terminalStatuses()) return false
        if (task.type.retired) return false
        val action = task.type.toAction() ?: return false
        if (task.type == TaskType.LINK_ENGAGEMENT) {
            if (PostLink.parse(task.targetUrl) == null || task.limit != 1 || task.repeatCount != 1) return false
        } else if (task.type.requiresLink && !validXUrl(task.targetUrl) &&
            !(task.type == TaskType.FOLLOW && XListMembers.name(task.targetUrl) != null)) return false
        if (task.type in setOf(TaskType.LIKE, TaskType.RETWEET, TaskType.BOOKMARK) && !AccountEngagementTweetPolicy.validTweetUrl(task.targetUrl)) return false
        if (task.type.followsFromProfileFollowers && ProfileFollowTarget.sources(task).isEmpty()) return false
        if (task.type == TaskType.ACCOUNT_ENGAGEMENT && !com.atmacanext.app.domain.engine.AccountEngagementPolicy.valid(task)) return false
        val requestedTargets = if (task.type == TaskType.COMMENT_QUOTE_TARGETS && task.quoteTargetHandles.isNotEmpty()) task.quoteTargetHandles else targets
        if ((task.type.isDiscoveryFollow || task.type == TaskType.COMMENT_QUOTE_TARGETS) && requestedTargets.isEmpty()) return false
        val pooled = task.type == TaskType.COMMENT_QUOTE_TARGETS &&
            (serviceRef?.get()?.let { com.atmacanext.app.data.settings.ReplyTextPool.count(it) } ?: 0) > 0
        val tweetPooled = task.type == TaskType.TEXT_TWEET &&
            (serviceRef?.get()?.let { com.atmacanext.app.data.settings.TweetTextPool.count(it, task.accountId) } ?: 0) > 0
        if (task.type in CONTENT_TYPES && contents.none(String::isNotBlank) && !pooled && !tweetPooled) return false
        if (task.type == TaskType.IMAGE_TWEET && task.mediaUri.isNullOrBlank()) return false

        resetTransient(clearSession = true)
        queueOwnsCycleWait = delegateCycleWait
        val session = UUID.randomUUID().toString()
        activeSessionToken = session
        activeTask = task
        memberFollowStopAt = (task.progress.toLong() + memberFollowBudget).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        publicationProfile = if (task.type == TaskType.TEXT_TWEET && task.contentText.isNullOrBlank()) {
            publicationAccount?.takeIf { it.id == task.accountId }?.let { account ->
                serviceRef?.get()?.let { TweetTextPool.publication(it, account) }
            }
        } else null
        preparedContents = contents.filter(String::isNotBlank).ifEmpty { listOfNotNull(task.contentText) }
        poolLines = if (task.type == TaskType.COMMENT_QUOTE_TARGETS) {
            serviceRef?.get()?.let { com.atmacanext.app.data.settings.ReplyTextPool.lines(it) }.orEmpty()
        } else emptyList()
        poolCursor = if (poolLines.isEmpty()) 0 else serviceRef?.get()?.let { com.atmacanext.app.data.settings.ReplyTextPool.cursor(it) } ?: 0
        tweetLines = if (task.type == TaskType.TEXT_TWEET && task.contentText.isNullOrBlank()) {
            serviceRef?.get()?.let { com.atmacanext.app.data.settings.TweetTextPool.lines(it, task.accountId) }.orEmpty()
        } else emptyList()
        tweetCursor = if (tweetLines.isEmpty()) 0 else serviceRef?.get()?.let { com.atmacanext.app.data.settings.TweetTextPool.cursor(it, task.accountId) } ?: 0
        discoveryTargets = requestedTargets.map(XIdentityDetector::normalizeUsername).filter(String::isNotBlank).distinct()
            .let { normalized -> if (task.type == TaskType.COMMENT_QUOTE_TARGETS) normalized.take(5) else normalized.take(1) }
        if ((task.type.isDiscoveryFollow || task.type == TaskType.COMMENT_QUOTE_TARGETS) && discoveryTargets.isEmpty()) return false
        quotePostedKeys.clear()
        quotePostedKeys.addAll(task.quotePostedKeys.orEmpty().lineSequence().filter(String::isNotBlank).toList())
        discoveryProcessedTweets.addAll(quotePostedKeys)
        if (task.type == TaskType.COMMENTER_FOLLOW || task.type == TaskType.RETWEETER_FOLLOW) {
            rememberFollowedTweetsToday()
        }
        val perCycle = if (task.type == TaskType.COMMENT_QUOTE_TARGETS) QuoteTargetProgressPolicy.perCycle(task.limit, discoveryTargets.size) else task.limit.coerceIn(1, 100)
        val repeats = task.repeatCount.coerceIn(1, 100)
        val total = perCycle * repeats
        val progress = task.progress.coerceIn(0, total)
        cycleStartProgress = (progress / perCycle) * perCycle
        if (task.type == TaskType.COMMENT_QUOTE_TARGETS) discoveryTargetIndex = QuoteTargetProgressPolicy.targetIndex(progress, task.limit, discoveryTargets.size)
        unfollowIssuedCount = progress

        _state.value = AutomationRuntimeState(
            sessionId = session,
            taskId = task.id,
            username = task.username,
            taskType = task.type,
            action = action,
            status = if (progress >= total) RuntimeStatus.COMPLETED else RuntimeStatus.PREPARING,
            verifiedCount = progress,
            limit = total,
            repeatCount = repeats,
            perCycleLimit = perCycle,
            intervalMinutes = task.intervalMinutes.coerceIn(1, 1_440),
            cycleIndex = (progress / perCycle).coerceAtMost(repeats - 1),
            message = if (progress >= total) "Görev daha önce tamamlanmış" else "${task.username} aktif X hesabı doğrulanıyor",
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            unfollowRevertCount = initialUnfollowReverts.coerceIn(0, 5),
            quotePostedKeys = task.quotePostedKeys,
            quotePendingKey = task.quotePendingKey,
        )
        if (progress >= total) return true
        if (task.type == TaskType.COMMENT_QUOTE_TARGETS && !task.quotePendingKey.isNullOrBlank()) {
            pause("Önceki yorumun gönderim sonucu belirsiz; aynı yorum tekrar gönderilmedi. X'teki sonucu kontrol et.")
            return true
        }
        val service = serviceRef?.get()
        if (service == null) {
            pause("Erişilebilirlik servisi bağlı değil")
            return true
        }
        val opened = openHomeForTask(service)
        if (opened || task.type == TaskType.VERIFIED_FOLLOW || task.type.isDiscoveryFollow) {
            if (!opened) OperationLog.w("NAV", "X ana sayfası hemen açılmadı; hesap doğrulaması gönderiden çıkarak sürecek")
            service.requestAutomationTick(TICK_MS)
        } else fail("X uygulaması açılamadı")
        return true
    }

    /** Only definite local failures can release a queue row. Never rotate on an unresolved tap. */
    private fun unavailableForAccount(reason: String) {
        val state = _state.value
        if (pendingAction != null || state.quotePendingKey != null || quoteSubmitIssued ||
            quoteMenuAt != 0L || linkedPost?.awaitingActionResult == true) {
            pause("$reason Sonuç belirsiz, X ekranını kontrol et.")
            return
        }
        if (state.accountVerified && appServicesQueueRunning(state) &&
            TaskFlowPolicy.multiAccount(com.atmacanext.app.core.AppServices.orchestrator.state.value, state.taskId)) {
            blockAccountTask("${state.username} · $reason")
        } else pause("$reason Devam etmeden önce X ekranını kontrol et.")
    }

    private fun blockAccountTask(reason: String) {
        pendingAction = null
        _state.value = _state.value.copy(
            status = RuntimeStatus.FAILED,
            accountTaskBlocked = true,
            message = reason,
        )
    }

    fun pause(reason: String = "Görev duraklatıldı") {
        navigationRecoveryReturning = false
        unfollowRecoveryReturning = false
        val current = _state.value
        if (current.taskId == null || current.status in terminalStatuses()) return
        val review = current.resultNeedsReview || pendingAction != null || quoteSubmitIssued ||
            current.quotePendingKey != null || linkedPost?.awaitingActionResult == true
        if (pendingAction?.kind != PendingKind.POST || current.taskType != TaskType.COMMENT_QUOTE_TARGETS && current.taskType !in TaskFlowPolicy.publications) pendingAction = null
        _state.value = current.copy(status = RuntimeStatus.PAUSED, message = reason, resultNeedsReview = review)
    }

    fun resume() {
        val current = _state.value
        if (current.status != RuntimeStatus.PAUSED || activeTask == null) return
        if (current.taskType in TaskFlowPolicy.publications && pendingAction?.kind == PendingKind.POST) {
            _state.value = current.copy(status = RuntimeStatus.VERIFYING, resultNeedsReview = false, message = "Önceki tweetin gönderimi doğrulanıyor")
            serviceRef?.get()?.requestAutomationTickExact(200L)
            return
        }
        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS && current.quotePendingKey != null) {
            if (pendingAction == null) {
                if (quoteCheckpointToken == current.sessionId + ":" + current.quotePendingKey &&
                    !quoteSubmitIssued && quoteReplyPost?.key == current.quotePendingKey && current.flowStage == XFlowStage.SUBMIT_COMPOSER) {
                    _state.value = current.copy(status = RuntimeStatus.RUNNING, resultNeedsReview = false, message = "Kaydedilmiş yorum gönderim hazırlığı sürdürülüyor")
                    serviceRef?.get()?.requestAutomationTickExact(150L)
                    return
                }
                _state.value = current.copy(message = "Önceki yorumun sonucu belirsiz; X'te kontrol etmeden görev tekrar başlatılamaz")
                return
            }
            _state.value = current.copy(status = RuntimeStatus.VERIFYING, resultNeedsReview = false, message = "Önceki yorum yalnız doğrulanıyor; tekrar gönderilmiyor")
            serviceRef?.get()?.requestAutomationTick(TICK_MS)
            return
        }
        resetCycleNavigation()
        _state.value = current.copy(
            status = RuntimeStatus.PREPARING,
            resultNeedsReview = false,
            accountVerified = false,
            activeScreen = XScreen.UNKNOWN,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            message = "Görev yeniden başlıyor; hesap ve ekran sıfırdan doğrulanacak",
        )
        serviceRef?.get()?.let { service ->
            service.launchXHome()
            service.requestAutomationTick(TICK_MS)
        }
    }

    @Synchronized
    fun stop() {
        activeSessionToken = null
        resetTransient(clearSession = true)
        _state.value = AutomationRuntimeState(message = "Görev durduruldu")
    }

    /** Called by the queue only after every explicitly selected item is terminal. */
    fun returnToAtmaca(onResult: ((Boolean) -> Unit)? = null): Boolean {
        val service = serviceRef?.get()
        if (service == null) {
            onResult?.invoke(false)
            return false
        }
        return service.launchAtmaca(onResult)
    }

    fun closeXAfterQueue() {
        serviceRef?.get()?.closeXAfterFullQueue()
    }

    fun onOutsideXSnapshot(service: AtmacaAccessibilityService, packageName: String?) {
        attach(service)
        val current = _state.value
        if (navigationRecoveryReturning || !isSessionActive(current) || current.status in terminalStatuses() || current.status == RuntimeStatus.PAUSED) return
        if (unfollowRecoveryReturning) return
        if (service.isOutsideSuppressed()) {
            service.requestAutomationTick(TICK_MS)
            return
        }
        if (packageName?.contains("permissioncontroller", true) == true || packageName?.contains("packageinstaller", true) == true) {
            pause("Android sistem izin ekranı açıldı; otomasyon izin düğmelerine basmaz")
            return
        }
        if (current.flowStage == XFlowStage.WAIT_INTERVAL) {
            handleIntervalWait(service, System.currentTimeMillis())
            return
        }
        val flow = linkedPost
        if (flow != null && flow.opening && current.flowStage == XFlowStage.OPEN_TARGET_LINK) {
            val surface = packageName ?: "Android geçişi"
            val now = System.currentTimeMillis()
            when (val step = flow.outsideBeforeArrival(now, surface, packageName == service.packageName)) {
                LinkedPostEngagement.Step.RestoreX -> {
                    if (!service.launchX()) return pause("Gönderi aranırken X yeniden öne alınamadı.")
                    OperationLog.i("LINK_LOOKUP", "Atmaca önde kaldı; doğrulanmış görev için X bir kez yeniden açıldı")
                }
                is LinkedPostEngagement.Step.Stop -> return pause(step.reason)
                else -> Unit
            }
            service.requestAutomationTickExact(500L)
            return
        }
        if (linkedPost != null || pendingAction != null) {
            pause("X işlem sonucu okunmadan ön plandan çıktı; aynı işlem tekrar gönderilmedi")
            return
        }
        _state.value = current.copy(
            status = RuntimeStatus.RECOVERING,
            accountVerified = false,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            activeScreen = XScreen.UNKNOWN,
            message = "X ön plandan çıktı; hedef hesap baştan doğrulanıyor",
        )
        if (!service.launchXHome()) fail("X tekrar açılamadı") else service.requestAutomationTick(TICK_MS)
    }

    fun onSnapshotReadFailure(service: AtmacaAccessibilityService) {
        val current = _state.value
        if (navigationRecoveryReturning || !isSessionActive(current) || current.status in terminalStatuses() || current.status == RuntimeStatus.PAUSED) return
        // Preserve pendingAction and every navigation checkpoint. Only its result is re-read.
        _state.value = current.copy(status = if (pendingAction == null) RuntimeStatus.RECOVERING else RuntimeStatus.VERIFYING,
            message = "Geçici ekran okuma hatası; aynı aşama taze ekrandan yeniden okunuyor")
        service.requestAutomationTick(500L)
    }

    fun requestStallRecovery(taskId: String?, sessionId: String?, stuckSignature: String? = null): Boolean {
        val service = serviceRef?.get() ?: return false
        return service.runOnAutomationThread {
            val current = _state.value
            if (current.taskId == taskId && current.sessionId == sessionId && !unfollowRecoveryReturning && AutomationStallPolicy.shouldWatch(current)) {
                if (pendingAction != null || quoteSubmitIssued || current.quotePendingKey != null ||
                    System.currentTimeMillis() < nextActionNotBefore || linkedPost != null ||
                    current.accountVerified && (isMemberListTask() || current.taskType?.followsFromProfileFollowers == true)) {
                    service.requestAutomationTickExact(0L)
                    return@runOnAutomationThread
                }
                val signature = AutomationStallPolicy.signature(current)
                if (stuckSignature != null && signature != stuckSignature) return@runOnAutomationThread
                if (navigationRecoveryReturning) {
                    if (NavigationRestartPolicy.returnExpired(navigationRecoveryStartedAt, System.currentTimeMillis())) {
                        navigationRecoveryReturning = false
                        restartNavigationThroughAtmaca(service, "Atmaca'ya dönüş yanıtı 10 saniyede gelmedi", forceReturn = true)
                    }
                    return@runOnAutomationThread
                }
                if (signature != stallRecoverySignature) { stallRecoverySignature = signature; stallRecoveryAttempts = 0 }
                stallRecoveryAttempts++
                nextActionNotBefore = 0L
                loopGuard.clear()
                val knownStreak = runCatching {
                    com.atmacanext.app.ai.PilotIncident.recent(service.applicationContext)
                        .firstOrNull { it.screen == current.activeScreen.name && it.stage == current.flowStage.name }
                        ?.streak ?: 0
                }.getOrDefault(0)
                val failed = runCatching {
                    com.atmacanext.app.ai.PilotIncident.failedRecoveries(
                        service.applicationContext,
                        current.activeScreen.name,
                        current.flowStage.name,
                    )
                }.getOrDefault(0)
                val lastFailed = runCatching {
                    com.atmacanext.app.ai.PilotIncident.lastFailedRecovery(
                        service.applicationContext,
                        current.activeScreen.name,
                        current.flowStage.name,
                    )
                }.getOrNull()
                val pilot = com.atmacanext.app.ai.PilotPolicy.stallMove(
                    stallRecoveryAttempts,
                    pendingAction != null,
                    knownStreak,
                    current.activeScreen.name,
                    failed,
                    lastFailed,
                    current.taskType?.name.orEmpty(),
                )
                val recovery = when (pilot) {
                    com.atmacanext.app.ai.PilotPolicy.Move.REFRESH -> "ekranı tazeliyor"
                    com.atmacanext.app.ai.PilotPolicy.Move.BACK -> "geri çıkıyor"
                    com.atmacanext.app.ai.PilotPolicy.Move.HOME -> "ana sayfaya dönüyor"
                    com.atmacanext.app.ai.PilotPolicy.Move.CONTINUE -> "bekliyor"
                }
                val note = "Pilot takılmayı gördü; $recovery (${current.activeScreen}/${current.flowStage})"
                com.atmacanext.app.ai.PilotBoard.lastMove = note
                OperationLog.i("PILOT", note)
                runCatching {
                    com.atmacanext.app.ai.PilotIncident.record(
                        service.applicationContext,
                        current.activeScreen.name,
                        current.flowStage.name,
                        current.username.orEmpty(),
                        pilot.name,
                    )
                }
                if (pilot == com.atmacanext.app.ai.PilotPolicy.Move.REFRESH) {
                    if (current.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS && !nonFollowerViewportGate.pending) {
                        nonFollowerScrollBoundary.reset()
                    }
                    _state.value = current.copy(status = RuntimeStatus.RUNNING, message = note)
                    service.requestAutomationTick(280L)
                    return@runOnAutomationThread
                }
                if (pilot == com.atmacanext.app.ai.PilotPolicy.Move.BACK) {
                    service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
                    _state.value = current.copy(status = RuntimeStatus.RUNNING, message = note)
                    service.requestAutomationTick(400L)
                    return@runOnAutomationThread
                }
                if (pilot == com.atmacanext.app.ai.PilotPolicy.Move.HOME) {
                    restartNavigationThroughAtmaca(service, "ardışık takılma: ana sayfadan yeniden doğrulama", forceReturn = true)
                    return@runOnAutomationThread
                }
                if (current.taskType == TaskType.VERIFIED_FOLLOW) {
                    restartNavigationThroughAtmaca(service, "10 saniye gerçek ilerleme yok", forceReturn = true)
                } else if (pendingAction == null && current.quotePendingKey == null) {
                    val commenterStuckReturning = current.taskType == TaskType.COMMENTER_FOLLOW &&
                        current.flowStage == XFlowStage.RETURN_ENGAGEMENT
                    val onOpenTweet = current.flowStage == XFlowStage.PROCESS_ENGAGEMENT && (
                        (current.taskType == TaskType.COMMENTER_FOLLOW && current.activeScreen == XScreen.TWEET_DETAIL) ||
                            (current.taskType in setOf(TaskType.RETWEETER_FOLLOW, TaskType.QUOTER_FOLLOW) &&
                                current.activeScreen == XScreen.ENGAGEMENT_LIST)
                        )
                    if (commenterStuckReturning) {
                        restartNavigationThroughAtmaca(service, "10 saniye gerçek ilerleme yok", forceReturn = true)
                    } else if (onOpenTweet && discoveryTargetToResume() != null) {
                        OperationLog.w(
                            "DISCOVERY_RESUME",
                            "target=@${discoveryTargetToResume()} screen=${current.activeScreen}; limit dolmadı, gönderiden çıkılmadı",
                        )
                        service.requestAutomationTick(400L)
                    } else if (discoveryTargetToResume() != null) {
                        reopenSameTarget(service, discoveryTargetToResume()!!, "10 saniye gerçek ilerleme yok")
                    } else {
                        restartNavigationThroughAtmaca(service, "10 saniye gerçek ilerleme yok")
                    }
                } else {
                    // A submitted action is only re-read. Never discard it and issue it twice.
                    _state.value = current.copy(status = RuntimeStatus.VERIFYING,
                        message = "10 saniye hareketsizlik: bekleyen işlem sonucu yeniden doğrulanıyor; aynı eylem tekrarlanmadı")
                    service.requestAutomationTick(250L)
                }
            }
        }
    }

    internal fun onAccessibilitySnapshot(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        screen: XScreen,
        popup: PopupType,
        livePostNodes: List<AccessibilityNodeInfo>? = null,
        postSnapshot: List<NodeSnapshot>? = null,
        rows: List<NonFollowerFollowingInspector.TreeNode>? = null,
    ) {
        attach(service)
        var current = _state.value
        if (unfollowRecoveryReturning || navigationRecoveryReturning) return
        if (!isSessionActive(current) || current.status in terminalStatuses() || current.status == RuntimeStatus.PAUSED) return
        if (current.activeScreen != screen) {
            val previous = current.activeScreen.name
            val previousStage = current.flowStage.name
            current = current.copy(activeScreen = screen)
            _state.value = current
            if (previous != "UNKNOWN" && previous != screen.name) {
                runCatching {
                    com.atmacanext.app.ai.PilotIncident.markSucceeded(service.applicationContext, previous, previousStage)
                }
            }
        }
        val now = System.currentTimeMillis()

        if (current.flowStage == XFlowStage.WAIT_INTERVAL) {
            handleIntervalWait(service, now)
            return
        }
        if (now < nextActionNotBefore) {
            if (readingLinkedPost) {
                service.requestPostTick(nextActionNotBefore - now)
            } else {
                _state.value = current.copy(status = RuntimeStatus.WAITING, message = "X ekran değişiminin oturması bekleniyor")
                service.requestAutomationTickExact((nextActionNotBefore - now).coerceAtLeast(16L))
            }
            return
        }

        val overlay = popup != PopupType.NONE || screen == XScreen.DIALOG
        if (current.accountVerified && screen == XScreen.DIALOG && popup != PopupType.RATE_LIMIT &&
            PopupClassifier.isAccountRestricted(postSnapshot ?: AccessibilityTree.snapshots(root))) {
            blockAccountTask("${current.username} hesabı X kısıtlaması nedeniyle bu görevi yapamıyor.")
            return
        }
        if (overlay && popup != PopupType.ACTION_CONFIRMATION && (postSnapshot ?: AccessibilityTree.snapshots(root)).any { node ->
            node.visible && listOfNotNull(node.text, node.contentDescription).any { label ->
                XUiVocabulary.normalize(label) in setOf("verify your identity", "verify your account", "kimliğini doğrula",
                    "hesabını doğrula", "authenticate your account", "enter your password", "şifreni gir")
            }
        }) {
            pause("X kimlik doğrulaması istiyor; kullanıcı kontrolü gerekiyor")
            return
        }
        if (popup in setOf(PopupType.PROMOTION, PopupType.NOTIFICATION_PROMPT, PopupType.CONTACT_SYNC,
                PopupType.GENERIC_ERROR, PopupType.RETRYABLE_ERROR)) {
            if (pendingAction != null || linkedPost?.awaitingActionResult == true || current.quotePendingKey != null || quoteSubmitIssued) {
                val dismissed = if (popup in setOf(PopupType.PROMOTION, PopupType.NOTIFICATION_PROMPT, PopupType.CONTACT_SYNC))
                    PopupHandler.handle(root, popup).type == PopupResolutionType.DISMISSED else false
                if (dismissed) {
                    nextActionNotBefore = now + 1000L
                    service.requestAutomationTickExact(1000L)
                } else pause("X penceresi işlem sonucunu örttü; belirsiz işlem yeniden gönderilmedi")
            } else restartQueuedTaskInsideX(service, "X ekranı görevi kesti ($popup)", restartScreen = true)
            return
        }

        if (linkedPost != null && current.accountVerified &&
            current.flowStage in setOf(XFlowStage.OPEN_TARGET_LINK, XFlowStage.PERFORM_LINK_ACTION)) {
            handleLinkedPost(service, root, screen, popup, now, livePostNodes, postSnapshot)
            return
        }

        if (!current.accountVerified && current.flowStage == XFlowStage.VERIFY_ACCOUNT) {
            when (switchTransition.decide(screen, popup, now)) {
                AccountSwitchTransition.Decision.WAIT -> {
                    service.requestPostTick(160L)
                    return
                }
                AccountSwitchTransition.Decision.CLOSE_ONCE -> {
                    val accepted = service.closeAccountSwitcher()
                    OperationLog.i("ACCOUNT_SHEET_CLOSE", "Seçici hâlâ açık, tek kapatma isteği=$accepted")
                    service.requestPostTick(200L)
                    return
                }
                AccountSwitchTransition.Decision.EXPIRED ->
                    return pause("Hesap seçimi doğrulanamadı. X penceresini kontrol et.")
                AccountSwitchTransition.Decision.READ -> Unit
            }
        }

        if (popup == PopupType.NONE && NavigationSurfaceEvidence.loading(postSnapshot ?: AccessibilityTree.snapshots(root))) {
            if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS && pendingAction?.kind == PendingKind.POST) {
                verifyPendingAction(service, root, screen, now, pendingAction!!)
                return
            }
            // A loading surface is neither failure nor proof that a click succeeded.
            pendingAction?.let { action ->
                val wait = TaskFlowPolicy.resultWaitMs(now - action.startedAt)
                if (wait == 0L) pause("İşlem sonucu belirsiz. X yüklenemedi, son işlemi kontrol et.")
                else service.requestPostTick(wait)
                return
            }
            if (loadingSince == 0L) loadingSince = now
            if (current.accountVerified && current.taskType?.followsFromProfileFollowers == true) {
                if (now - loadingSince >= 12_000L) {
                    loadingSince = 0L
                    skipFollowerSource(service, "Takipçiler listesi yüklenemedi")
                } else service.requestAutomationTickExact(450L)
                return
            }
            if (current.accountVerified && isMemberListTask()) {
                if (now - loadingSince >= 12_000L) unavailableForAccount("X listesi yüklenemedi. İlerleme korundu.")
                else service.requestAutomationTickExact(450L)
                return
            }
            if (current.taskType == TaskType.VERIFIED_FOLLOW && current.flowStage == XFlowStage.PROCESS_VERIFIED_FOLLOW) {
                verifiedPaging.reset()
                if (now - loadingSince >= 8_000L) unavailableForAccount("X onaylı listesini yükleyemedi. Kaynak ve ilerleme korundu.")
                else service.requestAutomationTickExact(450L)
                return
            }
            if (current.taskType == TaskType.COMMENTER_FOLLOW && current.flowStage == XFlowStage.OPEN_ENGAGER_PROFILE) {
                if (now - loadingSince >= 8_000L) retryNavigationWithDeadline(service, "Yorumcu ekranı yüklenmedi; kullanıcı atlanmadı, ilerleme korundu", System.currentTimeMillis())
                else service.requestAutomationTick(450L)
                return
            }
            if (now - loadingSince < 1_800L) { service.requestAutomationTick(450L); return }
            if (loadingRecoveries >= 2) {
                retryNavigationWithDeadline(service, "X yükleme ekranı iki geri denemesinden sonra kapanmadı; ilerleme korundu", System.currentTimeMillis())
                return
            }
            val backed = XUiActions.clickVisibleBack(service, root)
            loadingRecoveries++
            lastLoadingBackAt = now
            loadingSince = now
            stageStartedAt = now
            when (current.flowStage) {
                XFlowStage.OPEN_ENGAGER_PROFILE -> {
                    engagerHandle?.let(skippedHandles::add)
                    moveStage(XFlowStage.RETURN_ENGAGEMENT, "Yorumcu yüklenmedi; ana yorumlara dönülüyor")
                }
                XFlowStage.OPEN_ENGAGEMENT -> {
                    if (QuoteReplyFlowPolicy.openedIsProcessed(current.taskType)) discoveryTweetKey?.let(discoveryProcessedTweets::add)
                    moveStage(XFlowStage.RETURN_DISCOVERY_TARGET, "Gönderi yüklenmedi; sıradaki gönderi aranıyor")
                }
                XFlowStage.SEARCH_DISCOVERY_TARGET -> discoverySearchStep = 0
                else -> Unit
            }
            OperationLog.w("LOADING_RECOVERY", "stage=${current.flowStage} back=$backed attempt=$loadingRecoveries progress=${current.verifiedCount}")
            nextActionNotBefore = now + taskDelay(900L)
            service.requestAutomationTick(900L)
            return
        }
        loadingSince = 0L
        if (now - lastLoadingBackAt > 4_000L) loadingRecoveries = 0

        val pending = pendingAction
        if (pending?.kind == PendingKind.UNFOLLOW && popup == PopupType.ACTION_CONFIRMATION) {
            when (UnfollowConfirmationPolicy.decide(pending.confirmationClicked, now - pending.startedAt, ACTION_TIMEOUT_MS)) {
                UnfollowConfirmationDecision.CLICK -> {
                    if (XUiActions.clickUnfollowConfirmation(service, root)) {
                        pendingAction = pending.copy(confirmationClicked = true, startedAt = now)
                        _state.value = current.copy(status = RuntimeStatus.VERIFYING, message = "Takibi bırak onayı verildi; ilişki durumu yeniden okunuyor")
                        service.requestAutomationTick(500L)
                    } else fail("Takibi bırak onay düğmesi güvenle bulunamadı")
                }
                UnfollowConfirmationDecision.WAIT -> service.requestAutomationTick(350L)
                UnfollowConfirmationDecision.PAUSE -> {
                    pendingAction = null
                    pause("Takibi bırak onayı kapanmadı; sonuç doğrulanamadı")
                }
            }
            return
        }

        if (pending?.kind == PendingKind.RETWEET && popup in setOf(PopupType.UNKNOWN_DIALOG, PopupType.ACTION_CONFIRMATION) &&
            TweetEngagementEvidence.repostSheet(postSnapshot ?: AccessibilityTree.snapshots(root))) {
            verifyPendingAction(service, root, screen, now, pending, postSnapshot)
            return
        }
        if (pending != null && pending.kind in setOf(PendingKind.UNFOLLOW, PendingKind.RETWEET) &&
            TaskFlowPolicy.mayWaitForSheet(popup, now - pending.startedAt)) {
            service.requestPostTick(140L)
            return
        }

        if (current.taskType == TaskType.QUOTE && current.accountVerified &&
            current.flowStage == XFlowStage.PERFORM_LINK_ACTION && quoteMenuAt != 0L &&
            popup in setOf(PopupType.NONE, PopupType.UNKNOWN_DIALOG, PopupType.ACTION_CONFIRMATION)) {
            val frame = postSnapshot ?: AccessibilityTree.snapshots(root)
            if (TweetEngagementEvidence.repostSheet(frame) && XUiActions.clickQuote(service, root)) {
                quoteMenuAt = 0L
                moveStage(XFlowStage.OPEN_COMPOSER, "Alıntı oluşturucu açılıyor")
                service.requestPostTick(200L)
            } else if (now - quoteMenuAt >= 3_000L) {
                quoteMenuAt = 0L
                pause("Alıntı seçeneği doğrulanamadı. X menüsünü kontrol et.")
            } else service.requestPostTick(150L)
            return
        }

        if (popup != PopupType.NONE) {
            if (popup == PopupType.RATE_LIMIT) {
                pendingAction = null
                pause("X işlem limiti gösterdi; otomatik hesap döndürme veya limit aşma denenmedi")
                return
            }
            val resolution = PopupHandler.handle(root, popup)
            popupRecoveries++
            if (pending != null) {
                pendingAction = null
                val type = current.taskType
                if (type?.isDiscoveryFollow == true) {
                    pending.target?.removePrefix("@")?.let(skippedHandles::add)
                    OperationLog.w("FOLLOW_POPUP", "@${pending.target.orEmpty()} sırasında pencere açıldı; başarı sayılmadan devam")
                    if (type == TaskType.COMMENTER_FOLLOW) skipEngagerAndReturn(service, "Pencere açıldı; sonuç sayılmadı")
                    else {
                        _state.value = current.copy(status = RuntimeStatus.RUNNING, popupRecoveries = popupRecoveries,
                            message = "Pencere kapatıldı; belirsiz takip sayılmadı, sıradaki kişi")
                        service.requestAutomationTick(700L)
                    }
                    return
                }
                pause("İşlem sırasında X penceresi açıldı; belirsiz sonuç sayılmadı: ${resolution.message}")
                return
            }
            if (resolution.type in setOf(PopupResolutionType.DISMISSED, PopupResolutionType.RETRIED)) {
                _state.value = current.copy(popupRecoveries = popupRecoveries, status = RuntimeStatus.RECOVERING, message = resolution.message)
                service.requestAutomationTick(700L)
            } else {
                if (popup == PopupType.UNKNOWN_DIALOG && current.accountVerified && current.quotePendingKey == null && !quoteSubmitIssued) {
                    restartQueuedTaskInsideX(service, "Tanımlanamayan X penceresi", restartScreen = true)
                } else pause("X penceresinde güvenli otomatik karar verilemedi: ${resolution.message}")
            }
            return
        }

        var verifiedFrame: VerifiedListFrame? = null
        if (current.taskType == TaskType.VERIFIED_FOLLOW && current.accountVerified &&
            current.flowStage == XFlowStage.PROCESS_VERIFIED_FOLLOW) {
            val owner = current.username.orEmpty()
            if (knownVerifiedFollows == null) knownVerifiedFollows = ConfirmedVerifiedFollows.known(service, owner)
            if (screen == XScreen.VERIFIED_FOLLOWERS_LIST) {
                verifiedFrame = VerifiedListFrame.read(rows ?: NonFollowerFollowingInspector.capture(root))
            }
            if (pending?.kind == PendingKind.FOLLOW) {
                val handle = pending.target.orEmpty().removePrefix("@")
                val button = verifiedFrame?.rows?.singleOrNull { it.handle == handle }?.state
                verifyVerifiedFollow(service, now, pending, handle, button ?: FollowButton.UNKNOWN)
                return
            }
        }

        if (current.accountVerified && (isMemberListTask() || current.taskType?.followsFromProfileFollowers == true)) {
            handleMemberListFollow(service, root, screen, now, pending, rows)
            return
        }

        if (pending != null) {
            verifyPendingAction(service, root, screen, now, pending, postSnapshot)
            return
        }

        if (!current.accountVerified || current.flowStage == XFlowStage.VERIFY_ACCOUNT) {
            verifyTargetAccount(service, root, screen, now, livePostNodes, postSnapshot)
            return
        }

        when (current.taskType) {
            TaskType.UNFOLLOW, TaskType.UNFOLLOW_NON_FOLLOWERS -> handleUnfollow(service, root, screen, now, rows)
            TaskType.VERIFIED_FOLLOW -> handleVerifiedFollow(service, root, screen, now, verifiedFrame)
            TaskType.COMMENTER_FOLLOW, TaskType.RETWEETER_FOLLOW, TaskType.QUOTER_FOLLOW, TaskType.COMMENT_QUOTE_TARGETS -> handleDiscoveryFollow(service, root, screen, now)
            TaskType.ACCOUNT_ENGAGEMENT -> handleAccountEngagement(service, root, screen, now, postSnapshot)
            TaskType.TEXT_TWEET, TaskType.IMAGE_TWEET -> handlePost(service, root, screen, now)
            TaskType.FOLLOW, TaskType.LIKE, TaskType.RETWEET, TaskType.BOOKMARK, TaskType.COMMENT, TaskType.QUOTE -> handleLinkedAction(service, root, screen, now, postSnapshot)
            else -> fail("Bu eski görev türü V24 motorunda çalıştırılmaz")
        }
    }

    private fun verifyTargetAccount(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        screen: XScreen,
        now: Long,
        live: List<AccessibilityNodeInfo>?,
        frame: List<NodeSnapshot>?,
    ) {
        val current = _state.value
        val target = XIdentityDetector.normalizeUsername(current.username.orEmpty())
        if (target.isBlank()) {
            fail("Görev hesabının @handle bilgisi geçersiz")
            return
        }

        if (accountSettleUntil > now) {
            _state.value = current.copy(status = RuntimeStatus.SWITCHING_ACCOUNT, message = "X hesap değişiminin tamamlanması bekleniyor")
            service.requestAutomationTickExact((accountSettleUntil - now).coerceAtLeast(16L))
            return
        }
        if (accountSettleUntil > 0L) {
            accountSettleUntil = 0L
            stageStartedAt = now
            _state.value = current.copy(status = RuntimeStatus.SWITCHING_ACCOUNT, message = "Seçilen hesabın kendi profiliyle doğrulama yapılıyor")
        }

        val profileFollow = current.taskType == TaskType.PROFILE_FOLLOW
        val fastMenu = profileFollow || current.taskType == TaskType.LINK_ENGAGEMENT
        if (accountNavigationGate.wait(screen, now, expectedTimeoutMs = if (fastMenu) 1_800L else 3_000L)) {
            service.requestAutomationTick(300L)
            return
        }

        if (screen in setOf(XScreen.UNKNOWN, XScreen.HOME, XScreen.EXPLORE)) {
            val nodes = live ?: AccessibilityTree.nodes(root)
            val cancel = DiscoverySearchSelector.autocompleteCancel(if (live != null && frame != null) frame else nodes.map { it.toSnapshot() })
            if (cancel != null) {
                if (accountReturnAttempts >= 8) {
                    pause("X arama ekranı kapatılamadı. Sıradaki hesap doğrulanmadı.")
                    return
                }
                accountReturnAttempts++
                accountReturnLastBackAt = now
                val closed = GestureClick.clickNodeOnly(service, nodes[cancel])
                OperationLog.i("ACCOUNT_RETURN", "arama önerileri iptal edildi=$closed; hesap menüsü bekleniyor")
                val settle = if (fastMenu) 300L else 450L
                nextActionNotBefore = now + settle
                service.requestAutomationTickExact(settle)
                return
            }
        }

        if (screen == XScreen.PROFILE) {
            val identity = XIdentityDetector.inspectOwnProfile(root, target)
            if (identity.isOwnProfile && identity.expectedAccountVisible) {
                markAccountVerified(service, identity.detectedUsername ?: target)
                return
            }
            val detected = identity.detectedUsername?.let(XIdentityDetector::normalizeUsername)
            val explicitMismatch = identity.isOwnProfile && detected != null && detected != target
            if (explicitMismatch) {
                accountSelectionMade = false
                switchTransition.reset()
                accountSettleUntil = 0L
                OperationLog.w(
                    "RUNTIME",
                    "Hesap doğrulama reddedildi: beklenen @$target, açık @${detected.orEmpty()}",
                )
            } else if (accountSelectionMade && now - stageStartedAt < UI_TIMEOUT_MS) {
                service.requestAutomationTickExact(40L)
                return
            }
            returnToAccountDrawer(service, root, screen, now)
            return
        }

        if (screen in setOf(XScreen.HOME, XScreen.EXPLORE, XScreen.ACCOUNT_DRAWER, XScreen.ACCOUNT_SWITCHER)) {
            accountReturnStartedAt = 0L
            accountReturnLastBackAt = 0L
            accountReturnAttempts = 0
        }

        when (screen) {
            XScreen.HOME, XScreen.EXPLORE -> {
                if (!performStep(service, root, screen, "open_drawer", target) {
                        if (screen == XScreen.EXPLORE) XNavigator.clickExploreAccountMenu(service, root, preferTouch = profileFollow)
                        else XUiActions.clickDrawer(service, root)
                    }) {
                    retryOrRecover(service, "X hesap çekmecesi açılamadı")
                } else waitForAccountNavigation(service, now, XScreen.ACCOUNT_DRAWER)
            }
            XScreen.ACCOUNT_DRAWER -> {
                val linkedActor = if (current.taskType == TaskType.LINK_ENGAGEMENT || poolFollowTarget() != null || isMemberListTask() || current.taskType?.followsFromProfileFollowers == true)
                    AccountSwitcherInspector.visibleDrawerHandle(frame ?: AccessibilityTree.snapshots(root)) else null
                val activeDrawerAccount = linkedActor ?: AccountSwitcherInspector.readActiveDrawerAccount(root).username
                val targetConfirmed = activeDrawerAccount == target
                if (targetConfirmed) {
                    // The account switcher's rows are candidates. This is the active account in the drawer.
                    if (linkedActor == target) {
                        if (isMemberListTask() && memberListName() == null || current.taskType?.followsFromProfileFollowers == true)
                            service.dismissOverlay(expectedDrawerActor = target)
                        OperationLog.i("LINK_OPEN", "Hesap menüsünde doğrulandı @$target")
                        markAccountVerified(service, target)
                        return
                    }
                    if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS ||
                        current.taskType == TaskType.TEXT_TWEET ||
                        current.taskType == TaskType.IMAGE_TWEET ||
                        current.taskType?.isDiscoveryFollow == true
                    ) {
                        service.dismissOverlay()
                        markAccountVerified(service, target)
                        return
                    }
                    accountSelectionMade = true
                    val profileOpened = XNavigator.execute(
                        service = service,
                        root = root,
                        command = NavigationCommand.OPEN_PROFILE_FROM_DRAWER,
                        targetUsername = target,
                        detectedUsername = activeDrawerAccount,
                    )
                    if (profileOpened) {
                        accountNavigationGate.issued(screen, now, XScreen.PROFILE)
                        stageStartedAt = now
                        _state.value = current.copy(
                            status = RuntimeStatus.SWITCHING_ACCOUNT,
                            message = "@$target aktif; çekmecedeki Profil satırı açıldı ve kimlik doğrulanacak",
                        )
                        service.requestAutomationTickExact(40L)
                        nextActionNotBefore = now + 40L
                    } else {
                        retryOrRecover(service, "Doğrulanan hesabın Profil satırı açılamadı")
                    }
                } else if (!performStep(service, root, screen, "open_account_switcher", target) { XUiActions.clickAccountSwitcher(service, root, target) }) {
                    retryOrRecover(service, "X hesap seçici açılamadı")
                } else waitForAccountNavigation(service, now, XScreen.ACCOUNT_SWITCHER)
            }
            XScreen.ACCOUNT_SWITCHER -> {
                // Import already proved this path on the user's device. Always click the
                // exact target row; a checkmark elsewhere in the sheet is not identity proof.
                if (performStep(service, root, screen, "select_account", target) { XUiActions.clickExactHandle(service, root, target) }) {
                    accountSelectionMade = true
                    switchTransition.selected(System.currentTimeMillis())
                    val settle = (AutomationTuning.accountSwitchSettleMs / 20L).coerceIn(20L, 80L)
                    accountSettleUntil = now + settle
                    _state.value = current.copy(status = RuntimeStatus.SWITCHING_ACCOUNT, message = "@$target seçildi; X oturumu doğrulanacak")
                    service.requestAutomationTickExact(settle)
                } else if (target in AccountSwitcherInspector.visibleAccountHandles(root)) {
                    // Görünür olmak seçili olmak değildir. Yanlış hesaptan işlem
                    // yapılmaması için bu durumu başarı sayma; güvenli yeniden dene.
                    retryOrRecover(service, "@$target satırı görünür ancak seçimi doğrulanamadı")
                } else retryOrRecover(service, "@$target hesap satırı seçicide bulunamadı")
            }
            XScreen.DIALOG -> retryOrRecover(service, "X hesap doğrulama ekranı tanınamadı")
            else -> returnToAccountDrawer(service, root, screen, now)
        }
    }

    private fun returnToAccountDrawer(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long) {
        val type = _state.value.taskType
        if (type == TaskType.VERIFIED_FOLLOW && screen in PREVIOUS_ACCOUNT_LISTS) {
            leavePreviousAccountList(service, screen, now)
            return
        }
        if ((type?.isDiscoveryFollow == true || type == TaskType.LINK_ENGAGEMENT || type == TaskType.PROFILE_FOLLOW) &&
            screen in DISCOVERY_HANDOFF_SCREENS) {
            leavePreviousAccountList(service, screen, now)
            return
        }
        if (screen == XScreen.UNKNOWN) {
            val nodes = AccessibilityTree.snapshots(root)
            val visible = nodes.count { it.visible }
            if ((nodes.size in 1..24 || visible in 1..24) && (accountReturnLastBackAt == 0L || now - accountReturnLastBackAt >= 40L)) {
                accountReturnLastBackAt = now
                accountReturnAttempts++
                val closed = service.dismissThinOverlay()
                OperationLog.i("ACCOUNT_RETURN", "ince örtü nodes=$visible closed=$closed; hesaba dönülecek")
                service.requestAutomationTickExact(40L)
                return
            }
        }
        if (accountReturnStartedAt == 0L) accountReturnStartedAt = now
        if (screen == XScreen.COMPOSER && accountReturnAttempts < 1) {
            accountReturnAttempts++
            accountReturnLastBackAt = now
            OperationLog.i("ACCOUNT_RETURN", "oluşturucu kapatılıyor")
            service.pressBack()
            service.requestAutomationTickExact(40L)
            return
        }
        val hasBack = NavigationSurfaceEvidence.backIndex(AccessibilityTree.snapshots(root), XFlowStage.VERIFY_ACCOUNT, screen) != null
        val decision = AccountVerificationReturnPolicy.decide(screen, hasBack, accountReturnAttempts,
            now - accountReturnStartedAt, if (accountReturnLastBackAt == 0L) Long.MAX_VALUE else now - accountReturnLastBackAt)
        when (decision) {
            AccountVerificationReturnPolicy.Decision.BACK -> {
                if (queueOwnsCycleWait) {
                    accountReturnAttempts++
                    accountReturnLastBackAt = now
                    val ready = service.openDiscoveryHome()
                    OperationLog.i("ACCOUNT_RETURN", "screen=$screen attempt=$accountReturnAttempts ready=$ready; X içinde, uygulamaya çıkılmadı")
                    nextActionNotBefore = now + 40L
                    service.requestAutomationTickExact(40L)
                    return
                }
                val accepted = service.pressBack()
                accountReturnAttempts++
                accountReturnLastBackAt = now
                _state.value = _state.value.copy(status = RuntimeStatus.NAVIGATING,
                    message = "Önceki X ekranından hesap menüsüne dönülüyor (${accountReturnAttempts}/6)")
                OperationLog.i("ACCOUNT_RETURN", "screen=$screen back=$accepted attempt=$accountReturnAttempts; görev hesabı henüz doğrulanmadı")
                nextActionNotBefore = now + 40L
                service.requestAutomationTickExact(40L)
            }
            AccountVerificationReturnPolicy.Decision.WAIT -> service.requestAutomationTick(350L)
            AccountVerificationReturnPolicy.Decision.RECOVER -> {
                accountReturnStartedAt = 0L
                accountReturnLastBackAt = 0L
                accountReturnAttempts = 0
                if (type == TaskType.LINK_ENGAGEMENT && screen == XScreen.UNKNOWN) {
                    val visible = AccessibilityTree.snapshots(root).filter { it.visible }
                    val search = visible.any { LinkedPostSearch.searchId(it) || LinkedPostSearch.searchLabel(it) }
                    OperationLog.w("ACCOUNT_RETURN", "Ekran tanınamadı: geri=$hasBack arama=$search görünür=${visible.size}; hesap doğrulaması kurtarılıyor")
                }
                recoverAccount(service, "Önceki görev ekranından hesap menüsüne dönüş doğrulanamadı")
            }
        }
    }

    /** The finished account's verified-follower page stays up if home is only
     *  reordered to the front. Clear it, then back out, then return to Atmaca. */
    private fun leavePreviousAccountList(service: AtmacaAccessibilityService, screen: XScreen, now: Long) {
        if (accountReturnStartedAt == 0L) accountReturnStartedAt = now
        val elapsed = now - accountReturnStartedAt
        if (elapsed >= AutomationStallPolicy.TIMEOUT_MS || accountReturnAttempts >= 8) {
            accountReturnStartedAt = 0L
            accountReturnLastBackAt = 0L
            accountReturnAttempts = 0
            accountReturnStartedAt = now
            OperationLog.w("ACCOUNT_RETURN", "screen=$screen; uygulamaya dönülmedi, X içinde ana sayfaya bir adım daha")
            service.openDiscoveryHome()
            nextActionNotBefore = now + 40L
            service.requestAutomationTickExact(40L)
            return
        }
        accountReturnAttempts++
        accountReturnLastBackAt = now
        val ready = service.openDiscoveryHome()
        OperationLog.i("ACCOUNT_RETURN", "screen=$screen attempt=$accountReturnAttempts ready=$ready; sıradaki hesap için listeden çıkılıyor")
        _state.value = _state.value.copy(status = RuntimeStatus.NAVIGATING,
            message = "Önceki hesabın listesinden çıkılıyor ($accountReturnAttempts/8)")
        nextActionNotBefore = now + if (ready) 180L else 450L
        service.requestAutomationTickExact(if (ready) 180L else 450L)
    }

    /** Discovery and verified follow stay inside X. A home intent only reorders
     *  the task and leaves the finished account's tweet on screen, so the worker
     *  walks that screen off one step at a time. Launch only when X is not in front. */
    private fun openHomeForTask(service: AtmacaAccessibilityService): Boolean {
        val type = _state.value.taskType
        val handoff = type == TaskType.VERIFIED_FOLLOW || type == TaskType.LINK_ENGAGEMENT ||
            type == TaskType.PROFILE_FOLLOW || type?.isDiscoveryFollow == true
        if (!handoff) return service.launchXHome()
        val root = service.rootInActiveWindow
        return if (root?.packageName?.toString() == "com.twitter.android") true else service.launchXHomeFresh()
    }

    private fun waitForAccountNavigation(service: AtmacaAccessibilityService, now: Long, expected: XScreen) {
        accountNavigationGate.issued(_state.value.activeScreen, now, expected)
        nextActionNotBefore = now + 40L
        service.requestAutomationTickExact(40L)
    }

    private fun markAccountVerified(service: AtmacaAccessibilityService, detected: String) {
        val current = _state.value
        navRecoveries = 0
        discoveryHandoffEscapes = 0
        stageAttempts = 0
        accountSelectionMade = false
        switchTransition.reset()
        accountNavigationGate.clear()
        loopGuard.clear()
        _state.value = current.copy(
            status = RuntimeStatus.RUNNING,
            accountVerified = true,
            detectedAccount = if (detected.startsWith("@")) detected else "@$detected",
            navigationRecoveries = 0,
            message = "${current.username} aktif X hesabı doğrulandı",
        )
        beginOperation(service)
    }

    private fun beginOperation(service: AtmacaAccessibilityService) {
        val current = _state.value
        resetOperationNavigation()
        when (current.taskType) {
            TaskType.UNFOLLOW, TaskType.UNFOLLOW_NON_FOLLOWERS -> {
                moveStage(XFlowStage.OPEN_REQUIRED_SURFACE, "Kendi profilindeki Takip ediliyor sayacı aranıyor")
                if (!service.launchXProfile(current.username.orEmpty())) fail("Kendi X profili açılamadı")
            }
            TaskType.VERIFIED_FOLLOW -> {
                moveStage(XFlowStage.OPEN_VERIFIED_OWN_PROFILE, "En yeni takipçi için kendi profilin açılıyor")
                service.requestAutomationTick(300L)
            }
            TaskType.COMMENTER_FOLLOW, TaskType.RETWEETER_FOLLOW, TaskType.QUOTER_FOLLOW, TaskType.COMMENT_QUOTE_TARGETS -> openDiscoveryTarget(service)
            TaskType.LINK_ENGAGEMENT -> {
                val link = PostLink.parse(activeTask?.targetUrl) ?: return fail("Gönderi bağlantısı geçersiz")
                val actor = XIdentityDetector.normalizeUsername(current.username.orEmpty())
                linkedPost = LinkedPostEngagement(link, actor, System.currentTimeMillis())
                moveStage(XFlowStage.OPEN_TARGET_LINK, "Gönderi ${link.id} açılmadan önce X ekranı doğrulanıyor")
            }
            TaskType.ACCOUNT_FOLLOW, TaskType.PROFILE_FOLLOW -> {
                crossFollowSources = activeTask?.let(ProfileFollowTarget::sources).orEmpty()
                crossFollowSource = 0
                openCrossFollowSource(service)
            }
            TaskType.ACCOUNT_ENGAGEMENT -> openPeerProfile(service)
            TaskType.TEXT_TWEET -> {
                if (!preparePoolTweet(service)) return
                // Çekmece kapanınca alttaki ana sayfa duruyor. Home intent burada
                // X'i baştan açıp ilk saniyede sağa sola sıçratıyordu.
                moveStage(XFlowStage.OPEN_COMPOSER, "Ana sayfadaki + ile gönderi açılıyor")
            }
            TaskType.IMAGE_TWEET -> {
                val content = currentCycleContent()
                moveStage(XFlowStage.OPEN_COMPOSER, "X gönderi oluşturucu açılıyor")
                if (!service.launchXComposer(content, activeTask?.mediaUri)) fail("X gönderi oluşturucu açılamadı")
            }
            TaskType.FOLLOW, TaskType.LIKE, TaskType.RETWEET, TaskType.BOOKMARK, TaskType.COMMENT, TaskType.QUOTE -> {
                val listName = memberListName()
                if (listName != null) {
                    ownListSectionSeen = false
                    moveStage(XFlowStage.OPEN_OWN_LISTS, "X menüsünden Listeler açılıyor")
                } else {
                    moveStage(XFlowStage.OPEN_TARGET_LINK, "Görev bağlantısı X içinde açılıyor")
                    if (poolFollowTarget() == null && !service.launchXWebUrl(memberListUrl() ?: activeTask?.targetUrl.orEmpty(), "task")) {
                        fail("Görev bağlantısı geçersiz veya X içinde açılamadı")
                    }
                }
            }
            else -> fail("Desteklenmeyen eski görev türü")
        }
        service.requestAutomationTick(700L)
    }

    private fun handleLinkedPost(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, popup: PopupType, now: Long,
                                 livePostNodes: List<AccessibilityNodeInfo>?, postSnapshot: List<NodeSnapshot>?) {
        val flow = linkedPost ?: return
        val live = livePostNodes ?: AccessibilityTree.nodes(root)
        val snapshot = if (livePostNodes != null && postSnapshot != null) postSnapshot else live.map { it.toSnapshot(readActionLabels = true) }
        val area = if (android.os.Build.VERSION.SDK_INT >= 30) flow.toolbarArea(snapshot, screen, popup, root?.windowId) else null
        val icons = if (area != null && root != null && android.os.Build.VERSION.SDK_INT >= 30) {
            flow.toolbarCapture.frame(area, root.windowId, now) { token ->
                service.capturePostToolbar(area) { result ->
                    service.runOnAutomationThread {
                        if (linkedPost === flow && _state.value.status != RuntimeStatus.PAUSED) {
                            flow.toolbarCapture.complete(token, result, System.currentTimeMillis())
                            service.requestPostTick(0L)
                        }
                    }
                }
            }
        } else {
            flow.toolbarCapture.invalidate()
            emptyList()
        }
        val nodes = if (icons.isNullOrEmpty()) snapshot else snapshot + icons
        val step = flow.readFrame(nodes, screen, popup, root?.windowId, now, visualPending = icons == null)
        if (linkedPost !== flow || _state.value.status == RuntimeStatus.PAUSED) return
        val decision = when (step) {
            LinkedPostEngagement.Step.Wait -> "bekle"
            LinkedPostEngagement.Step.Scroll -> "aşağı kaydır"
            LinkedPostEngagement.Step.ScrollBack -> "yukarı kaydır"
            is LinkedPostEngagement.Step.Tap -> "dokun/${step.label}"
            is LinkedPostEngagement.Step.Stop -> "dur"
            else -> "ilerle"
        }
        val evidence = when {
            area == null -> "alan yok"
            icons == null -> "bekleniyor"
            else -> "${icons.size} ikon"
        }
        flow.nextDecisionLog("$decision görsel=$evidence")?.let { OperationLog.i("LINK_DECISION", "Gönderi=${flow.link.id} $it") }
        if (flow.reachedPost && _state.value.flowStage == XFlowStage.OPEN_TARGET_LINK) {
            moveStage(XFlowStage.PERFORM_LINK_ACTION, "Hedef gönderi ${flow.link.id} açıldı, gönderinin işlemleri kontrol ediliyor")
        }
        val delay = when (step) {
            LinkedPostEngagement.Step.CloseAccountDrawer -> {
                val accepted = service.dismissOverlay(XIdentityDetector.normalizeUsername(_state.value.username.orEmpty()))
                OperationLog.i("LINK_OPEN", "Hesap menüsünü kapatma isteği kabul=$accepted; ekrandan çıkış bekleniyor")
                140L
            }
            is LinkedPostEngagement.Step.Open -> {
                flow.activityResult(step.route, service.launchLinkedPost(flow.link, step.route), System.currentTimeMillis())
                _state.value = _state.value.copy(status = RuntimeStatus.NAVIGATING, message = "Hedef gönderi X’te açılıyor")
                200L
            }
            is LinkedPostEngagement.Step.Search -> {
                val node = live.getOrNull(step.index) ?: return pause("X arama öğesi okunamadı.")
                val query = flow.searchQuery ?: return pause("Gönderi araması bulunamadı.")
                val accepted = service.performPostSearch(node, step.action, query)
                flow.searchActionResult(step.action, accepted, System.currentTimeMillis())
                OperationLog.i("LINK_LOOKUP", "Gönderi=${flow.link.id} adım=${step.action.label} kabul=$accepted")
                // SUBMIT refreshes the live editor and checks X, editability and the entire query.
                val submitted = accepted && step.action == LinkedPostSearch.Action.WRITE &&
                    service.performPostSearch(node, LinkedPostSearch.Action.SUBMIT, query)
                if (submitted) {
                    flow.searchActionResult(LinkedPostSearch.Action.SUBMIT, true, System.currentTimeMillis())
                    OperationLog.i("LINK_LOOKUP", "Gönderi=${flow.link.id} sorgu doğrulandı ve gönderildi")
                }
                val label = if (submitted) LinkedPostSearch.Action.SUBMIT.label else step.action.label
                _state.value = _state.value.copy(status = RuntimeStatus.NAVIGATING,
                    linkProgress = _state.value.linkProgress + if (accepted) 1 else 0,
                    message = "X içinde gönderi aranıyor · $label")
                100L
            }
            LinkedPostEngagement.Step.RestoreX -> return pause("X arama ekranı doğrulanamadı.")
            is LinkedPostEngagement.Step.OpenCard -> {
                val node = live.getOrNull(step.index)
                val accepted = node != null && node.windowId == root?.windowId &&
                    node.packageName?.toString() == AtmacaAccessibilityService.X_PACKAGE &&
                    (if (step.retry) GestureClick.gestureTapTextRetry(service, node, 1)
                        else GestureClick.gestureTapText(service, node))
                OperationLog.i("LINK_CARD", "Gönderi=${flow.link.id} deneme=${if (step.retry) 2 else 1} kabul=$accepted")
                if (accepted) _state.value = _state.value.copy(linkProgress = _state.value.linkProgress + 1,
                    message = "Gönderi ayrıntısı doğrulanıyor")
                160L
            }
            is LinkedPostEngagement.Step.Tap -> {
                val control = nodes.getOrNull(step.index)
                if (control == null || !service.tapPostControl(root, live.getOrNull(step.index), control))
                    return pause("${step.label} düğmesine ulaşılamadı. Gönderiyi kontrol et.")
                OperationLog.i("LINK_POST", "${_state.value.username} · ${step.label} · kaynak=${if (step.index >= live.size) "ikon" else "erişilebilirlik"} x=${control.bounds.centerX()} y=${control.bounds.centerY()} kabul=true")
                _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING, linkProgress = _state.value.linkProgress + 1,
                    message = "${step.label} sonucu bekleniyor")
                160L
            }
            LinkedPostEngagement.Step.CloseMenu -> {
                if (!service.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
                    return pause("Gönderi menüsü kapatılamadı.")
                220L
            }
            LinkedPostEngagement.Step.Scroll, LinkedPostEngagement.Step.ScrollBack -> {
                flow.dragStarted(now)
                val back = step == LinkedPostEngagement.Step.ScrollBack
                OperationLog.i("LINK_SCROLL", "Gönderi=${flow.link.id} yön=${if (back) "yukarı" else "aşağı"} pencere=${root?.windowId}")
                val accepted = ListGesture.postStep(service, root, nodes, back, flow.repeatedScroll) { success ->
                    service.runOnAutomationThread {
                        if (linkedPost === flow && _state.value.status != RuntimeStatus.PAUSED) {
                            flow.dragFinished()
                            OperationLog.i("LINK_SCROLL", "Kısa kaydırma bitti=$success; gönderinin işlem satırı okunuyor")
                            service.requestPostTick(70L)
                        }
                    }
                }
                if (!accepted) return pause("Gönderi kaydırılamadı. X ekranını kontrol et.")
                _state.value = _state.value.copy(listScrolls = _state.value.listScrolls + 1, message = "Gönderinin işlem satırı aranıyor")
                // The held drag lasts 460 ms. Its callback schedules the first settled read.
                400L
            }
            LinkedPostEngagement.Step.Wait -> {
                // Wait is a request to sample again, not a barrier to a fresh X frame.
                service.requestPostTick(120L)
                return
            }
            LinkedPostEngagement.Step.Done -> {
                linkedPost = null
                recordSuccess(service, activeTask?.targetUrl)
                return
            }
            is LinkedPostEngagement.Step.Stop -> {
                val current = _state.value
                if (step.unavailable && current.accountVerified && root?.packageName?.toString() == AtmacaAccessibilityService.X_PACKAGE &&
                    appServicesQueueRunning(current) && step.skipInBatch(com.atmacanext.app.core.AppServices.orchestrator.state.value,
                        current.taskId, popup, screen, flow.awaitingActionResult)) {
                    return blockAccountTask("${current.username} · ${step.reason} Bu görev atlandı.")
                }
                return pause(step.reason)
            }
        }
        flow.toolbarCapture.invalidate()
        nextActionNotBefore = now + delay
        service.requestPostTick(delay)
    }

    private fun handleUnfollow(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long,
        rows: List<NonFollowerFollowingInspector.TreeNode>?) {
        val current = _state.value
        if (current.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS &&
            current.flowStage in setOf(XFlowStage.SEEK_UNFOLLOW_DEPTH, XFlowStage.PROCESS_UNFOLLOW)) {
            handleNonFollowers(service, root, screen, now, rows)
            return
        }
        when (current.flowStage) {
            XFlowStage.OPEN_REQUIRED_SURFACE -> {
                val selectedRelationshipTab = RelationshipTabInspector.selectedTab(root)
                val followingScreen = screen == XScreen.FOLLOWING_LIST ||
                    selectedRelationshipTab == RelationshipTabInspector.FOLLOWING
                if (followingScreen && ListLoadVerifier.isLoaded(root, XScreen.FOLLOWING_LIST)) {
                    depthHandles.clear()
                    unfollowBeforeAnchorHandles.clear()
                    unfollowProfileStatClickIssued = false
                    unfollowAnchorPending = false
                    unfollowNeedForwardScroll = false
                    unfollowReverseMode = false
                    listEndStable = 0
                    lastListSignature = ""
                    if (current.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS) {
                        resetNonFollowerNavigation()
                        moveStage(XFlowStage.SEEK_UNFOLLOW_DEPTH, "Takip edilenler doğrulandı; ilk 100 kişi korunacak")
                    } else moveStage(XFlowStage.PROCESS_UNFOLLOW, "Takip edilenler doğrulandı; görünür kullanıcılardan başlanıyor")
                    service.requestAutomationTick(150L)
                } else if (selectedRelationshipTab == RelationshipTabInspector.FOLLOWING) {
                    // Doğru sekme seçildi fakat satırlar henüz yüklenmedi. Profil
                    // seçicisini ikinci kez çalıştırma; listeyi bekle.
                    if (stageTimedOut(now)) {
                        recoverOperation(service, "Takip edilenler sekmesi seçildi ancak liste yüklenmedi")
                    } else service.requestAutomationTick(TICK_MS)
                } else if (
                    unfollowProfileStatClickIssued &&
                    (selectedRelationshipTab == RelationshipTabInspector.FOLLOWERS ||
                        selectedRelationshipTab == RelationshipTabInspector.OTHER)
                ) {
                    // X bazen sayaç tıklamasından sonra komşu Subscribers/Subscriptions
                    // sekmesini seçebiliyor. Doğru Following rotasını açıkça yeniden aç.
                    stageStartedAt = now
                    if (!service.launchXFollowing(current.username.orEmpty())) {
                        recoverOperation(service, "Yanlış ilişki sekmesinden Takip edilenlere dönülemedi")
                    } else {
                        _state.value = current.copy(
                            status = RuntimeStatus.NAVIGATING,
                            message = "Yanlış ilişki sekmesi düzeltildi; Takip edilenler yükleniyor",
                        )
                        service.requestAutomationTick(650L)
                    }
                } else if (screen == XScreen.PROFILE) {
                    val identity = XIdentityDetector.inspectOwnProfile(root, current.username.orEmpty())
                    if (!identity.isOwnProfile || !identity.expectedAccountVisible) {
                        recoverOperation(service, "Takip ediliyor sayacı için açılan profil hedef hesabın kendi profili değil")
                    } else if (!unfollowProfileStatClickIssued) {
                        if (UnfollowProfileStatSelector.click(service, root)) {
                            unfollowProfileStatClickIssued = true
                            stageStartedAt = now
                            _state.value = current.copy(
                                status = RuntimeStatus.NAVIGATING,
                                message = "Kendi profilindeki Takip ediliyor sayacı açıldı; liste doğrulanıyor",
                            )
                            service.requestAutomationTick(650L)
                        } else if (stageTimedOut(now)) {
                            recoverOperation(service, "Kendi profilindeki sayılı Takip ediliyor alanı semantik olarak bulunamadı")
                        } else service.requestAutomationTick(TICK_MS)
                    } else if (stageTimedOut(now)) {
                        recoverOperation(service, "Takip ediliyor sayacı tıklandı ancak liste açılmadı")
                    } else service.requestAutomationTick(TICK_MS)
                } else if (stageTimedOut(now)) recoverOperation(service, "Kendi profilinden Takip edilenler listesi açılamadı")
                else service.requestAutomationTick(TICK_MS)
            }
            XFlowStage.SEEK_UNFOLLOW_DEPTH -> {
                if (screen != XScreen.FOLLOWING_LIST) {
                    if (restoreFollowingTabWithoutAccountRecovery(service, root, now)) return
                    recoverOperation(service, "100 kullanıcı derinliği aranırken liste kayboldu")
                    return
                }
                depthHandles += XListInspector.visibleHandles(root)
                _state.value = current.copy(depthUniqueUsers = depthHandles.size, listScrolls = listScrolls)
                if (depthHandles.size >= FOLLOWING_DEPTH_TARGET) {
                    val anchor = depthHandles.lastOrNull()
                    unfollowBeforeAnchorHandles.clear()
                    if (anchor != null) unfollowBeforeAnchorHandles += depthHandles.filterNot { it == anchor }
                    unfollowAnchorPending = anchor != null
                    unfollowNeedForwardScroll = false
                    unfollowReverseMode = false
                    moveStage(XFlowStage.PROCESS_UNFOLLOW, "${depthHandles.size} kullanıcı derinliğine ulaşıldı; en alttan başlanıyor")
                    service.requestAutomationTick(150L)
                    return
                }
                if (listScrolls >= MAX_DEPTH_SCROLLS) {
                    fail("Takip edilenler listesinde güvenli kaydırma sınırı aşıldı")
                    return
                }
                if (!scrollForwardAndTrack(service, root)) {
                    listEndStable++
                    if (listEndStable >= UNFOLLOW_END_STABLE_COUNT) {
                        unfollowBeforeAnchorHandles.clear()
                        unfollowAnchorPending = false
                        unfollowNeedForwardScroll = false
                        unfollowReverseMode = true
                        moveStage(XFlowStage.PROCESS_UNFOLLOW, "Liste 100 kişiden önce bitti; bulunan ${depthHandles.size} kullanıcıyla en sondan başlanıyor")
                    }
                }
                service.requestAutomationTick(550L)
            }
            XFlowStage.PROCESS_UNFOLLOW -> {
                if (screen != XScreen.FOLLOWING_LIST) {
                    if (restoreFollowingTabWithoutAccountRecovery(service, root, now)) return
                    recoverOperation(service, "Takipten çıkma listesi kayboldu")
                    return
                }
                if (cycleTargetReached()) {
                    finishCycleOrTask(service, "Takipten çıkma döngü limiti tamamlandı")
                    return
                }
                if (unfollowNeedForwardScroll) {
                    if (scrollForwardAndTrack(service, root)) {
                        unfollowNeedForwardScroll = false
                        listEndStable = 0
                    } else {
                        listEndStable++
                        if (listEndStable >= UNFOLLOW_END_STABLE_COUNT) {
                            unfollowNeedForwardScroll = false
                            unfollowReverseMode = true
                            unfollowAnchorPending = false
                            unfollowBeforeAnchorHandles.clear()
                            listEndStable = 0
                            lastListSignature = ""
                            _state.value = current.copy(
                                status = RuntimeStatus.NAVIGATING,
                                message = "Listenin sonuna ulaşıldı; işlenmemiş kullanıcılar kontrol ediliyor",
                            )
                        }
                    }
                    service.requestAutomationTick(500L)
                    return
                }
                val excluded = processedHandles + skippedHandles +
                    if (unfollowReverseMode) emptySet() else unfollowBeforeAnchorHandles
                val target = XUiActions.findRelationshipTarget(
                    root,
                    acceptedLabels = XUiVocabulary.followingActions,
                    excludedHandles = excluded,
                    fromBottom = unfollowAnchorPending || unfollowReverseMode,
                )
                if (target != null) {
                    if (!UnfollowAttemptBudget.mayIssue(unfollowIssuedCount, current.limit, current.cycleIndex, current.perCycleLimit)) {
                        pause("Takipten çıkma işlem sınırına ulaşıldı: $unfollowIssuedCount/${current.limit}. Doğrulanamayan işlemler yerine ek kişiye basılmadı.")
                        return
                    }
                    if (performStep(service, root, screen, "unfollow", target.handle) { XUiActions.clickRelationship(service, target) }) {
                        unfollowIssuedCount++
                        unfollowFollowObservedAt = 0L
                        unfollowNoConfirmationSince = 0L
                        pendingAction = PendingAction(PendingKind.UNFOLLOW, target.handle)
                        _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1, message = "@${target.handle} için takipten çıkma sonucu doğrulanıyor")
                        service.requestAutomationTick(450L)
                    }
                    return
                }
                val scrolled = if (unfollowReverseMode) scrollBackwardAndTrack(service, root) else scrollForwardAndTrack(service, root)
                if (!scrolled) {
                    listEndStable++
                    if (listEndStable >= UNFOLLOW_END_STABLE_COUNT) {
                        if (!unfollowReverseMode) {
                            unfollowReverseMode = true
                            unfollowAnchorPending = false
                            unfollowBeforeAnchorHandles.clear()
                            listEndStable = 0
                            lastListSignature = ""
                            _state.value = current.copy(
                                status = RuntimeStatus.NAVIGATING,
                                message = "Listenin alt sınırına ulaşıldı; kalan Limit için işlenmemiş hesaplara geriye doğru devam ediliyor",
                            )
                        } else finishCycleOrTask(service, "Takip edilenler listesinin gerçek sınırına ulaşıldı; bulunan kadar işlem yapıldı")
                    }
                }
                service.requestAutomationTick(500L)
            }
            else -> recoverOperation(service, "Takipten çıkma state'i tutarsızlaştı")
        }
    }

    private fun scrollNonFollowers(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?,
                                   reading: NonFollowerFollowingInspector.Reading, forward: Boolean, precision: Boolean = false): Boolean {
        val task = _state.value
        val token = ++nonFollowerScrollGeneration
        nonFollowerViewportGate.afterScroll(System.currentTimeMillis(), settleMs = 450L)
        val accepted = NonFollowerFollowingScroller.scroll(service, root, reading.rows, forward, reading.snapshots,
            onGestureStarted = { nonFollowerViewportGate.gestureStarted(it) },
            onGestureFinished = { completed, at ->
                service.runOnAutomationThread {
                    val active = _state.value
                    if (token == nonFollowerScrollGeneration && active.taskId == task.taskId &&
                        active.sessionId == task.sessionId && active.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS &&
                        active.flowStage in setOf(XFlowStage.SEEK_UNFOLLOW_DEPTH, XFlowStage.PROCESS_UNFOLLOW) &&
                        active.status != RuntimeStatus.PAUSED && active.status !in terminalStatuses()) {
                        nonFollowerViewportGate.gestureFinished(completed, at)
                        service.requestAutomationTickExact(NonFollowerViewportGate.STABLE_MS)
                    }
                }
            }, precision = precision)
        if (!accepted) nonFollowerViewportGate.reset()
        return accepted
    }

    private fun handleNonFollowers(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long,
        captured: List<NonFollowerFollowingInspector.TreeNode>?) {
        val current = _state.value
        val onFollowing = screen == XScreen.FOLLOWING_LIST ||
            RelationshipTabInspector.selectedTab(root) == RelationshipTabInspector.FOLLOWING
        if (!onFollowing) {
            // One verified return attempt per settling window. Repeated deep links reopen the top.
            if (now - nonFollowerSurfaceReturnAt < 750L) { service.requestAutomationTickExact(250L); return }
            val own = AccountProfileReturnPolicy.ownProfile(AccessibilityTree.snapshots(root), current.username)
            if (own && XUiActions.clickProfileFollowing(service, root)) {
                nonFollowerSurfaceReturnAt = now
                nextActionNotBefore = now + 500L
                service.requestAutomationTickExact(500L)
                return
            }
            if (now - stageStartedAt < 8_000L) {
                nonFollowerSurfaceReturnAt = now
                service.launchXFollowing(current.username.orEmpty())
                service.requestAutomationTick(500L)
                return
            }
            recoverOperation(service, "Seni takip etmeyenler taranırken Takip ediliyor listesi kayboldu")
            return
        }
        val reading = captured?.let { NonFollowerFollowingInspector.readCaptured(it) } ?: NonFollowerFollowingInspector.read(root)
        val rows = reading.rows
        val signature = rows.joinToString("|") { "${it.evidence.handle}:${it.bounds.top}:${it.bounds.bottom}" }
        // Events can arrive while X is still moving or recycling its rows. Do not count,
        // pause for an apparent gap, or issue another drag until fresh geometry is stable.
        val settled = nonFollowerViewportGate.observe(
            signature.takeIf { rows.isNotEmpty() && rows.all { it.evidence.treeComplete } }, now)
        if (settled == NonFollowerViewportGate.Decision.WAIT) {
            service.requestAutomationTickExact(NonFollowerViewportGate.POLL_MS)
            return
        }
        if (settled == NonFollowerViewportGate.Decision.CANCELLED) {
            nonFollowerScrollBoundary.reset()
            nonFollowerScrollMisses++
            OperationLog.w("NONFOLLOWER_SCROLL", "İptal edilen kaydırma kişi sayımı/liste sonu üretmedi; deneme=$nonFollowerScrollMisses")
            service.requestAutomationTickExact(450L)
            return
        }
        if (settled == NonFollowerViewportGate.Decision.TIMED_OUT) {
            retryNavigationWithDeadline(service, "Kaydırmadan sonra X listesi sabitlenmedi; kişi sayımı korunarak duraklatıldı", System.currentTimeMillis())
            return
        }
        if (rows.any { !it.evidence.treeComplete }) {
            retryNavigationWithDeadline(service, "X ekran ağacı eksik okundu; 100 kişi sınırı tahmin edilmedi", System.currentTimeMillis())
            return
        }
        if (rows.isEmpty()) {
            if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Kişi satırları tam okunamadı; ilk 100 kişi korunarak görev duraklatıldı", System.currentTimeMillis())
            else service.requestAutomationTickExact(20L)
            return
        }
        val changed = signature != nonFollowerViewport
        val reachedBoundary = nonFollowerScrollBoundary.observe(signature)
        if (changed) {
            nonFollowerViewport = signature
            listEndStable = 0
            listScrolls++
            // Real list movement also counts while locating the top or restoring overlap.
            _state.value = _state.value.copy(listScrolls = listScrolls)
            stageStartedAt = now
        }
        if (!nonFollowerAtTop) {
            // A previously opened X list may restore an old scroll position. Count only from a stable top.
            if (reachedBoundary) {
                nonFollowerAtTop = true
                nonFollowerScrollBoundary.reset()
                nonFollowerViewport = ""
                moveStage(XFlowStage.SEEK_UNFOLLOW_DEPTH, "Liste başı doğrulandı; ilk 100 farklı kişi atlanıyor")
                service.requestAutomationTickExact(20L)
                return
            }
            if (!scrollNonFollowers(service, root, reading, forward = false)) {
                nonFollowerScrollMisses++
                if (nonFollowerScrollMisses < 4) { service.requestAutomationTickExact(450L); return }
                retryNavigationWithDeadline(service, "Liste başına kaydırma tamamlanamadı; başlangıç sırası tahmin edilmedi", System.currentTimeMillis())
                return
            }
            nonFollowerScrollMisses = 0
            nonFollowerScrollBoundary.afterScroll(signature)
            service.requestAutomationTickExact(450L)
            return
        }
        val handles = rows.map { it.evidence.handle }
        if (nonFollowerSeekingOverlap && nonFollowerFollowingRun.overlapsPrevious(handles)) {
            nonFollowerSeekingOverlap = false
            nonFollowerOverlapAttempts = 0
            nonFollowerScrollBoundary.reset()
            OperationLog.i("NONFOLLOWER_OVERLAP", "Önceki kişi aralığı bulundu; korunan kişiler ve ilerleme aynı")
        }
        if (nonFollowerSeekingOverlap || !nonFollowerFollowingRun.observe(handles)) {
            // A fling can skip the retained rows. Restore that exact range before counting anyone.
            nonFollowerSeekingOverlap = true
            if (++nonFollowerOverlapAttempts > 8) {
                retryNavigationWithDeadline(service, "Kişi aralığı geri kaydırmada bulunamadı; ilk 100 korundu", now)
                return
            }
            nonFollowerScrollBoundary.reset()
            _state.value = _state.value.copy(status = RuntimeStatus.RECOVERING,
                message = "Atlanan kişi aralığı kısa geri kaydırmayla bulunuyor; ilk 100 korunuyor")
            OperationLog.w("NONFOLLOWER_OVERLAP", "Örtüşme geri alınıyor; deneme=$nonFollowerOverlapAttempts protected=${nonFollowerFollowingRun.protectedHandles.size}")
            scrollNonFollowers(service, root, reading, forward = nonFollowerFollowingRun.recoveryForward(handles), precision = true)
            service.requestAutomationTickExact(450L)
            return
        }
        _state.value = _state.value.copy(depthUniqueUsers = nonFollowerFollowingRun.seenCount, listScrolls = listScrolls,
            message = if (!nonFollowerFollowingRun.ready) "İlk 100 kişi korunuyor: ${nonFollowerFollowingRun.protectedHandles.size}/100"
                else "İlk 100 kişi korunuyor; daha eski kişiler kontrol ediliyor")
        if (nonFollowerFollowingRun.ready && current.flowStage == XFlowStage.SEEK_UNFOLLOW_DEPTH) {
            moveStage(XFlowStage.PROCESS_UNFOLLOW, "101. kişiden aşağıya; seni takip edenler korunuyor")
        }
        if (cycleTargetReached()) {
            finishCycleOrTask(service, "Seni takip etmeyenlerden belirlenen sayıda çıkıldı")
            return
        }
        val excluded = processedHandles + skippedHandles
        val candidate = rows.firstOrNull { nonFollowerFollowingRun.mayUnfollow(it.evidence, current.username.orEmpty(), excluded) }
        if (candidate != null) {
            nonFollowerScrollBoundary.reset()
            val handle = candidate.evidence.handle
            val proof = "$handle:${candidate.bounds.top}:${candidate.bounds.bottom}:${candidate.evidence.labels.joinToString("|")}"
            if (nonFollowerProbeHandle != handle || proof != nonFollowerProbeSignature) {
                nonFollowerProbeHandle = handle
                nonFollowerProbeSignature = proof
                nonFollowerProbeSince = now
                service.requestAutomationTickExact(20L)
                return
            }
            // Read the same complete row twice; an absent badge during loading is not enough.
            if (now - nonFollowerProbeSince < 20L) { service.requestAutomationTickExact(20L); return }
            val target = XUiActions.findRelationshipTarget(root, XUiVocabulary.followingActions,
                excluded + rows.filter { it.evidence.handle != handle }.map { it.evidence.handle }, fromBottom = false)
            if (target?.handle != handle) {
                retryNavigationWithDeadline(service, "@$handle için kişi ve Takip ediliyor düğmesi eşleşmedi; işlem yapılmadı", System.currentTimeMillis())
                return
            }
            if (!UnfollowAttemptBudget.mayIssue(unfollowIssuedCount, current.limit, current.cycleIndex, current.perCycleLimit)) {
                pause("Takipten çıkma deneme sınırına ulaşıldı; belirsiz sonuç yerine yeni kişiye basılmadı")
                return
            }
            if (performStep(service, root, screen, "unfollow-non-follower", handle) { XUiActions.clickRelationship(service, target) }) {
                unfollowIssuedCount++
                unfollowFollowObservedAt = 0L
                unfollowNoConfirmationSince = 0L
                pendingAction = PendingAction(PendingKind.UNFOLLOW, handle)
                nonFollowerProbeHandle = null
                nonFollowerProbeSince = 0L
                _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                    message = "@$handle seni takip etmiyor; takipten çıkma sonucu doğrulanıyor")
                service.requestAutomationTick(450L)
            }
            return
        }
        nonFollowerProbeHandle = null
        nonFollowerProbeSince = 0L
        val uncertain = rows.count { it.evidence.handle !in nonFollowerFollowingRun.protectedHandles &&
            it.evidence.handle !in excluded && NonFollowerPolicy.relationship(it.evidence) == NonFollowerRelationship.UNKNOWN }
        if (reachedBoundary) {
            val reason = if (!nonFollowerFollowingRun.ready) "Liste 100 kişiden önce bitti; herkes korundu"
                else "Listenin eski ucuna ulaşıldı; ${current.verifiedCount} işlem doğrulandı"
            // A partial scan ends with its actual count; the requested limit is never fabricated.
            finishCycleOrTask(service, "$reason; belirsiz satırlar işlenmedi")
            return
        }
        if (listScrolls >= 10000) { unavailableForAccount("Tarama kaydırma sınırında duraklatıldı; ilerleme korundu"); return }
        if (uncertain > 0) nonFollowerUnknownViewports++
        if (!scrollNonFollowers(service, root, reading, forward = true)) {
            nonFollowerScrollMisses++
            if (nonFollowerScrollMisses < 4) { service.requestAutomationTickExact(450L); return }
            retryNavigationWithDeadline(service, "Daha eski kişilere kaydırma tamamlanamadı; yeni kişilere dönülmedi", System.currentTimeMillis())
            return
        }
        nonFollowerScrollMisses = 0
        nonFollowerSeekingOverlap = false
        nonFollowerOverlapAttempts = 0
        nonFollowerSurfaceReturnAt = 0L
        // Forward only: no reverse pass can touch the protected recent users.
        nonFollowerScrollBoundary.afterScroll(signature)
        service.requestAutomationTickExact(450L)
    }

    private fun handleVerifiedFollow(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen,
                                     now: Long, verifiedFrame: VerifiedListFrame?) {
        val current = _state.value
        when (current.flowStage) {
            XFlowStage.OPEN_VERIFIED_OWN_PROFILE -> {
                val own = XIdentityDetector.normalizeUsername(current.username.orEmpty())
                if (screen == XScreen.PROFILE && XIdentityDetector.detectProfileHandle(root) == own) {
                    if (XUiActions.clickProfileFollowers(service, root)) {
                        moveStage(XFlowStage.OPEN_MY_FOLLOWERS, "Kendi takipçiler listenin başı aranıyor")
                        nextActionNotBefore = now + taskDelay(700L)
                    } else if (stageTimedOut(now)) return retryNavigationWithDeadline(service, "Kendi profilinde takipçiler sayacı bulunamadı", now)
                } else {
                    if (now - stageStartedAt >= 30_000L || stageAttempts >= 10)
                        return retryNavigationWithDeadline(service, "X içinde geri gezinmeyle kendi profil kimliği doğrulanamadı", now)
                    if (root != null && screen != XScreen.UNKNOWN) {
                        when (screen) {
                            XScreen.HOME -> XNavigator.execute(service, root, NavigationCommand.OPEN_ACCOUNT_DRAWER, own, null)
                            XScreen.ACCOUNT_DRAWER -> XNavigator.execute(service, root, NavigationCommand.OPEN_PROFILE_FROM_DRAWER, own, null)
                            else -> service.pressBack()
                        }
                        stageAttempts++
                        nextActionNotBefore = now + taskDelay(1_200L)
                    }
                }
                service.requestAutomationTick(700L)
            }
            XFlowStage.OPEN_MY_FOLLOWERS -> {
                if (now - stageStartedAt > 30_000L) return retryNavigationWithDeadline(service, "Kendi takipçiler listesinin başı doğrulanamadı", now)
                if (screen == XScreen.FOLLOWERS_LIST) {
                    val followerNodes = AccessibilityTree.snapshots(root)
                    // A source can already be followed or have no exposed follow button.
                    // Dedicated visible usernames, not action buttons, prove source rows.
                    val handles = RecentFollowerSelector.orderedHandles(followerNodes, emptySet())
                    if (handles.isEmpty()) {
                        service.requestAutomationTick(500L)
                        return
                    }
                    val signature = handles.joinToString("|")
                    if (lastListSignature == signature) listEndStable++ else listEndStable = 0
                    lastListSignature = signature
                    // Never drag down at the top: X treats that as pull-to-refresh.
                    // Read the settled viewport before issuing another native scroll.
                    if (listEndStable >= END_STABLE_COUNT) {
                        moveStage(XFlowStage.FIND_RECENT_FOLLOWER, "Takipçiler listesinin başı doğrulandı; en yeni ziyaret edilmemiş takipçi aranıyor")
                        service.requestAutomationTick(150L)
                        return
                    }
                    val scroll = ListViewportController.tryScrollUserRowsBackward(root)
                    if (scroll == ScrollAttemptResult.NO_SCROLL_CONTAINER) {
                        // X may expose only the horizontal tabs on the first loaded frame.
                        // Re-read the same follower viewport before trying navigation recovery.
                        nextActionNotBefore = now + 350L
                        service.requestAutomationTickExact(350L)
                        return
                    }
                    if (scroll == ScrollAttemptResult.SCROLLED) listScrolls++
                    nextActionNotBefore = now + taskDelay(700L)
                    service.requestAutomationTick(700L)
                } else if (screen == XScreen.VERIFIED_FOLLOWERS_LIST || screen == XScreen.FOLLOWING_LIST) {
                    if (XUiActions.clickFollowersTab(service, root)) {
                        nextActionNotBefore = now + taskDelay(600L)
                        service.requestAutomationTick(600L)
                    }
                    else {
                        ListGesture.left(service, root)
                        nextActionNotBefore = now + taskDelay(600L)
                        service.requestAutomationTick(600L)
                    }
                } else service.requestAutomationTickExact(350L)
            }
            XFlowStage.FIND_RECENT_FOLLOWER -> {
                if (screen != XScreen.FOLLOWERS_LIST) {
                    recoverOperation(service, "Kaynak takipçi seçilirken liste kayboldu")
                    return
                }
                val own = XIdentityDetector.normalizeUsername(current.username.orEmpty())
                val source = RecentFollowerSelector.orderedHandles(AccessibilityTree.snapshots(root), sourceHandles + own).firstOrNull()
                if (source == null) {
                    if (!scrollForwardAndTrack(service, root)) unavailableForAccount("Ziyaret edilecek yeni takipçi kalmadı; ${current.verifiedCount}/${current.limit} korundu")
                    service.requestAutomationTick(500L)
                    return
                }
                if (parentSourceHandle == null) parentSourceHandle = own
                sourceHandle = source
                if (performStep(service, root, screen, "open_source_follower", source) { XUiActions.clickSourceProfile(service, root, source) }) {
                    moveStage(XFlowStage.OPEN_SOURCE_PROFILE, "Followers listesinin en üstündeki @$source profili açılıyor")
                    service.requestAutomationTick(500L)
                }
            }
            XFlowStage.RETURN_VERIFIED_SOURCE -> {
                if (fallbackFollowersOpened && screen == XScreen.FOLLOWERS_LIST) {
                    fallbackFollowersOpened = false
                    moveStage(XFlowStage.FIND_RECENT_FOLLOWER, "Kaynak takipçileri sırayla deneniyor; ziyaret edilenler atlanacak")
                } else if (screen == XScreen.PROFILE && XIdentityDetector.detectProfileHandle(root) == parentSourceHandle) {
                    if (XUiActions.clickProfileFollowers(service, root)) fallbackFollowersOpened = true
                } else if (!fallbackFollowersOpened && screen in setOf(XScreen.PROFILE, XScreen.FOLLOWERS_LIST, XScreen.VERIFIED_FOLLOWERS_LIST)) {
                    if (!XUiActions.clickVisibleBack(service, root)) service.pressBack()
                } else if (now - stageStartedAt >= 15_000L) {
                    return retryNavigationWithDeadline(service, "Kaynak profilin takipçi listesine dönüş doğrulanamadı; ilerleme korundu", System.currentTimeMillis())
                }
                nextActionNotBefore = now + taskDelay(700L)
                service.requestAutomationTick(700L)
            }
            XFlowStage.LOCATE_SOURCE_ROW -> {
                if (screen != XScreen.VERIFIED_FOLLOWERS_LIST) {
                    if ((screen == XScreen.PROFILE && XIdentityDetector.detectProfileHandle(root) == parentSourceHandle) ||
                        (now - stageStartedAt >= 2_000L && screen == XScreen.FOLLOWERS_LIST)) {
                        fallbackFollowersOpened = false
                        moveStage(XFlowStage.RETURN_VERIFIED_SOURCE, "Kaynak değişiminde üst profile dönülüyor; takipçi sırası korunuyor")
                        service.requestAutomationTick(150L)
                        return
                    }
                    if (now - stageStartedAt >= 8_000L) return retryNavigationWithDeadline(service, "Yeni kaynak için ekran kimliği doğrulanamadı; ilerleme korundu", System.currentTimeMillis())
                    service.requestAutomationTick(500L)
                    return
                }
                val own = XIdentityDetector.normalizeUsername(current.username.orEmpty())
                val tree = NonFollowerFollowingInspector.capture(root)
                val frame = VerifiedListFrame.read(tree)
                if (frame.target(own, processedHandles + knownVerifiedFollows.orEmpty(), skippedHandles, plainOnly = true) != null || frame.loading ||
                    frame.handles.isEmpty() && !frame.empty) {
                    moveStage(XFlowStage.PROCESS_VERIFIED_FOLLOW, "Kaynak değiştirmeden önce güncellenen onaylı liste okunuyor")
                    service.requestAutomationTickExact(150L)
                    return
                }
                val nodes = tree.map { it.snapshot }
                val viewport = root?.let { android.graphics.Rect().also(it::getBoundsInScreen) }
                val visible = VerifiedSourcePolicy.visible(nodes, own, sourceHandles, viewport)
                val source = VerifiedSourcePolicy.choose(visible, verifiedSourceCandidates, own, sourceHandles)
                if (source != null && source in visible && XUiActions.clickSourceProfile(service, root, source)) {
                    parentSourceHandle = exhaustedSourceHandle ?: parentSourceHandle
                    sourceHandle = source
                    verifiedSourceCandidates.clear()
                    moveStage(XFlowStage.OPEN_SOURCE_PROFILE, "Onaylı listedeki @$source adına dokunuldu; profil doğrulanıyor")
                    nextActionNotBefore = now + 160L
                } else {
                    if (visible.isEmpty() && now - stageStartedAt >= 800L) {
                        if (listEndStable >= 3) return unavailableForAccount("Açık onaylı listede yeni profil kalmadı; ${current.verifiedCount}/${current.limit} korundu")
                        listEndStable++
                        scrollForwardAndTrack(service, root)
                        service.requestAutomationTickExact(80L)
                        return
                    }
                    if (now - stageStartedAt >= 8_000L) return unavailableForAccount("Açık onaylı listede yeni profil kalmadı; ${current.verifiedCount}/${current.limit} korundu")
                    if (visible.isEmpty()) {
                        service.requestAutomationTick(500L)
                        return
                    }
                    val moved = ListViewportController.tryScrollUserRowsBackward(root) == ScrollAttemptResult.SCROLLED ||
                        ListGesture.backward(service, root)
                    if (!moved) {
                        listEndStable++
                        if (listEndStable >= 4) return unavailableForAccount("Onaylı listede yeni kaynak kalmadı; ${current.verifiedCount}/${current.limit} korundu")
                    }
                    nextActionNotBefore = now + 160L
                }
                service.requestAutomationTickExact(160L)
            }
            XFlowStage.OPEN_SOURCE_PROFILE -> {
                val source = sourceHandle ?: return pause("Kaynak kullanıcı adı kayboldu. İlerleme korundu.")
                if (screen == XScreen.PROFILE && XIdentityDetector.detectProfileHandle(root) == source) {
                    sourceHandles += source
                    if (performStep(service, root, screen, "open_source_followers", source) { XUiActions.clickProfileFollowers(service, root) }) {
                        moveStage(XFlowStage.OPEN_SOURCE_FOLLOWERS, "@$source takipçileri açılıyor")
                        service.requestAutomationTick(500L)
                    } else if (stageTimedOut(now)) {
                        retryNavigationWithDeadline(service, "@$source profili doğrulandı fakat takipçiler sayacı tıklanamadı", System.currentTimeMillis())
                    } else service.requestAutomationTick(500L)
                } else {
                    val elapsed = now - stageStartedAt
                    if (elapsed >= 15_000L) {
                        val nodes = AccessibilityTree.snapshots(root)
                        val profile = ProfileSurfaceEvidence.read(nodes)
                        OperationLog.w("PROFILE_EVIDENCE", "screen=$screen nodes=${nodes.size} header=${XIdentityDetector.detectProfileHandle(root)} pairedCounters=${profile != null} selectedTab=${RelationshipTabInspector.selectedTab(root)}")
                        return retryNavigationWithDeadline(service, "@$source profil kimliği doğrulanamadı; PROFILE_EVIDENCE teşhisi kaydedildi, takip yapılmadı", System.currentTimeMillis())
                    }
                    // Retry once only when the same username is still on a verified list surface.
                    if (elapsed >= 2_000L && stageAttempts == 0 &&
                        screen in setOf(XScreen.FOLLOWERS_LIST, XScreen.VERIFIED_FOLLOWERS_LIST)) {
                        stageAttempts++
                        XUiActions.clickSourceProfile(service, root, source)
                        nextActionNotBefore = now + taskDelay(900L)
                    }
                    service.requestAutomationTick(TICK_MS)
                }
            }
            XFlowStage.OPEN_SOURCE_FOLLOWERS -> {
                if (screen == XScreen.FOLLOWERS_LIST || screen == XScreen.VERIFIED_FOLLOWERS_LIST ||
                    RelationshipTabInspector.selectedTab(root) == RelationshipTabInspector.OTHER) {
                    moveStage(XFlowStage.OPEN_VERIFIED_TAB, "Onaylı Takipçiler sekmesi aranıyor")
                    service.requestAutomationTick(150L)
                } else if (stageTimedOut(now)) unavailableForAccount("Kaynak takipçinin listesi açılamadı. İlerleme korundu.")
                else service.requestAutomationTick(TICK_MS)
            }
            XFlowStage.OPEN_VERIFIED_TAB -> {
                if (screen == XScreen.VERIFIED_FOLLOWERS_LIST) {
                    moveStage(XFlowStage.PROCESS_VERIFIED_FOLLOW, "Onaylı Takipçiler doğrulandı; yalnız Takip et düğmeleri işlenecek")
                    service.requestAutomationTick(150L)
                } else if (now - stageStartedAt >= 10_000L) {
                    unavailableForAccount("Onaylı Takipçiler sekmesi doğrulanamadı. Kaynak ve ilerleme korundu.")
                } else if (stageAttempts >= 3 || RelationshipTabInspector.selectedTab(root) == RelationshipTabInspector.VERIFIED) {
                    service.requestAutomationTick(500L)
                } else {
                    stageAttempts++
                    val clicked = XUiActions.clickVerifiedTab(service, root)
                    val swiped = if (!clicked) ListGesture.right(service, root) else false
                    OperationLog.i("NAV", "onaylı sekme click=$clicked swipe=$swiped attempt=$stageAttempts")
                    nextActionNotBefore = now + 900L
                    service.requestAutomationTickExact(900L)
                }
            }
            XFlowStage.PROCESS_VERIFIED_FOLLOW -> {
                if (screen != XScreen.VERIFIED_FOLLOWERS_LIST) {
                    verifiedPaging.reset()
                    if (screen == XScreen.UNKNOWN ||
                        RelationshipTabInspector.selectedTab(root) == RelationshipTabInspector.VERIFIED) {
                        if (++stageAttempts >= 6)
                            recoverVerifiedTab(service, root, screen, "Onaylı Takipçiler ekranı yeniden doğrulanamadı")
                        else service.requestAutomationTickExact(350L)
                        return
                    }
                    if (screen == XScreen.FOLLOWERS_LIST || screen == XScreen.FOLLOWING_LIST || screen == XScreen.PROFILE) {
                        if (!XUiActions.clickVisibleBack(service, root)) service.pressBack()
                        OperationLog.i("NAV", "onaylı listeden geri screen=$screen")
                        nextActionNotBefore = now + taskDelay(500L)
                        service.requestAutomationTick(500L)
                        return
                    }
                    stageAttempts++
                    if (stageAttempts >= 6) recoverVerifiedTab(service, root, screen, "Onaylı Takipçiler listesi doğrulanamadı")
                    else service.requestAutomationTick(500L)
                    return
                }
                stageAttempts = 0
                if (cycleTargetReached()) {
                    finishCycleOrTask(service, "Onaylı takip döngü limiti tamamlandı")
                    return
                }
                val frame = verifiedFrame ?: return pause("Onaylı liste okunamadı. İlerleme korundu.")
                val own = XIdentityDetector.normalizeUsername(current.username.orEmpty())
                frame.handles.forEach { handle ->
                    if (handle != own && handle !in sourceHandles && verifiedSourceCandidates.size < 200)
                        verifiedSourceCandidates.add(handle)
                }
                val target = frame.target(own, processedHandles + knownVerifiedFollows.orEmpty(), skippedHandles, plainOnly = true)
                when (verifiedPaging.decide(frame, target, now)) {
                    VerifiedListPaging.Action.TAP -> {
                        val row = requireNotNull(target)
                        val bounds = row.bounds
                        val accepted = GestureClick.gestureTapAt(service, bounds.exactCenterX(), bounds.exactCenterY())
                        OperationLog.i("VERIFIED_LIST", "hesap=@$own hedef=@${row.handle} düğmeyeDokunma=$accepted")
                        if (!accepted) return pause("@${row.handle} için takip düğmesine dokunulamadı. Liste korundu.")
                        verifiedFollowingObservedAt = 0L
                        verifiedFollowingStableAt = 0L
                        pendingAction = PendingAction(PendingKind.FOLLOW, row.handle)
                        _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                            message = "@${row.handle} takip sonucu doğrulanıyor")
                        service.requestAutomationTickExact(300L)
                    }
                    VerifiedListPaging.Action.WAIT -> service.requestPostTick(180L)
                    VerifiedListPaging.Action.PAUSE -> {
                        OperationLog.w("VERIFIED_LIST", "hesap=@$own eşleşen=${frame.rows.size} belirsiz=${frame.unresolved}")
                        unavailableForAccount("Onaylı listedeki düğmeler kullanıcı adlarıyla eşleştirilemedi. İlerleme korundu.")
                    }
                    VerifiedListPaging.Action.SCROLL -> {
                        val accepted = dispatchListScroll(service, root, forward = true)
                        OperationLog.i("VERIFIED_SCROLL", "görünen=${frame.handles.size} düğme=${frame.rows.size} kabul=$accepted")
                        if (!accepted) {
                            if (verifiedPaging.failedDispatch(now)) {
                                unavailableForAccount("Android onaylı listeyi kaydıramadı. İlerleme korundu.")
                            } else service.requestAutomationTickExact(500L)
                            return
                        }
                        verifiedPaging.dispatched(frame.signature, now)
                        listScrolls++
                        _state.value = current.copy(status = RuntimeStatus.RUNNING, listScrolls = listScrolls)
                        nextActionNotBefore = now + VerifiedListPaging.SETTLE_MS
                        service.requestAutomationTickExact(VerifiedListPaging.SETTLE_MS)
                    }
                    VerifiedListPaging.Action.END -> nextVerifiedSource(service,
                        if (frame.unresolved) "Onaylı liste ilerlemiyor; belirsiz düğmeler atlandı"
                        else "Onaylı listenin sonu doğrulandı")
                }
            }
            else -> recoverOperation(service, "Onaylı takip state'i tutarsızlaştı")
        }
    }

    private fun handlePost(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long) {
        val current = _state.value
        val content = currentCycleContent()
        when (current.flowStage) {
            XFlowStage.OPEN_COMPOSER -> {
                if (screen == XScreen.COMPOSER || XUiActions.composerOpen(root)) {
                    moveStage(XFlowStage.FILL_COMPOSER, "Gönderi metni yazılıyor")
                    service.requestAutomationTick(250L)
                } else if (screen == XScreen.HOME) {
                    if ((tweetFabAt == 0L || now - tweetFabAt >= 1_800L) && XUiActions.clickNewPost(service, root)) tweetFabAt = now
                    if (stageTimedOut(now) && (tweetFabAt == 0L || now - tweetFabAt > 4_000L)) {
                        retryNavigationWithDeadline(service, "Ana sayfadaki + bulunamadı", now)
                    } else service.requestAutomationTick(700L)
                } else if (screen == XScreen.ACCOUNT_DRAWER) {
                    service.dismissOverlay()
                    service.requestAutomationTick(500L)
                } else if (tweetFabAt > 0L && screen == XScreen.UNKNOWN && now - tweetFabAt < 2_500L) {
                    service.requestAutomationTick(400L)
                } else if (tweetFabAt == 0L && now - stageStartedAt < 1_600L) {
                    service.requestAutomationTick(400L)
                } else if (tweetHomeAt == 0L || now - tweetHomeAt >= 1_500L) {
                    tweetHomeAt = now
                    OperationLog.i("TWEET_OPEN", "screen=$screen alt ana sayfa")
                    // Home intent X'i bazen profile düşürüyor. Sekme yoksa bekle, kör tıklama yok.
                    XUiActions.clickBottomHome(service, root)
                    if (stageTimedOut(now) && screen != XScreen.HOME) {
                        retryNavigationWithDeadline(service, "Alt ana sayfa sekmesi bulunamadı", now)
                    } else service.requestAutomationTick(800L)
                } else service.requestAutomationTick(400L)
            }
            XFlowStage.FILL_COMPOSER -> {
                if (content.isBlank()) {
                    retryNavigationWithDeadline(service, "Gönderilecek metin yok", now)
                    return
                }
                val captured = AccessibilityTree.nodes(root, maxNodes = 800)
                if (screen != XScreen.COMPOSER && !XUiActions.composerOpen(root)) {
                    if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Metin girilirken X oluşturucu kayboldu; gönderim yapılmadı", now)
                    else service.requestAutomationTick(TICK_MS)
                    return
                }
                val written = XUiActions.tweetTextPresent(service, captured, content)
                val result = if (written) ReplyTextTransfer.Result.ALREADY_PRESENT
                    else XUiActions.writeTweetText(service, captured, content, stageAttempts + 1)
                if (result in setOf(ReplyTextTransfer.Result.INPUT_CONNECTION, ReplyTextTransfer.Result.SET_TEXT, ReplyTextTransfer.Result.PASTE)) stageAttempts++
                if (written || result == ReplyTextTransfer.Result.ALREADY_PRESENT) {
                    moveStage(XFlowStage.SUBMIT_COMPOSER, "Gönderi metni doğrulandı; Gönder düğmesi aranıyor")
                    service.requestAutomationTick(300L)
                } else if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Gönderi metni oluşturucuya güvenle yazılamadı; gönderim yapılmadı", now)
                else service.requestAutomationTick(400L)
            }
            XFlowStage.SUBMIT_COMPOSER -> submitComposer(service, root, screen, now)
            else -> recoverOperation(service, "Gönderi state'i tutarsızlaştı")
        }
    }

    private fun openPeerProfile(service: AtmacaAccessibilityService) {
        val current = _state.value
        val task = activeTask ?: return
        val peer = com.atmacanext.app.domain.engine.AccountEngagementPolicy.peer(task, current.verifiedCount)
            ?: return fail("Etkileşim hesabı bulunamadı")
        if (peer != peerHandle) { peerPost = null; peerAction = 0; peerBest = null }
        peerHandle = peer; peerAtTop = false; peerScrolls = 0; peerCandidateSince = 0L; peerCandidateKey = null
        moveStage(XFlowStage.OPEN_PEER_PROFILE, "@$peer hesabının en yeni özgün gönderisi aranıyor")
        if (!service.launchXProfile(peer)) fail("Etkileşim hedefinin profili açılamadı")
        else { nextActionNotBefore = System.currentTimeMillis() + 500L; service.requestAutomationTickExact(500L) }
    }

    private fun handleAccountEngagement(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long,
        snapshot: List<NodeSnapshot>?) {
        val nodes = snapshot ?: AccessibilityTree.snapshots(root, maxNodes = 1_200)
        when (_state.value.flowStage) {
            XFlowStage.OPEN_PEER_PROFILE -> {
                val profile = ProfileSurfaceEvidence.read(nodes)
                if (profile?.handle == peerHandle) {
                    if (!peerAtTop) {
                        if (!XUiActions.clickProfilePosts(service, root)) {
                            if (stageTimedOut(now)) pause("Gönderiler sekmesi açılamadı; yanıtlar işlenmedi.") else service.requestAutomationTick(300L)
                            return
                        }
                        peerAtTop = true; peerScrolls = 0
                    }
                    moveStage(XFlowStage.SCAN_PEER_POST, "@$peerHandle için en yeni gönderi seçiliyor; sabitlenmiş gönderinin tarihi de karşılaştırılır")
                    nextActionNotBefore = now + 350L
                    service.requestAutomationTickExact(350L)
                } else if (DiscoveryProfileEvidence.openedTarget(nodes, XIdentityDetector.detectProfileHandle(root), peerHandle) && peerScrolls < 6) {
                    peerScrolls++
                    ListGesture.backward(service, root)
                    nextActionNotBefore = now + 700L
                    service.requestAutomationTickExact(700L)
                } else if (stageTimedOut(now)) pause("@$peerHandle profilinin üst bölümü doğrulanamadı; başka hesaba ait gönderiye işlem yapılmadı.")
                else service.requestAutomationTick(300L)
            }
            XFlowStage.SCAN_PEER_POST -> {
                if (!DiscoveryProfileEvidence.openedTarget(nodes, XIdentityDetector.detectProfileHandle(root), peerHandle)) {
                    if (stageTimedOut(now)) pause("Etkileşim profili değişti; hedef doğrulanamadı.") else service.requestAutomationTick(300L)
                    return
                }
                if (nodes.any { it.visible && (it.selected || it.checked) && listOfNotNull(it.text, it.contentDescription).any { label -> XUiVocabulary.normalize(label) in setOf("yanıtlar", "replies", "medya", "media") } }) {
                    pause("Gönderiler yerine başka profil sekmesi açık; etkileşim yapılmadı.")
                    return
                }
                val rows = XTweetInspector.visibleTweets(root, now, includePinned = true)
                    .filter { it.author == peerHandle && !it.authorTruncated }
                val posts = rows.map { AccountEngagementTweetPolicy.Post(it.key, it.author, XTweetInspector.text(it), it.ageMinutes, it.pinned) }
                val expected = peerPost
                val chosen = if (expected != null) posts.firstOrNull {
                    DiscoveryTweetOpenRecovery.matches(expected, DiscoveryTweetOpenRecovery.Candidate(it.key, it.author, it.text, it.age), false)
                } else {
                    val latest = AccountEngagementTweetPolicy.latest(posts + listOfNotNull(peerBest), peerHandle)
                    peerBest = latest
                    if (posts.any { !it.pinned && it.text.isNotBlank() && it.age != null }) latest else null
                }
                if (chosen != null) {
                    val row = rows.firstOrNull { it.key == chosen.key }
                    if (row == null) {
                        peerPost = DiscoveryTweetOpenRecovery.Attempt(chosen.key, peerHandle, chosen.text, 0, now)
                        openPeerProfile(service)
                        return
                    }
                    if (peerCandidateKey != chosen.key || peerCandidateSince == 0L) { peerCandidateKey = chosen.key; peerCandidateSince = now; service.requestAutomationTick(250L); return }
                    if (now - peerCandidateSince < 200L) { service.requestAutomationTick(100L); return }
                    if (performStep(service, root, screen, "open_peer_post", chosen.key) { XTweetInspector.click(service, row) }) {
                        peerPost = DiscoveryTweetOpenRecovery.Attempt(chosen.key, peerHandle, chosen.text, 1, now)
                        moveStage(XFlowStage.OPEN_PEER_POST, "@$peerHandle gönderisinin yazarı ve metni doğrulanıyor")
                        nextActionNotBefore = now + 450L
                        service.requestAutomationTickExact(450L)
                    } else if (stageTimedOut(now)) unavailableForAccount("En yeni gönderi açılamadı; eski gönderiye geçilmedi.")
                    else service.requestAutomationTick(300L)
                } else if (peerScrolls < 5) {
                    peerScrolls++; peerCandidateSince = 0L
                    ListGesture.forward(service, root)
                    nextActionNotBefore = now + 700L
                    service.requestAutomationTickExact(700L)
                } else unavailableForAccount("@$peerHandle için doğrulanabilir özgün gönderi bulunamadı; hedef başarı sayılmadı.")
            }
            XFlowStage.OPEN_PEER_POST -> {
                val expected = peerPost ?: return pause("Etkileşim gönderisi kayboldu")
                if (screen == XScreen.TWEET_DETAIL && !FeedRowEvidence.profileFeed(nodes) && ReplyComposerEvidence.matchesPost(nodes, expected)) {
                    moveStage(XFlowStage.ENGAGE_PEER_POST, "@$peerHandle gönderisinde beğeni, yeniden gönder ve kaydetme başlıyor")
                    service.requestAutomationTick(200L)
                } else if (now - expected.at >= 1_200L && expected.count < 3 && FeedRowEvidence.profileFeed(nodes)) {
                    val row = XTweetInspector.visibleTweets(root, now, includePinned = true).firstOrNull {
                        DiscoveryTweetOpenRecovery.matches(expected, DiscoveryTweetOpenRecovery.Candidate(it.key, it.author, XTweetInspector.text(it), it.ageMinutes), false)
                    }
                    if (row != null && XTweetInspector.click(service, row, expected.count)) peerPost = expected.copy(count = expected.count + 1, at = now)
                    nextActionNotBefore = now + 400L
                    service.requestAutomationTickExact(400L)
                } else if (stageTimedOut(now)) unavailableForAccount("Açılan gönderinin kimliği doğrulanamadı; etkileşim yapılmadı.")
                else service.requestAutomationTick(300L)
            }
            XFlowStage.ENGAGE_PEER_POST -> {
                val expected = peerPost ?: return pause("Etkileşim hedefi kayboldu")
                if (screen != XScreen.TWEET_DETAIL || !ReplyComposerEvidence.matchesPost(nodes, expected)) {
                    if (stageTimedOut(now)) pause("Etkileşim sırasında gönderi değişti; işlem duraklatıldı.") else service.requestAutomationTick(300L)
                    return
                }
                val action = TweetEngagementEvidence.Action.entries[peerAction.coerceIn(0, 2)]
                val control = TweetEngagementEvidence.control(nodes, action)
                if (control?.done == true) { recordSuccess(service, expected.key); return }
                val accepted = control != null && performStep(service, root, screen, "peer_${action.name}", expected.key) {
                    when (action) {
                        TweetEngagementEvidence.Action.LIKE -> XUiActions.clickLike(service, root)
                        TweetEngagementEvidence.Action.REPOST -> XUiActions.clickRepost(service, root)
                        TweetEngagementEvidence.Action.BOOKMARK -> XUiActions.clickBookmark(service, root)
                    }
                }
                if (accepted) {
                    val kind = when (action) { TweetEngagementEvidence.Action.LIKE -> PendingKind.LIKE
                        TweetEngagementEvidence.Action.REPOST -> PendingKind.RETWEET
                        TweetEngagementEvidence.Action.BOOKMARK -> PendingKind.BOOKMARK }
                    pendingAction = PendingAction(kind, expected.key)
                    _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                        message = "@$peerHandle: ${when(action) { TweetEngagementEvidence.Action.LIKE -> "Beğeni"; TweetEngagementEvidence.Action.REPOST -> "Yeniden gönder"; TweetEngagementEvidence.Action.BOOKMARK -> "Kaydetme" }} sonucu doğrulanıyor")
                    service.requestAutomationTick(350L)
                } else if (stageTimedOut(now)) pause("${action.name} düğmesi güvenle bulunamadı; hedef tamamlandı sayılmadı.")
                else service.requestAutomationTick(300L)
            }
            else -> openPeerProfile(service)
        }
    }

    private fun memberListUrl(): String? = activeTask?.takeIf { it.type == TaskType.FOLLOW }
        ?.let { XListMembers.url(it.targetUrl) }

    private fun memberListName(): String? = activeTask?.takeIf { it.type == TaskType.FOLLOW }
        ?.let { XListMembers.name(it.targetUrl) }

    private fun isMemberListTask() = memberListName() != null || memberListUrl() != null

    private fun openCrossFollowSource(service: AtmacaAccessibilityService) {
        val target = crossFollowSources.getOrNull(crossFollowSource)
        if (target == null) {
            releaseCrossFollow("Takip edilecek başka kaynak kalmadı")
            return
        }
        if (_state.value.taskType == TaskType.PROFILE_FOLLOW) {
            beginDiscoverySearch(service, target)
            return
        }
        moveStage(XFlowStage.OPEN_SOURCE_PROFILE, "@$target takipçi kaynağı açılıyor")
        service.requestAutomationTickExact(300L)
    }

    private fun skipFollowerSource(service: AtmacaAccessibilityService, reason: String) {
        if (_state.value.taskType == TaskType.PROFILE_FOLLOW) {
            unavailableForAccount("$reason. İlerleme korundu.")
        } else {
            crossFollowSource++
            openCrossFollowSource(service)
        }
    }

    private fun releaseCrossFollow(reason: String) {
        val current = _state.value
        if (!queueOwnsCycleWait) {
            pause("$reason. ${current.verifiedCount}/${current.limit} doğrulandı.")
            return
        }
        _state.value = current.copy(status = RuntimeStatus.PAUSED, discoveryReleased = true,
            message = "$reason. ${current.verifiedCount}/${current.limit} doğrulandı; sıradaki hesaba geçiliyor.")
    }

    private fun prepareCrossFollow(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?,
                                   screen: XScreen, now: Long): Boolean {
        val target = crossFollowSources.getOrNull(crossFollowSource) ?: return false
        when (_state.value.flowStage) {
            XFlowStage.OPEN_SOURCE_PROFILE, XFlowStage.SEARCH_DISCOVERY_TARGET -> {
                if (screen == XScreen.PROFILE && ProfileSurfaceEvidence.read(AccessibilityTree.snapshots(root))?.handle == target) {
                    if (XUiActions.clickProfileFollowers(service, root))
                        moveStage(XFlowStage.OPEN_SOURCE_FOLLOWERS, "@$target Takipçiler listesi açılıyor")
                    else if (stageTimedOut(now)) {
                        skipFollowerSource(service, "@$target profilinde Takipçiler düğmesi açılamadı")
                    }
                } else if (_state.value.flowStage == XFlowStage.SEARCH_DISCOVERY_TARGET) {
                    handleDiscoverySearch(service, root, screen, now, target)
                    return false
                } else if (now - stageStartedAt >= 8_000L) {
                    beginDiscoverySearch(service, target)
                    return false
                } else if (stageAttempts < 3 && now - stageStartedAt >= stageAttempts * 2_000L) {
                    service.launchDiscoveryProfile(target, ++stageAttempts)
                }
            }
            XFlowStage.OPEN_SOURCE_FOLLOWERS -> {
                val selectedTab = RelationshipTabInspector.selectedTab(root)
                if (screen == XScreen.FOLLOWERS_LIST && selectedTab == RelationshipTabInspector.FOLLOWERS) {
                    moveStage(XFlowStage.PERFORM_LINK_ACTION, "@$target Takipçiler listesi doğrulandı")
                } else if (stageTimedOut(now)) {
                    skipFollowerSource(service, "@$target Takipçiler listesi doğrulanamadı")
                } else if (root != null && (screen == XScreen.VERIFIED_FOLLOWERS_LIST ||
                        selectedTab in setOf(RelationshipTabInspector.VERIFIED, RelationshipTabInspector.OTHER, RelationshipTabInspector.FOLLOWING))) {
                    val live = AccessibilityTree.nodes(root)
                    val frame = live.map { it.toSnapshot() }
                    val viewport = frame.firstOrNull()?.bounds
                    val index = viewport?.let { RelationshipTabInspector.followerTabInHeader(frame, it) }
                    val clicked = index?.let { GestureClick.clickNodeOnly(service, live[it]) } == true
                    val referenceTab = if (screen == XScreen.VERIFIED_FOLLOWERS_LIST) RelationshipTabInspector.VERIFIED else selectedTab
                    val reference = frame.firstOrNull { item ->
                        item.visible && viewport != null && item.bounds.top in viewport.top until (viewport.top + viewport.height() / 4) &&
                            RelationshipTabInspector.classifySelectedLabels(listOfNotNull(item.text, item.contentDescription))
                                .let { it != RelationshipTabInspector.NONE && it == referenceTab }
                    }
                    val revealed = !clicked && reference != null &&
                        ListGesture.revealFollowerTabs(service, root, reference.bounds.exactCenterY())
                    OperationLog.i("ACCOUNT_FOLLOW_TAB", "@$target selected=$selectedTab click=$clicked reveal=$revealed")
                    nextActionNotBefore = now + 550L
                }
            }
            XFlowStage.PERFORM_LINK_ACTION -> return screen == XScreen.FOLLOWERS_LIST &&
                RelationshipTabInspector.selectedTab(root) == RelationshipTabInspector.FOLLOWERS
            else -> return false
        }
        service.requestAutomationTickExact(450L)
        return false
    }

    private fun handleMemberListFollow(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        screen: XScreen,
        now: Long,
        pending: PendingAction?,
        captured: List<NonFollowerFollowingInspector.TreeNode>?,
    ) {
        val current = _state.value
        val crossFollow = current.taskType?.followsFromProfileFollowers == true
        if (current.verifiedCount >= memberFollowStopAt && pending == null) {
            if (crossFollow) releaseCrossFollow("Günlük takip limiti doldu")
            else unavailableForAccount("Günlük takip limiti doldu. Doğrulanan takipler kaydedildi.")
            return
        }
        if (crossFollow && !prepareCrossFollow(service, root, screen, now)) {
            if (current.flowStage == XFlowStage.PERFORM_LINK_ACTION) {
                val selectedTab = RelationshipTabInspector.selectedTab(root)
                if (pending == null && (screen == XScreen.VERIFIED_FOLLOWERS_LIST ||
                        selectedTab in setOf(RelationshipTabInspector.VERIFIED, RelationshipTabInspector.OTHER, RelationshipTabInspector.FOLLOWING))) {
                    moveStage(XFlowStage.OPEN_SOURCE_FOLLOWERS, "Normal Takipçiler sekmesi yeniden açılıyor")
                    service.requestAutomationTickExact(250L)
                    return
                }
                if (pending != null && now - pending.startedAt >= 7_000L || pending == null && stageTimedOut(now))
                    unavailableForAccount("Takipçiler listesi doğrulanamadı. İlerleme korundu.")
                else service.requestAutomationTickExact(450L)
            }
            return
        }
        val listName = memberListName()
        if (listName != null && current.flowStage in setOf(XFlowStage.OPEN_OWN_LISTS, XFlowStage.SELECT_OWN_LIST)) {
            val nodes = AccessibilityTree.nodes(root)
            val snapshots = nodes.map { it.toSnapshot() }
            val ownHeader = XListMembers.ownHeader(snapshots)
            if (now - stageStartedAt >= 15_000L) {
                unavailableForAccount("X Listelerin bölümünde «$listName» bulunamadı veya aynı adda birden çok liste görünüyor.")
                return
            }
            if (current.flowStage == XFlowStage.OPEN_OWN_LISTS) {
                when {
                    ownHeader != null || XListMembers.isListHub(snapshots) ->
                        moveStage(XFlowStage.SELECT_OWN_LIST, "Listelerin bölümünde «$listName» aranıyor")
                    screen == XScreen.ACCOUNT_DRAWER -> {
                        val actor = current.username.orEmpty()
                        val active = AccountSwitcherInspector.visibleDrawerHandle(snapshots)
                            ?: AccountSwitcherInspector.readActiveDrawerAccount(root).username
                        if (active == XIdentityDetector.normalizeUsername(actor)) {
                            XListMembers.drawerEntry(snapshots)?.let { GestureClick.click(service, nodes[it]) }
                        }
                    }
                    screen == XScreen.HOME -> XUiActions.clickDrawer(service, root)
                    screen == XScreen.EXPLORE -> XNavigator.clickExploreAccountMenu(service, root)
                    else -> if (stageAttempts++ == 0) service.openDiscoveryHome()
                }
            } else {
                if (ownHeader != null) ownListSectionSeen = true
                val row = XListMembers.listRow(snapshots, listName, ownHeader,
                    belowOwnHeader = ownListSectionSeen && XListMembers.isListHub(snapshots))
                if (row != null && GestureClick.click(service, nodes[row])) {
                    moveStage(XFlowStage.OPEN_TARGET_LINK, "«$listName» açıldı; Üyeler aranıyor")
                } else if (ownHeader != null || XListMembers.isListHub(snapshots)) {
                    ListGesture.steady(service, root, true)
                }
            }
            nextActionNotBefore = now + 700L
            service.requestAutomationTickExact(700L)
            return
        }
        if (current.flowStage == XFlowStage.OPEN_TARGET_LINK) {
            val nodes = AccessibilityTree.nodes(root)
            val snapshots = nodes.map { it.toSnapshot() }
            val counter = XListMembers.counter(snapshots).takeIf { listName == null || XListMembers.hasTitle(snapshots, listName) }
            if (counter != null && GestureClick.click(service, nodes[counter])) {
                moveStage(XFlowStage.PERFORM_LINK_ACTION, "X listesinin Üyeler ekranı açılıyor")
            } else if (stageTimedOut(now)) {
                unavailableForAccount("X listesinin Üyeler düğmesi doğrulanamadı.")
                return
            }
            service.requestAutomationTickExact(400L)
            return
        }
        val tree = captured ?: NonFollowerFollowingInspector.capture(root)
        val headerBottom = if (crossFollow) tree.map { it.snapshot }.filter { node ->
            node.visible && RelationshipTabInspector.classifySelectedLabels(
                listOfNotNull(node.text, node.contentDescription)) == RelationshipTabInspector.FOLLOWERS
        }.minOfOrNull { it.bounds.bottom } ?: tree.firstOrNull()?.snapshot?.bounds?.top
        else XListMembers.header(tree.map { it.snapshot })?.bounds?.bottom
        if (headerBottom == null) {
            if (stageTimedOut(now) || pending != null && now - pending.startedAt >= 7_000L) {
                unavailableForAccount("X liste üyeleri doğrulanamadı. İlerleme korundu.")
            } else service.requestAutomationTickExact(350L)
            return
        }
        val frame = VerifiedListFrame.read(tree, headerBottom)
        if (pending?.kind == PendingKind.FOLLOW) {
            val target = pending.target.orEmpty()
            val state = frame.rows.singleOrNull { it.handle == target }?.state ?: FollowButton.UNKNOWN
            if (state == FollowButton.REQUESTED) {
                pendingAction = null
                skippedHandles += target
                service.requestAutomationTickExact(350L)
            } else verifyVerifiedFollow(service, now, pending, target, state)
            return
        }
        val own = XIdentityDetector.normalizeUsername(current.username.orEmpty())
        if (knownVerifiedFollows == null) knownVerifiedFollows = ConfirmedVerifiedFollows.known(service, own)
        val row = frame.target(own, processedHandles + knownVerifiedFollows.orEmpty(), skippedHandles)
        when (memberPaging.decide(frame, row, now)) {
            VerifiedListPaging.Action.TAP -> {
                val target = requireNotNull(row)
                if (!GestureClick.gestureTapAt(service, target.bounds.exactCenterX(), target.bounds.exactCenterY())) {
                    pause("@${target.handle} takip düğmesine dokunulamadı.")
                    return
                }
                verifiedFollowingObservedAt = 0L
                verifiedFollowingStableAt = 0L
                pendingAction = PendingAction(PendingKind.FOLLOW, target.handle, poolAlreadyFollower = !target.plain)
                _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                    message = "@${target.handle} takip sonucu doğrulanıyor")
                service.requestAutomationTickExact(300L)
            }
            VerifiedListPaging.Action.WAIT -> service.requestPostTick(180L)
            VerifiedListPaging.Action.PAUSE -> if (crossFollow) {
                OperationLog.w("ACCOUNT_FOLLOW", "Takipçi satırları okunamadı: @${crossFollowSources.getOrNull(crossFollowSource)}")
                skipFollowerSource(service, "Takipçi satırları okunamadı")
            } else unavailableForAccount("Üye satırları okunamadı. İlerleme korundu.")
            VerifiedListPaging.Action.END -> if (current.taskType == TaskType.PROFILE_FOLLOW) {
                releaseCrossFollow("Takipçiler listesinde uygun kişi kalmadı")
            } else if (crossFollow) {
                crossFollowSource++
                openCrossFollowSource(service)
            } else finishCycleOrTask(service, "X listesinde takip edilecek üye kalmadı")
            VerifiedListPaging.Action.SCROLL -> {
                val alternate = memberPaging.retryingStationaryPage
                val accepted = ListGesture.membersForward(service, root, headerBottom, alternate) ||
                    ListViewportController.tryScrollUserRowsForward(root) == ScrollAttemptResult.SCROLLED
                OperationLog.i("MEMBER_SCROLL", "görünen=${frame.handles.size} kabul=$accepted alternatif=$alternate")
                if (accepted) {
                    memberPaging.dispatched(frame.signature, now)
                    _state.value = current.copy(listScrolls = current.listScrolls + 1)
                    nextActionNotBefore = now + VerifiedListPaging.SETTLE_MS
                    service.requestAutomationTickExact(VerifiedListPaging.SETTLE_MS)
                } else if (memberPaging.failedDispatch(now)) {
                    unavailableForAccount("X üye listesi kaydırılamadı. İlerleme korundu.")
                } else service.requestAutomationTickExact(500L)
            }
        }
    }

    private fun poolFollowTarget(): String? = activeTask?.takeIf { it.type == TaskType.FOLLOW }
        ?.contentPrompt?.takeIf { it.startsWith("atmaca-pool-follow:") }
        ?.removePrefix("atmaca-pool-follow:")?.let(SharedFollowPool::handle)

    private fun handleLinkedAction(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long,
                                   snapshot: List<NodeSnapshot>? = null) {
        val frame by lazy(LazyThreadSafetyMode.NONE) { snapshot ?: AccessibilityTree.snapshots(root, 1_200) }
        val current = _state.value
        val type = current.taskType ?: return
        when (current.flowStage) {
            XFlowStage.OPEN_TARGET_LINK -> {
                val poolTarget = poolFollowTarget()
                if (poolTarget != null) {
                    val profile = if (screen == XScreen.PROFILE)
                        ProfileSurfaceEvidence.read(AccessibilityTree.snapshots(root))?.handle else null
                    if (profile == poolTarget) {
                        moveStage(XFlowStage.PERFORM_LINK_ACTION, "@$poolTarget profili doğrulandı")
                    } else if (now - stageStartedAt >= 12_000L) {
                        fail("@$poolTarget hedef profili X’te doğrulanamadı")
                        return
                    } else if (stageAttempts < 3 && now - stageStartedAt >= stageAttempts * 3_300L) {
                        service.launchDiscoveryProfile(poolTarget, ++stageAttempts)
                    }
                    service.requestAutomationTickExact(300L)
                    return
                }
                val expected = when (type) {
                    TaskType.FOLLOW -> screen == XScreen.PROFILE
                    else -> screen == XScreen.TWEET_DETAIL || screen == XScreen.COMPOSER
                }
                if (expected) {
                    moveStage(XFlowStage.PERFORM_LINK_ACTION, "Bağlantı hedefi doğrulandı; ${type.title} işlemi hazırlanıyor")
                    service.requestAutomationTick(120L)
                } else if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Bağlantı X içinde beklenen ekrana açılmadı", now)
                else service.requestAutomationTick(TICK_MS)
            }
            XFlowStage.PERFORM_LINK_ACTION -> {
                if (type in setOf(TaskType.LIKE, TaskType.RETWEET, TaskType.BOOKMARK) &&
                    (screen != XScreen.TWEET_DETAIL || !AccountEngagementTweetPolicy.linkedTarget(frame, activeTask?.targetUrl))) {
                    if (stageTimedOut(now)) unavailableForAccount("Bağlantıdaki gönderi yazarı/ekranı doğrulanamadı; etkileşim yapılmadı.")
                    else service.requestAutomationTick(300L)
                    return
                }
                when (type) {
                TaskType.FOLLOW -> {
                    val poolTarget = poolFollowTarget()
                    val expected = poolTarget ?: TaskFlowPolicy.profileHandle(activeTask?.targetUrl)
                    val profile = ProfileSurfaceEvidence.read(frame)
                    if (expected == null || profile?.handle != expected || screen != XScreen.PROFILE) {
                        if (stageTimedOut(now)) unavailableForAccount("Takip edilecek profil doğrulanamadı.")
                        else service.requestPostTick(220L)
                        return
                    }
                    val state = TaskFlowPolicy.profileButton(frame, expected)
                    if (state == FollowButton.FOLLOWING || state == FollowButton.REQUESTED) {
                        recordSuccess(service, "@$expected")
                    } else if (state == FollowButton.AVAILABLE && XUiActions.clickDirectFollow(service, root, expected)) {
                        pendingAction = PendingAction(PendingKind.DIRECT_FOLLOW, expected,
                            poolAlreadyFollower = poolTarget != null && frame.any { node ->
                                node.visible && listOfNotNull(node.text, node.contentDescription).any(NonFollowerPolicy::hasFollowsYouLabel)
                            })
                        verifiedFollowingObservedAt = 0L
                        verifiedFollowingStableAt = 0L
                        _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now,
                            actionProgress = current.actionProgress + 1, message = "Profil takip durumu doğrulanıyor")
                        service.requestPostTick(250L)
                    } else if (stageTimedOut(now)) unavailableForAccount("@$expected profilinde Takip et düğmesi doğrulanamadı.")
                    else service.requestPostTick(220L)
                }
                TaskType.LIKE, TaskType.RETWEET, TaskType.BOOKMARK -> {
                    val action = when (type) {
                        TaskType.LIKE -> TweetEngagementEvidence.Action.LIKE
                        TaskType.RETWEET -> TweetEngagementEvidence.Action.REPOST
                        else -> TweetEngagementEvidence.Action.BOOKMARK
                    }
                    val control = TweetEngagementEvidence.control(frame, action)
                    if (control?.done == true) return recordSuccess(service, activeTask?.targetUrl)
                    val accepted = control != null && when (action) {
                        TweetEngagementEvidence.Action.LIKE -> XUiActions.clickLike(service, root)
                        TweetEngagementEvidence.Action.REPOST -> XUiActions.clickRepost(service, root)
                        TweetEngagementEvidence.Action.BOOKMARK -> XUiActions.clickBookmark(service, root)
                    }
                    if (accepted) {
                        val kind = when (type) {
                            TaskType.LIKE -> PendingKind.LIKE
                            TaskType.RETWEET -> PendingKind.RETWEET
                            else -> PendingKind.BOOKMARK
                        }
                        pendingAction = PendingAction(kind, activeTask?.targetUrl)
                        _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now,
                            actionProgress = current.actionProgress + 1, message = "${type.title} sonucu doğrulanıyor")
                        service.requestPostTick(180L)
                    } else if (stageTimedOut(now)) unavailableForAccount("${type.title} düğmesi doğrulanamadı. İşlem yapılmadı.")
                    else service.requestPostTick(220L)
                }
                TaskType.COMMENT -> {
                    if (performStep(service, root, screen, "reply", activeTask?.targetUrl) { XUiActions.clickReply(service, root) }) {
                        moveStage(XFlowStage.OPEN_COMPOSER, "Yanıt oluşturucu açılıyor")
                        service.requestAutomationTick(450L)
                    }
                }
                TaskType.QUOTE -> {
                    if (screen == XScreen.TWEET_DETAIL && AccountEngagementTweetPolicy.linkedTarget(frame, activeTask?.targetUrl) &&
                        XUiActions.clickRepost(service, root)) {
                        quoteMenuAt = System.currentTimeMillis()
                        _state.value = current.copy(status = RuntimeStatus.NAVIGATING, actionProgress = current.actionProgress + 1,
                            message = "Alıntı seçeneği açılıyor")
                        service.requestPostTick(180L)
                    } else if (stageTimedOut(now)) unavailableForAccount("Alıntı menüsü açılamadı.")
                    else service.requestPostTick(220L)
                }
                else -> Unit
                }
            }
            XFlowStage.OPEN_COMPOSER -> {
                if (screen == XScreen.COMPOSER) {
                    moveStage(XFlowStage.FILL_COMPOSER, "Metin oluşturucuya aktarılıyor")
                    service.requestAutomationTick(120L)
                } else if (type == TaskType.QUOTE && XUiActions.clickQuote(service, root)) {
                    service.requestAutomationTick(450L)
                } else if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Yorum/alıntı oluşturucu açılmadı", now)
                else service.requestAutomationTick(TICK_MS)
            }
            XFlowStage.FILL_COMPOSER -> {
                val content = currentCycleContent()
                if (screen != XScreen.COMPOSER) retryNavigationWithDeadline(service, "Metin yazılırken oluşturucu kayboldu; gönderim yapılmadı", now)
                else if (XUiActions.composerContains(root, content) || XUiActions.setComposerText(root, content)) {
                    moveStage(XFlowStage.SUBMIT_COMPOSER, "Metin doğrulandı; gönderiliyor")
                    service.requestAutomationTick(300L)
                } else if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Yorum/alıntı metni yazılamadı; gönderim yapılmadı", now)
            }
            XFlowStage.SUBMIT_COMPOSER -> submitComposer(service, root, screen, now)
            else -> recoverOperation(service, "Bağlantılı görev state'i tutarsızlaştı")
        }
    }

    private fun submitComposer(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long) {
        val current = _state.value
        if (screen != XScreen.COMPOSER && !(current.taskType == TaskType.TEXT_TWEET && XUiActions.composerOpen(root))) {
            if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Gönder düğmesi bulunmadan oluşturucu kapandı", now) else service.requestAutomationTick(TICK_MS)
            return
        }
        val text = if (current.taskType in TaskFlowPolicy.publications) currentCycleContent() else null
        val before = if (text != null) AccessibilityTree.snapshots(root, maxNodes = 400) else emptyList()
        if (performStep(service, root, screen, "submit_post", current.taskType?.title) {
                if (current.taskType == TaskType.TEXT_TWEET) XUiActions.clickComposerPost(service, root)
                else XUiActions.clickSubmit(service, root)
            }) {
            pendingAction = PendingAction(PendingKind.POST, activeTask?.targetUrl, postText = text,
                ownRepliesBefore = if (text != null) ReplyComposerEvidence.ownReplyKeys(before, current.username.orEmpty(), text) else emptySet(),
                sentNoticeWasVisible = text != null && ReplyComposerEvidence.hasSentNotice(before))
            _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1, message = "Gönderim sonucu X ekranında doğrulanıyor")
            service.requestAutomationTick(700L)
        } else if (stageTimedOut(now)) retryNavigationWithDeadline(service, "X Gönder/Yanıtla düğmesi bulunamadı; gönderim yapılmadı", now)
    }

    private fun handleQuoteReply(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long) {
        val current = _state.value
        val captured = AccessibilityTree.nodes(root, maxNodes = 2_000)
        val nodes = captured.map { it.toSnapshot() }
        val liveScreen = ScreenDetector.detect(nodes)
        val content = currentCycleContent()
        val expected = quoteReplyPost
        val author = ReplyComposerEvidence.postHeader(nodes)?.handle
        val conflict = expected == null || (liveScreen != XScreen.COMPOSER && author != null && author != expected.author)
        val textVerified = !conflict && (ReplyComposerEvidence.contains(nodes, content) ||
            (current.flowStage in setOf(XFlowStage.FILL_COMPOSER, XFlowStage.SUBMIT_COMPOSER) &&
                XUiActions.replyTextVerified(service, captured, content)))
        val openAvailable = liveScreen in setOf(XScreen.TWEET_DETAIL, XScreen.COMPOSER, XScreen.UNKNOWN) &&
            ReplyComposerEvidence.openIndex(nodes, retry = true) != null
        val decision = QuoteReplyFlowPolicy.decide(current.flowStage,
            ReplyComposerEvidence.ready(nodes, liveScreen), textVerified,
            openAvailable, ReplyComposerEvidence.submitIndex(nodes) != null, stageAttempts,
            now - stageStartedAt, targetConflict = conflict)
        if (now - lastDiscoveryDiagnosticAt >= 2_000L) {
            lastDiscoveryDiagnosticAt = now
            OperationLog.i("QUOTE_REPLY", "stage=${current.flowStage} screen=$liveScreen decision=$decision " +
                "editor=${ReplyComposerEvidence.editorIndex(nodes)} submit=${ReplyComposerEvidence.submitIndex(nodes)} " +
                "textVerified=$textVerified attempts=$stageAttempts")
        }
        when (decision) {
            QuoteReplyFlowPolicy.Decision.OPEN -> {
                stageAttempts++
                val accepted = XUiActions.openReplyComposer(service, root, retry = stageAttempts % 2 == 0, capturedNodes = captured)
                OperationLog.i("QUOTE_REPLY_OPEN", "key=${expected?.key} attempt=$stageAttempts accepted=$accepted")
                service.requestAutomationTickExact(300L)
            }
            QuoteReplyFlowPolicy.Decision.FILL -> {
                XUiActions.focusReplyEditor(service, root, captured)
                moveStage(XFlowStage.FILL_COMPOSER, "Yorum alanı açıldı; metin aktarılıyor")
                service.requestAutomationTickExact(250L)
            }
            QuoteReplyFlowPolicy.Decision.WRITE -> {
                val result = XUiActions.writeReplyText(service, root, content, captured, attempt = stageAttempts + 1)
                if (result in setOf(ReplyTextTransfer.Result.INPUT_CONNECTION, ReplyTextTransfer.Result.SET_TEXT, ReplyTextTransfer.Result.PASTE)) stageAttempts++
                val editor = ReplyComposerEvidence.editorIndex(nodes)?.let(captured::get)
                OperationLog.i("QUOTE_REPLY_WRITE", "attempt=$stageAttempts result=$result focused=${editor?.isFocused} " +
                    "id=${editor?.viewIdResourceName} class=${editor?.className}; taze okumada metin doğrulanacak")
                service.requestAutomationTickExact(350L)
            }
            QuoteReplyFlowPolicy.Decision.PREPARE_SUBMIT -> {
                moveStage(XFlowStage.SUBMIT_COMPOSER, "Yorum metni ekranda doğrulandı; Yanıtla hazırlanıyor")
                service.requestAutomationTickExact(150L)
            }
            QuoteReplyFlowPolicy.Decision.SUBMIT -> {
                if (quoteSubmitIssued) return pause("Önceki yorumun sonucu bekleniyor; aynı gönderim tekrar uygulanmadı")
                val key = expected?.key ?: return
                val token = current.sessionId + ":" + key
                if (quoteCheckpointToken != token) {
                    if (quoteCheckpointSaving != token) {
                        quoteCheckpointSaving = token
                        val checkpoint = current.copy(quotePendingKey = key, message = "Gönderim öncesi görev ilerlemesi kaydediliyor")
                        _state.value = checkpoint
                        quoteCheckpointScope.launch {
                            val saved = runCatching { com.atmacanext.app.core.AppServices.repository.persistRuntime(checkpoint) }.isSuccess
                            service.runOnAutomationThread {
                                val live = _state.value
                                if (live.sessionId == checkpoint.sessionId && live.taskId == checkpoint.taskId &&
                                    live.quotePendingKey == key && live.status !in terminalStatuses()) {
                                    if (saved) quoteCheckpointToken = token
                                    else pause("Gönderim öncesi ilerleme kaydedilemedi; yorum gönderilmedi")
                                    if (live.status != RuntimeStatus.PAUSED) service.requestAutomationTickExact(150L)
                                }
                            }
                        }
                    }
                    service.requestAutomationTickExact(250L)
                    return
                }
                // Reserve before the single tap. Even an unacknowledged tap is only verified, never repeated.
                quoteSendNoticeBefore = ReplyComposerEvidence.hasSentNotice(nodes)
                quoteSendNoticeReset = !quoteSendNoticeBefore
                quoteSubmitIssued = true
                pendingAction = PendingAction(PendingKind.POST, key, startedAt = now, postText = content,
                    inlineReply = liveScreen == XScreen.TWEET_DETAIL,
                    ownRepliesBefore = ReplyComposerEvidence.ownReplyKeys(nodes, current.username.orEmpty(), content))
                val accepted = XUiActions.submitReply(service, root, captured)
                _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                    message = "Yorum gönderim sonucu doğrulanıyor")
                OperationLog.i("QUOTE_REPLY_SUBMIT", "key=$key accepted=$accepted; yalnız sonuç okunacak")
                service.requestAutomationTickExact(150L)
            }
            QuoteReplyFlowPolicy.Decision.RESTART ->
                retryNavigationWithDeadline(service, "Yorum adımı 10 saniyede ilerlemedi; aynı hedef yeniden açılacak", now)
            QuoteReplyFlowPolicy.Decision.WAIT -> {
                if (!conflict && current.flowStage == XFlowStage.OPEN_COMPOSER && !openAvailable &&
                    liveScreen == XScreen.TWEET_DETAIL && quoteEditorScrolls < 3 &&
                    now - stageStartedAt >= (quoteEditorScrolls + 1) * 1_000L) {
                    quoteEditorScrolls++
                    scrollForwardAndTrack(service, root)
                }
                service.requestAutomationTickExact(250L)
            }
        }
    }

    private fun handleDiscoveryFollow(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long) {
        if (readDiscoveryPage(service, root, now)) return
        val current = _state.value
        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS && current.flowStage in setOf(XFlowStage.OPEN_COMPOSER, XFlowStage.FILL_COMPOSER, XFlowStage.SUBMIT_COMPOSER)) {
            handleQuoteReply(service, root, screen, now)
            return
        }
        val target = discoveryTargets.getOrNull(discoveryTargetIndex)
            ?: return finishCycleOrTask(service, "Hedefin erişilebilir uygun gönderileri tarandı; bulunan kadar kullanıcı takip edildi")
        if (now - lastDiscoveryDiagnosticAt >= 2_000L) {
            lastDiscoveryDiagnosticAt = now
            val nodes = AccessibilityTree.snapshots(root)
            OperationLog.i("DISCOVERY_STATE", "account=@${current.username} target=@$target stage=${current.flowStage} screen=$screen " +
                "elapsed=${now - stageStartedAt} searchStep=$discoverySearchStep resultAttempts=$discoveryResultAttempts " +
                "comment=@$engagerHandle detailAuthor=@${CommentDetailEvidence.header(nodes)?.handle} " +
                "nodes=${nodes.size} progress=${current.verifiedCount}/${current.limit}")
            if (current.flowStage == XFlowStage.OPEN_ENGAGER_PROFILE) {
                val evidence = nodes.filter { it.visible && !it.editable && (it.text != null || it.contentDescription != null) }
                    .sortedBy { it.bounds.top }.take(20).joinToString(" | ") {
                        "${XDiagnosticSanitizer.sanitizeLabel(it.text)}/${XDiagnosticSanitizer.sanitizeLabel(it.contentDescription)}" +
                            " bounds=${it.bounds} click=${it.clickable} enabled=${it.enabled}"
                    }
                OperationLog.i("COMMENT_EVIDENCE", evidence)
            }
        }
        when (current.flowStage) {
            XFlowStage.RETURN_DISCOVERY_TARGET -> {
                continueDiscoveryReturn(service, root, screen, now, target)
            }
            XFlowStage.OPEN_DISCOVERY_TARGET -> {
                val nodes = AccessibilityTree.snapshots(root)
                if (screen in setOf(XScreen.PROFILE, XScreen.UNKNOWN) && DiscoveryProfileEvidence.matches(
                        nodes, XIdentityDetector.detectProfileHandle(root), target)) {
                    discoveryReachedTarget = true
                    moveStage(XFlowStage.SCAN_LATEST_TWEETS, "@$target profilindeki en az 2 saatlik gönderiler taranıyor")
                    service.requestAutomationTick(150L)
                } else {
                    // twitter://user and x.com links are accepted but this X build stays on HOME.
                    // Never reset the attempt counter and fire them again.
                    beginDiscoverySearch(service, target)
                }
            }
            XFlowStage.SEARCH_DISCOVERY_TARGET -> handleDiscoverySearch(service, root, screen, now, target)
            XFlowStage.SCAN_LATEST_TWEETS -> {
                discoveryReachedTarget = true
                val upsell = ProfileUpsellEvidence.present(AccessibilityTree.snapshots(root))
                if (screen !in setOf(XScreen.PROFILE, XScreen.UNKNOWN) && !upsell) {
                    if (stageTimedOut(now)) retryNavigationWithDeadline(service, "@$target gönderi listesi doğrulanamadı; görev tamamlanmadı", System.currentTimeMillis()) else service.requestAutomationTick(TICK_MS)
                    return
                }
                val seen = discoverySeenTweets.getOrPut(target) { LinkedHashMap() }
                val rows = XTweetInspector.visibleTweets(root).filter { it.author == target }
                if (rows.isEmpty() && listScrolls % 3 == 0) {
                    val evidence = AccessibilityTree.snapshots(root).filter { it.visible && !it.editable }
                        .filter { it.text != null || it.contentDescription != null }.take(24)
                        .joinToString(" | ") { "${it.viewId}:${(it.text ?: it.contentDescription).orEmpty().take(140)}@${it.bounds}" }
                    OperationLog.w("DISCOVERY_READ", "Gönderi okunamadı; ekran kanıtı=$evidence")
                }
                if (now - stageStartedAt > 180_000L) {
                    retryNavigationWithDeadline(service, "Üç dakikada yeni uygun gönderi açılamadı; tarama kanıtı DISCOVERY_READ kaydında", System.currentTimeMillis())
                    return
                }
                rows.forEach { row -> seen.putIfAbsent(row.key, row.ageMinutes) }
                OperationLog.i("DISCOVERY_SCAN", "target=@$target screen=$screen rows=${rows.size} ages=${rows.map { it.ageMinutes }} scroll=$listScrolls")
                if (upsell && rows.isEmpty()) {
                    OperationLog.i("PROFILE_UPSELL", "Onay kartı geçiliyor; gönderiler için aşağı kaydırılıyor")
                    scrollForwardAndTrack(service, root)
                    service.requestAutomationTick(550L)
                    return
                }
                val eligible = rows.firstOrNull { row ->
                    row.key !in discoveryProcessedTweets &&
                        (current.taskType == TaskType.COMMENT_QUOTE_TARGETS || XTweetInspector.eligibleAge(row.ageMinutes))
                }
                if (eligible != null) {
                    if (discoveryCandidateKey != eligible.key) {
                        discoveryCandidateKey = eligible.key
                        discoveryCandidateSince = now
                        service.requestAutomationTickExact(120L)
                        return
                    }
                    if (now - discoveryCandidateSince < 120L) { service.requestAutomationTickExact(120L); return }
                    discoveryTweetKey = eligible.key
                    OperationLog.i("DISCOVERY_TWEET", "target=@$target age=${eligible.ageMinutes} text=${eligible.textTarget != null} key=${eligible.key}")
                    if (eligible.textTarget == null) {
                        retryNavigationWithDeadline(service, "Uygun gönderi bulundu fakat metin alanı okunamadı; yanlış yere basılmadı", System.currentTimeMillis())
                        return
                    }
                    if (performStep(service, root, screen, "open_discovery_tweet", eligible.key) { XTweetInspector.click(service, eligible) }) {
                        discoveryOpenAttempt = DiscoveryTweetOpenRecovery.Attempt(eligible.key, target, XTweetInspector.text(eligible), 1, now)
                        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS) quoteReplyPost = discoveryOpenAttempt
                        lastListSignature = ""
                        engagementOpenAttempts = 0
                        engagementRestoreAttempts = 0
                        moveStage(XFlowStage.OPEN_ENGAGEMENT, "Gönderi metnine dokunuldu; detay ekranı doğrulanıyor")
                        service.requestAutomationTick(500L)
                    }
                    return
                }
                discoveryCandidateKey = null
                if (!scrollForwardAndTrack(service, root)) {
                    listEndStable++
                    // X can acknowledge a gesture while an inline player consumes it.
                    // A stuck viewport is not permission to abandon the target while the limit is open.
                    if (listEndStable >= 6) {
                        if (current.taskType?.isDiscoveryFollow == true && !cycleTargetReached()) {
                            listEndStable = 0
                            OperationLog.w(
                                "DISCOVERY_HOLD",
                                "target=@$target progress=${current.verifiedCount}/${current.limit}; limit dolmadı, hedeften çıkılmadı",
                            )
                            pacedDiscoveryScroll(service, root, false)
                            service.requestAutomationTickExact(120L)
                            return
                        }
                        nextDiscoveryTarget(service, "@$target profilinde başka erişilebilir uygun gönderi kalmadı")
                    }
                }
                service.requestAutomationTick(550L)
            }
            XFlowStage.OPEN_ENGAGEMENT -> {
                if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
                    val quoteNodes = AccessibilityTree.snapshots(root, maxNodes = 2_000)
                    val quoteScreen = ScreenDetector.detect(quoteNodes)
                    val detailReady = QuoteReplyFlowPolicy.detailReady(quoteNodes, quoteScreen, quoteReplyPost)
                    if (now - lastDiscoveryDiagnosticAt >= 2_000L) {
                        lastDiscoveryDiagnosticAt = now
                        val header = ReplyComposerEvidence.postHeader(quoteNodes)
                        OperationLog.i("QUOTE_REPLY_TARGET", "screen=$quoteScreen ready=$detailReady expected=@${quoteReplyPost?.author} " +
                            "author=@${header?.handle} header=${header?.index} expectedChars=${quoteReplyPost?.text?.length} " +
                            "entry=${ReplyComposerEvidence.openIndex(quoteNodes)} nodes=${quoteNodes.size}")
                    }
                    if (detailReady) {
                        discoveryOpenAttempt = null
                        quoteEditorScrolls = 0
                        quoteResultScrolls = 0
                        moveStage(XFlowStage.OPEN_COMPOSER, "Hedef gönderi doğrulandı; yorum alanı açılıyor")
                        service.requestAutomationTickExact(150L)
                        return
                    }
                }
                if (screen == XScreen.PROFILE && DiscoveryProfileEvidence.matches(
                        AccessibilityTree.snapshots(root), XIdentityDetector.detectProfileHandle(root), target)) {
                    val attempt = discoveryOpenAttempt
                    if (attempt == null) {
                        moveStage(XFlowStage.SCAN_LATEST_TWEETS, "Hedef profilde gönderi taraması sürüyor")
                        service.requestAutomationTick(400L)
                        return
                    }
                    val same = XTweetInspector.visibleTweets(root).filter { row ->
                        DiscoveryTweetOpenRecovery.matches(attempt, DiscoveryTweetOpenRecovery.Candidate(
                            row.key, row.author, XTweetInspector.text(row), row.ageMinutes), requireOlderPost = current.taskType != TaskType.COMMENT_QUOTE_TARGETS)
                    }.singleOrNull()
                    when (DiscoveryTweetOpenRecovery.decide(attempt, same != null, now)) {
                        DiscoveryTweetOpenRecovery.Decision.WAIT -> service.requestAutomationTick(400L)
                        DiscoveryTweetOpenRecovery.Decision.RETRY -> {
                            val row = same ?: return
                            val accepted = XTweetInspector.click(service, row, retryAttempt = attempt.count)
                            discoveryTweetKey = row.key
                            discoveryOpenAttempt = attempt.copy(count = attempt.count + 1, at = now)
                            OperationLog.i("DISCOVERY_OPEN_RETRY", "key=${attempt.key} freshKey=${row.key} attempt=${attempt.count + 1} accepted=$accepted; aynı gönderi profilde kaldı")
                            nextActionNotBefore = now + taskDelay(1_500L)
                            service.requestAutomationTick(1_500L)
                        }
                        DiscoveryTweetOpenRecovery.Decision.RESCAN -> {
                            if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
                                retryNavigationWithDeadline(service, "Yorum hedefi açılması yeniden deneniyor; gönderi işlenmiş sayılmadı", now)
                                return
                            }
                            // No navigation occurred: Back here would leave the target.
                            discoveryProcessedTweets += attempt.key
                            same?.let { discoveryProcessedTweets += it.key }
                            discoveryOpenAttempt = null
                            discoveryCandidateKey = null
                            moveStage(XFlowStage.SCAN_LATEST_TWEETS, "Gönderinin açılması doğrulanamadı; profilde sıradaki gönderi aranıyor")
                            OperationLog.w("DISCOVERY_OPEN_SKIP", "key=${attempt.key} attempts=${attempt.count}; geri basılmadı, başarı sayılmadı")
                            service.requestAutomationTick(400L)
                        }
                    }
                    return
                }
                if (current.taskType == TaskType.RETWEETER_FOLLOW && screen == XScreen.ENGAGEMENT_LIST) {
                    if (EngagementListEvidence.selected(root)) {
                        repostListWindow = root?.windowId
                        moveStage(XFlowStage.PROCESS_ENGAGEMENT, "Yeniden gönderenler sekmesi doğrulandı")
                    } else if (stageAttempts++ < 6) XUiActions.clickEngagementList(service, root, false)
                    else return nextDiscoveryTweet(service, "Yeniden gönderenler sekmesi doğrulanamadı")
                    service.requestAutomationTick(600L)
                    return
                }
                if (screen != XScreen.TWEET_DETAIL) {
                    if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Gönderi metnine dokunuldu fakat detay açılmadı; gönderi işlenmiş sayılmadı", System.currentTimeMillis()) else service.requestAutomationTick(TICK_MS)
                    return
                }
                rememberEnteredTweet(discoveryTweetKey ?: discoveryOpenAttempt?.key)
                if (QuoteReplyFlowPolicy.openedIsProcessed(current.taskType)) {
                    discoveryTweetKey?.let(discoveryProcessedTweets::add)
                    discoveryOpenAttempt?.key?.let(discoveryProcessedTweets::add)
                    discoveryOpenAttempt = null
                }
                val detailAge = TweetAgeEvidence.detailMinutes(AccessibilityTree.snapshots(root), now)
                if (current.taskType != TaskType.COMMENT_QUOTE_TARGETS && detailAge != null && !XTweetInspector.eligibleAge(detailAge)) {
                    OperationLog.w("DISCOVERY_AGE", "Gönderinin tam zamanı $detailAge dk; 120 dk sınırı nedeniyle atlandı")
                    nextDiscoveryTweet(service, "Gönderinin tam zamanı iki saatten yeni")
                    return
                }
                when (current.taskType) {
                    TaskType.COMMENTER_FOLLOW -> {
                        listScrolls = 0
                        moveStage(XFlowStage.PROCESS_ENGAGEMENT, "Yorum yapan kullanıcılar taranıyor")
                        service.requestAutomationTick(150L)
                    }
                    TaskType.COMMENT_QUOTE_TARGETS -> {
                        val expected = quoteReplyPost
                        if (expected == null || !ReplyComposerEvidence.matchesPost(AccessibilityTree.snapshots(root), expected)) {
                            if (stageTimedOut(now)) retryNavigationWithDeadline(service, "Açılan gönderinin yazarı ve metni hedefle eşleşmedi; yorum yazılmadı", System.currentTimeMillis())
                            else service.requestAutomationTick(350L)
                            return
                        }
                        moveStage(XFlowStage.OPEN_COMPOSER, "Hedef gönderi doğrulandı; görünür yorum alanı açılıyor")
                        service.requestAutomationTick(150L)
                    }
                    TaskType.RETWEETER_FOLLOW, TaskType.QUOTER_FOLLOW -> {
                        val quotes = current.taskType == TaskType.QUOTER_FOLLOW
                        if (XUiActions.clickEngagementList(service, root, quotes)) {
                            // Count accepted taps too: dispatch success is not proof of navigation.
                            if (++engagementOpenAttempts >= 12) return retryNavigationWithDeadline(service, "Alıntıları görüntüle dokunuşu listeyi açmadı", System.currentTimeMillis())
                            // Searching below media must not consume the next screen's tab retries.
                            stageAttempts = 0
                            listEndStable = 0
                            lastListSignature = ""
                            nextActionNotBefore = now + taskDelay(700L)
                            service.requestAutomationTick(500L)
                        } else if (DiscoveryViewportEvidence.quotesExhausted(stageAttempts++, listEndStable)) nextDiscoveryTweet(service, "Bu gönderide Alıntıları görüntüle/etkileşim listesi yok")
                        else {
                            // Quotes entry sits below the post's media, not always in the first viewport.
                            if (!scrollForwardAndTrack(service, root)) listEndStable++
                            service.requestAutomationTick(800L)
                        }
                    }
                    else -> Unit
                }
            }
            XFlowStage.OPEN_COMPOSER -> {
                if (screen == XScreen.COMPOSER) {
                    moveStage(XFlowStage.FILL_COMPOSER, "Yorum metni oluşturucuya aktarılıyor")
                    service.requestAutomationTick(120L)
                } else if (stageTimedOut(now)) {
                    nextDiscoveryTweet(service, "Yorum oluşturucu açılmadı")
                } else service.requestAutomationTick(TICK_MS)
            }
            XFlowStage.FILL_COMPOSER -> {
                val content = currentCycleContent()
                if (screen != XScreen.COMPOSER) {
                    if (stageTimedOut(now)) nextDiscoveryTweet(service, "Yorum yazılırken oluşturucu kayboldu")
                    else service.requestAutomationTick(TICK_MS)
                } else if (XUiActions.composerContains(root, content) || XUiActions.setComposerText(root, content)) {
                    moveStage(XFlowStage.SUBMIT_COMPOSER, "Yorum metni doğrulandı; gönderiliyor")
                    service.requestAutomationTick(300L)
                } else if (stageTimedOut(now)) nextDiscoveryTweet(service, "Yorum metni yazılamadı")
                else service.requestAutomationTick(TICK_MS)
            }
            XFlowStage.SUBMIT_COMPOSER -> submitComposer(service, root, screen, now)
            XFlowStage.PROCESS_ENGAGEMENT -> {
                if (current.taskType != TaskType.COMMENT_QUOTE_TARGETS &&
                    closeAccidentalEngagementSurface(service, root, screen, now)) return
                val expected = if (current.taskType == TaskType.COMMENTER_FOLLOW) XScreen.TWEET_DETAIL else XScreen.ENGAGEMENT_LIST
                val repostSelected = current.taskType == TaskType.RETWEETER_FOLLOW && EngagementListEvidence.selected(root)
                if (repostSelected) repostListWindow = root?.windowId
                val repostContinues = current.taskType == TaskType.RETWEETER_FOLLOW &&
                    EngagementListEvidence.continuesVerifiedList(repostListWindow != null, root?.windowId == repostListWindow,
                        screen, XListInspector.visibleHandleRows(root).isNotEmpty(), AccessibilityTree.snapshots(root))
                if (!repostContinues && (screen != expected || (current.taskType == TaskType.RETWEETER_FOLLOW && !repostSelected))) {
                    if (current.taskType == TaskType.RETWEETER_FOLLOW && screen in setOf(XScreen.ENGAGEMENT_LIST, XScreen.FOLLOWING_LIST, XScreen.UNKNOWN) &&
                        engagementRestoreAttempts < 2 && now - stageStartedAt >= 1_500L) {
                        engagementRestoreAttempts++
                        scrollBackwardAndTrack(service, root)
                        nextActionNotBefore = maxOf(nextActionNotBefore, now + 180L)
                        service.requestAutomationTick(900L)
                    } else if (stageTimedOut(now)) nextDiscoveryTweet(service, "Etkileşim listesi doğrulanamadı") else service.requestAutomationTick(TICK_MS)
                    return
                }
                engagementRestoreAttempts = 0
                if (cycleTargetReached()) {
                    finishCycleOrTask(service, "Etkileşim takip döngü limiti tamamlandı")
                    return
                }
                if (current.taskType == TaskType.COMMENTER_FOLLOW && commenterAdvanceRequired) {
                    commenterAdvanceRequired = false
                    val afterReturnExcluded = processedHandles + skippedHandles + setOf(
                        XIdentityDetector.normalizeUsername(current.username.orEmpty()),
                        target,
                    )
                    val visibleAfterReturn = XTweetInspector.visibleReplyAuthors(root)
                    CommenterViewportPolicy.shouldScroll(visibleAfterReturn, afterReturnExcluded, now)
                    OperationLog.i("COMMENT_DRAIN", "Görünür yorumlar yeniden okunuyor; yerleşme bekleyişi liste sonu sayılmayacak")
                }
                val excluded = processedHandles + skippedHandles + setOf(
                    XIdentityDetector.normalizeUsername(current.username.orEmpty()),
                    target,
                )
                val relationship = if (current.taskType == TaskType.COMMENTER_FOLLOW) null else XUiActions.findRelationshipTarget(
                    root,
                    acceptedLabels = XUiVocabulary.followActions,
                    excludedHandles = excluded,
                    fromBottom = false,
                )
                if (relationship != null) {
                    if (performStep(service, root, screen, "follow_engager", relationship.handle) { XUiActions.clickRelationship(service, relationship) }) {
                        pendingAction = PendingAction(PendingKind.FOLLOW, relationship.handle)
                        _state.value = current.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1, message = "@${relationship.handle} etkileşim takibi doğrulanıyor")
                        service.requestAutomationTick(450L)
                    }
                    return
                }
                if (current.taskType == TaskType.COMMENTER_FOLLOW) {
                    val nodes = AccessibilityTree.snapshots(root)
                    val endTop = nodes.filter { it.visible && listOfNotNull(it.text, it.contentDescription)
                        .any(ReplyThreadEndEvidence::isEndLabel) }.minOfOrNull { it.bounds.top } ?: Int.MAX_VALUE
                    val composerTop = DiscoveryScrollGesturePolicy.composerCeiling(nodes) ?: Int.MAX_VALUE
                    val rows = XTweetInspector.visibleTweets(root).filter { it.bounds.top < minOf(endTop, composerTop) }
                    val reply = rows.firstOrNull { it.author != null && it.key !in skippedReplyKeys &&
                        (it.authorTruncated || it.author !in excluded) }
                    if (reply == null && (screen == XScreen.COMPOSER || replyComposerOpened)) {
                        replyComposerOpened = false
                        nextDiscoveryTweet(service, "Yanıt kutusuna basıldı; yorum yok, sıradaki gönderiye geçildi")
                        return
                    }
                    // "Yanıtını gönder" is pinned to the bottom of every tweet. It is not
                    // the end of the thread. Comments sit under the media, so keep scrolling.
                    if (reply != null) {
                        val author = reply.author!!
                        if (XTweetInspector.replyHasMedia(root, reply, rows, nodes)) {
                            skippedReplyKeys += reply.key
                            OperationLog.i("COMMENT_SKIP_MEDIA", "@$author yalnız bu medyalı yorum atlandı; görünür metin yorumlarına devam")
                            service.requestAutomationTick(250L)
                            return
                        }
                        if (reply.authorTruncated) {
                            retryNavigationWithDeadline(service, "Yorumcu kullanıcı adı eksik okunuyor; metin yorumu atlanmadı, ilerleme korundu", System.currentTimeMillis())
                            return
                        }
                        val parentSignature = DiscoveryViewportEvidence.signature(nodes)
                        val parentKeys = rows.map { it.key }
                        if (XTweetInspector.clickReplyAuthor(service, root, author, reply.key)) {
                            replyOpenAttempts.remove(reply.key)
                            engagerHandle = author
                            engagerReplyKey = reply.key
                            engagerParentSignature = parentSignature
                            engagerParentKeys = parentKeys
                            engagerParentAuthor = CommentDetailEvidence.header(nodes)?.handle
                            moveStage(XFlowStage.OPEN_ENGAGER_PROFILE, "Yorumcu @$author gönderisi veya profili doğrulanıyor")
                            nextActionNotBefore = now + taskDelay(700L)
                            service.requestAutomationTick(700L)
                        } else {
                            val attempts = (replyOpenAttempts[reply.key] ?: 0) + 1
                            replyOpenAttempts[reply.key] = attempts
                            OperationLog.w("COMMENT_OPEN_RETRY", "@$author attempt=$attempts; metin yorumu atlanmadı")
                            if (attempts >= 3) retryNavigationWithDeadline(service, "@$author yorumu açılamadı; kullanıcı atlanmadı, ilerleme korundu", System.currentTimeMillis())
                            else {
                                nextActionNotBefore = now + taskDelay(650L)
                                service.requestAutomationTick(650L)
                            }
                        }
                        return
                    }
                    if (endTop != Int.MAX_VALUE) {
                        nextDiscoveryTweet(service, "Yorumlar bitti; önerilen gönderiler işlenmeden sıradaki hedef gönderisine dönülüyor")
                        return
                    }
                    if (!CommenterViewportPolicy.allowScrollAfterStableEmpty(
                            XTweetInspector.visibleReplyAuthors(root), DiscoveryViewportEvidence.signature(nodes), now)) {
                        OperationLog.i("COMMENT_DRAIN_WAIT", "Ana yorum ağacı yerleşiyor; bekleme liste sonu sayılmadı")
                        service.requestAutomationTick(350L)
                        return
                    }
                    val visibleNodes = nodes.count { it.visible }
                    // A collapsing tree (header + reply bar only) is not an empty thread.
                    // Three 16ms failures were leaving the tweet before comments loaded.
                    if (visibleNodes < 25 || now - stageStartedAt < 650L) {
                        listEndStable = 0
                        service.requestAutomationTickExact(400L)
                        return
                    }
                }
                if (!scrollForwardAndTrack(service, root)) {
                    listEndStable++
                    if (listEndStable >= 2) nextDiscoveryTweet(service, "Bu gönderide yeni takip edilebilir etkileşim kalmadı")
                }
                service.requestAutomationTickExact(700L)
            }
            XFlowStage.OPEN_ENGAGER_PROFILE -> {
                val handle = engagerHandle ?: return retryNavigationWithDeadline(service, "Yorumcu kimliği okunamadı; kullanıcı atlanmadı, ilerleme korundu", System.currentTimeMillis())
                if (screen == XScreen.TWEET_DETAIL && isEngagerParent(root, AccessibilityTree.snapshots(root))) {
                    if (stageTimedOut(now)) retryNavigationWithDeadline(service, "@$handle yorumu açılmadı; kullanıcı atlanmadı, ilerleme korundu", System.currentTimeMillis())
                    else {
                        if (now - stageStartedAt >= 1_500L && stageAttempts < 2) {
                            val retry = ++stageAttempts
                            val row = XTweetInspector.visibleTweets(root).firstOrNull { !it.authorTruncated && it.author == handle && it.key == engagerReplyKey }
                            val accepted = row != null && !XTweetInspector.replyHasMedia(root, row) &&
                                XTweetInspector.click(service, row, retryAttempt = retry)
                            OperationLog.i("COMMENT_OPEN_RETRY", "@$handle bodyAttempt=$retry accepted=$accepted; aynı ana yorum görünümü")
                            nextActionNotBefore = now + taskDelay(850L)
                        }
                        service.requestAutomationTick(350L)
                    }
                    return
                }
                val detailNodes = AccessibilityTree.snapshots(root)
                val detailAuthor = if (screen in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN)) CommentDetailEvidence.header(detailNodes)?.handle else null
                val detailSurface = screen == XScreen.TWEET_DETAIL || (screen == XScreen.UNKNOWN &&
                    detailNodes.any { it.visible && listOfNotNull(it.text, it.contentDescription).any(CommentDetailEvidence::isTitle) })
                if (detailSurface) {
                    val following = CommentDetailEvidence.relationshipActionIndex(
                        detailNodes, handle, XUiVocabulary.followingActions + XUiVocabulary.requestedActions) != null
                    val available = CommentDetailEvidence.relationshipActionIndex(
                        detailNodes, handle, VerifiedFollowPolicy.plainFollowLabels) != null
                    OperationLog.i("COMMENT_FOLLOW", "expected=@$handle author=@$detailAuthor screen=$screen available=$available following=$following")
                    if (following && !available) {
                        skippedHandles += handle
                        returnFromEngager(service)
                    } else if (available && !following && performStep(service, root, screen, "follow_comment_detail_author", handle) {
                            XUiActions.clickCommentDetailFollow(service, root, handle)
                        }) {
                        pendingAction = PendingAction(PendingKind.ENGAGER_FOLLOW, handle)
                        _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                            message = "@$handle gönderi başlığındaki takip sonucu doğrulanıyor")
                        service.requestAutomationTick(450L)
                    } else if (now - stageStartedAt >= 1_200L) {
                        skipEngagerAndReturn(service, "Yorum başlığında uygun Takip et yok; alt yanıtlara girilmedi")
                    } else service.requestAutomationTick(350L)
                    return
                }
                if (screen != XScreen.PROFILE || XIdentityDetector.detectProfileHandle(root) != handle) {
                    if (stageTimedOut(now)) skipEngagerAndReturn(service, "Yorumcu gönderisi/profili takip için doğrulanamadı")
                    else service.requestAutomationTick(350L)
                } else if (XUiActions.isDirectFollowing(root) || XUiActions.directRequested(root)) {
                    skippedHandles += handle
                    returnFromEngager(service)
                } else if (XUiActions.directFollowAvailable(root) && performStep(service, root, screen, "follow_comment_author", handle) { XUiActions.clickDirectFollow(service, root) }) {
                    pendingAction = PendingAction(PendingKind.ENGAGER_FOLLOW, handle)
                    _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING, lastActionAt = now, actionProgress = _state.value.actionProgress + 1,
                        message = "@$handle profilindeki takip sonucu doğrulanıyor")
                    service.requestAutomationTick(450L)
                } else if (now - stageStartedAt >= 1_200L) skipEngagerAndReturn(service, "Yorumcu profilinde uygun Takip et yok")
                else service.requestAutomationTick(350L)
            }
            XFlowStage.RETURN_ENGAGEMENT -> continueEngagerReturn(service, root, screen, now, target)
            XFlowStage.LIKE_SENT_REPLY -> likeSentReply(service, root, now)
            else -> recoverOperation(service, "Etkileşim takip state'i tutarsızlaştı")
        }
    }

    private fun returnFromEngager(service: AtmacaAccessibilityService) {
        commenterAdvanceRequired = true
        moveStage(XFlowStage.RETURN_ENGAGEMENT, "Gönderinin yorumlarına dönülüyor")
        engagerReturnLastBackAt = 0L
        val root = service.rootInActiveWindow
        val nodes = AccessibilityTree.snapshots(root)
        val screen = ScreenDetector.detect(root, nodes)
        val target = discoveryTargets.getOrNull(discoveryTargetIndex).orEmpty()
        continueEngagerReturn(service, root, screen, System.currentTimeMillis(), target)
    }

    private fun skipEngagerAndReturn(service: AtmacaAccessibilityService, reason: String) {
        engagerReplyKey?.let(skippedReplyKeys::add)
        OperationLog.i("COMMENT_SKIP_NO_FOLLOW", "@${engagerHandle.orEmpty()}: $reason; başarı sayılmadı, ana yorumlarda devam")
        returnFromEngager(service)
    }

    private fun continueEngagerReturn(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long, target: String) {
        val nodes = AccessibilityTree.snapshots(root)
        val headerAuthor = CommentDetailEvidence.header(nodes)?.handle
        val parent = screen == XScreen.TWEET_DETAIL && isEngagerParent(root, nodes)
        val targetVisible = DiscoveryProfileEvidence.matches(nodes, XIdentityDetector.detectProfileHandle(root), target)
        val child = (screen in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN) &&
            CommenterReturnPolicy.provenChildDetail(headerAuthor, engagerHandle, engagerParentAuthor)) ||
            (screen == XScreen.PROFILE && XIdentityDetector.detectProfileHandle(root) == engagerHandle)
        val onForeignDetail = screen == XScreen.TWEET_DETAIL || screen == XScreen.PROFILE
        val decision = CommenterReturnPolicy.decide(parent, targetVisible, child, stageAttempts, now - stageStartedAt,
            if (engagerReturnLastBackAt == 0L) Long.MAX_VALUE else now - engagerReturnLastBackAt, onForeignDetail)
        OperationLog.i("COMMENT_RETURN", "decision=$decision screen=$screen attempt=$stageAttempts header=@$headerAuthor child=@$engagerHandle parent=@$engagerParentAuthor elapsed=${now - stageStartedAt}")
        when (decision) {
            CommenterReturnPolicy.Decision.PARENT -> {
                engagerHandle = null
                engagerReplyKey = null
                lastListSignature = ""
                moveStage(XFlowStage.PROCESS_ENGAGEMENT, "Sıradaki yorumcu aranıyor")
                service.requestAutomationTick(250L)
            }
            CommenterReturnPolicy.Decision.TARGET -> nextDiscoveryTweet(service, "Hedef profile dönüldü; limit için tarama sürüyor")
            CommenterReturnPolicy.Decision.BACK -> {
                stageAttempts++
                engagerReturnLastBackAt = now
                service.pressBack()
                nextActionNotBefore = now + 150L
                service.requestAutomationTickExact(150L)
            }
            CommenterReturnPolicy.Decision.WAIT -> service.requestAutomationTickExact(120L)
            CommenterReturnPolicy.Decision.RESTART -> {
                val resume = discoveryTargetToResume()
                if (resume != null) {
                    OperationLog.w("COMMENT_RETURN", "hedeften çıkılmadı; @$resume profiline dönülüp bir alt gönderi açılacak")
                    reopenSameTarget(service, resume, "Ana yorumlara dönüş doğrulanamadı")
                } else {
                    restartNavigationThroughAtmaca(
                        service,
                        "Ana yorumlara dönüş 10 saniyede doğrulanamadı; screen=$screen; backAttempts=$stageAttempts",
                        forceReturn = true,
                    )
                }
            }
        }
    }

    private fun isEngagerParent(root: AccessibilityNodeInfo?, nodes: List<NodeSnapshot>): Boolean {
        return DiscoveryViewportEvidence.returnedToParent(engagerParentSignature,
            DiscoveryViewportEvidence.signature(nodes), engagerParentKeys, XTweetInspector.visibleTweets(root).map { it.key },
            CommentDetailEvidence.header(nodes)?.handle, engagerHandle, engagerReplyKey, engagerParentAuthor)
    }

    private fun verifyPendingAction(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        screen: XScreen,
        now: Long,
        pending: PendingAction,
        snapshot: List<NodeSnapshot>? = null,
    ) {
        val frame by lazy(LazyThreadSafetyMode.NONE) { snapshot ?: AccessibilityTree.snapshots(root, maxNodes = 1_200) }
        val repostSheet by lazy(LazyThreadSafetyMode.NONE) { TweetEngagementEvidence.repostSheet(frame) }
        val elapsed = now - pending.startedAt
        if (_state.value.taskType == TaskType.ACCOUNT_ENGAGEMENT && pending.kind in setOf(PendingKind.LIKE, PendingKind.RETWEET, PendingKind.BOOKMARK) &&
            !repostSheet &&
            (peerPost == null || !ReplyComposerEvidence.matchesPost(frame, peerPost!!))) {
            if (elapsed >= ACTION_TIMEOUT_MS) pause("Etkileşim hedefi değişti veya sonucu okunamadı; işlem tekrar tıklanmadı.")
            else service.requestAutomationTick(300L)
            return
        }
        if (_state.value.taskType in setOf(TaskType.LIKE, TaskType.RETWEET, TaskType.BOOKMARK) &&
            !repostSheet &&
            (screen != XScreen.TWEET_DETAIL || !AccountEngagementTweetPolicy.linkedTarget(frame, activeTask?.targetUrl))) {
            if (elapsed >= ACTION_TIMEOUT_MS) pause("Etkileşimin gönderi hedefi doğrulanamadı; sonuç başarı sayılmadı.") else service.requestAutomationTick(300L)
            return
        }
        when (pending.kind) {
            PendingKind.UNFOLLOW -> {
                val handle = pending.target ?: return fail("Takipten çıkma hedefi kayboldu")
                val (rowShowsFollow, rowStillFollowing) = XUiActions.relationshipStates(
                    root, handle, XUiVocabulary.followActions, XUiVocabulary.followingActions)

                // Verify both readings against the same relationship row.
                if (pending.confirmationClicked && unfollowFollowObservedAt > 0L) {
                    if (!rowStillFollowing || rowShowsFollow) {
                        if (pending.unchangedFollowSince != null) {
                            pendingAction = pending.copy(unchangedFollowSince = null)
                            unfollowFollowObservedAt = now
                        }
                    }
                    when {
                        rowStillFollowing && !rowShowsFollow -> {
                            // A return of the same button does not establish a platform limit.
                            val since = pending.unchangedFollowSince ?: now
                            if (now - since >= 500L) {
                                pendingAction = null
                                unavailableForAccount("@$handle yeniden Takip ediliyor göründü. İşlem sayılmadı.")
                            } else if (elapsed >= ACTION_TIMEOUT_MS * 2L) {
                                pause("@$handle ilişki sonucu belirsiz. X durumunu kontrol et.")
                            } else {
                                pendingAction = pending.copy(unchangedFollowSince = since)
                                service.requestPostTick(250L)
                            }
                        }
                        rowShowsFollow && !rowStillFollowing && now - unfollowFollowObservedAt >= taskDelay(UNFOLLOW_RESULT_STABLE_MS) -> recordSuccess(service, "@$handle")
                        elapsed >= ACTION_TIMEOUT_MS * 2L -> skipUnfollowTarget(service, handle, "İlişki sonucu kararsız; başarı sayılmadan kullanıcı atlandı")
                        else -> service.requestAutomationTick(350L)
                    }
                    return
                }
                if (pending.confirmationClicked && rowShowsFollow && !rowStillFollowing) {
                    unfollowFollowObservedAt = now
                    _state.value = _state.value.copy(
                        status = RuntimeStatus.VERIFYING,
                        message = "@$handle Takip et durumuna geçti; geri dönüş kontrol ediliyor",
                    )
                    service.requestAutomationTick(350L)
                    return
                }
                when (UnfollowOutcomePolicy.evaluate(
                    confirmationClicked = pending.confirmationClicked,
                    elapsedMs = elapsed,
                    rowShowsFollow = rowShowsFollow,
                    rowStillFollowing = rowStillFollowing,
                    timeoutMs = ACTION_TIMEOUT_MS,
                )) {
                    // SUCCESS yukarıdaki gözlem penceresinde ele alınır.
                    UnfollowOutcome.SUCCESS -> service.requestAutomationTick(350L)
                    UnfollowOutcome.DAILY_LIMIT -> skipUnfollowTarget(service, handle, "Günlük limit için önce Takip et geçişi görülmedi; sonuç sayılmadı")
                    UnfollowOutcome.UNCONFIRMED -> {
                        if (rowStillFollowing && !rowShowsFollow) {
                            if (unfollowNoConfirmationSince == 0L) unfollowNoConfirmationSince = now
                        } else unfollowNoConfirmationSince = 0L
                        val stable = if (unfollowNoConfirmationSince == 0L) 0L else now - unfollowNoConfirmationSince
                        when (UnfollowRecoveryPolicy.unconfirmed(rowShowsFollow, rowStillFollowing, elapsed, stable)) {
                            UnfollowRecoveryPolicy.Next.RESTART -> restartUnconfirmedUnfollow(service, handle)
                            UnfollowRecoveryPolicy.Next.REVIEW ->
                                pause("@$handle için takipten çıkma sonucu belirsiz. X ekranını kontrol et.")
                            UnfollowRecoveryPolicy.Next.READ -> {
                                _state.value = _state.value.copy(status = RuntimeStatus.VERIFYING,
                                    message = "@$handle için onay açılmadı. Takip durumu kontrol ediliyor.")
                                service.requestPostTick(250L)
                            }
                        }
                    }
                    UnfollowOutcome.UNKNOWN -> skipUnfollowTarget(service, handle, "Takipten çıkma sonucu kesin doğrulanamadı; günlük limit sayılmadan hesap atlandı")
                    UnfollowOutcome.WAIT -> service.requestAutomationTick(400L)
                }
            }
            PendingKind.FOLLOW -> {
                val handle = pending.target ?: return fail("Takip hedefi kayboldu")
                if (_state.value.taskType == TaskType.VERIFIED_FOLLOW) {
                    verifyVerifiedFollow(service, now, pending, handle, FollowButton.UNKNOWN)
                    return
                }
                val (following, available) = XUiActions.relationshipStates(root, handle,
                    XUiVocabulary.followingActions + XUiVocabulary.requestedActions, VerifiedFollowPolicy.plainFollowLabels)
                if (following && !available) recordSuccess(service, "@$handle")
                else if (elapsed >= ACTION_TIMEOUT_MS) {
                    pendingAction = null
                    if (_state.value.taskType?.isDiscoveryFollow == true) {
                        skippedHandles += handle
                        OperationLog.w("FOLLOW_UNCONFIRMED", "@$handle sonucu okunamadı; tekrar basılmadı, sıradaki kişi")
                        _state.value = _state.value.copy(status = RuntimeStatus.RUNNING,
                            message = "@$handle sonucu kesinleşmedi; sayılmadan sıradaki kişi")
                        nextActionNotBefore = now + 80L
                        service.requestAutomationTickExact(80L)
                    } else pause("@$handle takip sonucu kesinleşmedi; limit aşılmaması için yeni takip yapılmadı")
                } else service.requestAutomationTick(400L)
            }
            PendingKind.ENGAGER_FOLLOW -> {
                val nodes = frame
                val handle = pending.target.orEmpty()
                val detailConfirmed = screen in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN) &&
                    !isEngagerParent(root, nodes) &&
                    CommentDetailEvidence.relationshipActionIndex(nodes, handle, XUiVocabulary.followingActions + XUiVocabulary.requestedActions) != null &&
                    CommentDetailEvidence.relationshipActionIndex(nodes, handle, VerifiedFollowPolicy.plainFollowLabels) == null
                val profileConfirmed = screen == XScreen.PROFILE && XIdentityDetector.detectProfileHandle(root) == pending.target &&
                    (XUiActions.isDirectFollowing(root) || XUiActions.directRequested(root)) && !XUiActions.directFollowAvailable(root)
                if (detailConfirmed || profileConfirmed) {
                    recordSuccess(service, pending.target)
                } else if (elapsed >= 1_600L) {
                    pendingAction = null
                    if (handle.isNotBlank()) skippedHandles += handle
                    OperationLog.w("FOLLOW_UNCONFIRMED", "@$handle yorumcu sonucu okunamadı; tekrar basılmadı")
                    skipEngagerAndReturn(service, "takip sonucu okunamadı")
                } else service.requestAutomationTick(350L)
            }
            PendingKind.DIRECT_FOLLOW -> {
                val handle = pending.target ?: return pause("Takip sonucu belirsiz. Hedef profili kontrol et.")
                val button = if (screen == XScreen.PROFILE) TaskFlowPolicy.profileButton(frame, handle) else FollowButton.UNKNOWN
                verifyVerifiedFollow(service, now, pending, handle, button)
            }
            PendingKind.LIKE -> {
                if (TweetEngagementEvidence.control(frame, TweetEngagementEvidence.Action.LIKE)?.done == true) recordSuccess(service, pending.target)
                else if (elapsed >= ACTION_TIMEOUT_MS) fail("Beğeni sonucu doğrulanamadı") else service.requestAutomationTick(400L)
            }
            PendingKind.RETWEET -> {
                if (TweetEngagementEvidence.undoRepostSheet(frame)) {
                    if (!pending.confirmationClicked) {
                        XUiActions.clickVisibleBack(service, root)
                        pendingAction = pending.copy(confirmationClicked = true, startedAt = now)
                    } else if (elapsed >= ACTION_TIMEOUT_MS) { pause("Yeniden gönder menüsü kapanmadı; geri alma seçilmedi."); return }
                    service.requestAutomationTick(350L)
                } else if (!repostSheet && TweetEngagementEvidence.control(frame, TweetEngagementEvidence.Action.REPOST)?.done == true) recordSuccess(service, pending.target)
                else if (repostSheet && !pending.confirmationClicked && XUiActions.clickRepostConfirmation(service, root)) {
                    pendingAction = pending.copy(confirmationClicked = true, startedAt = now)
                    service.requestAutomationTick(450L)
                } else if (elapsed >= ACTION_TIMEOUT_MS) fail("Retweet sonucu doğrulanamadı")
                else service.requestAutomationTick(350L)
            }
            PendingKind.BOOKMARK -> {
                if (TweetEngagementEvidence.control(frame, TweetEngagementEvidence.Action.BOOKMARK)?.done == true) recordSuccess(service, pending.target)
                else if (elapsed >= ACTION_TIMEOUT_MS) fail("Kaydetme sonucu doğrulanamadı") else service.requestAutomationTick(400L)
            }
            PendingKind.POST -> {
                if (_state.value.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
                    val nodes = AccessibilityTree.snapshots(root, maxNodes = 2_000)
                    val content = pending.postText.orEmpty()
                    val liveScreen = ScreenDetector.detect(nodes)
                    val sameThread = QuoteReplyFlowPolicy.sameThread(nodes, liveScreen, quoteReplyPost, pending.target)
                    val newReply = QuoteReplyFlowPolicy.newReplyVisible(nodes, liveScreen, quoteReplyPost, pending.target,
                        _state.value.username.orEmpty(), content, pending.ownRepliesBefore)
                    val notice = ReplyComposerEvidence.hasSentNotice(nodes)
                    if (!notice) quoteSendNoticeReset = true
                    val onDetail = liveScreen in setOf(XScreen.TWEET_DETAIL, XScreen.UNKNOWN, XScreen.COMPOSER)
                    val landed = elapsed >= 900L && onDetail && ReplyComposerEvidence.replyLanded(nodes, content)
                    if ((notice && quoteSendNoticeReset) || newReply || landed) {
                        if (landed && !(notice && quoteSendNoticeReset) && !newReply) {
                            OperationLog.i("QUOTE_REPLY_CONFIRMED", "taslak alandan çıktı; gönderim doğrulandı")
                        }
                        recordSuccess(service, pending.target)
                    } else if (elapsed >= 10_000L) {
                        pause("Yorum gönderimine dokunuldu fakat sonuç doğrulanamadı; başarı sayılmadı ve tekrar gönderilmedi")
                    } else {
                        // Search the same thread for the new reply without leaving it or sending twice.
                        if (sameThread && liveScreen == XScreen.TWEET_DETAIL && quoteResultScrolls < 3 &&
                            elapsed >= (quoteResultScrolls + 1) * 1_500L && ReplyComposerEvidence.inlineCleared(nodes, content)) {
                            quoteResultScrolls++
                            scrollForwardAndTrack(service, root)
                        }
                        service.requestAutomationTickExact(250L)
                    }
                } else if (_state.value.taskType in TaskFlowPolicy.publications) {
                    val frame = snapshot?.take(400) ?: AccessibilityTree.snapshots(root, maxNodes = 400)
                    val sent = ReplyComposerEvidence.hasSentNotice(frame)
                    val owner = XIdentityDetector.normalizeUsername(_state.value.username.orEmpty())
                    val exactPost = !pending.postText.isNullOrBlank() && screen in setOf(XScreen.HOME, XScreen.PROFILE, XScreen.TWEET_DETAIL) &&
                        FeedRowEvidence.rows(frame).any { row ->
                            row.author == owner && !row.authorTruncated && row.age == 0L && row.key !in pending.ownRepliesBefore &&
                                row.bodyIndex?.let { i -> (frame[i].text ?: frame[i].contentDescription)?.trim() } == pending.postText
                        }
                    if (TaskFlowPolicy.publicationConfirmed(pending.sentNoticeWasVisible, sent, exactPost)) recordSuccess(service, pending.target)
                    else if (elapsed >= ACTION_TIMEOUT_MS + 2_000L) fail("Gönderim doğrulanamadı. Yeniden başlatmadan önce X’te kontrol et.")
                    else {
                        if (!sent && pending.sentNoticeWasVisible) pendingAction = pending.copy(sentNoticeWasVisible = false)
                        service.requestAutomationTickExact(450L)
                    }
                } else if (screen in setOf(XScreen.HOME, XScreen.TWEET_DETAIL, XScreen.PROFILE) && elapsed >= 700L) recordSuccess(service, pending.target)
                else if (elapsed >= ACTION_TIMEOUT_MS + 2_000L) fail("Gönderim sonrası oluşturucu kapanmadı; gönderim doğrulanamadı")
                else service.requestAutomationTick(450L)
            }
        }
    }

    private fun verifyVerifiedFollow(service: AtmacaAccessibilityService, now: Long,
                                     pending: PendingAction, handle: String, button: FollowButton) {
        // Apply the same stable reversion check to verified, member and direct follows.
        if (followHealth.check(mapOf(handle to button), emptySet(), now) && followHealth.confirmedReversion == null) {
            if (now - pending.startedAt >= 8_000L) pause("@$handle takip sonucu belirsiz. X ekranını kontrol et.")
            else service.requestPostTick(180L)
            return
        }
        val following = button == FollowButton.FOLLOWING
        val available = button == FollowButton.AVAILABLE
        val unchanged = if (available) pending.unchangedFollowSince ?: now else null
        pendingAction = pending.copy(unchangedFollowSince = unchanged)
        if (following && verifiedFollowingObservedAt == 0L) verifiedFollowingObservedAt = now
        verifiedFollowingStableAt = if (following) verifiedFollowingStableAt.takeIf { it != 0L } ?: now else 0L
        val outcome = VerifiedFollowPolicy.outcome(verifiedFollowingObservedAt != 0L, following, available,
            if (following) now - verifiedFollowingStableAt else 0L, now - pending.startedAt,
            requestedNow = button == FollowButton.REQUESTED,
            stableRequiredMs = when (_state.value.taskType) {
                TaskType.VERIFIED_FOLLOW -> 900L
                TaskType.PROFILE_FOLLOW -> 1_400L
                else -> 2_000L
            },
            unchangedFollowMs = unchanged?.let { now - it } ?: 0L)
        when (outcome) {
            VerifiedFollowOutcome.SUCCESS -> {
                if (following) {
                    ConfirmedVerifiedFollows.update(service, _state.value.username.orEmpty(), handle, following = true)
                    knownVerifiedFollows = null
                    if (isMemberListTask() || poolFollowTarget() != null) {
                        runCatching { SharedFollowPool.recordVerifiedFollow(service, _state.value.username.orEmpty(), handle, alreadyFollower = pending.poolAlreadyFollower) }
                            .onFailure { OperationLog.w("FOLLOWER_POOL", "Listeden takip istatistiği kaydedilemedi @$handle") }
                    }
                }
                recordSuccess(service, "@$handle")
            }
            VerifiedFollowOutcome.NO_EFFECT, VerifiedFollowOutcome.UNKNOWN -> {
                pendingAction = null
                OperationLog.w("VERIFIED_LIST", "@$handle takip doğrulanamadı durum=$button sonuç=$outcome")
                if (outcome == VerifiedFollowOutcome.NO_EFFECT)
                    unavailableForAccount("@$handle için Takip et değişmedi. İşlem sayılmadı, ilerleme korundu.")
                else pause("@$handle için takip sonucu belirsiz. İşlem sayılmadı, liste ve ilerleme korundu.")
            }
            VerifiedFollowOutcome.REVERTED -> {
                val owner = _state.value.username.orEmpty()
                ConfirmedVerifiedFollows.update(service, owner, handle, following = false)
                blockAccountTask("$owner takip yapamıyor. @$handle için düğme yeniden Takip et oldu.")
            }
            VerifiedFollowOutcome.WAIT ->
                service.requestPostTick(AutomationTuning.betweenActionsMs.coerceIn(180L, 300L))
        }
    }

    private fun recordSuccess(service: AtmacaAccessibilityService, target: String?) {
        val current = _state.value
        if (current.taskType == TaskType.ACCOUNT_ENGAGEMENT) {
            pendingAction = null
            peerAction++
            stageStartedAt = System.currentTimeMillis()
            if (peerAction < 3) {
                _state.value = current.copy(status = RuntimeStatus.RUNNING, lastActionAt = System.currentTimeMillis(), actionProgress = current.actionProgress + 1,
                    message = "@$peerHandle gönderisinde $peerAction/3 etkileşim doğrulandı; sıradaki işlem hazırlanıyor")
                service.requestAutomationTick(200L)
                return
            }
            peerAction = 0; peerPost = null; peerHandle = ""; peerBest = null
        }
        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
            val key = quoteReplyPost?.key ?: discoveryTweetKey
            key?.let {
                quotePostedKeys.add(it)
                discoveryProcessedTweets.add(it)
                serviceRef?.get()?.let { host -> CommentedTweetMemory.remember(host, current.username, it) }
            }
            com.atmacanext.app.data.settings.ActivityStats.noteComment(service, current.username)
        }
        if (current.taskType == TaskType.COMMENTER_FOLLOW || current.taskType == TaskType.RETWEETER_FOLLOW) {
            discoveryTweetKey?.let { key ->
                discoveryProcessedTweets.add(key)
                serviceRef?.get()?.let { host -> FollowedTweetDayMemory.remember(host, key) }
                OperationLog.i("TWEET_DAY", "takip yapılan gönderi bugün bir daha açılmayacak key=$key")
            }
        }
        pendingAction = null
        navigationRestartAttempts = 0
        discoveryReopenAttempts = 0
        unfollowFollowObservedAt = 0L
        target?.removePrefix("@")?.let(processedHandles::add)
        if (target != null && current.taskType in setOf(TaskType.UNFOLLOW, TaskType.UNFOLLOW_NON_FOLLOWERS)) {
            service.applicationContext?.let { ConfirmedVerifiedFollows.update(it, current.username.orEmpty(), target, following = false) }
        }
        if (current.taskType == TaskType.UNFOLLOW) afterUnfollowTargetHandled()
        if (current.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS) nonFollowerScrollBoundary.reset()
        val next = (current.verifiedCount + 1).coerceAtMost(current.limit)
        _state.value = current.copy(
            status = RuntimeStatus.RUNNING,
            verifiedCount = next,
            lastTarget = target,
            lastActionAt = System.currentTimeMillis(),
            message = "$next/${current.limit} işlem sonucu X üzerinde doğrulandı",
            quotePostedKeys = if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS) quotePostedKeys.joinToString("\n") else current.quotePostedKeys,
            quotePendingKey = null,
        )
        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS && poolLines.isNotEmpty()) {
            val used = ReplyTextPoolPolicy.slot(poolCursor, poolLines.size) + 1
            poolCursor = com.atmacanext.app.data.settings.ReplyTextPool.advance(service)
            OperationLog.i("REPLY_POOL", "kullanılan=$used/${poolLines.size} sıradaki=${poolCursor + 1}")
            _state.value = _state.value.copy(message = "$next/${current.limit} doğrulandı. Havuz ${poolCursor + 1}/${poolLines.size}")
        }
        if (current.taskType == TaskType.ACCOUNT_ENGAGEMENT) {
            _state.value = _state.value.copy(message = "$next/${current.limit} hedefte beğeni + yeniden gönder + kaydet doğrulandı")
            if (cycleTargetReached(next)) finishCycleOrTask(service, "Hesaplar arası etkileşim turu tamamlandı")
            else openPeerProfile(service)
            return
        }
        if (current.taskType == TaskType.TEXT_TWEET) {
            if (tweetLines.isNotEmpty()) {
                val used = ReplyTextPoolPolicy.slot(tweetCursor, tweetLines.size) + 1
                val id = requireNotNull(activeTask).accountId
                TweetTextPool.noteForm(service, id, EditorialText.question(currentCycleContent()))
                tweetCursor = TweetTextPool.advance(service, id, afterIndex = tweetCursor)
                if (tweetCursor >= tweetLines.size) {
                    tweetLines = com.atmacanext.app.data.settings.TweetTextPool.lines(service, requireNotNull(activeTask).accountId)
                }
                OperationLog.i("TWEET_POOL", "kullanılan=$used/${tweetLines.size} sıradaki=${tweetCursor + 1}")
            }
            com.atmacanext.app.data.settings.AccountPulse.noteTweet(service, current.username)
            if (cycleTargetReached(next)) finishCycleOrTask(service, "Döngüde ${current.perCycleLimit} doğrulanmış işlem tamamlandı")
            else {
                if (!preparePoolTweet(service)) return
                val content = currentCycleContent()
                moveStage(XFlowStage.OPEN_COMPOSER, "Sıradaki tweet hazırlanıyor")
                if (!service.launchXComposer(content, null)) fail("Sıradaki tweet açılamadı")
                else service.requestAutomationTick(800L)
            }
            return
        }
        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
            discoveryTweetKey?.let(discoveryProcessedTweets::add)
            replyLikeAttempts = 0
            afterReplyLike = when {
                cycleTargetReached(next) -> AfterReplyLike.FINISH_CYCLE
                QuoteTargetProgressPolicy.targetReached(next, activeTask!!.limit) -> AfterReplyLike.NEXT_TARGET
                else -> AfterReplyLike.NEXT_TWEET
            }
            afterReplyLikeReason = when (afterReplyLike) {
                AfterReplyLike.FINISH_CYCLE -> "Döngüde ${current.perCycleLimit} doğrulanmış işlem tamamlandı"
                AfterReplyLike.NEXT_TARGET -> "Hedefin yorum limiti tamamlandı"
                AfterReplyLike.NEXT_TWEET -> "Yorum gönderildi"
            }
            moveStage(XFlowStage.LIKE_SENT_REPLY, "Yorum doğrulandı; gönderi beğeniliyor")
            service.requestAutomationTick(400L)
            return
        }
        if (cycleTargetReached(next)) finishCycleOrTask(service, "Döngüde ${current.perCycleLimit} doğrulanmış işlem tamamlandı")
        else {
            if (current.flowStage == XFlowStage.OPEN_ENGAGER_PROFILE) returnFromEngager(service)
            val actionGap = when {
                current.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS -> NonFollowerTiming.ACTION_MS
                current.taskType == TaskType.VERIFIED_FOLLOW -> 40L
                current.taskType?.isDiscoveryFollow == true || current.taskType == TaskType.COMMENT_QUOTE_TARGETS -> 80L
                else -> AutomationTuning.betweenActionsMs
            }
            nextActionNotBefore = System.currentTimeMillis() + actionGap
            service.requestAutomationTickExact(actionGap)
        }
    }

    private fun rememberCommentedTweets(username: String?) {
        val service = serviceRef?.get() ?: return
        rememberCommentedTweets(service, username)
    }

    private fun rememberCommentedTweets(service: AtmacaAccessibilityService, username: String?) {
        val known = CommentedTweetMemory.keys(service, username)
        if (known.isEmpty()) return
        val added = known.count { discoveryProcessedTweets.add(it) }
        if (added > 0) OperationLog.i("REPLY_MEMORY", "@${username?.removePrefix("@")} daha önce $added gönderiye yorum yazmış; onlar atlanacak")
    }

    private fun rememberFollowedTweetsToday() {
        val service = serviceRef?.get() ?: return
        val known = FollowedTweetDayMemory.keys(service)
        if (known.isEmpty()) return
        val added = known.count { discoveryProcessedTweets.add(it) }
        if (added > 0) OperationLog.i("TWEET_DAY", "bugün girilmiş $added gönderi atlanacak")
    }

    private fun likeSentReply(service: AtmacaAccessibilityService, root: android.view.accessibility.AccessibilityNodeInfo?, now: Long) {
        val liked = XUiActions.isLiked(root)
        if (liked || (replyLikeAttempts > 0 && now - stageStartedAt > 8_000L)) {
            if (!liked) OperationLog.w("REPLY_LIKE", "beğeni doğrulanamadı; yorum duruyor, sıradaki gönderiye geçiliyor")
            leaveAfterReplyLike(service, liked)
            return
        }
        when (ReplyLikePolicy.step(false, replyLikeAttempts)) {
            ReplyLikePolicy.Step.TAP -> {
                val clicked = XUiActions.clickLike(service, root)
                replyLikeAttempts++
                OperationLog.i("REPLY_LIKE", "beğeni denemesi=$replyLikeAttempts sonuç=$clicked")
                if (!clicked) scrollBackwardAndTrack(service, root)
                service.requestAutomationTick(700L)
            }
            ReplyLikePolicy.Step.LOOK_UP -> {
                replyLikeAttempts++
                scrollBackwardAndTrack(service, root)
                service.requestAutomationTick(700L)
            }
            ReplyLikePolicy.Step.DONE, ReplyLikePolicy.Step.GIVE_UP -> leaveAfterReplyLike(service, liked)
        }
    }

    private fun leaveAfterReplyLike(service: AtmacaAccessibilityService, liked: Boolean) {
        val reason = if (liked && afterReplyLike == AfterReplyLike.NEXT_TWEET) "Yorum gönderildi ve beğenildi" else afterReplyLikeReason
        val next = afterReplyLike
        replyLikeAttempts = 0
        afterReplyLike = AfterReplyLike.NEXT_TWEET
        when (next) {
            AfterReplyLike.FINISH_CYCLE -> finishCycleOrTask(service, reason.ifBlank { "Döngü tamamlandı" })
            AfterReplyLike.NEXT_TARGET -> nextDiscoveryTarget(service, reason)
            AfterReplyLike.NEXT_TWEET -> nextDiscoveryTweet(service, reason)
        }
    }

    /** Keep transient navigation failures visible to the common ten-second watchdog. */
    private fun retryNavigationWithDeadline(service: AtmacaAccessibilityService, reason: String, now: Long) {
        val current = _state.value
        if (!isSessionActive(current) || current.status == RuntimeStatus.PAUSED || current.status in terminalStatuses()) return
        if (pendingAction != null || current.quotePendingKey != null) {
            _state.value = current.copy(status = RuntimeStatus.VERIFYING, message = "$reason; bekleyen işlem yalnız yeniden doğrulanıyor")
            service.requestAutomationTickExact(250L)
            return
        }
        if (stageStartedAt == 0L) stageStartedAt = now
        val resumeTarget = discoveryTargetToResume()
        if (NavigationRestartPolicy.deadlineReached(now - stageStartedAt)) {
            if (resumeTarget != null) reopenSameTarget(service, resumeTarget, reason)
            else restartNavigationThroughAtmaca(service, reason)
        } else {
            val next = if (resumeTarget != null) "aynı hedefin sıradaki gönderisine dönülecek"
            else "Atmaca'ya dönülüp yeniden başlatılacak"
            _state.value = current.copy(status = RuntimeStatus.RECOVERING,
                message = "$reason; 10 saniye içinde düzelmezse $next")
            service.requestAutomationTickExact(250L)
        }
    }

    /** Reset navigation, never the task/session, confirmed count, cycle or completed people. */
    private fun prepareNavigationRestart(reason: String): Pair<String?, String?>? {
        val current = _state.value
        if (!isSessionActive(current) || !NavigationRestartPolicy.mayPrepare(current, pendingAction != null, navigationRecoveryReturning)) return null
        if (++navigationRestartAttempts > NavigationRestartPolicy.MAX_ATTEMPTS) {
            pause("$reason; ${NavigationRestartPolicy.MAX_ATTEMPTS} yeniden başlatmada sonuç alınamadı, ilerleme korundu")
            return null
        }
        resetOperationNavigation()
        accountNavigationGate.clear()
        accountSelectionMade = false
        switchTransition.reset()
        accountSettleUntil = 0L
        accountReturnStartedAt = 0L
        accountReturnLastBackAt = 0L
        accountReturnAttempts = 0
        discoverySearchStep = 0
        discoverySearchSubmitted = false
        discoveryResultAttempts = 0
        nextActionNotBefore = 0L
        loopGuard.clear()
        navigationRecoveryReturning = true
        navigationRecoveryStartedAt = System.currentTimeMillis()
        navigationRecoveryGeneration++
        _state.value = current.copy(status = RuntimeStatus.RECOVERING, accountVerified = false,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            message = "$reason; Atmaca'ya dönülüp aynı görev ${current.verifiedCount}/${current.limit} ilerlemesiyle yeniden başlatılıyor")
        return current.taskId to current.sessionId
    }

    private fun restartNavigationThroughAtmaca(service: AtmacaAccessibilityService, reason: String, forceReturn: Boolean = false) {
        if (!forceReturn && NavigationRestartPolicy.staysInX(queueOwnsCycleWait)) {
            restartQueuedTaskInsideX(service, reason)
            return
        }
        val token = prepareNavigationRestart(reason) ?: return
        val generation = navigationRecoveryGeneration
        OperationLog.w("TASK_RESTART", "task=${token.first} attempt=$navigationRestartAttempts reason=$reason; progress=${_state.value.verifiedCount}")
        val accepted = service.launchAtmaca { returned ->
            service.runOnAutomationThread {
                val live = _state.value
                if (NavigationRestartPolicy.acceptsCallback(live, token.first, token.second, navigationRecoveryReturning,
                    generation, navigationRecoveryGeneration) && isSessionActive(live)) {
                    navigationRecoveryReturning = false
                    navigationRecoveryStartedAt = 0L
                    OperationLog.i("TASK_RESTART_RETURN", "returned=$returned task=${live.taskId} progress=${live.verifiedCount}/${live.limit} cycle=${live.cycleIndex + 1}")
                    _state.value = live.copy(status = RuntimeStatus.PREPARING, activeScreen = XScreen.UNKNOWN,
                        message = "Aynı görev kaldığı ilerlemeden başlatılıyor; aktif hesap yeniden doğrulanacak")
                    if (!openHomeForTask(service)) fail("10 saniye kurtarmasında X yeniden açılamadı")
                    else service.requestAutomationTick(TICK_MS)
                }
            }
        }
        if (!accepted) {
            navigationRecoveryReturning = false
            pause("Atmaca'ya dönüş başlatılamadı; görev ilerlemesi korundu")
        }
    }

    /** Same progress, same account check, but the batch never leaves X for the app. */
    private fun restartQueuedTaskInsideX(service: AtmacaAccessibilityService, reason: String, restartScreen: Boolean = false) {
        val current = _state.value
        if (!isSessionActive(current) || current.status == RuntimeStatus.PAUSED || current.status in terminalStatuses()) return
        if (pendingAction != null || current.quotePendingKey != null) {
            _state.value = current.copy(status = RuntimeStatus.VERIFYING, message = "$reason; bekleyen işlem yalnız yeniden doğrulanıyor")
            service.requestAutomationTickExact(250L)
            return
        }
        if (++navigationRestartAttempts > NavigationRestartPolicy.MAX_ATTEMPTS) {
            pause("$reason; ${NavigationRestartPolicy.MAX_ATTEMPTS} yeniden başlatmada sonuç alınamadı, ilerlemeyi kontrol et")
            return
        }
        resetOperationNavigation()
        accountNavigationGate.clear()
        accountSelectionMade = false
        switchTransition.reset()
        accountSettleUntil = 0L
        accountReturnStartedAt = 0L
        accountReturnLastBackAt = 0L
        accountReturnAttempts = 0
        discoverySearchStep = 0
        discoverySearchSubmitted = false
        discoveryResultAttempts = 0
        nextActionNotBefore = 0L
        loopGuard.clear()
        navigationRecoveryReturning = false
        navigationRecoveryStartedAt = 0L
        OperationLog.w("TASK_RESTART", "task=${current.taskId} attempt=$navigationRestartAttempts reason=$reason; X içinde kalındı progress=${current.verifiedCount}")
        _state.value = current.copy(
            status = RuntimeStatus.PREPARING,
            accountVerified = false,
            activeScreen = XScreen.UNKNOWN,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            message = "$reason; hesap X içinde doğrulanacak, uygulamaya dönülmedi",
        )
        val opened = if (restartScreen) service.restartXScreen() else service.launchXHome()
        if (!opened) {
            pause("X yeniden açılamadı; görev ilerlemesini kontrol et")
            return
        }
        if (restartScreen) nextActionNotBefore = System.currentTimeMillis() + 1500L
        service.requestAutomationTick(TICK_MS)
    }

    private fun restartUnconfirmedUnfollow(service: AtmacaAccessibilityService, handle: String) {
        val current = _state.value
        val completed = processedHandles.toSet()
        val skipped = skippedHandles.toSet() + handle
        val issued = (unfollowIssuedCount - 1).coerceAtLeast(current.verifiedCount)
        val cycleStart = cycleStartProgress
        pendingAction = null // No confirmation was clicked and Following remained stable.
        unfollowFollowObservedAt = 0L
        unfollowNoConfirmationSince = 0L
        resetCycleNavigation()
        processedHandles.addAll(completed)
        skippedHandles.addAll(skipped)
        unfollowIssuedCount = issued
        cycleStartProgress = cycleStart
        unfollowRecoveryReturning = true
        _state.value = current.copy(status = RuntimeStatus.RECOVERING, accountVerified = false,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            message = "Onay açılmadı; Atmaca'ya dönülüp aynı görev ${current.verifiedCount}/${current.limit} ilerlemesiyle yeniden başlatılıyor")
        val token = current.sessionId
        service.launchAtmaca { returned ->
            service.runOnAutomationThread {
                val live = _state.value
                if (unfollowRecoveryReturning && live.sessionId == token && isSessionActive(live) &&
                    live.status != RuntimeStatus.PAUSED && live.status !in terminalStatuses()) {
                    unfollowRecoveryReturning = false
                    OperationLog.i("UNFOLLOW_RESTART", "returned=$returned progress=${live.verifiedCount}/${live.limit}; skipped=@$handle; cycle=${live.cycleIndex + 1}")
                    _state.value = live.copy(status = RuntimeStatus.PREPARING, activeScreen = XScreen.UNKNOWN,
                        message = "Takipten çıkma aynı ilerlemeyle yeniden tetiklendi; görev hesabı doğrulanıyor")
                    if (!service.launchXHome()) fail("Takipten çıkma kurtarmasında X açılamadı")
                    else service.requestAutomationTick(TICK_MS)
                }
            }
        }
    }

    private fun skipUnfollowTarget(service: AtmacaAccessibilityService, handle: String, reason: String) {
        val current = _state.value
        pendingAction = null
        unfollowFollowObservedAt = 0L
        if (current.taskType?.isUnfollowAction == true) {
            pause("$reason: @$handle. Sonuç belirsiz; yerine başka kullanıcı işlenmedi.")
            return
        }
        skippedHandles += handle
        afterUnfollowTargetHandled()
        _state.value = current.copy(status = RuntimeStatus.RUNNING, message = "$reason: @$handle")
        service.requestAutomationTick(350L)
    }

    private fun afterUnfollowTargetHandled() {
        if (!unfollowAnchorPending) return
        unfollowAnchorPending = false
        if (!unfollowReverseMode) unfollowNeedForwardScroll = true
    }

    private fun finishCycleOrTask(service: AtmacaAccessibilityService, reason: String) {
        val current = _state.value
        if (!cycleTargetReached() && (isMemberListTask() || current.taskType?.isUnfollowAction == true)) {
            unavailableForAccount("$reason. ${current.verifiedCount}/${current.limit} doğrulandı. İlerleme korundu.")
            return
        }
        if ((current.taskType?.isDiscoveryFollow == true || current.taskType == TaskType.COMMENT_QUOTE_TARGETS) && !cycleTargetReached()) {
            if (current.taskType?.isDiscoveryFollow == true && queueOwnsCycleWait) {
                pendingAction = null
                if (!sessionStill(current.sessionId)) return
                _state.value = current.copy(
                    status = RuntimeStatus.PAUSED,
                    discoveryReleased = true,
                    message = "$reason. ${current.verifiedCount}/${current.limit} doğrulandı; bu hesapta uygun kişi kalmadı, sıradaki hesaba geçiliyor.",
                )
                return
            }
            pause("$reason. ${current.verifiedCount}/${current.limit}; limit tamamlanmadı, ilerleme korundu")
            return
        }
        pendingAction = null
        val nextCycle = current.cycleIndex + 1
        if (nextCycle >= current.repeatCount || current.verifiedCount >= current.limit) {
            if (!sessionStill(current.sessionId)) return
            _state.value = current.copy(
                status = RuntimeStatus.COMPLETED,
                cycleIndex = current.repeatCount - 1,
                message = "$reason. Toplam ${current.verifiedCount}/${current.limit} doğrulandı; görev tamamlandı.",
            )
            return
        }
        val waitUntil = System.currentTimeMillis() + current.intervalMinutes * 60_000L
        cycleStartProgress = current.verifiedCount
        if (!sessionStill(current.sessionId)) return
        _state.value = current.copy(
            status = RuntimeStatus.WAITING,
            cycleIndex = nextCycle,
            cycleWaitUntil = waitUntil,
            accountVerified = false,
            flowStage = XFlowStage.WAIT_INTERVAL,
            message = "$reason. ${nextCycle + 1}/${current.repeatCount} döngü için ${current.intervalMinutes} dakika bekleniyor.",
        )
        if (queueOwnsCycleWait) return // The batch runs the other accounts before its shared wait.
        service.launchAtmacaOnAutomationThread()
        service.requestAutomationTick(min(60_000L, current.intervalMinutes * 60_000L))
    }

    private fun handleIntervalWait(service: AtmacaAccessibilityService, now: Long) {
        if (queueOwnsCycleWait) return
        val current = _state.value
        val until = current.cycleWaitUntil ?: now
        if (now < until) {
            val remaining = until - now
            _state.value = current.copy(status = RuntimeStatus.WAITING, message = "Sonraki döngüye ${formatRemaining(remaining)} kaldı")
            service.requestAutomationTick(min(60_000L, remaining.coerceAtLeast(1_000L)))
            return
        }
        resetCycleNavigation()
        _state.value = current.copy(
            status = RuntimeStatus.PREPARING,
            cycleWaitUntil = null,
            accountVerified = false,
            activeScreen = XScreen.UNKNOWN,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            message = "${current.cycleIndex + 1}/${current.repeatCount} döngü başlıyor; aktif hesap yeniden doğrulanacak",
        )
        if (!service.launchXHome()) fail("Yeni döngü için X açılamadı") else service.requestAutomationTick(TICK_MS)
    }

    private fun nextVerifiedSource(service: AtmacaAccessibilityService, reason: String) {
        sourceHandle?.let { sourceHandles.add(it); exhaustedSourceHandle = it }
        listEndStable = 0
        lastListSignature = ""
        sourceHandle = null
        moveStage(XFlowStage.LOCATE_SOURCE_ROW, "$reason; açık onaylı listeden rastgele başka profil açılacak")
        OperationLog.i("VERIFIED_SOURCE_CHAIN", "progress=${_state.value.verifiedCount}/${_state.value.limit}; visited=${sourceHandles.size}; cached=${verifiedSourceCandidates.size}; back=false")
        service.requestAutomationTickExact(80L)
    }

    private fun recoverVerifiedTab(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, reason: String) {
        val headers = AccessibilityTree.snapshots(root).filter { it.visible }.mapNotNull { node ->
            val labels = listOfNotNull(node.text, node.contentDescription)
            if (RelationshipTabInspector.classifySelectedLabels(labels) == RelationshipTabInspector.NONE) null
            else "${labels.joinToString("/").take(120)} selected=${node.selected} checked=${node.checked} bounds=${node.bounds}"
        }.distinct().take(24).joinToString(" | ")
        OperationLog.w("VERIFIED_TAB", "screen=$screen selected=${RelationshipTabInspector.selectedTab(root)} headers=$headers")
        retryNavigationWithDeadline(service, "$reason; ekran teşhisi kaydedildi", System.currentTimeMillis())
    }

    private fun beginDiscoverySearch(service: AtmacaAccessibilityService, target: String) {
        discoverySearchStep = 0
        discoverySearchSubmitted = false
        discoveryQueryWrittenAt = 0L
        discoveryResultAttempts = 0
        discoveryResultTappedAt = 0L
        moveStage(XFlowStage.SEARCH_DISCOVERY_TARGET, "@$target X içi aramayla açılıyor")
        OperationLog.i("DISCOVERY_SEARCH", "X içi arama account=@${_state.value.username} target=@$target")
        service.requestAutomationTick(250L)
    }

    private fun handleDiscoverySearch(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, screen: XScreen, now: Long, target: String) {
        val nodes = AccessibilityTree.nodes(root)
        val snapshots = nodes.map { it.toSnapshot() }
        val detected = XIdentityDetector.detectProfileHandle(root)
        val crossFollow = _state.value.taskType?.followsFromProfileFollowers == true
        val profileFollow = _state.value.taskType == TaskType.PROFILE_FOLLOW
        val recognized = if (crossFollow) screen == XScreen.PROFILE &&
            ProfileSurfaceEvidence.read(snapshots)?.handle == target
        else DiscoveryProfileEvidence.matches(snapshots, detected, target) ||
            (screen == XScreen.PROFILE && discoverySearchStep >= 3 && DiscoveryProfileEvidence.openedTarget(snapshots, detected, target))
        if (screen in setOf(XScreen.PROFILE, XScreen.UNKNOWN) && recognized) {
            discoveryReachedTarget = true
            OperationLog.i("DISCOVERY_SEARCH", "Hedef profil doğrulandı target=@$target")
            if (crossFollow) moveStage(XFlowStage.OPEN_SOURCE_PROFILE, "@$target profilinde Takipçiler açılıyor")
            else moveStage(XFlowStage.SCAN_LATEST_TWEETS, "@$target profilindeki en az 2 saatlik gönderiler taranıyor")
            service.requestAutomationTick(150L)
            return
        }
        val searchTimeout = if (profileFollow) 16_000L else 45_000L
        if (now - stageStartedAt >= searchTimeout) {
            if (_state.value.taskType?.followsFromProfileFollowers == true) {
                skipFollowerSource(service, "@$target aramasında tam eşleşen profil doğrulanamadı")
                return
            }
            retryNavigationWithDeadline(service, "@$target X içi aramada açılamadı; hedef doğrulanmadığı için görev tamamlanmadı", System.currentTimeMillis())
            return
        }
        var action = "wait"
        var accepted = false
        when (discoverySearchStep) {
            0 -> {
                // Never press Back here. X's home is the task root, so one extra
                // back after the drawer closes opens the phone launcher.
                val tab = DiscoverySearchSelector.searchTab(snapshots)
                if (screen == XScreen.ACCOUNT_DRAWER || screen == XScreen.ACCOUNT_SWITCHER) {
                    action = "wait"
                } else if (profileFollow && DiscoverySearchSelector.searchControlsVisible(snapshots)) {
                    discoverySearchStep = 1
                } else if (tab != null && screen != XScreen.UNKNOWN) {
                    accepted = GestureClick.gestureTap(service, nodes[tab])
                    action = "open-search-tab"
                    if (accepted) discoverySearchStep = 1
                } else if (screen == XScreen.HOME || screen == XScreen.UNKNOWN) {
                    action = "wait"
                } else if (stageAttempts < 2) {
                    stageAttempts++
                    accepted = service.launchXHomeFresh()
                    action = "home-for-search"
                }
            }
            1 -> {
                val field = DiscoverySearchSelector.searchField(snapshots)
                if (field != null) {
                    accepted = service.performPostSearch(nodes[field], LinkedPostSearch.Action.WRITE, "@$target")
                    action = "set-query"
                    if (accepted) {
                        discoverySearchStep = 2
                        discoveryQueryWrittenAt = now
                    }
                } else {
                    val entry = DiscoverySearchSelector.searchEntry(snapshots)
                    if (entry != null) {
                        accepted = GestureClick.gestureTap(service, nodes[entry])
                        action = "focus-search"
                    }
                }
            }
            2 -> {
                val field = DiscoverySearchSelector.searchField(snapshots)
                val queryMatches = field != null && snapshots[field].text?.trim().equals("@$target", ignoreCase = true)
                if (queryMatches || profileFollow && discoverySearchSubmitted) {
                    val people = DiscoverySearchSelector.peopleTab(snapshots)
                    if (discoverySearchSubmitted && (people == null || !snapshots[people].selected)) {
                        if (people != null) GestureClick.gestureTap(service, nodes[people])
                        nextActionNotBefore = now + taskDelay(1_000L)
                        service.requestAutomationTick(1_000L)
                        return
                    }
                    val result = if (profileFollow) {
                        DiscoverySearchSelector.profileResult(snapshots, target, field, people?.takeIf { discoverySearchSubmitted })
                    } else field?.let { DiscoverySearchSelector.result(snapshots, target, it) }
                    if (result != null) {
                        accepted = GestureClick.gestureTap(service, nodes[result])
                        action = "open-exact-result"
                        if (accepted) {
                            discoverySearchStep = 3
                            discoveryResultAttempts++
                            discoveryResultTappedAt = now
                        }
                    } else if (!discoverySearchSubmitted && field != null && android.os.Build.VERSION.SDK_INT >= 30 &&
                        (if (profileFollow) now - discoveryQueryWrittenAt >= 3_000L else now - stageStartedAt > 18_000L)) {
                        accepted = service.performPostSearch(nodes[field], LinkedPostSearch.Action.SUBMIT, "@$target")
                        discoverySearchSubmitted = accepted || !profileFollow
                        action = "submit-search"
                    }
                }
            }
            3 -> {
                val field = DiscoverySearchSelector.searchField(snapshots)
                val queryStillVisible = field != null && snapshots[field].text?.trim().equals("@$target", ignoreCase = true) ||
                    profileFollow && discoverySearchSubmitted &&
                    DiscoverySearchSelector.peopleTab(snapshots)?.let { snapshots[it].selected } == true
                when (DiscoverySearchRecovery.decide(now - discoveryResultTappedAt, discoveryResultAttempts, queryStillVisible)) {
                    SearchRecovery.RETRY_RESULT -> {
                        discoverySearchStep = 2
                        action = "retry-unopened-exact-result"
                    }
                    SearchRecovery.PAUSE -> {
                        if (profileFollow) return skipFollowerSource(service, "@$target profil sonucu açılamadı")
                        return retryNavigationWithDeadline(service, "@$target arama sonucu üç dokunuşta açılmadı; başka hesaba dokunulmadı", System.currentTimeMillis())
                    }
                    SearchRecovery.WAIT -> Unit
                }
            }
        }
        if (action != "wait") OperationLog.i("DISCOVERY_SEARCH", "target=@$target step=$discoverySearchStep action=$action accepted=$accepted screen=$screen")
        val gap = taskDelay(350L)
        nextActionNotBefore = now + gap
        service.requestAutomationTick(gap)
    }

    private fun openDiscoveryTarget(service: AtmacaAccessibilityService) {
        val target = discoveryTargets.getOrNull(discoveryTargetIndex)
            ?: return finishCycleOrTask(service, "Tüm hedef hesaplar tarandı")
        listEndStable = 0
        lastListSignature = ""
        discoveryReachedTarget = false
        replyComposerOpened = false
        beginDiscoverySearch(service, target)
    }

    private fun nextDiscoveryTweet(service: AtmacaAccessibilityService, reason: String) {
        repostListWindow = null
        val exhaustedKey = discoveryTweetKey
        val exhaustedAttempt = discoveryOpenAttempt?.key
        quoteReplyPost = null
        quoteSubmitIssued = false
        quoteCheckpointToken = null
        quoteCheckpointSaving = null
        discoveryOpenAttempt = null
        discoveryTweetKey = null
        engagerHandle = null
        engagerReplyKey = null
        engagerParentSignature = ""
        engagerParentKeys = emptyList()
        commenterAdvanceRequired = false
        replyOpenAttempts.clear()
        CommenterViewportPolicy.clearScrollGuard()
        listEndStable = 0
        lastListSignature = ""
        rememberEnteredTweet(exhaustedKey)
        rememberEnteredTweet(exhaustedAttempt)
        replyComposerOpened = false
        val target = discoveryTargets.getOrNull(discoveryTargetIndex)
            ?: return finishCycleOrTask(service, reason)
        moveStage(XFlowStage.RETURN_DISCOVERY_TARGET, "$reason; @$target gönderilerine geri dönülüyor")
        discoveryReturnLastBackAt = 0L
        val root = service.rootInActiveWindow
        continueDiscoveryReturn(service, root, ScreenDetector.detect(root), System.currentTimeMillis(), target)
    }

    private fun continueDiscoveryReturn(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?,
                                        screen: XScreen, now: Long, target: String) {
        val nodes = AccessibilityTree.snapshots(root)
        val detected = XIdentityDetector.detectProfileHandle(root)
        val targetVisible = DiscoveryProfileEvidence.matches(nodes, detected, target) ||
            (screen == XScreen.PROFILE && DiscoveryProfileEvidence.openedTarget(nodes, detected, target))
        val decision = DiscoveryReturnPolicy.decide(targetVisible, screen, stageAttempts,
            now - stageStartedAt, now - discoveryReturnLastBackAt)
        OperationLog.i("DISCOVERY_RETURN", "target=@$target screen=$screen decision=$decision backAttempts=$stageAttempts progress=${_state.value.verifiedCount}/${_state.value.limit}")
        when (decision) {
            DiscoveryReturnPolicy.Decision.SCAN -> {
                moveStage(XFlowStage.SCAN_LATEST_TWEETS, "@$target profilinde sıradaki uygun gönderi aranıyor")
                service.requestAutomationTick(250L)
            }
            DiscoveryReturnPolicy.Decision.BACK -> {
                val clicked = XUiActions.clickVisibleBack(service, root, XFlowStage.VERIFY_ACCOUNT, screen)
                OperationLog.i(
                    "DISCOVERY_RETURN",
                    "target=@$target screen=$screen inApp=$clicked attempt=$stageAttempts; sistem geri yok, hedeften çıkılmadı",
                )
                if (clicked) {
                    stageAttempts++
                    discoveryReturnLastBackAt = now
                }
                nextActionNotBefore = now + 700L
                service.requestAutomationTickExact(700L)
            }
            DiscoveryReturnPolicy.Decision.WAIT -> service.requestAutomationTick(350L)
            DiscoveryReturnPolicy.Decision.PAUSE -> {
                if (screen == XScreen.TWEET_DETAIL || screen == XScreen.ENGAGEMENT_LIST || screen == XScreen.COMPOSER) {
                    OperationLog.w("DISCOVERY_RETURN", "target=@$target screen=$screen; profil görünmedi, hedeften çıkılmadı")
                    stageAttempts = 0
                    discoveryReturnLastBackAt = 0L
                    if (screen == XScreen.COMPOSER) service.pressBack()
                    else XUiActions.clickVisibleBack(service, root, XFlowStage.VERIFY_ACCOUNT, screen)
                    service.requestAutomationTickExact(700L)
                } else reopenSameTarget(service, target, "@$target profiline dönüş doğrulanamadı")
            }
        }
    }

    /** Limit is still open, so a lost tweet must not drop the target or open Atmaca. */
    private fun discoveryTargetToResume(): String? {
        val current = _state.value
        if (current.taskType?.isDiscoveryFollow != true || !current.accountVerified || cycleTargetReached()) return null
        return discoveryTargets.getOrNull(discoveryTargetIndex)?.takeIf(String::isNotBlank)
    }

    private fun reopenSameTarget(service: AtmacaAccessibilityService, target: String, reason: String) {
        val root = service.rootInActiveWindow
        val screen = ScreenDetector.detect(root)
        val nodes = AccessibilityTree.snapshots(root)
        val detected = XIdentityDetector.detectProfileHandle(root)
        val onTarget = screen == XScreen.PROFILE && (
            DiscoveryProfileEvidence.matches(nodes, detected, target) ||
                DiscoveryProfileEvidence.openedTarget(nodes, detected, target))
        OperationLog.w(
            "DISCOVERY_RESUME",
            "target=@$target screen=$screen onTarget=$onTarget attempt=$discoveryReopenAttempts $reason; hedeften çıkılmadı, bir alt gönderiye geçilecek",
        )
        listEndStable = 0
        lastListSignature = ""
        discoveryTweetKey?.let(discoveryProcessedTweets::add)
        if (onTarget) {
            discoveryReachedTarget = true
            discoveryReopenAttempts = 0
            moveStage(XFlowStage.SCAN_LATEST_TWEETS, "@$target profilinde bir alt gönderi aranıyor")
            service.requestAutomationTick(300L)
            return
        }
        if (screen == XScreen.TWEET_DETAIL || screen == XScreen.ENGAGEMENT_LIST || screen == XScreen.COMPOSER) {
            if (screen == XScreen.COMPOSER) service.pressBack()
            if (++discoveryReopenAttempts > 3) {
                stayOnDiscoveryTarget(service, target)
                return
            }
            moveStage(XFlowStage.RETURN_DISCOVERY_TARGET, "$reason; @$target profiline dönülüp bir alt gönderi açılacak")
            discoveryReturnLastBackAt = 0L
            stageAttempts = 0
            continueDiscoveryReturn(service, root, screen, System.currentTimeMillis(), target)
            return
        }
        stayOnDiscoveryTarget(service, target)
    }

    /** Same target, still inside X. If the profile is not actually on screen, search it again.
     *  Scanning a home timeline here is what looked like leaving the target. */
    private fun stayOnDiscoveryTarget(service: AtmacaAccessibilityService, target: String) {
        discoveryReopenAttempts = 0
        val root = service.rootInActiveWindow
        val screen = ScreenDetector.detect(root)
        val nodes = AccessibilityTree.snapshots(root)
        val detected = XIdentityDetector.detectProfileHandle(root)
        val onProfile = screen == XScreen.PROFILE && (
            DiscoveryProfileEvidence.matches(nodes, detected, target) ||
                DiscoveryProfileEvidence.openedTarget(nodes, detected, target))
        if (discoveryReachedTarget && onProfile) {
            moveStage(XFlowStage.SCAN_LATEST_TWEETS, "@$target profilinde kalındı; bir alt gönderi aranıyor")
            service.requestAutomationTick(400L)
            return
        }
        if (discoveryReachedTarget) {
            OperationLog.w("DISCOVERY_RESUME", "target=@$target screen=$screen; profilde değil, aynı hedef X içinde yeniden aranıyor")
        }
        beginDiscoverySearch(service, target)
    }

    /** A tweet that was opened is closed for the rest of the local day, even if nobody was followed. */
    private fun rememberEnteredTweet(key: String?) {
        if (key.isNullOrBlank()) return
        val type = _state.value.taskType
        if (type != TaskType.COMMENTER_FOLLOW && type != TaskType.RETWEETER_FOLLOW) {
            discoveryProcessedTweets.add(key)
            return
        }
        val fresh = discoveryProcessedTweets.add(key)
        serviceRef?.get()?.let { FollowedTweetDayMemory.remember(it, key) }
        if (fresh) OperationLog.i("TWEET_DAY", "girilen gönderi bugün bir daha açılmayacak key=$key")
    }

    /** A scroll that opens the reply field or the repost menu stays on this tweet. */
    private fun closeAccidentalEngagementSurface(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        screen: XScreen,
        now: Long,
    ): Boolean {
        val sheet = DiscoveryScrollGesturePolicy.repostSheet(AccessibilityTree.snapshots(root))
        if (screen != XScreen.COMPOSER && !sheet) return false
        OperationLog.w("DISCOVERY_SCROLL", "screen=$screen sheet=$sheet; yorum veya yeniden gönder alanı kapatılıyor, gönderiden çıkılmıyor")
        replyComposerOpened = screen == XScreen.COMPOSER
        service.pressBack()
        listEndStable = 0
        nextActionNotBefore = now + taskDelay(800L)
        service.requestAutomationTick(800L)
        return true
    }

    private fun nextDiscoveryTarget(service: AtmacaAccessibilityService, reason: String) {
        val current = _state.value
        if (current.taskType == TaskType.COMMENT_QUOTE_TARGETS &&
            !QuoteTargetProgressPolicy.completedTarget(current.verifiedCount, cycleStartProgress, discoveryTargetIndex, activeTask!!.limit)) {
            pause(reason + "; hedefin yorum limiti dolmadı, ilerleme korundu")
            return
        }
        quoteReplyPost = null
        quoteSubmitIssued = false
        quoteCheckpointToken = null
        quoteCheckpointSaving = null
        discoveryOpenAttempt = null
        discoveryCandidateKey = null
        discoveryTargetIndex++
        discoveryTweetKey = null
        engagementOpenAttempts = 0
        engagerHandle = null
        engagerReplyKey = null
        engagerParentSignature = ""
        engagerParentKeys = emptyList()
        commenterAdvanceRequired = false
        discoveryReturnLastBackAt = 0L
        replyOpenAttempts.clear()
        CommenterViewportPolicy.clearScrollGuard()
        listEndStable = 0
        lastListSignature = ""
        listScrolls = 0
        if (discoveryTargetIndex >= discoveryTargets.size) finishCycleOrTask(service, reason)
        else openDiscoveryTarget(service)
    }

    private fun recoverAccount(service: AtmacaAccessibilityService, reason: String) {
        accountNavigationGate.clear()
        navRecoveries++
        if (navRecoveries > MAX_NAV_RECOVERIES) {
            fail("Hesap doğrulama $MAX_NAV_RECOVERIES kurtarma denemesinden sonra başarısız: $reason")
            return
        }
        pendingAction = null
        accountSelectionMade = false
        switchTransition.reset()
        accountSettleUntil = 0L
        accountReturnStartedAt = 0L
        accountReturnLastBackAt = 0L
        accountReturnAttempts = 0
        loopGuard.clear()
        stageAttempts = 0
        stageStartedAt = System.currentTimeMillis()
        _state.value = _state.value.copy(
            status = RuntimeStatus.RECOVERING,
            accountVerified = false,
            flowStage = XFlowStage.VERIFY_ACCOUNT,
            navigationRecoveries = navRecoveries,
            message = "Hesap doğrulama kurtarma $navRecoveries/$MAX_NAV_RECOVERIES: $reason",
        )
        if (!openHomeForTask(service)) fail("X ana sayfası kurtarma için açılamadı") else service.requestAutomationTick(700L)
    }

    private fun recoverOperation(service: AtmacaAccessibilityService, reason: String) {
        _state.value = _state.value.copy(accountVerified = false, flowStage = XFlowStage.VERIFY_ACCOUNT, status = RuntimeStatus.RECOVERING, message = reason)
        recoverAccount(service, reason)
    }

    private fun retryOrRecover(service: AtmacaAccessibilityService, reason: String) {
        stageAttempts++
        if (stageAttempts >= MAX_STAGE_ATTEMPTS || stageTimedOut(System.currentTimeMillis())) recoverAccount(service, reason)
        else service.requestAutomationTick(TICK_MS)
    }

    private fun performStep(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        screen: XScreen,
        action: String,
        target: String?,
        block: () -> Boolean,
    ): Boolean {
        val loop = loopGuard.record(LoopGuard.Step(screen, ListViewportController.signature(root), action, target))
        if (loop) {
            recoverAccount(service, "Aynı ekran/eylem döngüsü algılandı: $action")
            return false
        }
        // Keep this as a concrete try/catch. The partial APK compile pipeline must not
        // leave a direct call to Kotlin's private inline-only Result helpers in dex.
        val result = try {
            block()
        } catch (_: Throwable) {
            false
        }
        if (result) {
            stageStartedAt = System.currentTimeMillis()
            stageAttempts = 0
        }
        return result
    }

    private fun moveStage(stage: XFlowStage, message: String) {
        verifiedPaging.reset()
        memberPaging.reset()
        discoveryPageGeneration++; discoveryPagination.reset(); discoveryPageResult = null
        stageStartedAt = System.currentTimeMillis()
        stageAttempts = 0
        listEndStable = 0
        _state.value = _state.value.copy(flowStage = stage, status = RuntimeStatus.NAVIGATING, message = message, listScrolls = listScrolls)
        OperationLog.i("FLOW", "account=@${_state.value.username} task=${_state.value.taskType} stage=$stage | $message")
    }

    private fun scrollForwardAndTrack(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?): Boolean {
        if (pacedEngagementTask()) return pacedDiscoveryScroll(service, root, true)
        if (_state.value.taskType == TaskType.UNFOLLOW) return pacedUnfollowScroll(service, root, forward = true)
        val signature = if (_state.value.taskType?.isDiscoveryFollow == true || _state.value.taskType == TaskType.COMMENT_QUOTE_TARGETS)
            DiscoveryViewportEvidence.signature(AccessibilityTree.snapshots(root))
            else if (_state.value.taskType in setOf(TaskType.VERIFIED_FOLLOW, TaskType.UNFOLLOW)) RecentFollowerSelector.viewportSignature(AccessibilityTree.snapshots(root))
            else ListViewportController.signature(root)
        val changed = lastListSignature.isBlank() || signature != lastListSignature
        val moved = lastListSignature.isNotBlank() && signature != lastListSignature
        lastListSignature = signature
        val dispatched = dispatchListScroll(service, root, forward = true)
        if (moved) {
            listScrolls++
            _state.value = _state.value.copy(listScrolls = listScrolls)
        }
        if (dispatched) {
            if (_state.value.taskType?.isDiscoveryFollow == true || _state.value.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
                // Stroke is 36ms after the 5x cut. Reading sooner cancels the swipe.
                val settled = System.currentTimeMillis() + 50L
                nextActionNotBefore = settled
                service.requestAutomationTickExact(250L)
            }
            if (_state.value.taskType == TaskType.UNFOLLOW) {
                nextActionNotBefore = maxOf(nextActionNotBefore, System.currentTimeMillis() + taskDelay(UNFOLLOW_SCROLL_SETTLE_MS))
            }
            if (_state.value.taskType == TaskType.VERIFIED_FOLLOW) {
                nextActionNotBefore = maxOf(nextActionNotBefore, System.currentTimeMillis() + 80L)
            }
        }
        if (changed) listEndStable = 0
        // dispatchGesture alt sınıra gelince de 'tamamlandı' dönebilir. Gerçek
        // ilerleme yalnız yeni erişilebilirlik imzasıyla kabul edilir.
        return changed
    }

    private fun scrollBackwardAndTrack(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?): Boolean {
        if (pacedEngagementTask()) return pacedDiscoveryScroll(service, root, false)
        if (_state.value.taskType == TaskType.UNFOLLOW) return pacedUnfollowScroll(service, root, forward = false)
        val signature = ListViewportController.signature(root)
        val changed = lastListSignature.isBlank() || signature != lastListSignature
        val moved = lastListSignature.isNotBlank() && signature != lastListSignature
        lastListSignature = signature
        val dispatched = dispatchListScroll(service, root, forward = false)
        if (moved) {
            listScrolls++
            _state.value = _state.value.copy(listScrolls = listScrolls)
        }
        if (dispatched) {
            if (_state.value.taskType?.isDiscoveryFollow == true || _state.value.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
                // Stroke is 36ms after the 5x cut. Reading sooner cancels the swipe.
                val settled = System.currentTimeMillis() + 50L
                nextActionNotBefore = settled
                service.requestAutomationTickExact(250L)
            }
            if (_state.value.taskType == TaskType.UNFOLLOW) {
                nextActionNotBefore = maxOf(nextActionNotBefore, System.currentTimeMillis() + taskDelay(UNFOLLOW_SCROLL_SETTLE_MS))
            }
            if (_state.value.taskType == TaskType.VERIFIED_FOLLOW) {
                nextActionNotBefore = maxOf(nextActionNotBefore, System.currentTimeMillis() + 80L)
            }
        }
        if (changed) listEndStable = 0
        return changed
    }

    /**
     * Unfollow used to read the list again a few milliseconds after the finger moved,
     * cancel the swipe, then treat the unchanged page as the end of the list.
     * Wait out the drag before a still page can stop the task.
     */
    private fun pacedUnfollowScroll(service: AtmacaAccessibilityService, root: AccessibilityNodeInfo?, forward: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (UnfollowScrollPace.inFlight(unfollowScrollArmedAt, now)) {
            val left = UnfollowScrollPace.SETTLE_MS - (now - unfollowScrollArmedAt)
            service.requestAutomationTickExact(left.coerceIn(80L, UnfollowScrollPace.SETTLE_MS))
            return true
        }
        val signature = RecentFollowerSelector.viewportSignature(AccessibilityTree.snapshots(root))
        if (unfollowScrollArmedAt != 0L) {
            val moved = signature != unfollowScrollBase
            unfollowScrollArmedAt = 0L
            lastListSignature = signature
            if (moved) {
                listScrolls++
                listEndStable = 0
                _state.value = _state.value.copy(listScrolls = listScrolls)
                return true
            }
            return false
        }
        val dispatched = dispatchListScroll(service, root, forward)
        lastListSignature = signature
        if (!dispatched) return false
        unfollowScrollArmedAt = now
        unfollowScrollBase = signature
        nextActionNotBefore = now + UnfollowScrollPace.SETTLE_MS
        service.requestAutomationTickExact(UnfollowScrollPace.SETTLE_MS)
        return true
    }

    /**
     * The unfollow relationship screen contains a full-screen horizontal pager.
     * Start from a real user row and use its nearest proven vertical ancestor;
     * fall back to the row-bounded gesture only when the node action is absent
     * or rejected. Other task types retain the existing behavior.
     */
    private fun dispatchListScroll(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        forward: Boolean,
    ): Boolean {
        if (_state.value.taskType?.isDiscoveryFollow == true || _state.value.taskType == TaskType.COMMENT_QUOTE_TARGETS) {
            // ACTION_SCROLL_FORWARD on X's profile pager changes Posts to Replies
            // and Videos. Centre swipes are also swallowed by inline media, so use
            // the profile's left gutter for an explicitly vertical gesture.
            return if (forward) ListGesture.discoveryForward(service, root, listEndStable)
            else ListGesture.discoveryBackward(service, root, listEndStable)
        }
        if (_state.value.taskType == TaskType.UNFOLLOW) {
            val rowContainerResult = if (forward) {
                ListViewportController.tryScrollUserRowsForward(root)
            } else {
                ListViewportController.tryScrollUserRowsBackward(root)
            }
            if (rowContainerResult == ScrollAttemptResult.SCROLLED) return true
            return ListGesture.steady(service, root, forward)
        }
        if (_state.value.taskType == TaskType.VERIFIED_FOLLOW) {
            val rowContainerResult = if (forward) ListViewportController.tryScrollUserRowsForward(root)
                else ListViewportController.tryScrollUserRowsBackward(root)
            if (rowContainerResult == ScrollAttemptResult.SCROLLED) return true
            val reading = NonFollowerFollowingInspector.read(root)
            return NonFollowerFollowingScroller.scroll(service, root, reading.rows, forward, reading.snapshots) ||
                ListGesture.steady(service, root, forward)
        }
        val result = if (forward) {
            ListViewportController.tryScrollForward(root)
        } else {
            ListViewportController.tryScrollBackward(root)
        }
        return result == ScrollAttemptResult.SCROLLED ||
            if (forward) ListGesture.forward(service, root) else ListGesture.backward(service, root)
    }

    /**
     * A horizontal pager movement must not restart account verification. If X is
     * visibly on another relationship tab, reopen Following and keep the current
     * unfollow stage and accumulated depth intact.
     */
    private fun restoreFollowingTabWithoutAccountRecovery(
        service: AtmacaAccessibilityService,
        root: AccessibilityNodeInfo?,
        now: Long,
    ): Boolean {
        val selectedTab = RelationshipTabInspector.selectedTab(root)
        if (selectedTab != RelationshipTabInspector.FOLLOWERS && selectedTab != RelationshipTabInspector.OTHER) {
            return false
        }
        service.launchXFollowing(_state.value.username.orEmpty())
        lastListSignature = ""
        listEndStable = 0
        stageStartedAt = now
        service.requestAutomationTick(650L)
        return true
    }

    private fun taskDelay(nominalMs: Long): Long =
        NonFollowerTiming.scaleDelay(nominalMs, _state.value.taskType == TaskType.UNFOLLOW_NON_FOLLOWERS)

    private fun stageTimedOut(now: Long): Boolean = stageStartedAt > 0L && now - stageStartedAt >= UI_TIMEOUT_MS

    private fun cycleTargetReached(progress: Int = _state.value.verifiedCount): Boolean =
        progress - cycleStartProgress >= _state.value.perCycleLimit || progress >= _state.value.limit

    private fun preparePoolTweet(service: AtmacaAccessibilityService): Boolean {
        val profile = publicationProfile ?: return true
        val id = requireNotNull(activeTask).accountId
        tweetLines = TweetTextPool.lines(service, id)
        val credits = if (profile.news) ContentPoolStore.historyCredits(service, id, tweetLines) else emptyMap()
        val index = profile.nextIndex(tweetLines, TweetTextPool.cursor(service, id), credits, TweetTextPool.sentQuestions(service, id))
        if (index == null) {
            val needed = if (profile.news) "kaynaklı tarihsel tweet" else "yayın diline uygun bildirme cümlesi"
            pause("Havuzda $needed bulunamadı. Pilot’tan bu hesap için yeni tweet hazırla.")
            return false
        }
        tweetCursor = index
        return true
    }

    private fun currentCycleContent(): String {
        if (_state.value.taskType == TaskType.TEXT_TWEET && tweetLines.isNotEmpty()) {
            return tweetLines[ReplyTextPoolPolicy.slot(tweetCursor, tweetLines.size)]
        }
        if (_state.value.taskType == TaskType.COMMENT_QUOTE_TARGETS && poolLines.isNotEmpty()) {
            val line = poolLines[ReplyTextPoolPolicy.slot(poolCursor, poolLines.size)]
            return ReplyTextPoolPolicy.comment(line, activeTask?.contentText.orEmpty())
        }
        val index = _state.value.cycleIndex.coerceAtLeast(0)
        return preparedContents.getOrNull(index)
            ?: preparedContents.getOrNull(index % preparedContents.size.coerceAtLeast(1))
            ?: activeTask?.contentText.orEmpty()
    }

    private fun resetNonFollowerNavigation() {
        nonFollowerScrollGeneration++
        nonFollowerFollowingRun = NonFollowerFollowingRun()
        nonFollowerViewportGate.reset()
        nonFollowerScrollBoundary.reset()
        nonFollowerAtTop = false
        nonFollowerViewport = ""
        nonFollowerProbeHandle = null
        nonFollowerProbeSince = 0L
        nonFollowerProbeSignature = ""
        nonFollowerUnknownViewports = 0
        nonFollowerScrollMisses = 0
        nonFollowerSeekingOverlap = false
        nonFollowerOverlapAttempts = 0
        nonFollowerSurfaceReturnAt = 0L
    }

    private fun resetOperationNavigation() {
        linkedPost = null
        verifiedPaging.reset()
        resetNonFollowerNavigation()
        discoveryPageGeneration++; discoveryPagination.reset(); discoveryPageResult = null; repostListWindow = null
        quoteReplyPost = null
        quoteEditorScrolls = 0
        quoteResultScrolls = 0
        quoteSubmitIssued = false
        quoteSendNoticeBefore = false
        quoteSendNoticeReset = true
        quoteCheckpointToken = null
        quoteCheckpointSaving = null
        pendingAction = null
        engagementOpenAttempts = 0
        engagementRestoreAttempts = 0
        loadingSince = 0L
        loadingRecoveries = 0
        lastLoadingBackAt = 0L
        discoveryCandidateKey = null
        discoveryCandidateSince = 0L
        discoveryOpenAttempt = null
        engagerHandle = null
        engagerReplyKey = null
        engagerParentSignature = ""
        engagerParentKeys = emptyList()
        engagerParentAuthor = null
        engagerReturnLastBackAt = 0L
        commenterAdvanceRequired = false
        discoveryReturnLastBackAt = 0L
        replyOpenAttempts.clear()
        CommenterViewportPolicy.clearScrollGuard()
        stageStartedAt = System.currentTimeMillis()
        stageAttempts = 0
        listEndStable = 0
        lastListSignature = ""
        unfollowScrollArmedAt = 0L
        unfollowScrollBase = ""
        depthHandles.clear()
        unfollowBeforeAnchorHandles.clear()
        unfollowProfileStatClickIssued = false
        unfollowAnchorPending = false
        unfollowNeedForwardScroll = false
        unfollowReverseMode = false
        unfollowFollowObservedAt = 0L
        sourceHandle = null
        exhaustedSourceHandle = null
        parentSourceHandle = null
        fallbackFollowersOpened = false
    }

    private fun resetCycleNavigation() {
        accountNavigationGate.clear()
        resetOperationNavigation()
        processedHandles.clear()
        skippedHandles.clear()
        skippedReplyKeys.clear()
        depthHandles.clear()
        sourceHandles.clear()
        discoveryTargetIndex = 0
        discoveryTweetKey = null
        discoverySeenTweets.clear()
        discoveryProcessedTweets.clear()
        if (activeTask?.type == TaskType.COMMENT_QUOTE_TARGETS) {
            discoveryProcessedTweets.addAll(quotePostedKeys)
            discoveryTargetIndex = QuoteTargetProgressPolicy.targetIndex(_state.value.verifiedCount, activeTask!!.limit, discoveryTargets.size)
        }
        if (activeTask?.type == TaskType.COMMENTER_FOLLOW || activeTask?.type == TaskType.RETWEETER_FOLLOW) {
            rememberFollowedTweetsToday()
        }
        discoverySearchStep = 0
        discoverySearchSubmitted = false
        discoveryResultAttempts = 0
        discoveryResultTappedAt = 0L
        lastDiscoveryDiagnosticAt = 0L
        listScrolls = 0
        nextActionNotBefore = 0L
        accountSelectionMade = false
        switchTransition.reset()
        accountSettleUntil = 0L
        accountReturnStartedAt = 0L
        accountReturnLastBackAt = 0L
        accountReturnAttempts = 0
        navRecoveries = 0
        loopGuard.clear()
    }

    private fun resetTransient(clearSession: Boolean) {
        peerPost = null; peerHandle = ""; peerAction = 0; peerBest = null; peerAtTop = false; peerScrolls = 0; peerCandidateSince = 0L; peerCandidateKey = null
        navigationRecoveryReturning = false
        navigationRestartAttempts = 0
        discoveryReopenAttempts = 0
        discoveryHandoffEscapes = 0
        discoveryReachedTarget = false
        replyComposerOpened = false
        unfollowRecoveryReturning = false
        unfollowNoConfirmationSince = 0L
        pendingAction = null
        quoteMenuAt = 0L
        tweetFabAt = 0L
        tweetHomeAt = 0L
        stallRecoverySignature = ""
        stallRecoveryAttempts = 0
        nextActionNotBefore = 0L
        cycleStartProgress = 0
        quotePostedKeys.clear()
        verifiedFollowingObservedAt = 0L
        verifiedFollowingStableAt = 0L
        followHealth = VerifiedFollowHealth()
        knownVerifiedFollows = null
        verifiedSourceCandidates.clear()
        unfollowIssuedCount = 0
        popupRecoveries = 0
        listScrolls = 0
        resetCycleNavigation()
        if (clearSession) {
            activeTask = null
            preparedContents = emptyList()
            discoveryTargets = emptyList()
        }
    }

    private fun sessionStill(token: String?): Boolean =
        token != null && _state.value.sessionId == token && isSessionActive(_state.value)

    private fun isSessionActive(current: AutomationRuntimeState): Boolean =
        current.sessionId != null && current.sessionId == activeSessionToken && current.taskId != null

    private fun fail(message: String) {
        pendingAction = null
        _state.value = _state.value.copy(status = RuntimeStatus.FAILED, message = message)
        // TaskOrchestrator records the failure and owns return/advance.
    }

    private fun formatRemaining(ms: Long): String {
        val minutes = (ms + 59_999L) / 60_000L
        return if (minutes >= 60L) "${minutes / 60} sa ${minutes % 60} dk" else "$minutes dk"
    }

    private fun terminalStatuses(): Set<RuntimeStatus> = setOf(RuntimeStatus.IDLE, RuntimeStatus.COMPLETED, RuntimeStatus.FAILED)

    internal fun validXUrl(value: String?): Boolean = try {
        val uri = java.net.URI(value?.trim().orEmpty())
        uri.scheme in setOf("https", "http") && uri.host?.lowercase() in setOf("x.com", "www.x.com", "twitter.com", "www.twitter.com")
    } catch (_: Throwable) {
        false
    }

    private fun TaskType.toAction(): AutomationAction? = when (this) {
        TaskType.TEXT_TWEET -> AutomationAction.POST_TEXT
        TaskType.IMAGE_TWEET -> AutomationAction.POST_IMAGE
        TaskType.FOLLOW, TaskType.ACCOUNT_FOLLOW, TaskType.PROFILE_FOLLOW -> AutomationAction.FOLLOW
        TaskType.ACCOUNT_ENGAGEMENT, TaskType.LINK_ENGAGEMENT -> AutomationAction.LIKE
        TaskType.LIKE -> AutomationAction.LIKE
        TaskType.RETWEET -> AutomationAction.RETWEET
        TaskType.BOOKMARK -> AutomationAction.BOOKMARK
        TaskType.COMMENT -> AutomationAction.COMMENT
        TaskType.QUOTE -> AutomationAction.QUOTE
        TaskType.COMMENT_QUOTE_TARGETS -> AutomationAction.COMMENT
        TaskType.UNFOLLOW, TaskType.UNFOLLOW_NON_FOLLOWERS -> AutomationAction.UNFOLLOW
        TaskType.VERIFIED_FOLLOW -> AutomationAction.FOLLOW_VERIFIED
        TaskType.COMMENTER_FOLLOW -> AutomationAction.FOLLOW_COMMENTER
        TaskType.RETWEETER_FOLLOW -> AutomationAction.FOLLOW_RETWEETER
        TaskType.QUOTER_FOLLOW -> AutomationAction.FOLLOW_QUOTER
        else -> null
    }

    private val CONTENT_TYPES = setOf(TaskType.TEXT_TWEET, TaskType.IMAGE_TWEET, TaskType.COMMENT, TaskType.QUOTE, TaskType.COMMENT_QUOTE_TARGETS)
}
