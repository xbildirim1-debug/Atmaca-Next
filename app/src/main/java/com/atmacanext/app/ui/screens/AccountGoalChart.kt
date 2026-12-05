package com.atmacanext.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.atmacanext.app.data.settings.*
import com.atmacanext.app.domain.model.Account
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.ui.Alignment
import com.atmacanext.app.ui.theme.Success
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay

@Composable
internal fun currentGoalDay(): LocalDate {
    val today by produceState(LocalDate.now()) {
        while (true) {
            value = LocalDate.now()
            val tomorrow = value.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            delay((tomorrow - System.currentTimeMillis()).coerceAtLeast(1_000))
        }
    }
    return today
}

@Composable
internal fun GoalCheck(description: String) {
    Icon(Icons.Filled.CheckCircle, description, modifier = Modifier.size(20.dp), tint = Success)
}

@Composable
internal fun AccountGoalChart(accounts: List<Account>, today: LocalDate, goalRevision: Int,
                             byAccount: Map<String, Map<GoalPeriod, GoalProgress>>) {
    val context = LocalContext.current
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Hesap hedefleri", style = MaterialTheme.typography.titleLarge)
            AccountChoice(accounts) { account ->
                val targets = remember(account.id, goalRevision) {
                    GoalMetric.entries.associateWith { AccountGoals.read(context, account.id, it) }
                        .filterValues { it != GoalTargets() }
                }
                if (targets.isEmpty()) Text("Bu hesap için Ayarlar’dan hedef belirleyebilirsin.")
                else {
                    val progress = byAccount[account.username].orEmpty()
                    targets.forEach { (metric, settings) ->
                        Text(metric.title, style = MaterialTheme.typography.titleMedium)
                        GoalPeriod.entries.forEach { period ->
                            val target = settings.target(period, today)
                            if (target > 0) {
                                val reading = progress[period]
                                val measured = if (metric == GoalMetric.FOLLOWERS) reading?.followers else reading?.tweets
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${period.title}    ${measured?.let(::grouped) ?: "—"} / ${grouped(target)}")
                                    if (goalReached(measured, target)) GoalCheck("${period.title} hedef tamamlandı")
                                }
                                LinearProgressIndicator(progress = { ((measured ?: 0L).toDouble() / target).coerceIn(0.0, 1.0).toFloat() },
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                        if (metric == GoalMetric.FOLLOWERS && progress.values.any { it.followers == null }) {
                            Text("Net kazanım için iki takipçi ölçümü gerekir.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
