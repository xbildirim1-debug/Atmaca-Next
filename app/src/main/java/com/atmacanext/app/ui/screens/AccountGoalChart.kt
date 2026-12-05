package com.atmacanext.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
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
import com.atmacanext.app.ui.theme.*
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
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = accounts.firstOrNull { it.id == selectedId }
    var expanded by remember { mutableStateOf(false) }
    val settings = remember(accounts, goalRevision) {
        accounts.associate { account -> account.id to GoalMetric.entries.associateWith { AccountGoals.read(context, account.id, it) } }
    }
    val summaries = remember(selected?.id, settings, byAccount, today, accounts) {
        val scope = selected?.let(::listOf) ?: accounts
        GoalMetric.entries.associateWith { metric ->
            val readings = scope.map { AccountGoalReading(settings.getValue(it.id).getValue(metric), byAccount[it.username].orEmpty()) }
            GoalPeriod.entries.map { it to summarizeGoal(readings, metric, it, today) }.filter { it.second.target > 0 }
        }.filterValues { it.isNotEmpty() }
    }

    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = CardBackground) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Hesap hedefleri", color = TextPrimary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Box {
                Surface(onClick = { expanded = true }, shape = RoundedCornerShape(14.dp), color = AppBackground) {
                    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(if (selected == null) Icons.Filled.Groups else Icons.Filled.Person, null, Modifier.size(19.dp), tint = Teal)
                        Text(selected?.username ?: "Tüm hesaplar (${accounts.size})", modifier = Modifier.weight(1f, fill = false),
                            color = TextPrimary, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Icon(Icons.Filled.ExpandMore, "Hesap filtresi", Modifier.size(18.dp), tint = TextSecondary)
                    }
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("Tüm hesaplar (${accounts.size})") }, onClick = { selectedId = null; expanded = false })
                    accounts.forEach { account ->
                        DropdownMenuItem(text = { Text(account.username) }, onClick = { selectedId = account.id; expanded = false })
                    }
                }
            }
            if (summaries.isEmpty()) Text("Ayarlar’dan bir hesap hedefi belirleyebilirsin.", color = TextSecondary)
            summaries.forEach { (metric, periods) ->
                Text(metric.title, color = TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                periods.forEach { (period, summary) -> GoalPeriodRow(period, summary) }
                if (metric == GoalMetric.FOLLOWERS && periods.any { !it.second.completeReading })
                    Text("Net kazanım, iki hesap taraması arasındaki takipçi farkıdır.",
                        color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun GoalPeriodRow(period: GoalPeriod, goal: PeriodGoal) {
    val accent = if (goal.reached) Success else Teal
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(AppBackground)
        .padding(horizontal = 14.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(period.title, Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.SemiBold)
            if (goal.reached) GoalCheck("${period.title} hedef tamamlandı")
            goal.percent?.let { Text(if (goal.completeReading) "%$it" else "Ölçülen %$it", Modifier.padding(start = 6.dp), color = accent,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
        }
        val progress = if (goal.percent != null) Modifier.progressSemantics(goal.fraction) else Modifier
        Box(Modifier.fillMaxWidth().height(9.dp).then(progress).clip(RoundedCornerShape(50)).background(Divider)) {
            if (goal.fraction > 0f) Box(Modifier.fillMaxWidth(goal.fraction).fillMaxHeight()
                .clip(RoundedCornerShape(50)).background(accent))
        }
        if (goal.completeReading) {
            Text("${grouped(goal.measured)} / ${grouped(goal.target)}   ·   ${grouped(requireNotNull(goal.remaining))} kaldı",
                color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
        } else {
            Text("Hedef ${grouped(goal.target)}", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            val coverage = if (goal.measuredAccounts > 0)
                "${goal.measuredAccounts}/${goal.accounts} hesap ölçüldü · Net ${grouped(goal.measured)}"
            else "İlerleme için ölçüm bekleniyor"
            Text(coverage, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
