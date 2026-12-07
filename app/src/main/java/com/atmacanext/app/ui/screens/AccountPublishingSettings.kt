package com.atmacanext.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atmacanext.app.ai.PilotChatCoordinator
import com.atmacanext.app.ai.ContentPool
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.*
import com.atmacanext.app.domain.model.Account
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AccountChoice(accounts: List<Account>, content: @Composable (Account) -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val account = accounts.find { it.id == selected } ?: accounts.find { it.isCurrent } ?: accounts.firstOrNull()
    if (account == null) { Text("Hesaplar bölümünden X hesaplarını tara."); return }
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text("Hesap  ·  ${account.username}  ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            accounts.forEach { item -> DropdownMenuItem(text = { Text(item.username) }, onClick = {
                selected = item.id
                open = false
            }) }
        }
    }
    key(account.id) { content(account) }
}

@Composable
internal fun AccountConceptButton(account: Account, pilot: PilotChatCoordinator, enabled: Boolean = true) {
    val context = LocalContext.current
    val revision by TweetTextPool.revision.collectAsStateWithLifecycle()
    val active = remember(account.id, revision) { TweetTextPool.activeConcept(context, account.id) }
    val manual = remember(account.id, revision) { TweetTextPool.concept(context, account.id).isNotBlank() }
    val chat by pilot.state.collectAsStateWithLifecycle()
    var open by rememberSaveable(account.id) { mutableStateOf(false) }
    TextButton(onClick = { open = true }, enabled = enabled) { Text("Hesap konsepti") }
    if (!open) return
    var draft by rememberSaveable(account.id, active) { mutableStateOf(active) }
    var error by remember { mutableStateOf("") }
    val available = enabled && !chat.reviewingConcept && chat.generation?.active != true
    AlertDialog(onDismissRequest = { open = false }, title = { Text("${account.username} · Hesap konsepti") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(when {
                active.isBlank() -> "Henüz bir konsept seçilmedi."
                manual -> "Senin seçtiğin konsept: $active"
                else -> "Gemini’nin seçtiği konsept: $active"
            })
            remember(account.id, revision) { TweetTextPool.category(context, account.id) }.takeIf { it.isNotBlank() }?.let {
                Text("Yayın kategorisi · $it", style = MaterialTheme.typography.titleSmall)
            }
            OutlinedTextField(draft, { draft = it.take(1500); error = "" }, label = { Text("Yeni konsept") },
                modifier = Modifier.fillMaxWidth(), maxLines = 5)
            Button(enabled = available && draft.isNotBlank(), onClick = {
                error = runCatching { pilot.saveConcept(account, draft); "" }.getOrElse { it.localizedMessage.orEmpty() }
            }) { Text("Konsepti kaydet") }
            Text("Gemini kayıtlı profil bilgilerini yeniden inceler. Başarılı olursa seçtiği konsept sonraki üretimlerde kullanılır.")
            OutlinedButton(enabled = available, onClick = { error = ""; pilot.reassessConcept(account) }) {
                Text("Gemini ile yeniden değerlendir")
            }
            val message = error.ifBlank { chat.conceptMessage }
            if (message.isNotBlank()) Text(message)
        }
    }, confirmButton = { TextButton(onClick = { open = false }) { Text("Kapat") } })
}

@Composable
internal fun AccountPublishingSettings(enabled: Boolean) {
    val accounts by AppServices.repository.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fileOwner by rememberSaveable { mutableStateOf<String?>(null) }
    var receipt by rememberSaveable { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = fileOwner
        fileOwner = null
        val owner = accounts.find { it.id == id }
        if (uri != null && owner != null) scope.launch {
            receipt = runCatching {
                val added = withContext(Dispatchers.IO) {
                    val raw = requireNotNull(context.contentResolver.openInputStream(uri)).bufferedReader().use { reader ->
                        val buffer = CharArray(8192)
                        buildString {
                            while (true) {
                                val n = reader.read(buffer)
                                if (n < 0) break
                                require(length + n <= 3_000_000) { "Dosya 3 milyon karakteri aşıyor." }
                                append(buffer, 0, n)
                            }
                        }
                    }
                    ContentPoolStore.append(context, ContentPool.TWEET, raw.lineSequence().take(10_000).toList(), owner.id).size
                }
                "${owner.username} havuzuna $added yeni tweet eklendi."
            }.getOrElse { it.localizedMessage ?: "Dosya okunamadı." }
        }
    }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Hesap ayarları", style = MaterialTheme.typography.titleLarge)
            AccountChoice(accounts) { account ->
                val id = account.id
                val pilot = remember(id) { AppServices.pilotFor(context, id) }
                val chat by pilot.state.collectAsStateWithLifecycle()
                val changes by ContentPoolStore.revision.collectAsStateWithLifecycle()
                val count = remember(id, changes) { TweetTextPool.count(context, id) }
                val conceptRevision by TweetTextPool.revision.collectAsStateWithLifecycle()
                var amount by rememberSaveable { mutableStateOf("10") }
                var draft by rememberSaveable { mutableStateOf("") }
                var result by rememberSaveable { mutableStateOf("") }
                val job = chat.generation
                Text("Tweet havuzu · $count kayıt", style = MaterialTheme.typography.titleMedium)
                AccountConceptButton(account, pilot, enabled)
                var deletion by rememberSaveable(id) { mutableStateOf<String?>(null) }
                val editable = enabled && !chat.reviewingConcept && job?.active != true
                TextButton(enabled = editable && count > 0, onClick = { deletion = "pool" }) {
                    Text("Tweet havuzunu sil")
                }
                val hasCharacter = remember(id, conceptRevision, account.aiPersona, account.aiTone) {
                    TweetTextPool.activeConcept(context, id).isNotBlank() || account.aiPersona.isNotBlank() ||
                        account.aiTone !in setOf("", "doğal")
                }
                TextButton(enabled = editable && hasCharacter, onClick = { deletion = "character" }) {
                    Text("Karakteri ve konsepti sil")
                }
                deletion?.let { selection ->
                    val pool = selection == "pool"
                    AlertDialog(onDismissRequest = { deletion = null },
                        title = { Text(if (pool) "Tweet havuzu silinsin mi?" else "Hesabın karakteri silinsin mi?") },
                        text = { Text(if (pool) "${account.username} havuzundaki $count tweet silinecek."
                            else "${account.username} için belirlenen karakter, ton ve konsept silinecek.") },
                        confirmButton = { TextButton(enabled = editable, onClick = {
                            deletion = null
                            scope.launch {
                                result = runCatching {
                                    pilot.clearAccountContent(account, pool)
                                    if (pool) "Tweet havuzu temizlendi." else "Karakter ve konsept silindi."
                                }.getOrElse { it.localizedMessage ?: "Silme tamamlanamadı." }
                            }
                        }) { Text("Sil") } },
                        dismissButton = { TextButton(onClick = { deletion = null }) { Text("Vazgeç") } })
                }
                OutlinedTextField(amount, { if (it.all(Char::isDigit)) amount = it }, label = { Text("Üretilecek tweet sayısı") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                Button(enabled = enabled && !chat.reviewingConcept && job?.active != true && (amount.toIntOrNull() ?: 0) in 1..1000,
                    onClick = {
                        result = runCatching { pilot.generateTweets("", amount.toInt()); "" }.getOrElse { it.localizedMessage.orEmpty() }
                    }) { Text("Tweet üret ve havuza ekle") }
                val inferred = remember(id, conceptRevision) { TweetTextPool.activeConcept(context, id) }
                if (inferred.isNotBlank()) {
                    val profile = TweetTextPool.publication(context, account)
                    Text("Pilot · ${profile.language} · $inferred")
                    if (profile.news) {
                        val available = remember(id, changes, profile.language) {
                            ContentPoolStore.historyCredits(context, id, TweetTextPool.lines(context, id)).values.count { it.language == profile.language }
                        }
                        Text("Yayına hazır tarihsel tweet · $available")
                    }
                }
                if (job != null) {
                    Text("${job.saved} / ${job.requested} havuz kaydı eklendi")
                    if (job.active) TextButton(onClick = pilot::stopGeneration) { Text("Üretimi durdur") }
                    else chat.lines.lastOrNull()?.let { Text(it.text, style = MaterialTheme.typography.bodySmall) }
                }
                OutlinedTextField(draft, { draft = it.take(8000) }, label = { Text("Her satıra bir tweet") }, modifier = Modifier.fillMaxWidth())
                TextButton(enabled = enabled && draft.isNotBlank(), onClick = {
                    val lines = draft.lines()
                    scope.launch {
                        result = runCatching {
                            val saved = withContext(Dispatchers.IO) { ContentPoolStore.append(context, ContentPool.TWEET, lines, id).size }
                            if (draft.lines() == lines) draft = ""
                            "$saved yeni tweet eklendi."
                        }.getOrElse { it.localizedMessage ?: "Metin kaydedilemedi." }
                    }
                }) { Text("Metinleri havuza ekle") }
                OutlinedButton(enabled = enabled, onClick = { fileOwner = id; picker.launch(arrayOf("text/*")) }) { Text("TXT dosyasından ekle") }
                if (result.isNotBlank()) Text(result)
                val hasLegacy by produceState(false) {
                    value = withContext(Dispatchers.IO) { ContentPoolStore.lines(context, ContentPool.TWEET).isNotEmpty() }
                }
                if (hasLegacy) TextButton(enabled = enabled, onClick = {
                    scope.launch {
                        result = runCatching {
                            val added = withContext(Dispatchers.IO) { ContentPoolStore.append(context, ContentPool.TWEET, ContentPoolStore.lines(context, ContentPool.TWEET), id).size }
                            "Eski ortak havuzdan $added tweet eklendi."
                        }.getOrElse { it.localizedMessage ?: "Metin kaydedilemedi." }
                    }
                }) { Text("Eski ortak havuzdan bu hesaba ekle") }
                HorizontalDivider()
                GoalSettings(account)
            }
            if (receipt.isNotBlank()) Text(receipt)
        }
    }
}

@Composable
private fun GoalSettings(account: Account) {
    val context = LocalContext.current
    var metricName by rememberSaveable { mutableStateOf(GoalMetric.FOLLOWERS.name) }
    val metric = GoalMetric.valueOf(metricName)
    Text("Hedefler", style = MaterialTheme.typography.titleMedium)
    GoalMetric.entries.forEach { option ->
        FilterChip(selected = metric == option, onClick = { metricName = option.name }, label = { Text(option.title) })
    }
    key(metric) {
        val stored = remember { AccountGoals.read(context, account.id, metric) }
        fun display(n: Int) = n.takeIf { it > 0 }?.toString().orEmpty()
        var daily by rememberSaveable { mutableStateOf(display(stored.daily)) }
        var weekly by rememberSaveable { mutableStateOf(display(stored.weekly)) }
        var monthly by rememberSaveable { mutableStateOf(display(stored.monthly)) }
        var saved by remember { mutableStateOf(false) }
        GoalNumber("Günlük hedef", daily) { daily = it; saved = false }
        if (metric == GoalMetric.FOLLOWERS) {
            val today = currentGoalDay()
            val targets = GoalTargets(daily.toIntOrNull() ?: 0)
            Text("Haftalık hedef  ${grouped(targets.target(GoalPeriod.WEEK, today))}")
            Text("Aylık hedef (${today.lengthOfMonth()} gün)  ${grouped(targets.target(GoalPeriod.MONTH, today))}")
        } else {
            GoalNumber("Haftalık hedef", weekly) { weekly = it; saved = false }
            GoalNumber("Aylık hedef", monthly) { monthly = it; saved = false }
            Text("Boş bırakılan hafta ve ay hedefleri günlük hedeften hesaplanır.", style = MaterialTheme.typography.bodySmall)
        }
        Button(onClick = {
            AccountGoals.save(context, account.id, metric, GoalTargets(daily.toIntOrNull() ?: 0, weekly.toIntOrNull() ?: 0, monthly.toIntOrNull() ?: 0))
            saved = true
        }) { Text("Hedefleri kaydet") }
        if (saved) Text("${account.username} hedefleri kaydedildi.")
    }
}

@Composable
private fun GoalNumber(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.filter(Char::isDigit).take(9)) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
}
