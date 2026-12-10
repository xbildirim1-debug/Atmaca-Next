package com.atmacanext.app.data.settings

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class GoalMetric(val title: String) { FOLLOWERS("Net takipçi kazanımı"), TWEETS("Atmaca ile atılan tweet") }
enum class GoalPeriod(val title: String) { DAY("Günlük"), WEEK("Haftalık"), MONTH("Aylık");
    fun start(day: LocalDate): LocalDate = when (this) {
        DAY -> day
        WEEK -> day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        MONTH -> day.withDayOfMonth(1)
    }
}

data class FollowerMovement(val increases: Long, val decreases: Long, val comparisons: Int) {
    val net: Long get() = increases - decreases
}

data class GoalProgress(
    val followers: Long?,
    val tweets: Long,
    val movement: FollowerMovement? = null,
    val comments: Long = 0,
    val followingChange: Long? = null,
)

/** Ratio of measured net follower change to recorded follow operations in the same period. */
internal fun followReturnRate(netFollowers: Long?, follows: Long): String =
    if (netFollowers == null || follows <= 0) "—" else
        String.format(java.util.Locale.forLanguageTag("tr-TR"), "%%%.1f", 100.0 * netFollowers / follows)

data class GoalTargets(val daily: Int = 0, val weekly: Int = 0, val monthly: Int = 0) {
    fun target(period: GoalPeriod, day: LocalDate): Long = when (period) {
        GoalPeriod.DAY -> daily.toLong()
        GoalPeriod.WEEK -> weekly.takeIf { it > 0 }?.toLong() ?: daily * 7L
        GoalPeriod.MONTH -> monthly.takeIf { it > 0 }?.toLong() ?: daily.toLong() * day.lengthOfMonth()
    }
}

object AccountGoals {
    private const val FOLLOWER_DAILY = "followers.daily.auto"
    private const val DEFAULT_DAILY_FOLLOWERS = 300
    private val changes = MutableStateFlow(0)
    val revision = changes.asStateFlow()
    private fun prefs(context: Context, id: String) = context.getSharedPreferences("account_goals_$id", Context.MODE_PRIVATE)
    fun read(context: Context, id: String, metric: GoalMetric): GoalTargets {
        val p = prefs(context, id)
        if (metric == GoalMetric.FOLLOWERS) return GoalTargets(p.getInt(FOLLOWER_DAILY, DEFAULT_DAILY_FOLLOWERS))
        return GoalTargets(p.getInt("$metric.day", 0), p.getInt("$metric.week", 0), p.getInt("$metric.month", 0))
    }
    fun save(context: Context, id: String, metric: GoalMetric, targets: GoalTargets) {
        require(minOf(targets.daily, targets.weekly, targets.monthly) >= 0)
        val edit = prefs(context, id).edit()
        if (metric == GoalMetric.FOLLOWERS) edit.putInt(FOLLOWER_DAILY, targets.daily)
        else edit.putInt("$metric.day", targets.daily).putInt("$metric.week", targets.weekly)
            .putInt("$metric.month", targets.monthly)
        edit.apply()
        changes.update { it + 1 }
    }
}

internal fun goalReached(measured: Long?, target: Long): Boolean =
    target > 0 && measured != null && measured >= target

internal data class AccountGoalReading(val targets: GoalTargets, val progress: Map<GoalPeriod, GoalProgress>)

internal data class PeriodGoal(
    val target: Long, val measured: Long, val measuredAccounts: Int, val accounts: Int,
) {
    val completeReading get() = accounts > 0 && measuredAccounts == accounts
    val reached get() = completeReading && goalReached(measured, target)
    val remaining: Long? get() = if (completeReading) (target - measured).coerceAtLeast(0L) else null
    val fraction: Float get() = if (measuredAccounts == 0 || target <= 0) 0f
        else (measured.toDouble() / target).coerceIn(0.0, 1.0).toFloat()
    val percent: Int? get() = if (measuredAccounts == 0 || target <= 0) null
        else (100.0 * measured / target).coerceIn(0.0, 100.0).toInt()
}

internal fun summarizeGoal(readings: List<AccountGoalReading>, metric: GoalMetric,
                           period: GoalPeriod, today: LocalDate): PeriodGoal {
    var target = 0L
    var measured = 0L
    var known = 0
    var participating = 0
    for (account in readings) {
        val amount = account.targets.target(period, today)
        if (amount <= 0) continue
        participating++
        target += amount
        val value = account.progress[period]?.let { if (metric == GoalMetric.FOLLOWERS) it.followers else it.tweets }
        if (value != null) {
            known++
            measured += value
        }
    }
    return PeriodGoal(target, measured, known, participating)
}
