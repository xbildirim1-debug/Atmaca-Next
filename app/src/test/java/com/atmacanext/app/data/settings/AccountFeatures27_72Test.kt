package com.atmacanext.app.data.settings

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.atmacanext.app.ai.ContentPool
import com.atmacanext.app.automation.AnalyticsLabels
import com.atmacanext.app.automation.AnalyticsValues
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
                method.name.startsWith("get") -> data[args[0]] ?: args[1]
                else -> error(method.name)
            }
        } as SharedPreferences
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
        assertEquals(GoalTargets(), AccountGoals.read(context, "two", GoalMetric.FOLLOWERS))
        assertEquals(300, AccountGoals.read(context, "one", GoalMetric.FOLLOWERS).daily)
        assertEquals(16, AccountGoals.read(context, "two", GoalMetric.TWEETS).weekly)
    }
    @Test fun calendarProgressUsesOnlyThisAccountsNetFollowerChangeAndTweets() {
        val day = LocalDate.of(2026, 12, 5)
        val start = day.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        File(context.filesDir, "activity_stats.log").writeText(listOf(
            "${start - 1}\tF\tone\t100", "$start\tF\tone\t98", "${start + 1}\tF\ttwo\t900",
            "$start\tT\ttwo\t1", "${start + 2}\tT\tone\t1"
        ).joinToString("\n"))
        val first = ActivityStats.goalProgress(context, "@One", day)
        assertEquals(-2L to 1L, first[GoalPeriod.DAY])
        assertEquals(null to 1L, ActivityStats.goalProgress(context, "two", day)[GoalPeriod.DAY])
        assertEquals(null to 0L, ActivityStats.goalProgress(context, "one", day.plusDays(1))[GoalPeriod.DAY])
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
    @Test fun analyticsNeedBothExactMetricsAndAnExplicitQuarter() {
        assertTrue(AnalyticsLabels.quarter("Son 3 ay"))
        assertTrue(AnalyticsLabels.quarter("90 days"))
        assertFalse(AnalyticsLabels.quarter("28 gün"))
        assertFalse(AnalyticsLabels.quarter("3 minutes"))
        assertEquals(AnalyticsValues("18,2 B", "%2,7"), AnalyticsLabels.values(listOf("Gösterimler", "18,2 B", "Etkileşim oranı: %2,7")))
        assertEquals(AnalyticsValues("0", "0%"), AnalyticsLabels.values(listOf("Impressions", "0", "Engagement rate", "0%")))
        assertNull(AnalyticsLabels.values(listOf("Video views", "400", "Engagement rate", "1%")))
        assertNull(AnalyticsLabels.values(listOf("Impressions", "400", "Engagements", "15")))
    }
    @Test fun failedReadPreservesOnlyTheSameAccountsPreviousQuarter() {
        AccountAnalytics.record(context, "@One", AnalyticsValues("120K", "3.5%"))
        AccountAnalytics.record(context, "one", null)
        AccountAnalytics.record(context, "two", null)
        assertEquals("120K", AccountAnalytics.read(context, "one").views)
        assertEquals("3.5%", AccountAnalytics.read(context, "@ONE").rate)
        assertNull(AccountAnalytics.read(context, "two").views)
        assertEquals(0L, AccountAnalytics.read(context, "two").sampled)
    }
}
