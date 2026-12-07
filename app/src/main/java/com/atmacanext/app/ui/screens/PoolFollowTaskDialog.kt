package com.atmacanext.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.SharedFollowPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.ScheduledTask
import com.atmacanext.app.domain.model.TaskType
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun PoolFollowTaskDialog(accounts: List<Account>, locked: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active = accounts.filter { it.active }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var count by rememberSaveable { mutableStateOf("10") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val limit = count.toIntOrNull()?.takeIf { it in 1..100 }
    val chosen = active.filter { it.id in selected }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Listeden takip et") },
        text = {
            Column {
                Text("Limit her seçili hesap için ayrı uygulanır.")
                OutlinedTextField(count, { count = it.filter(Char::isDigit).take(3) },
                    label = { Text("Hesap başına limit") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                TextButton(enabled = !saving && active.isNotEmpty(), onClick = {
                    selected = if (chosen.size == active.size) arrayListOf() else ArrayList(active.map { it.id })
                }) { Text(if (chosen.size == active.size) "Seçimi temizle" else "Tümünü seç") }
                LazyColumn(Modifier.heightIn(max = 260.dp)) {
                    items(active, key = { it.id }) { account ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(account.id in selected, enabled = !saving, onCheckedChange = { checked ->
                                selected = ArrayList(if (checked) selected + account.id else selected - account.id)
                            })
                            Text(account.username)
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(enabled = !locked && !saving && chosen.isNotEmpty() && limit != null, onClick = {
                val requested = limit ?: return@Button
                saving = true
                scope.launch {
                    try {
                        val pool = withContext(Dispatchers.IO) { SharedFollowPool.read(context) }
                        val own = accounts.mapNotNull { SharedFollowPool.handle(it.username) }.toSet()
                        val daily = AppServices.settings.settings.first().dailyFollowLimitPerAccount
                        val repo = AppServices.repository
                        val batch = UUID.randomUUID()
                        val tasks = mutableListOf<ScheduledTask>()
                        for (account in chosen) {
                            val actor = SharedFollowPool.handle(account.username) ?: continue
                            val used = repo.getTodayVerifiedUsage(account.id, TaskType.FOLLOW) +
                                repo.getTodayVerifiedUsage(account.id, TaskType.VERIFIED_FOLLOW)
                            val allowed = minOf(requested, (daily - used).coerceAtLeast(0))
                            val candidates = pool.asSequence().filter { it.handle !in own && actor !in it.reviewedBy }
                                .take(allowed)
                            for (candidate in candidates) tasks.add(ScheduledTask(
                                id = UUID.randomUUID().toString(), accountId = account.id, username = account.username,
                                time = "group:$batch:FOLLOW", type = TaskType.FOLLOW, limit = 1,
                                targetUrl = "https://x.com/${candidate.handle}", contentPrompt = "atmaca-pool-follow:${candidate.handle}",
                            ))
                        }
                        if (tasks.isEmpty()) error = "Uygun havuz adayı veya günlük takip hakkı bulunamadı."
                        else {
                            repo.upsertTasks(tasks)
                            AppServices.orchestrator.startSelection(tasks)
                            onDismiss()
                        }
                    } catch (cancelled: CancellationException) { throw cancelled }
                    catch (_: Exception) { error = "Havuz görevi oluşturulamadı." }
                    finally { saving = false }
                }
            }) { Text(if (saving) "Hazırlanıyor…" else "Görevi başlat") }
        },
        dismissButton = { TextButton(enabled = !saving, onClick = onDismiss) { Text("Vazgeç") } },
    )
}
