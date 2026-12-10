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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.shape.RoundedCornerShape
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
    var accountId by rememberSaveable { mutableStateOf(context.getSharedPreferences("x_list_settings", 0).getString("owner_account", null)) }
    val account = accounts.firstOrNull { it.id == accountId } ?: accounts.firstOrNull { it.isCurrent } ?: accounts.firstOrNull()
    val actor = account?.username?.let(SharedFollowPool::handle)
    var filesMenu by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var confirmedCount by remember { mutableStateOf(0) }
    val transfer by XListTransfer.state.collectAsStateWithLifecycle()
    val listPrefs = remember { context.getSharedPreferences("x_list_settings", 0) }
    var listName by rememberSaveable { mutableStateOf(listPrefs.getString("title", "").orEmpty()) }
    var listUrl by rememberSaveable { mutableStateOf(listPrefs.getString("url", "").orEmpty()) }
    var transferAccountsMenu by remember { mutableStateOf(false) }
    var showTransfer by rememberSaveable { mutableStateOf(false) }
    val listId = remember(listUrl) {
        Regex("""https?://(?:www\.)?(?:x\.com|twitter\.com)/i/lists/([0-9]{1,24})(?:[/?#].*)?""")
            .matchEntire(listUrl.trim())?.groupValues?.get(1)
    }
    val scan by AccountSyncController.state.collectAsStateWithLifecycle()
    val followerScan = scan.mode == AccountSyncController.Mode.FOLLOWER_POOL
    var showScan by rememberSaveable { mutableStateOf(false) }
    var includeVisibleFollowers by rememberSaveable { mutableStateOf(false) }
    var resetCheckpoint by rememberSaveable { mutableStateOf(false) }
    var lastOperationWasScan by rememberSaveable { mutableStateOf(false) }
    var selectedScanIds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val scanAccounts = accounts.filter { it.active }
    val selectedAccounts = scanAccounts.filter { it.id in selectedScanIds }

    LaunchedEffect(scan.active, transfer.active) {
        if (!scan.active && !transfer.active) {
            try {
                val snapshot = withContext(Dispatchers.IO) {
                    SharedFollowPool.read(context) to SharedFollowPool.verifiedTransfers(context).size
                }
                rows = snapshot.first
                confirmedCount = snapshot.second
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { message = error.localizedMessage ?: "Havuz okunamadı." }
            finally { busy = false }
        }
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
                    val receipt = SharedFollowPool.merge(context, inputs, recheckOldTransfers = true)
                    receipt to SharedFollowPool.read(context)
                }
                rows = updated
                message = "${result.added} aday aktarım için hazır · ${result.duplicates} tekrar · ${result.invalid} geçersiz"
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

    var saveVerifiedTxt by rememberSaveable { mutableStateOf(false) }
    fun textExport(verified: Boolean): ByteArray {
        val names = if (verified) SharedFollowPool.verifiedTransfers(context).sorted()
            else SharedFollowPool.read(context).map { it.handle }
        require(names.isNotEmpty()) {
            if (verified) "Henüz doğrulanmış üyelik yok." else "Havuzda indirilecek aday yok."
        }
        return names.joinToString("\n", postfix = "\n") { "@$it" }.encodeToByteArray()
    }

    val txtFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val verified = saveVerifiedTxt
            try {
                withContext(Dispatchers.IO) {
                    val data = textExport(verified)
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(data) }
                }
                message = "TXT dosyası kaydedildi."
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { message = error.localizedMessage ?: "TXT dosyası kaydedilemedi." }
            finally { busy = false }
        }
    }

    fun downloadTxt(verified: Boolean = false) {
        if ((verified && confirmedCount == 0) || (!verified && rows.isEmpty())) {
            message = if (verified) "Henüz doğrulanmış üyelik yok." else "Havuzda indirilecek aday yok."
            return
        }
        saveVerifiedTxt = verified
        val prefix = if (verified) "Atmaca-Dogrulanan-Liste-Uyeleri" else "Atmaca-Takip-Havuzu"
        if (Build.VERSION.SDK_INT < 29) {
            txtFile.launch("$prefix.txt")
            return
        }
        busy = true
        scope.launch {
            try {
                val name = withContext(Dispatchers.IO) {
                    val data = textExport(verified)
                    val fileName = "$prefix-${System.currentTimeMillis()}.txt"
                    val resolver = context.contentResolver
                    val uri = requireNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }))
                    try {
                        requireNotNull(resolver.openOutputStream(uri, "w")).use { it.write(data) }
                        check(resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) == 1)
                    } catch (error: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw error
                    }
                    fileName
                }
                message = "İndirilenler / $name"
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (_: Exception) {
                message = "İndirilenler’e yazılamadı. Kaydetme konumunu seçebilirsin."
                txtFile.launch("$prefix.txt")
            } finally { busy = false }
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

    fun deleteCandidate(candidate: FollowCandidate) {
        busy = true
        scope.launch {
            try {
                rows = withContext(Dispatchers.IO) {
                    SharedFollowPool.deleteCandidate(context, candidate.handle)
                }
                message = "@${candidate.handle} havuzdan silindi."
            } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
            catch (error: Exception) { message = error.localizedMessage ?: "Aday havuzdan silinemedi." }
            finally { busy = false }
        }
    }

    val own = remember(accounts) { accounts.mapNotNull { SharedFollowPool.handle(it.username) }.toSet() }
    val pending = remember(rows, own) { rows.filterNot { it.handle in own } }
    val candidates = remember(pending, query) {
        val term = query.trim().removePrefix("@")
        pending.filter { it.handle.contains(term, ignoreCase = true) }
    }
    if (showScan) {
        AlertDialog(
            onDismissRequest = { showScan = false },
            title = { Text("Takipçileri tara") },
            text = {
                Column {
                    Text("Normal tarama, başlangıç noktası kaydedildikten sonra yeni takipçileri ekler.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeVisibleFollowers, enabled = !resetCheckpoint,
                            onCheckedChange = { includeVisibleFollowers = it })
                        Text("İlk ekrandaki takipçileri havuza ekle")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = resetCheckpoint, onCheckedChange = {
                            resetCheckpoint = it
                            if (it) includeVisibleFollowers = false
                        })
                        Text("Başlangıç noktasını sıfırla")
                    }
                    if (resetCheckpoint) Text("Seçili hesaplar için bugünkü takipçi listesi ve sayısı kaydedilir. Havuzdaki adaylar korunur.")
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
                    if (AccountSyncController.scanFollowers(selectedAccounts, includeVisibleFollowers, resetCheckpoint)) {
                        message = ""
                        lastOperationWasScan = true
                        resetCheckpoint = false
                        showScan = false
                    }
                    else message = "Tarama için ekran okuma bağlantısı açık ve görev kuyruğu boş olmalı."
                }) { Text(if (resetCheckpoint) "Yeni nokta kaydet" else "Taramayı başlat") }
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
                    Box {
                        OutlinedButton(onClick = { transferAccountsMenu = true }) {
                            Text(account?.username?.let { "Yetkili hesap · $it" } ?: "Yetkili hesap seç")
                        }
                        DropdownMenu(expanded = transferAccountsMenu, onDismissRequest = { transferAccountsMenu = false }) {
                            accounts.forEach { item ->
                                DropdownMenuItem(text = { Text(item.username) }, onClick = {
                                    accountId = item.id
                                    transferAccountsMenu = false
                                })
                            }
                        }
                    }
                    OutlinedTextField(listName, { listName = it }, label = { Text("Liste adı") }, singleLine = true)
                    OutlinedTextField(listUrl, { listUrl = it }, label = { Text("X liste bağlantısı") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(enabled = actor != null && listId != null && listName.isNotBlank() && !transfer.active && !scan.active,
                    onClick = {
                        val owner = actor ?: return@TextButton
                        val id = listId ?: return@TextButton
                        listPrefs.edit().putString("owner_account", accountId ?: account?.id).putString("title", listName.trim()).putString("url", listUrl.trim()).apply()
                        if (XListTransfer.start(owner, listName.trim(), id, pending.map { it.handle })) {
                            message = ""
                            lastOperationWasScan = false
                            showTransfer = false
                        }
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
                }
                Box {
                    IconButton(onClick = { filesMenu = true }) { Icon(Icons.Filled.MoreVert, "Dosya işlemleri") }
                    DropdownMenu(expanded = filesMenu, onDismissRequest = { filesMenu = false }) {
                        DropdownMenuItem(text = { Text("Aday dosyası ekle") }, enabled = !busy && !scan.active && !transfer.active, onClick = {
                            filesMenu = false
                            importFile.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream"))
                        })
                        DropdownMenuItem(text = { Text("Doğrulananları indir") },
                            enabled = !busy && !transfer.active, onClick = {
                                filesMenu = false
                                downloadTxt(verified = true)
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
        item(key = "pool-overview") {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(pending.size.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text("Bekleyen aday", style = MaterialTheme.typography.labelMedium)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(confirmedCount.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary)
                            Text("Üyeliği doğrulanan", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    HorizontalDivider()
                    if (listName.isNotBlank()) {
                        Text(listName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = actor != null && !busy && !scan.active && !transfer.active && pending.isNotEmpty(),
                        onClick = { showTransfer = true },
                    ) { Text("X listesine aktar") }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        enabled = scanAccounts.isNotEmpty() && !busy && !scan.active && !transfer.active,
                        onClick = {
                            if (selectedAccounts.isEmpty()) selectedScanIds = ArrayList(listOfNotNull(account?.id))
                            showScan = true
                        },
                    ) { Text("Takipçileri tara") }
                }
            }
        }
        if (transfer.message.isNotBlank() || followerScan || message.isNotBlank()) item(key = "pool-status") {
            val status = when {
                transfer.active -> transfer.message
                followerScan && scan.active -> scan.message
                message.isNotBlank() -> message
                followerScan && lastOperationWasScan -> scan.message
                transfer.message.isNotBlank() -> transfer.message
                else -> scan.message
            }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    if (transfer.active) TextButton(onClick = XListTransfer::stop) { Text("Aktarımı durdur") }
                    if (followerScan && scan.active)
                        TextButton(onClick = AccountSyncController::cancel) { Text("Taramayı durdur") }
                    if (followerScan && !scan.active && status == scan.message)
                        scan.followerResults.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        item(key = "pool-candidates") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bekleyen adaylar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (pending.isNotEmpty()) OutlinedTextField(
                    query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Kullanıcı adı ara") }, leadingIcon = { Icon(Icons.Filled.Search, null) },
                    shape = RoundedCornerShape(14.dp),
                )
            }
        }
        if (candidates.isEmpty() && !busy) item {
            Text(if (pending.isEmpty()) "Havuzda bekleyen aday yok." else "Aramaya uyan aday yok.",
                style = MaterialTheme.typography.bodyMedium)
        }
        items(candidates, key = { it.handle }) { candidate ->
            var actions by remember { mutableStateOf(false) }
            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Person, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f).padding(vertical = 5.dp)) {
                        Text("@${candidate.handle}", style = MaterialTheme.typography.titleSmall)
                        if (candidate.followsAccounts.isNotEmpty()) Text(
                            candidate.followsAccounts.sorted().joinToString { "@$it" },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (candidate.returnsTo.isNotEmpty()) Text(
                            "Geri takip: " + candidate.returnsTo.sorted().joinToString { "@$it" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Box {
                        IconButton(onClick = { actions = true }, enabled = !busy && !scan.active && !transfer.active) {
                            Icon(Icons.Filled.MoreVert, "Aday işlemleri")
                        }
                        DropdownMenu(expanded = actions, onDismissRequest = { actions = false }) {
                            DropdownMenuItem(text = { Text("İşlendi") }, enabled = actor != null && actor !in candidate.reviewedBy,
                                onClick = { actions = false; mark(candidate, false) })
                            DropdownMenuItem(text = { Text("Geri takip etti") }, enabled = actor != null && actor !in candidate.returnsTo,
                                onClick = { actions = false; mark(candidate, true) })
                            DropdownMenuItem(text = { Text("Sil", color = MaterialTheme.colorScheme.error) },
                                onClick = { actions = false; deleteCandidate(candidate) })
                        }
                    }
                }
            }
        }
    }
}
