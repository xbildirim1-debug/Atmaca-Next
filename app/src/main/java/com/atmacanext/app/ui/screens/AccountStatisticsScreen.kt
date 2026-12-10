package com.atmacanext.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.atmacanext.app.ui.theme.ErrorRed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atmacanext.app.core.AppServices
import com.atmacanext.app.data.settings.ActivityStats
import com.atmacanext.app.data.settings.followReturnRate
import com.atmacanext.app.data.settings.GoalPeriod
import com.atmacanext.app.data.settings.GoalProgress
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.ui.theme.CardBackground
import com.atmacanext.app.ui.theme.Success
import com.atmacanext.app.ui.theme.TextSecondary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun AccountStatisticsScreen(
    account: Account,
    modifier: Modifier = Modifier,
    onBack: () -> Unit,
    avatar: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val day = currentGoalDay()
    val revision by ActivityStats.revision.collectAsStateWithLifecycle()
    val progress by produceState<Map<GoalPeriod, GoalProgress>>(emptyMap(), account.username, revision, day) {
        value = withContext(Dispatchers.IO) {
            ActivityStats.goalProgress(context, listOf(account.username), day)[account.username].orEmpty()
        }
    }
    val historySource = remember(account.username) { AppServices.repository.accountCompletions(account.username) }
    val history by historySource.collectAsStateWithLifecycle(initialValue = null)
    val tasks by AppServices.repository.tasks.collectAsStateWithLifecycle(initialValue = emptyList())
    val followCounts by produceState<Map<GoalPeriod, Long>?>(null, account.id, revision, day, tasks) {
        value = withContext(Dispatchers.IO) { AppServices.repository.followCountsByPeriod(day)[account.id].orEmpty() }
    }
    val titles = remember(account.id, tasks) {
        tasks.filter { it.accountId == account.id }.associate { it.id to it.type.title }
    }
    var period by rememberSaveable(account.id) { mutableStateOf(GoalPeriod.WEEK) }
    val totals = progress[period]
    val dates = remember {
        DateTimeFormatter.ofPattern("d MMM yyyy • HH:mm", Locale.forLanguageTag("tr-TR")).withZone(ZoneId.systemDefault())
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Hesaplara dön") }
            Text("Hesap istatistikleri", style = MaterialTheme.typography.titleLarge)
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Surface(color = CardBackground, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            avatar()
                            Column(Modifier.weight(1f)) {
                                val displayName = account.displayName.takeIf { it.isNotBlank() && it != account.username }
                                if (displayName != null) Text(displayName, style = MaterialTheme.typography.titleMedium)
                                Text(account.username, color = if (displayName == null) MaterialTheme.colorScheme.onSurface else TextSecondary)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            AccountStat("Takipçi", account.followers.ifBlank { "—" }, Modifier.weight(1f))
                            AccountStat("Takip edilen", account.following.ifBlank { "—" }, Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Text("Hesap hareketi", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalPeriod.entries.forEach { option ->
                        FilterChip(selected = option == period, onClick = { period = option }, label = { Text(option.title) })
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val net = totals?.followers
                    val movement = totals?.movement
                    val netLabel = net?.let { if (it > 0) "+${grouped(it)}" else grouped(it) }
                    AccountStat("Net takipçi değişimi", netLabel ?: "—", Modifier.fillMaxWidth(),
                        accent = when {
                            net == null || net == 0L -> MaterialTheme.colorScheme.onSurface
                            net > 0L -> Success
                            else -> ErrorRed
                        })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountStat("Ölçülen artış", movement?.increases?.let(::grouped) ?: "—",
                            Modifier.weight(1f), Success, Icons.Default.TrendingUp)
                        AccountStat("Ölçülen azalış", movement?.decreases?.let(::grouped) ?: "—",
                            Modifier.weight(1f), ErrorRed, Icons.Default.TrendingDown)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        AccountStat("Atmaca ile atılan tweet", totals?.tweets?.let(::grouped) ?: "—", Modifier.weight(1f))
                        AccountStat("Atmaca ile atılan yorum", totals?.comments?.let(::grouped) ?: "—", Modifier.weight(1f))
                    }
                    Text(
                        if (movement == null) "Takipçi hareketi için iki farklı zamanda tarama kaydı gerekir."
                        else "${movement.comparisons} tarama karşılaştırması. Taramalar arasında birbirini dengeleyen hareketler görünmez.",
                        style = MaterialTheme.typography.bodySmall, color = TextSecondary,
                    )
                }
            }
            item {
                val follows = followCounts?.get(period) ?: 0L
                Text("Takip ve takipçi kazanımı", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccountStat("Atmaca ile yapılan takip", if (followCounts == null) "—" else grouped(follows), Modifier.weight(1f))
                    AccountStat("Takip edilen net değişim", totals?.followingChange?.let(::grouped) ?: "—", Modifier.weight(1f))
                }
                AccountStat("Net kazanım / yapılan takip", followReturnRate(totals?.followers, follows), Modifier.fillMaxWidth())
                Text("Oran tüm net takipçi değişimini içerir. Dönem, yukarıdaki seçime göre hesaplanır.",
                    style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            item {
                Text("Tamamlanan görevler", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                if (history?.isEmpty() == true) {
                    Text("Bu hesap için kayıtlı tamamlanmış görev yok.", color = TextSecondary)
                }
            }
            items(history.orEmpty(), key = { it.id }) { entry ->
                Surface(color = CardBackground, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.CheckCircle, "Tamamlandı", tint = Success)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(titles[entry.taskId] ?: "Tamamlanan görev", fontWeight = FontWeight.SemiBold)
                            Text(entry.message, style = MaterialTheme.typography.bodyMedium)
                            Text(dates.format(Instant.ofEpochMilli(entry.timestamp)), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountStat(
    label: String,
    value: String,
    modifier: Modifier,
    accent: Color = MaterialTheme.colorScheme.onSurface,
    icon: ImageVector? = null,
) {
    Surface(modifier, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                Text(value, color = accent, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
