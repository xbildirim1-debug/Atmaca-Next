package com.atmacanext.app.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.saveable.rememberSaveable
import com.atmacanext.app.domain.model.Account
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atmacanext.app.automation.AutomationController
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import androidx.compose.ui.platform.LocalContext
import com.atmacanext.app.data.settings.AppSettings
import com.atmacanext.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun PilotPhoto(path: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, size)
                var sample = 1
                while (maxOf(size.outWidth, size.outHeight) / sample > 480) sample *= 2
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it, "Eklenen resim", modifier.heightIn(max = 260.dp), contentScale = ContentScale.Fit) }
}

@Composable
fun PilotScreen(modifier: Modifier = Modifier) {
    val accounts by AppServices.repository.accounts.collectAsStateWithLifecycle(initialValue = emptyList())
    Column(modifier.fillMaxSize()) {
        AccountChoice(accounts) { account ->
            val pilot = AppServices.pilotFor(androidx.compose.ui.platform.LocalContext.current, account.id)
            PilotAccountPane(pilot, account, accounts, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PilotAccountPane(pilot: com.atmacanext.app.ai.PilotChatCoordinator, account: Account, accounts: List<Account>, modifier: Modifier) {
    val context = LocalContext.current
    val selectedId = account.id
    val revision by ContentPoolStore.revision.collectAsStateWithLifecycle()
    val poolCount = remember(selectedId, revision) { TweetTextPool.count(context, selectedId) }
    val runtime by AutomationController.state.collectAsStateWithLifecycle()
    val chat by pilot.state.collectAsStateWithLifecycle()
    val settings by AppServices.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    var draft by remember { mutableStateOf("") }
    val list = rememberLazyListState()
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let(pilot::attachImage)
    }
    LaunchedEffect(chat.lines.size) { if (chat.lines.isNotEmpty()) list.animateScrollToItem(chat.lines.lastIndex) }
    Column(modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
        var openPools by rememberSaveable { mutableStateOf(false) }
        var openCategories by rememberSaveable { mutableStateOf(false) }
        val batch by pilot.conceptBatch.collectAsStateWithLifecycle()
        val conceptRevision by TweetTextPool.revision.collectAsStateWithLifecycle()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Pilot", fontWeight = FontWeight.Bold, fontSize = 22.sp)
            AccountConceptButton(account, pilot, enabled = batch?.active != true)
            TextButton(onClick = { openPools = true }, enabled = batch?.active != true && !chat.reviewingConcept && chat.generation?.active != true) { Text("Havuza tweet hazırla") }
        }
        TextButton(onClick = { openCategories = true }) { Text("Tüm hesapların kategorileri") }
        if (openCategories) {
            AlertDialog(
                onDismissRequest = { openCategories = false },
                title = { Text("Hesap kategorileri") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Gemini her hesabı kayıtlı biyografisi ve kendi gönderileriyle ayrı inceler. Elle kaydettiğin konseptler korunur.")
                        batch?.let { result ->
                            Text(result.message)
                            if (result.active) {
                                LinearProgressIndicator(progress = { result.saved.toFloat() / result.total }, modifier = Modifier.fillMaxWidth())
                                TextButton(onClick = pilot::stopConceptBatch) { Text("Analizi durdur") }
                            }
                        }
                        accounts.forEach { owner ->
                            val category = remember(owner.id, conceptRevision) { TweetTextPool.category(context, owner.id) }
                            val concept = remember(owner.id, conceptRevision) { TweetTextPool.activeConcept(context, owner.id) }
                            HorizontalDivider()
                            Text(owner.username, fontWeight = FontWeight.SemiBold)
                            Text(category.ifBlank { "Kategori belirlenmedi" }, color = TextSecondary)
                            if (concept.isNotBlank()) Text(concept, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    Button(enabled = batch?.active != true && accounts.isNotEmpty() && chat.generation?.active != true && !chat.reviewingConcept,
                        onClick = { pilot.reassessAllConcepts(accounts) }) { Text("Tüm hesapları analiz et") }
                },
                dismissButton = { TextButton(onClick = { openCategories = false }) { Text("Kapat") } },
            )
        }
        if (openPools) PilotPoolDialog(accounts, selectedId, { openPools = false }) { ids, count ->
            pilot.generateTweets("", count, ids)
        }
        Text(if (settings.pilotEnabled) "Görev denetimi açık" else "Hızlı görev denetimi kapalı", color = TextSecondary, fontSize = 12.sp)
        Text("${runtime.status} · Tweet: $poolCount", color = TextSecondary, fontSize = 12.sp)
        chat.generation?.let { job ->
            Text("Toplam ${job.saved}/${job.requested} havuz kaydı eklendi", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            if (job.active && job.owner.isNotBlank()) Text("${job.owner} · ${job.ownerSaved}/${job.perAccount}", fontSize = 12.sp)
            if (job.active) {
                LinearProgressIndicator(progress = { job.saved.toFloat() / job.requested.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { pilot.stopGeneration() }) { Text("Üretimi durdur") }
            }
        }
        LazyColumn(Modifier.weight(1f).padding(vertical = 8.dp), state = list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(chat.lines) { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start) {
                    val colors = PilotBubbleColors.current(line.mine)
                    Surface(color = colors.first, contentColor = colors.second,
                        border = BorderStroke(1.dp, if (line.mine) AtmacaBlue else Divider),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp,
                            bottomStart = if (line.mine) 18.dp else 4.dp, bottomEnd = if (line.mine) 4.dp else 18.dp),
                        modifier = Modifier.fillMaxWidth(.9f).widthIn(max = 560.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(if (line.mine) "Sen" else "Pilot", color = colors.second.copy(alpha = .8f),
                                fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                            line.imagePath?.let { PilotPhoto(it, Modifier.fillMaxWidth().padding(vertical = 6.dp)) }
                            SelectionContainer { Text(line.text, color = colors.second, fontSize = 14.sp) }
                        }
                    }
                }
            }
        }
        if (chat.chatting) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pilot düşünüyor…", color = TextSecondary, fontSize = 12.sp)
            }
        }
        if (chat.imageLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
        chat.pendingImage?.let { selected ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                PilotPhoto(selected.path, Modifier.height(96.dp).weight(1f))
                IconButton(onClick = { pilot.clearImage() }) { Icon(Icons.Filled.Close, "Resmi kaldır") }
            }
        }
        Row(verticalAlignment = Alignment.Bottom) {
            IconButton(onClick = { photoPicker.launch("image/*") }, enabled = !chat.imageLoading) {
                Icon(Icons.Filled.Add, "Resim ekle", tint = AtmacaBlue)
            }
            OutlinedTextField(value = draft, onValueChange = { draft = it.take(4_000) },
                modifier = Modifier.weight(1f), minLines = 1, maxLines = 5)
            IconButton(enabled = !chat.imageLoading && (draft.isNotBlank() || chat.pendingImage != null), onClick = {
                val text = draft; draft = ""; pilot.send(text)
            }) { Icon(Icons.Filled.Send, "Gönder", tint = AtmacaBlue) }
        }
    }
}

@Composable
private fun PilotPoolDialog(accounts: List<Account>, selectedId: String, close: () -> Unit,
                            start: (Set<String>, Int) -> Unit) {
    var ids by rememberSaveable(selectedId) { mutableStateOf(listOf(selectedId)) }
    var amount by rememberSaveable { mutableStateOf("10") }
    var error by remember { mutableStateOf("") }
    val count = amount.toIntOrNull()
    AlertDialog(onDismissRequest = close, title = { Text("Havuza tweet hazırla") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Her hesabın kayıtlı konsepti kullanılır. İlk üretimde Gemini eksik yayın bilgilerini belirler. Haber hesaplarının havuzuna önemli tarihsel olayları anlatan tweetler hazırlanır.")
            OutlinedTextField(amount, { if (it.all(Char::isDigit)) amount = it },
                label = { Text("Hesap başına tweet (1–1000)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            accounts.forEach { account ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = account.id in ids, onCheckedChange = { checked ->
                        ids = if (checked) ids + account.id else ids - account.id
                    })
                    Text(account.username)
                }
            }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        Button(enabled = ids.isNotEmpty() && count != null && count in 1..1000, onClick = {
            try { start(ids.toSet(), requireNotNull(count)); close() }
            catch (e: IllegalStateException) { error = e.localizedMessage.orEmpty() }
            catch (e: IllegalArgumentException) { error = e.localizedMessage.orEmpty() }
        }) { Text("Üret ve kaydet") }
    }, dismissButton = { TextButton(onClick = close) { Text("Vazgeç") } })
}
