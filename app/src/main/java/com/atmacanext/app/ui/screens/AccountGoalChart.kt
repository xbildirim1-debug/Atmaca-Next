package com.atmacanext.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.atmacanext.app.data.settings.*
import com.atmacanext.app.domain.model.Account
import java.text.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun AccountGoalChart(accounts: List<Account>) {
    val context = LocalContext.current
    val analyticsRevision by AccountAnalytics.revision.collectAsStateWithLifecycle()
    val goalRevision by AccountGoals.revision.collectAsStateWithLifecycle()
    val activityRevision by ActivityStats.revision.collectAsStateWithLifecycle()
    val today by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            val tomorrow = value.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((tomorrow - System.currentTimeMillis()).coerceAtLeast(1_000))
        }
    }
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Hesap istatistikleri ve hedefler", style = MaterialTheme.typography.titleLarge)
            AccountChoice(accounts) { account ->
                val snapshot = remember(account.username, analyticsRevision) { AccountAnalytics.read(context, account.username) }
                Text("Son 3 ay · X analizleri", style = MaterialTheme.typography.titleMedium)
                Text("Görüntülenme  ${snapshot.views ?: "—"}     Etkileşim oranı  ${snapshot.rate ?: "—"}")
                val stamp = remember(snapshot) {
                    fun format(time: Long) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(time))
                    when {
                        snapshot.attempted == 0L -> "Hesap taraması bekleniyor."
                        snapshot.sampled == 0L -> "Son taramada X analizleri okunamadı · ${format(snapshot.attempted)}"
                        snapshot.sampled < snapshot.attempted -> "Son ölçüm ${format(snapshot.sampled)} · Son taramada güncellenemedi."
                        else -> "Son ölçüm ${format(snapshot.sampled)}"
                    }
                }
                Text(stamp, style = MaterialTheme.typography.bodySmall)
                val targets = remember(account.id, goalRevision) {
                    GoalMetric.entries.associateWith { AccountGoals.read(context, account.id, it) }
                        .filterValues { it != GoalTargets() }
                }
                if (targets.isEmpty()) Text("Bu hesap için Ayarlar’dan hedef belirleyebilirsin.")
                else {
                    val progress by produceState<Map<GoalPeriod, Pair<Long?, Long>>>(emptyMap(), account.id, activityRevision, today) {
                        value = withContext(Dispatchers.IO) { ActivityStats.goalProgress(context, account.username, today) }
                    }
                    targets.forEach { (metric, settings) ->
                        Text(metric.title, style = MaterialTheme.typography.titleMedium)
                        GoalPeriod.entries.forEach { period ->
                            val target = settings.target(period, today)
                            if (target > 0) {
                                val pair = progress[period]
                                val measured = if (metric == GoalMetric.FOLLOWERS) pair?.first else pair?.second
                                Text("${period.title}    ${measured ?: "—"} / $target")
                                LinearProgressIndicator(progress = { ((measured ?: 0L).toDouble() / target).coerceIn(0.0, 1.0).toFloat() },
                                    modifier = Modifier.fillMaxWidth())
                                if (measured == null && pair != null) Text("Karşılaştırma için takipçi ölçümü bekleniyor.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
