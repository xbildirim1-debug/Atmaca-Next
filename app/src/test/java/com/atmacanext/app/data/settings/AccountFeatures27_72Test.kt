package com.atmacanext.app.data.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.atmacanext.app.ai.ContentPool
import java.io.File
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AccountFeatures27_72Test {
    @get:Rule val tmp = TemporaryFolder()
    private val storage = mutableMapOf<String, SharedPreferences>()
    private val context = object : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getFilesDir(): File = tmp.root
        override fun getSharedPreferences(name: String, mode: Int) = storage.getOrPut(name) { memoryPrefs() }
    }
    private fun memoryPrefs(): SharedPreferences {
        val data = mutableMapOf<String, Any?>()
        val editor = SharedPreferences.Editor::class.java
        val type = SharedPreferences::class.java
        return Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            when {
                method.name == "edit" -> Proxy.newProxyInstance(editor.classLoader, arrayOf(editor)) { obj, m, a ->
                    when {
                        m.name.startsWith("put") -> { data[a[0] as String] = a[1]; obj }
                        m.name == "remove" -> { data.remove(a[0]); obj }
                        m.name == "commit" -> true
                        m.name == "apply" -> null
                        else -> error(m.name)
                    }
                }
                method.name == "contains" -> args[0] in data
                method.name == "getAll" -> data.toMap()
                method.name.startsWith("get") -> data[args[0]] ?: args[1]
                else -> error(method.name)
            }
        } as SharedPreferences
    }
    @Test fun priorFollowEvidenceIsScopedToTheActingAccountAndClearedAfterUnfollow() {
        val history = com.atmacanext.app.automation.ConfirmedVerifiedFollows
        history.update(context, "@First", "@person", true)
        assertTrue("person" in history.known(context, "first"))
        assertTrue(history.known(context, "second").isEmpty())
        assertTrue("person" in history.known(context, "@FIRST"))
        history.update(context, "first", "@person", false)
        assertTrue(history.known(context, "first").isEmpty())
    }

    @Test fun dailyTargetsScaleWithTheActualMonthAndSupportOverrides() {
        val leap = LocalDate.of(2028, 2, 20)
        val g = GoalTargets(300)
        assertEquals(300L, g.target(GoalPeriod.DAY, leap))
        assertEquals(2100L, g.target(GoalPeriod.WEEK, leap))
        assertEquals(8700L, g.target(GoalPeriod.MONTH, leap))
        assertEquals(60L, g.copy(weekly = 60).target(GoalPeriod.WEEK, leap))
        assertEquals(24L, g.copy(monthly = 24).target(GoalPeriod.MONTH, leap))
        assertEquals(LocalDate.of(2028, 2, 14), GoalPeriod.WEEK.start(leap))
    }
    @Test fun goalsAreIndependentAcrossAccountsAndMetrics() {
        AccountGoals.save(context, "one", GoalMetric.FOLLOWERS, GoalTargets(300))
        AccountGoals.save(context, "two", GoalMetric.TWEETS, GoalTargets(2, 16))
        assertEquals(GoalTargets(), AccountGoals.read(context, "one", GoalMetric.TWEETS))
        assertEquals(GoalTargets(300), AccountGoals.read(context, "two", GoalMetric.FOLLOWERS))
        assertEquals(300, AccountGoals.read(context, "one", GoalMetric.FOLLOWERS).daily)
        assertEquals(16, AccountGoals.read(context, "two", GoalMetric.TWEETS).weekly)
    }
    @Test fun followerIncreasesAndDecreasesDoNotCancelInCards() {
        val day = LocalDate.of(2026, 12, 5)
        val start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        File(context.filesDir, "activity_stats.log").writeText(listOf(
            "${start - 1}\tF\tone\t100",
            "${start + 3}\tF\tone\t105",
            "${start + 1}\tF\tone\t108",
            "${start + 2}\tF\ttwo\t999",
        ).joinToString("\n"))
        val result = ActivityStats.goalProgress(context, listOf("one"), day).getValue("one").getValue(GoalPeriod.DAY)
        assertEquals(FollowerMovement(8, 3, 2), result.movement)
        assertEquals(5L, result.followers)
    }

    @Test fun calendarProgressUsesOnlyThisAccountsNetFollowerChangeAndTweets() {
        val day = LocalDate.of(2026, 12, 5)
        val start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        File(context.filesDir, "activity_stats.log").writeText(listOf(
            "${start - 1}\tF\tone\t100", "$start\tF\tone\t98", "${start + 1}\tF\ttwo\t900",
            "$start\tT\ttwo\t1", "${start + 2}\tT\tone\t1"
        ).joinToString("\n"))
        val first = ActivityStats.goalProgress(context, listOf("@One", "two"), day)
        assertEquals(GoalProgress(-2L, 1L, FollowerMovement(0L, 2L, 1)), first.getValue("@One")[GoalPeriod.DAY])
        assertEquals(GoalProgress(null, 1L), first.getValue("two")[GoalPeriod.DAY])
        val tomorrow = ActivityStats.goalProgress(context, listOf("one"), day.plusDays(1))
        assertEquals(GoalProgress(null, 0L), tomorrow.getValue("one")[GoalPeriod.DAY])
    }
    @Test fun legacyPoolIsOnlyCopiedByExplicitImportAndCursorsAreIndependent() {
        val pool = ContentPool.TWEET
        ContentPoolStore.append(context, pool, listOf("Ortak"))
        assertEquals(0, TweetTextPool.count(context, "one"))
        ContentPoolStore.append(context, pool, listOf("A", "B"), "one")
        ContentPoolStore.append(context, pool, listOf("X", "Y"), "two")
        assertEquals(1, TweetTextPool.advance(context, "one"))
        assertEquals(0, TweetTextPool.cursor(context, "two"))
        assertEquals(emptyList<String>(), ContentPoolStore.append(context, pool, listOf("a"), "one"))
        ContentPoolStore.append(context, pool, ContentPoolStore.lines(context, pool), "one")
        assertEquals(listOf("A", "B", "Ortak"), TweetTextPool.lines(context, "one"))
        assertEquals(listOf("X", "Y"), TweetTextPool.lines(context, "two"))
        ContentPoolStore.replace(context, pool, "Yeni", "one")
        assertEquals(0, TweetTextPool.cursor(context, "one"))
        assertEquals(1, TweetTextPool.count(context, "one"))
    }
    @Test fun accountConceptIsIsolated() {
        TweetTextPool.setConcept(context, "one", "Sanat")
        TweetTextPool.setConcept(context, "two", "Spor")
        assertEquals("Sanat", TweetTextPool.concept(context, "one"))
        assertEquals("Spor", TweetTextPool.concept(context, "two"))
    }
    @Test fun followerTargetsStartAt300ForNewAndPreviouslyConfiguredAccounts() {
        context.getSharedPreferences("account_goals_old", 0).edit()
            .putInt("FOLLOWERS.day", 50).putInt("FOLLOWERS.week", 90).putInt("FOLLOWERS.month", 200).apply()
        for (id in listOf("old", "new"))
            assertEquals(GoalTargets(300), AccountGoals.read(context, id, GoalMetric.FOLLOWERS))
        AccountGoals.save(context, "old", GoalMetric.FOLLOWERS, GoalTargets(200, 999, 1000))
        assertEquals(GoalTargets(200), AccountGoals.read(context, "old", GoalMetric.FOLLOWERS))
        assertEquals(GoalTargets(300), AccountGoals.read(context, "new", GoalMetric.FOLLOWERS))
        AccountGoals.save(context, "old", GoalMetric.FOLLOWERS, GoalTargets())
        assertEquals(GoalTargets(), AccountGoals.read(context, "old", GoalMetric.FOLLOWERS))
    }

    @Test fun monthlyTargetFollowsCalendarIncludingLeapYears() {
        for ((month, expected) in listOf("2026-02-28" to 8400L, "2028-02-29" to 8700L,
                "2026-04-01" to 9000L, "2026-12-31" to 9300L)) {
            val date = LocalDate.parse(month)
            assertEquals(2100L, GoalTargets(300).target(GoalPeriod.WEEK, date))
            assertEquals(expected, GoalTargets(300).target(GoalPeriod.MONTH, date))
        }
    }

    @Test fun greenCheckRequiresAPositiveTargetAndMeasuredNetGain() {
        assertFalse(goalReached(null, 300))
        assertFalse(goalReached(0, 0))
        assertFalse(goalReached(-30, 300))
        assertFalse(goalReached(299, 300))
        assertTrue(goalReached(300, 300))
        assertTrue(goalReached(301, 300))
    }

    @Test fun dailyWeeklyAndMonthlyCompletionAreIndependentAcrossAccountsAndCalendarReset() {
        val day = LocalDate.of(2026, 5, 31)
        val zone = ZoneId.systemDefault()
        fun time(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val events = listOf(day.withDayOfMonth(1).minusDays(1) to 1000,
            GoalPeriod.WEEK.start(day).minusDays(1) to 8000, day.minusDays(1) to 9900, day to 10200)
        File(context.filesDir, "activity_stats.log").writeText(events.joinToString("\n") { (date, n) ->
            "${time(date)}\tF\tone\t$n"
        } + "\n${time(day)}\tF\ttwo\t30000")
        val goals = GoalTargets(300)
        val readings = ActivityStats.goalProgress(context, listOf("one", "two"), day)
        fun reached(user: String, period: GoalPeriod) =
            goalReached(readings.getValue(user).getValue(period).followers, goals.target(period, day))
        assertTrue(reached("one", GoalPeriod.DAY))
        assertTrue(reached("one", GoalPeriod.WEEK))
        assertFalse(reached("one", GoalPeriod.MONTH))
        assertFalse(reached("two", GoalPeriod.DAY))
        val fresh = ActivityStats.goalProgress(context, listOf("one"), day.plusDays(1)).getValue("one")
        assertTrue(fresh.values.all { it.followers == null })
    }
}
