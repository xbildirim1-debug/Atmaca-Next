package com.atmacanext.app.ai

import android.content.Context
import android.net.Uri
import com.atmacanext.app.automation.AccountSyncController
import com.atmacanext.app.automation.AutomationController
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.QueueStatus
import com.atmacanext.app.domain.model.TaskType
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class PilotChatLine(val mine: Boolean, val text: String, val imagePath: String? = null)
data class PilotGeneration(val concept: String, val requested: Int, val saved: Int = 0,
                           val active: Boolean = true, val pool: ContentPool = ContentPool.TWEET,
                           val owner: String = "", val ownerSaved: Int = 0, val perAccount: Int = requested)
data class PilotChatState(val lines: List<PilotChatLine>, val chatting: Boolean = false,
    val generation: PilotGeneration? = null, val poolCount: Int = 0, val replyCount: Int = 0,
    val pendingImage: PilotImage? = null, val imageLoading: Boolean = false,
    val reviewingConcept: Boolean = false, val conceptMessage: String = "")

data class PilotConceptBatch(val total: Int, val saved: Int = 0, val active: Boolean = true, val message: String = "")

/** Executes typed native actions and reports receipts; chat alone cannot claim a mutation. */
class PilotChatCoordinator(context: Context, private val accountId: String) {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val execution = Mutex()
    private var generationJob: Job? = null
    // Coordinators run on Main. Reserve all destinations through the last confirmed write.
    private companion object {
        val busyPools = mutableSetOf<String>()
        val batchState = MutableStateFlow<PilotConceptBatch?>(null)
        var batchJob: Job? = null
    }
    val conceptBatch = batchState.asStateFlow()
    private var conversationJob: Job? = null
    private var conversationVersion = 0L
    private var lastApiFailure: String? = null
    private var pendingGeneration: PilotGenerationFollowup.Pending? = null
    private var imageVersion = 0L
    private val memory = app.getSharedPreferences("pilot_agent_$accountId", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(PilotChatState(
        PilotChatStore.load(app, accountId).map { PilotChatLine(it.mine, it.text, it.imagePath) }.ifEmpty {
            listOf(PilotChatLine(false, "Pilot hazır. Görevleri ve bu hesabın tweet havuzunu yönetebilir, resimleri ve gerçek işlem kayıtlarını inceleyebilirim."))
        }, poolCount = ContentPoolStore.count(app, ContentPool.TWEET, accountId),
        replyCount = ContentPoolStore.count(app, ContentPool.REPLY, accountId)))
    val state = _state.asStateFlow()

    private fun generationContext(): PilotGenerationContext? {
        // An empty focus is deliberate: an unrelated conversation must not reuse a pool pronoun.
        val stored = memory.getString("followup_pool", null)
        val pool = runCatching { ContentPool.valueOf(stored ?: memory.getString("last_pool", "").orEmpty()) }.getOrNull()
            ?: (if (stored == null) PilotProgramPolicy.recentPool(memory.getString("last_receipt", null)) else null)
            ?: return null
        val concept = memory.getString("generation_concept_${pool.name}", null)?.takeIf { it.isNotBlank() }
        if (concept != null) return PilotGenerationContext(pool, concept)
        return PilotGenerationFollowup.recover(pool, _state.value.lines.map {
            PilotGenerationFollowup.Turn(it.mine, it.text, it.imagePath != null)
        })?.also { memory.edit().putString("generation_concept_${pool.name}", it.concept.take(2_000)).apply() }
    }

    private fun clearGenerationFocus() { memory.edit().putString("followup_pool", "").apply() }

    private fun refreshCounts() { _state.update { it.copy(poolCount = ContentPoolStore.count(app, ContentPool.TWEET, accountId),
        replyCount = ContentPoolStore.count(app, ContentPool.REPLY, accountId)) } }
    private fun say(mine: Boolean, text: String, image: String? = null) {
        _state.update { it.copy(lines = (it.lines + PilotChatLine(mine, text, image)).takeLast(200)) }
        refreshCounts()
        PilotChatStore.save(app, accountId, _state.value.lines.map { PilotChatStore.Line(it.mine, it.text, it.imagePath) })
    }
    private suspend fun receipt(action: PilotAction, result: String) {
        val pool = action.destination ?: action.pool
        if (pool != null) memory.edit().putString("last_pool", pool.name).apply()
        memory.edit().putString("last_receipt", "${action.tool}: $result").apply()
        say(false, result)
        // A log write cannot turn a successfully committed pool edit into a reported failure.
        try {
            AppServices.repository.log("INFO", "PILOT_ACTION", null, AutomationController.state.value.username,
                result.take(1500), "tool=${action.tool}; pool=${action.pool}; destination=${action.destination}; count=${action.count}")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* The actual result is already visible and durable in chat. */ }
    }
    fun attachImage(uri: Uri) {
        val token = ++imageVersion
        _state.update { it.copy(imageLoading = true) }
        scope.launch {
            try { val value = withContext(Dispatchers.IO) { PilotImages.import(app, uri) }
                if (token == imageVersion) _state.update { it.copy(pendingImage = value) }
            } catch (error: Exception) { if (token == imageVersion) say(false, "Resim eklenemedi: ${error.message.orEmpty().take(160)}") }
            finally { if (token == imageVersion) _state.update { it.copy(imageLoading = false) } }
        }
    }
    fun clearImage() { imageVersion++; _state.update { it.copy(pendingImage = null, imageLoading = false) } }
    fun stopGeneration() {
        generationJob?.cancel()
    }
    fun send(raw: String) {
        if (_state.value.imageLoading) return
        val text = raw.trim().take(4_000)
        val attachment = _state.value.pendingImage
        if (text.isBlank() && attachment == null) return
        clearImage()
        say(true, text.ifBlank { "Bu resmi incele." }, attachment?.path)
        val token = ++conversationVersion
        conversationJob?.cancel()
        if (attachment == null) PilotConceptRequest.parse(text)?.let { request ->
            pendingGeneration = null
            _state.update { it.copy(chatting = false) }
            scope.launch {
                try {
                    val accounts = AppServices.repository.snapshotAccountDomains()
                    val account = requireNotNull(accounts.firstOrNull {
                        if (request.handle == null) it.id == accountId else it.username.removePrefix("@").equals(request.handle, true)
                    }) { "Belirtilen hesap kayıtlı değil." }
                    val target = AppServices.pilotFor(app, account.id)
                    if (request.reassess) {
                        val result = target.reviewConcept(account)
                        if (target !== this@PilotChatCoordinator) say(false, result)
                    } else if (request.topic != null) {
                        val result = target.saveConcept(account, request.topic)
                        if (target !== this@PilotChatCoordinator) say(false, result)
                    } else say(false, "Yeni konuyu yaz: “${account.username} için konsepti uzay tarihi olarak değiştir”.")
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (error: Exception) { say(false, error.localizedMessage.orEmpty()) }
            }
            return
        }
        val followup = if (attachment == null && !AccountTweetWriter.specifiesDestinations(text)) PilotGenerationFollowup.resolve(text, generationContext(), pendingGeneration)
            else PilotGenerationFollowup.Decision.None
        pendingGeneration = null
        when (followup) {
            is PilotGenerationFollowup.Decision.Ask -> {
                pendingGeneration = followup.pending
                _state.update { it.copy(chatting = false) }
                say(false, followup.message)
                return
            }
            is PilotGenerationFollowup.Decision.Ready -> {
                _state.update { it.copy(chatting = false) }
                scope.launch { executeFollowup(followup.request) }
                return
            }
            PilotGenerationFollowup.Decision.None -> Unit
        }
        if (attachment == null) GeminiApiErrors.localExplanation(text, lastApiFailure)?.let {
            _state.update { state -> state.copy(chatting = false) }
            say(false, it)
            return
        }
        val local = if (attachment == null) PilotIntentPolicy.local(text) else null
        if (local != null) {
            _state.update { it.copy(chatting = false) }
            if (local.actions.none { it.tool == PilotTool.GENERATE }) lastApiFailure = null
            if (local.actions.none { it.tool in setOf(PilotTool.GENERATE, PilotTool.SHOW_POOL) }) clearGenerationFocus()
            scope.launch { executePlan(local, text) }
            return
        }
        clearGenerationFocus()
        if (attachment == null) PilotProgramPolicy.clarification(text)?.let {
            _state.update { state -> state.copy(chatting = false) }
            say(false, it)
            return
        }
        if (!AppServices.contentService.hasApiKey()) {
            if (local == null) say(false, "Ayarlar > Pilot API anahtarını ekle. Görev kontrolü ve havuz işlemleri cihazda çalışıyor; bu mesajı anlamak için sohbet bağlantısı gerekli.")
            return
        }
        _state.update { it.copy(chatting = true) }
        conversationJob = scope.launch {
            try {
                val settings = AppServices.settings.settings.first()
                val tasks = AppServices.repository.tasks.first()
                val logs = AppServices.repository.snapshotLogs(2_000)
                val runtime = AutomationController.state.value
                val q = AppServices.orchestrator.state.value
                val context = buildString {
                    appendLine("${runtime.status}/${runtime.activeScreen}/${runtime.flowStage}; ${runtime.username}; ${runtime.verifiedCount}/${runtime.limit}; ${runtime.message}")
                    appendLine("Kuyruk=${q.status}; ${q.message}")
                    appendLine("TWEET=${ContentPoolStore.count(app, ContentPool.TWEET, accountId)}; REPLY=${ContentPoolStore.count(app, ContentPool.REPLY, accountId)}")
                    appendLine("Son GERÇEK işlem: ${memory.getString("last_receipt", "yok")}")
                    appendLine("Üretim=${_state.value.generation}")
                    appendLine("Kayıtlı görevler: ${tasks.take(80).joinToString { "${it.username}:${it.type}:${it.progress}/${it.totalLimit}:${it.status}" }}")
                    appendLine(PilotLogReport.summarize(logs))
                }
                val turns = _state.value.lines.takeLast(24).map { (if (it.mine) "Kullanıcı" else "Pilot") to it.text }
                val bytes = attachment?.let { withContext(Dispatchers.IO) { PilotImages.bytes(app, it) } }
                val rawPlan = AppServices.contentService.pilotConversation(turns, context, settings.geminiModel, bytes)
                if (token != conversationVersion) return@launch
                lastApiFailure = null
                val plan = PilotIntentPolicy.parseModel(rawPlan) ?: error("Pilot yanıtı işlem şemasına uymadı; hiçbir işlem uygulanmadı")
                if (!PilotProgramPolicy.acceptsNetworkPlan(plan)) {
                    say(false, "Bu sohbet yanıtıyla program görevlerinde veya havuz kayıtlarında değişiklik yapılmadı. Yapmamı istediğin program işlemini açıkça belirt.")
                } else if (plan.actions.isNotEmpty()) {
                    // Execute outside the network job; a newer chat cannot cancel a committed edit's receipt.
                    scope.launch { executePlan(plan, text) }
                } else say(false, PilotIntentPolicy.honestChat(plan.say.ifBlank { "Ne yapmamı istediğini biraz daha açık yazabilir misin?" }))
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (token == conversationVersion) {
                if (error is GeminiApiException && error.statusCode == 429) {
                    lastApiFailure = error.message
                    say(false, error.message.orEmpty())
                } else say(false, "Pilot yanıtı alınamadı: ${error.message.orEmpty().take(220)}")
            } }
            finally { if (token == conversationVersion) _state.update { it.copy(chatting = false) } }
        }
    }

    /** The only output of a resolved follow-up is GENERATE; program commands still require the current message. */
    private suspend fun executeFollowup(request: PilotGenerationFollowup.Request) = execution.withLock {
        try {
            check(_state.value.generation?.active != true) { "Metin üretimi zaten sürüyor. Önce bitmesini bekle veya üretimi durdur." }
            val current = ContentPoolStore.count(app, request.context.pool, accountId)
            val action = PilotGenerationFollowup.action(request, current)
            if (action == null) say(false, "${request.context.pool.title} havuzunda zaten $current metin var; hedef ${request.quantity}. Yeni üretim yapılmadı, kayıtlı metinler korundu.")
            else {
                if (request.mode == PilotGenerationFollowup.Mode.TOTAL)
                    say(false, "${request.context.pool.title}: $current kayıt var. Toplamı ${request.quantity} yapmak için ${action.count} yeni metin üretilecek.")
                generate(action)
            }
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) { say(false, "Üretim başlatılamadı: ${error.message.orEmpty().take(240)}") }
    }

    private suspend fun executePlan(plan: PilotToolPlan, raw: String) = execution.withLock {
        if (plan.actions.any { !PilotIntentPolicy.authorized(raw, it) }) {
            say(false, "Bu mesaj bu işlemler için açık talimat içermiyor; hiçbir işlem uygulanmadı."); return@withLock
        }
        for (action in plan.actions) {
            try {
                val result = execute(action, raw)
                if (result.isNotBlank()) {
                    // Stored text previews stay in the user's chat; do not copy their contents into diagnostic logs.
                    if (action.tool == PilotTool.SHOW_POOL) say(false, result) else receipt(action, result)
                }
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) {
                say(false, "İşlem uygulanamadı: ${error.message.orEmpty().take(240)}")
                AppServices.repository.log("WARN", "PILOT_ACTION", null, null, "${action.tool}: ${error.message.orEmpty().take(180)}")
                break
            }
        }
    }

    private suspend fun execute(action: PilotAction, raw: String): String {
        val q = AppServices.orchestrator.state.value
        require(action.pool != ContentPool.REPLY && action.destination != ContentPool.REPLY) { "Bu hesapta yalnız tweet havuzu kullanılabilir." }
        return when (action.tool) {
            PilotTool.GENERATE -> {
                val accounts = AppServices.repository.snapshotAccountDomains()
                generate(action, AccountTweetWriter.targetIds(raw, accountId, accounts))
                ""
            }
            PilotTool.TRANSFER, PilotTool.COPY, PilotTool.DELETE_LAST, PilotTool.UNDO_POOL -> {
                check(accountId !in busyPools && _state.value.generation?.active != true) { "Metin üretimi sürüyor. Önce üretimi durdur, sonra havuz işlemini ver." }
                val active = AutomationController.state.value
                check(!q.isActive || active.taskType !in setOf(TaskType.TEXT_TWEET, TaskType.IMAGE_TWEET, TaskType.COMMENT_QUOTE_TARGETS)) {
                    "Havuz metinlerini kullanan bir görev çalışıyor; önce görevi durdur."
                }
                val result = withContext(Dispatchers.IO) {
                    if (action.tool == PilotTool.UNDO_POOL) ContentPoolStore.undo(app, accountId)
                    else ContentPoolStore.edit(app, requireNotNull(action.pool), action.destination, requireNotNull(action.count), action.tool == PilotTool.COPY, accountId)
                }
                refreshCounts(); result
            }
            PilotTool.POOLS -> { refreshCounts(); "Tweet havuzunda ${_state.value.poolCount} kayıt var." }
            PilotTool.SHOW_POOL -> withContext(Dispatchers.IO) {
                val all = ContentPoolStore.lines(app, ContentPool.TWEET, accountId)
                val sources = ContentPoolStore.historyCredits(app, accountId, all.takeLast((action.count ?: 5).coerceIn(1, 20)))
                val preview = all.map { line -> sources[line]?.let { "$line\nKaynak · ${it.link}" } ?: line }
                PilotProgramPolicy.show(ContentPool.TWEET, preview, action.count ?: 5)
            }
            PilotTool.TASKS -> AppServices.repository.tasks.first().let { tasks ->
                if (tasks.isEmpty()) "Kayıtlı program görevi yok. Görevler bölümünden görev ekleyebilirsin."
                else "Kayıtlı program görevleri (${tasks.size}):\n" + tasks.take(30).joinToString("\n") {
                    "${it.username} · ${it.type.title} · ${it.progress}/${it.totalLimit} · ${it.status}"
                } + if (tasks.size > 30) "\nİlk 30 görev gösteriliyor." else ""
            }
            PilotTool.REPORT -> PilotLogReport.summarize(AppServices.repository.snapshotLogs(2_000))
            PilotTool.STATUS -> AutomationController.state.value.let { "${it.username.orEmpty()} · ${it.status} · ${it.activeScreen}/${it.flowStage} · ${it.verifiedCount}/${it.limit}\n${q.message}" }
            PilotTool.STOP_GENERATION -> { check(_state.value.generation?.active == true) { "Etkin metin üretimi yok" }; stopGeneration(); "" }
            PilotTool.STOP -> {
                check(q.isActive) { "Durdurulacak etkin görev yok" }; AppServices.orchestrator.stop()
                withTimeoutOrNull(1_500L) { AppServices.orchestrator.state.first { !it.isActive } }
                "Durdurma isteği motora iletildi. Kuyruk: ${AppServices.orchestrator.state.value.status}."
            }
            PilotTool.PAUSE -> {
                check(q.isActive) { "Duraklatılacak etkin görev yok" }; AppServices.orchestrator.pause()
                withTimeoutOrNull(1_500L) { AppServices.orchestrator.state.first { it.status == QueueStatus.PAUSED } }
                "Duraklatma isteği motora iletildi. Kuyruk: ${AppServices.orchestrator.state.value.status}."
            }
            PilotTool.RESUME -> { check(q.status == QueueStatus.PAUSED) { "Devam ettirilecek duraklatılmış görev yok" }
                AppServices.orchestrator.resume(); "Devam isteği motora iletildi; aynı görev ve ilerleme korunuyor." }
            PilotTool.SKIP_TASK -> { check(q.isActive) { "Etkin görev yok" }; AppServices.orchestrator.skipCurrentTask(); "Sıradaki göreve geçiş isteği motora iletildi." }
            PilotTool.SKIP_ACCOUNT -> { check(q.isActive) { "Etkin görev yok" }; AppServices.orchestrator.skipCurrentAccount(); "Sıradaki hesaba geçiş isteği motora iletildi." }
            PilotTool.START -> {
                check(!q.isActive && !AccountSyncController.isActive) { "Çalışan görev veya hesap taraması var; ikinci kuyruk açılmadı" }
                require(action.types.isNotEmpty() || action.all) { "Hangi kayıtlı görevi başlatacağımı belirt" }
                val tasks = AppServices.repository.tasks.first().filter { action.account == null || it.username.removePrefix("@").equals(action.account, true) }
                val chosen = if (action.types.isEmpty()) tasks.filter { it.type != TaskType.SYNC }
                    else action.types.flatMap { type -> tasks.filter { it.type == type } }.distinctBy { it.id }
                require(chosen.isNotEmpty()) { "Bu seçime uygun kayıtlı görev bulunamadı" }
                AppServices.orchestrator.startSelection(chosen)
                withTimeoutOrNull(1_500L) { AppServices.orchestrator.state.first { it.sessionId != q.sessionId } }
                "${chosen.size} kayıtlı görev için başlatma isteği verildi. Sıra: ${chosen.map { it.type.title }.distinct().joinToString(" → ")}. Kuyruk: ${AppServices.orchestrator.state.value.status}."
            }
        }
    }

    private fun conceptReceipt(message: String): String {
        _state.update { it.copy(conceptMessage = message) }
        say(false, message)
        return message
    }

    private fun rememberConceptForFollowup(concept: String) {
        pendingGeneration = null
        memory.edit().putString("followup_pool", ContentPool.TWEET.name)
            .putString("generation_concept_TWEET", concept).apply()
    }

    internal suspend fun clearAccountContent(account: Account, clearPool: Boolean) {
        require(accountId == account.id)
        check(busyPools.add(accountId)) { "Bu hesap için üretim veya değerlendirme sürüyor." }
        try {
            if (clearPool) {
                withContext(Dispatchers.IO) { ContentPoolStore.replace(app, ContentPool.TWEET, "", accountId) }
                refreshCounts()
            } else {
                AppServices.repository.clearPersona(accountId)
                TweetTextPool.clearConcept(app, accountId)
                pendingGeneration = null
                memory.edit().remove("generation_concept_TWEET").putString("followup_pool", "").apply()
                conceptReceipt("${account.username} için kayıtlı karakter ve konsept silindi.")
            }
        } finally {
            busyPools.remove(accountId)
        }
    }

    internal fun saveConcept(account: Account, value: String): String {
        require(accountId == account.id)
        check(accountId !in busyPools) { "Bu hesap için işlem sürüyor. Tamamlandığında konsepti değiştirebilirsin." }
        TweetTextPool.setConcept(app, accountId, value)
        val saved = TweetTextPool.concept(app, accountId)
        rememberConceptForFollowup(saved)
        return conceptReceipt("${account.username} · Konsept kaydedildi: $saved")
    }

    internal fun reassessConcept(account: Account) {
        scope.launch { reviewConcept(account) }
    }

    internal fun reassessAllConcepts(accounts: List<Account>) {
        if (batchState.value?.active == true) return
        val targets = accounts.distinctBy { it.id }
        if (targets.isEmpty()) return
        if (!AppServices.contentService.hasApiKey()) {
            batchState.value = PilotConceptBatch(targets.size, active = false, message = "Pilot ayarlarında Gemini API anahtarını kaydet.")
            return
        }
        if (targets.any { it.id in busyPools }) {
            batchState.value = PilotConceptBatch(targets.size, active = false, message = "Hesaplardan birinde üretim veya analiz sürüyor.")
            return
        }
        val ids = targets.map { it.id }
        busyPools.addAll(ids)
        batchState.value = PilotConceptBatch(targets.size)
        batchJob = scope.launch {
            var saved = 0
            var failed = 0
            var stopped = ""
            try {
                val model = AppServices.settings.settings.first().geminiModel
                for (account in targets) {
                    batchState.value = PilotConceptBatch(targets.size, saved, message = "${account.username} analiz ediliyor")
                    try {
                        TweetTextPool.reassess(app, account, keepManual = true) { prompt ->
                            withGeminiRetry { AppServices.contentService.inferAccountConcept(prompt, model) }
                        }
                        saved++
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (error: GeminiApiException) {
                        stopped = error.localizedMessage.orEmpty().take(240)
                        if (stopped.isBlank()) stopped = "Gemini yanıtı alınamadı."
                        break
                    } catch (_: Exception) {
                        failed++
                    }
                }
            } catch (cancelled: CancellationException) {
                stopped = "Analiz durduruldu."
                throw cancelled
            } finally {
                busyPools.removeAll(ids)
                val message = buildString {
                    append("$saved / ${targets.size} hesap güncellendi.")
                    if (failed > 0) append(" $failed hesapta geçerli bir analiz kaydedilemedi.")
                    if (stopped.isNotBlank()) append(" $stopped")
                }
                batchState.value = PilotConceptBatch(targets.size, saved, active = false, message = message)
            }
        }
    }

    internal fun stopConceptBatch() { batchJob?.cancel() }

    private suspend fun reviewConcept(account: Account): String {
        require(accountId == account.id)
        if (!AppServices.contentService.hasApiKey()) return conceptReceipt("Yeniden değerlendirme için Ayarlar bölümünde Gemini API anahtarını kaydet.")
        if (!busyPools.add(accountId)) return conceptReceipt("Bu hesap için işlem sürüyor. Tamamlandığında yeniden değerlendirebilirsin.")
        _state.update { it.copy(reviewingConcept = true, conceptMessage = "Gemini hesabı yeniden değerlendiriyor…") }
        try {
            val before = TweetTextPool.activeConcept(app, accountId)
            val model = AppServices.settings.settings.first().geminiModel
            val profile = TweetTextPool.reassess(app, account) { prompt ->
                withGeminiRetry { AppServices.contentService.inferAccountConcept(prompt, model) }
            }
            rememberConceptForFollowup(profile.concept)
            val result = if (profile.concept == before) "Gemini yeniden değerlendirdi ve aynı konsepti seçti"
                else "Gemini yeni konsepti kaydetti"
            return conceptReceipt("${account.username} · $result: ${profile.concept}")
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (error: Exception) {
            return conceptReceipt("${account.username} · Konsept güncellenemedi. ${error.localizedMessage.orEmpty().take(300)}")
        } finally {
            busyPools.remove(accountId)
            _state.update { it.copy(reviewingConcept = false) }
        }
    }

    fun generateTweets(concept: String, count: Int, targets: Set<String> = setOf(accountId)) {
        generate(PilotAction(PilotTool.GENERATE, ContentPool.TWEET, count = count, concept = concept), targets)
    }

    private suspend fun <T> withGeminiRetry(call: suspend () -> T): T {
        var attempts = 0
        while (true) {
            try { return call() }
            catch (e: GeminiApiException) {
                val wait = GeminiApiErrors.generationRetryDelay(e, ++attempts) ?: throw e
                say(false, "Gemini yoğunluk bildirdi. ${(wait + 999) / 1000} saniye sonra yeniden deneyeceğim.")
                delay(wait)
            }
        }
    }

    private fun generate(action: PilotAction, targets: Set<String> = setOf(accountId)) {
        check(_state.value.generation?.active != true) { "Metin üretimi zaten sürüyor" }
        check(AppServices.contentService.hasApiKey()) { "Ayarlar > Pilot API anahtarını ekle" }
        val count = requireNotNull(action.count)
        require(count in 1..TweetGenerationRequest.MAX_COUNT) { "Hesap başına 1–1000 tweet isteyebilirsin." }
        require(action.pool == ContentPool.TWEET) { "Bu hesapta yalnız tweet havuzu kullanılabilir." }
        val ids = targets.toSet()
        require(ids.isNotEmpty()) { "En az bir hesap seç." }
        check(ids.none { it in busyPools }) { "Seçtiğin hesaplardan birinin havuzu için üretim zaten sürüyor." }
        val total = count * ids.size
        val pool = ContentPool.TWEET
        _state.update { it.copy(generation = PilotGeneration("", total, perAccount = count)) }
        busyPools.addAll(ids)
        generationJob = scope.launch {
            var saved = 0
            var owner = ""
            try {
                val accounts = AppServices.repository.snapshotAccountDomains().filter { it.id in ids }
                require(accounts.size == ids.size) { "Seçilen hesaplardan biri artık kayıtlı değil." }
                val model = AppServices.settings.settings.first().geminiModel
                say(false, "${accounts.size} hesap için hesap başına $count havuz kaydı hazırlanıyor.")
                for (account in accounts) {
                    ensureActive()
                    owner = account.username
                    val context = withContext(Dispatchers.IO) { TweetTextPool.generationContext(app, account) }
                    _state.update { s -> s.copy(generation = s.generation?.copy(owner = owner, ownerSaved = 0, concept = "")) }
                    var edition: PublicationProfile? = null
                    val usedPages = ContentPoolStore.historyCredits(app, account.id, context.pool).values.map { it.pageId }.toMutableSet()
                    var credits = emptyMap<String, HistoryCredit>()
                    val result = AccountTweetWriter.generate(context, count, action.concept,
                        infer = { prompt -> withGeminiRetry { AppServices.contentService.inferAccountConcept(prompt, model) } },
                        onProfile = { profile ->
                            edition = profile
                            TweetTextPool.rememberPublication(app, account.id, profile)
                            val format = if (profile.news) "tarihe yön veren olaylar" else "tweet"
                            say(false, "$owner · Yayın dili ${profile.language} · $format")
                        },
                        onConcept = { concept ->
                            _state.update { s -> s.copy(generation = s.generation?.copy(concept = concept)) }
                            val label = if (context.hasContent) "Yayın konsepti" else "Önerilen yayın konsepti"
                            say(false, "$owner · $label\n$concept")
                        },
                        produce = { brief, wanted, batch, avoid ->
                            val profile = requireNotNull(edition)
                            if (profile.news) {
                                val drafts = HistoricalTweets.batch(profile, action.concept, wanted, batch, usedPages, avoid,
                                    ask = { prompt -> withGeminiRetry { AppServices.contentService.historicalResponse(prompt, model) } })
                                credits = drafts.associate { it.text to it.credit }
                                drafts.map { it.text }
                            } else withGeminiRetry { AppServices.contentService.generateTweetBatch(brief, wanted, batch, avoid, model) }
                        },
                        save = { id, values ->
                            currentCoroutineContext().ensureActive()
                            // Once committed, count this batch even when Stop is pressed during the disk write.
                            withContext(NonCancellable) {
                                val added = withContext(Dispatchers.IO) { ContentPoolStore.appendCredited(app, pool, values, id, credits) }
                                if (added.isNotEmpty()) {
                                    added.mapNotNull { credits[it]?.pageId }.let(usedPages::addAll)
                                    saved += added.size
                                    val concept = _state.value.generation?.concept.orEmpty()
                                    app.getSharedPreferences("pilot_agent_$id", Context.MODE_PRIVATE).edit()
                                        .putString("followup_pool", pool.name).putString("last_pool", pool.name)
                                        .putString("generation_concept_${pool.name}", action.concept.ifBlank { concept }.take(2000)).apply()
                                    _state.update { s -> s.copy(generation = s.generation?.let {
                                        it.copy(saved = saved, ownerSaved = it.ownerSaved + added.size)
                                    }) }
                                    refreshCounts()
                                }
                                added
                            }
                        }, progress = { _, _ -> })
                    val unit = if (edition?.news == true) "tarihsel tweet" else "yeni tweet"
                    say(false, "$owner · ${result.saved}/$count $unit hesabın havuzuna kaydedildi.")
                }
                lastApiFailure = null
                if (accountId in ids) memory.edit().putString("last_receipt", "GENERATE: ${pool.title}, $count tweet").apply()
                say(false, "Gemini üretimi tamamlandı. $saved/$total kayıt havuza eklendi.")
                runCatching { AppServices.repository.log("INFO", "PILOT_ACTION", null, null, "Havuz üretimi tamamlandı", "hesap=${ids.size}; kaydedilen=$saved") }
            } catch (cancelled: CancellationException) {
                say(false, "Üretim durduruldu. $saved/$total kayıt havuza eklendi.")
                throw cancelled
            } catch (error: Exception) {
                if (error is GeminiApiException && error.statusCode == 429) lastApiFailure = error.message
                say(false, "Üretim tamamlanamadı. $owner · ${error.message.orEmpty().take(360)} Toplam $saved/$total kayıt havuza eklendi.")
            } finally {
                busyPools.removeAll(ids)
                _state.update { it.copy(generation = it.generation?.copy(active = false)) }
                generationJob = null
                refreshCounts()
            }
        }
    }
}
