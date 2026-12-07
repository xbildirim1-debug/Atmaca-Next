package com.atmacanext.app.ui.screens

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atmacanext.app.automation.XListTransfer
import com.atmacanext.app.automation.AccountSyncController
import com.atmacanext.app.data.settings.FollowCandidate
import com.atmacanext.app.data.settings.SharedFollowPool
import com.atmacanext.app.domain.model.Account
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SharedFollowPoolScreen(accounts: List<Account>, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var rows by remember { mutableStateOf<List<FollowCandidate>>(emptyList()) }
    var accountId by rememberSaveable { mutableStateOf<String?>(null) }
    val account = accounts.firstOrNull { it.id == accountId } ?: accounts.firstOrNull { it.isCurrent } ?: accounts.firstOrNull()
    val actor = account?.username?.let(SharedFollowPool::handle)
    var filesMenu by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var onlyPending by rememberSaveable { mutableStateOf(true) }
    val transfer by XListTransfer.state.collectAsStateWithLifecycle()
    val listPrefs = remember { context.getSharedPreferences("x_list_settings", 0) }
    var listName by rememberSaveable { mutableStateOf(listPrefs.getString("title", "").orEmpty()) }
    var listUrl by rememberSaveable { mutableStateOf(listPrefs.getString("url", "").orEmpty()) }
    var showTransfer by rememberSaveable { mutableStateOf(false) }
    val listId = remember(listUrl) {
        Regex("""https?://(?:www\.)?(?:x\.com|twitter\.com)/i/lists/([0-9]{1,24})(?:[/?#].*)?""")
            .matchEntire(listUrl.trim())?.groupValues?.get(1)
    }
    val scan by AccountSyncController.state.collectAsStateWithLifecycle()
    val followerScan = scan.mode == AccountSyncController.Mode.FOLLOWER_POOL
    var showScan by rememberSaveable { mutableStateOf(false) }
    var selectedScanIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val scanAccounts = accounts.filter { it.active }
    val selectedAccounts = scanAccounts.filter { it.id in selectedScanIds }

    LaunchedEffect(scan.active, scan.followerResults) {
        if (followerScan && !scan.active) rows = withContext(Dispatchers.IO) { SharedFollowPool.read(context) }
    }
    LaunchedEffect(transfer.active, transfer.message) {
        if (!transfer.active && transfer.message.isNotBlank()) rows = withContext(Dispatchers.IO) { SharedFollowPool.read(context) }
    }

    LaunchedEffect(Unit) {
        try {
            rows = withContext(Dispatchers.IO) { SharedFollowPool.read(context) }
        } finally { busy = false }
    }

    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            busy = true
            try {
                val (result, updated) = withContext(Dispatchers.IO) {
                    val files = uris.distinct()
                    var totalBytes = 0
                    val inputs = files.map { uri ->
                        val bytes = requireNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            while (true) {
                                val count = stream.read(buffer)
                                if (count < 0) break
                                totalBytes += count
                                require(totalBytes <= 12_000_000) { "Seçilen dosyaların toplamı 12 MB sınırını aşıyor." }
                                output.write(buffer, 0, count)
                            }
                            output.toByteArray()
                        }
                        bytes.decodeToString(throwOnInvalidSequence = true).reader()
                    }
                    val receipt = SharedFollowPool.merge(context, inputs)
                    receipt to SharedFollowPool.read(context)
                }
                rows = updated
                message = "${uris.distinct().size} dosya birleşti · ${result.added} eklendi · ${result.duplicates} tekrar birleştirildi · ${result.invalid} geçersiz"
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { message = error.localizedMessage ?: "Dosya okunamadı." }
            finally { busy = false }
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
                        it.write(SharedFollowPool.csv(SharedFollowPool.read(context)).encodeToByteArray())
                    }
                }
                message = "Havuz CSV olarak kaydedildi."
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { message = error.localizedMessage ?: "Dosya kaydedilemedi." }
            finally { busy = false }
        }
    }

    val txtFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) {
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use {
                        it.write(SharedFollowPool.read(context).joinToString("\n") { row -> "@${row.handle}" }.encodeToByteArray())
                    }
                }
                message = "TXT dosyası kaydedildi."
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { message = "TXT dosyası kaydedilemedi." }
            finally { busy = false }
        }
    }

    fun downloadTxt() {
        if (Build.VERSION.SDK_INT < 29) {
            txtFile.launch("Atmaca-Takip-Havuzu.txt")
            return
        }
        busy = true
        scope.launch {
            try {
                val name = withContext(Dispatchers.IO) {
                    val fileName = "Atmaca-Takip-Havuzu-${System.currentTimeMillis()}.txt"
                    val resolver = context.contentResolver
                    val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }))
                    try {
                        requireNotNull(resolver.openOutputStream(uri, "w")).use {
                            it.write(SharedFollowPool.read(context).joinToString("\n") { row -> "@${row.handle}" }.encodeToByteArray())
                        }
                        check(resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1)
                    } catch (error: Exception) {
                        resolver.delete(uri, null, null)
                        throw error
                    }
                    fileName
                }
                message = "İndirilenler / $name"
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) { message = "İndirilenler’e yazılamadı. Dosya konumunu seçebilirsin."; txtFile.launch("Atmaca-Takip-Havuzu.txt") }
            finally { busy = false }
        }
    }

    fun mark(row: FollowCandidate, returned: Boolean) {
        val owner = actor ?: return
        busy = true
        scope.launch {
            try {
                rows = withContext(Dispatchers.IO) {
                    SharedFollowPool.mark(context, row.handle, owner, returned)
                    SharedFollowPool.read(context)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { message = error.localizedMessage ?: "Kayıt güncellenemedi." }
            finally { busy = false }
        }
    }

    val own = remember(accounts) { accounts.mapNotNull { SharedFollowPool.handle(it.username) }.toSet() }
    val candidates = remember(rows, actor, own, onlyPending) {
        rows.filter { !onlyPending || (it.handle !in own && (actor == null || actor !in it.reviewedBy)) }
            .sortedWith(compareByDescending<FollowCandidate> { it.returnsTo.isNotEmpty() }.thenBy { it.handle })
    }
    if (showScan) {
        AlertDialog(
            onDismissRequest = { showScan = false },
            title = { Text("Takipçileri tara") },
            text = {
                Column {
                    Text("İlk tarama başlangıç noktası alır. Sonraki taramada görülen yeniler ortak havuza yazılır.")
                    TextButton(onClick = {
                        selectedScanIds = if (selectedAccounts.size == scanAccounts.size) arrayListOf()
                            else ArrayList(scanAccounts.map { it.id })
                    }) { Text(if (selectedAccounts.size == scanAccounts.size) "Seçimi temizle" else "Tümünü seç") }
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(scanAccounts, key = { it.id }) { source ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = source.id in selectedScanIds, onCheckedChange = { checked ->
                                    selectedScanIds = ArrayList(if (checked) selectedScanIds + source.id else selectedScanIds - source.id)
                                })
                                Text(source.username)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = selectedAccounts.isNotEmpty() && !scan.active && !transfer.active, onClick = {
                    if (AccountSyncController.scanFollowers(selectedAccounts)) showScan = false
                    else message = "Tarama için ekran okuma bağlantısı açık ve görev kuyruğu boş olmalı."
                }) { Text("Taramayı başlat") }
            },
            dismissButton = { TextButton(onClick = { showScan = false }) { Text("Vazgeç") } },
        )
    }
    if (showTransfer) {
        AlertDialog(
            onDismissRequest = { showTransfer = false },
            title = { Text("X listesine aktar") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("X’te ${account?.username.orEmpty()} liste sahibi açık olmalı. Benzersiz liste adını X’te göründüğü gibi yaz.")
                    OutlinedTextField(listName, { listName = it }, label = { Text("Liste adı") }, singleLine = true)
                    OutlinedTextField(listUrl, { listUrl = it }, label = { Text("X liste bağlantısı") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = actor != null && listId != null && listName.isNotBlank() && !transfer.active && !scan.active,
                    onClick = {
                        val owner = actor ?: return@TextButton
                        val id = listId ?: return@TextButton
                        listPrefs.edit().putString("title", listName.trim()).putString("url", listUrl.trim()).apply()
                        if (XListTransfer.start(owner, listName.trim(), id, rows.map { it.handle })) showTransfer = false
                        else {
                            showTransfer = false
                            message = "Aktarım için ekran okuma bağlantısı açık ve görev kuyruğu boş olmalı."
                        }
                    }) { Text("Aktar") }
            },
            dismissButton = { TextButton(onClick = { showTransfer = false }) { Text("Vazgeç") } },
        )
    }
    LazyColumn(
        modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "pool-header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ortak Havuz", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${rows.size} kayıt", style = MaterialTheme.typography.bodySmall)
                }
                Box {
                    IconButton(onClick = { filesMenu = true }) { Icon(Icons.Filled.MoreVert, "Dosya işlemleri") }
                    DropdownMenu(expanded = filesMenu, onDismissRequest = { filesMenu = false }) {
                        DropdownMenuItem(text = { Text("Dosya ekle") }, enabled = !busy && !scan.active, onClick = {
                            filesMenu = false
                            importFile.launch(arrayOf("text/*", "application/csv", "application/octet-stream"))
                        })
                        DropdownMenuItem(text = { Text("CSV kaydet") }, enabled = !busy && rows.isNotEmpty(), onClick = {
                            filesMenu = false
                            exportFile.launch("Atmaca-Takip-Havuzu.csv")
                        })
                        DropdownMenuItem(text = { Text("TXT indir") }, enabled = !busy && rows.isNotEmpty(), onClick = {
                            filesMenu = false
                            downloadTxt()
                        })
                    }
                }
            }
        }
        item(key = "pool-tools") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = scanAccounts.isNotEmpty() && !busy && !scan.active && !transfer.active,
                        onClick = {
                            if (selectedAccounts.isEmpty()) selectedScanIds = ArrayList(listOfNotNull(account?.id))
                            showScan = true
                        }) { Text("Takipçileri tara") }
                    if (followerScan && scan.active) TextButton(onClick = AccountSyncController::cancel) { Text("Durdur") }
                }
                if (followerScan) {
                    Text(scan.message, style = MaterialTheme.typography.bodySmall)
                    if (scan.skipped > 0) scan.followerResults.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
                Box {
                    OutlinedButton(enabled = accounts.isNotEmpty() && !transfer.active, onClick = { menu = true }) { Text(account?.username ?: "Liste sahibini seç") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        accounts.forEach { item ->
                            DropdownMenuItem(text = { Text(item.username) }, onClick = { accountId = item.id; menu = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = actor != null && !busy && !scan.active && !transfer.active && rows.any { it.handle != actor },
                        onClick = { showTransfer = true }) { Text("X listesine aktar") }
                    if (transfer.active) TextButton(onClick = XListTransfer::stop) { Text("Durdur") }
                }
                if (transfer.message.isNotBlank()) Text(transfer.message, style = MaterialTheme.typography.bodySmall)
                FilterChip(selected = onlyPending, onClick = { onlyPending = !onlyPending }, label = { Text("İşlenmeyenler") })
                Text("${candidates.size} aday", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (candidates.isEmpty() && !busy) item { Text("Görüntülenecek aday yok.") }
        items(candidates, key = { it.handle }) { candidate ->
            ElevatedCard {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Text("@${candidate.handle}", style = MaterialTheme.typography.titleMedium)
                    if (candidate.returnsTo.isNotEmpty()) Text("Bildirilen geri takip: " + candidate.returnsTo.sorted().joinToString { "@$it" })
                    if (candidate.followsAccounts.isNotEmpty()) {
                        Text("Yeni takip ettiği hesaplar: " + candidate.followsAccounts.sorted().joinToString { "@$it" })
                    }
                    Row {
                        TextButton(enabled = actor != null && actor !in candidate.reviewedBy && candidate.handle !in own && !busy && !scan.active && !transfer.active,
                            onClick = { mark(candidate, false) }) { Text("İşlendi") }
                        TextButton(enabled = actor != null && actor !in candidate.returnsTo && candidate.handle !in own && !busy && !scan.active && !transfer.active,
                            onClick = { mark(candidate, true) }) { Text("Geri takip etti") }
                    }
                }
            }
        }
    }
}
