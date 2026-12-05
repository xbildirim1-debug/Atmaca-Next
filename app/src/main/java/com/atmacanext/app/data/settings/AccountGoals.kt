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

data class GoalProgress(val followers: Long?, val tweets: Long)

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
