package com.atmacanext.app.data.settings

import com.atmacanext.app.automation.AccessibilityHealth
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class DashboardGoals27_76Test {
    private val today = LocalDate.of(2026, 12, 5)
    private fun account(daily: Int, gain: Long?, tweets: Long = 0, weekly: Int = 0) =
        AccountGoalReading(GoalTargets(daily, weekly), GoalPeriod.entries.associateWith { GoalProgress(gain, tweets) })
    private fun day(vararg accounts: AccountGoalReading) =
        summarizeGoal(accounts.toList(), GoalMetric.FOLLOWERS, GoalPeriod.DAY, today)

    @Test fun fiveAccountsUseSumOfDailyTargetsAndCalendarPeriods() {
        val five = List(5) { account(300, 75) }
        val daily = day(*five.toTypedArray())
        assertEquals(1500L, daily.target)
        assertEquals(375L, daily.measured)
        assertEquals(1125L, daily.remaining)
        assertEquals(25, daily.percent)
        assertEquals(0.25f, daily.fraction, 0f)
        assertEquals(10500L, summarizeGoal(five, GoalMetric.FOLLOWERS, GoalPeriod.WEEK, today).target)
        assertEquals(46500L, summarizeGoal(five, GoalMetric.FOLLOWERS, GoalPeriod.MONTH, today).target)
    }
    @Test fun singleAccountShowsOnlyItsCustomTargetAndMeasuredGain() {
        val first = account(100, 90)
        val second = account(500, 10)
        assertEquals(100L, day(first).target)
        assertEquals(90, day(first).percent)
        assertEquals(16, day(first, second).percent)
        assertEquals(500L, day(first, second).remaining)
    }
    @Test fun disabledTargetsContributeNeitherTargetNorActivity() {
        val row = day(account(0, 1000), account(300, 1))
        assertEquals(1, row.accounts)
        assertEquals(1L, row.measured)
        assertEquals(300L, row.target)
        assertNull(day(account(0, 10)).percent)
    }
    @Test fun unknownAndPartialMeasurementsDoNotImplyGoalCompletion() {
        val missing = account(300, null)
        assertNull(day(missing).percent)
        assertNull(day(missing).remaining)
        val partial = day(missing, account(300, 700))
        assertEquals(1, partial.measuredAccounts)
        assertEquals(2, partial.accounts)
        assertEquals(100, partial.percent)
        assertFalse(partial.reached)
        assertNull(partial.remaining)
    }
    @Test fun negativeNetGainIncreasesRemainingDistanceWithoutNegativeFill() {
        val result = day(account(300, -12))
        assertEquals(312L, result.remaining)
        assertEquals(0, result.percent)
        assertEquals(0f, result.fraction, 0f)
    }
    @Test fun aFullBarAndTickUseActualCompletion() {
        assertFalse(day(account(300, 299)).reached)
        assertEquals(99, day(account(300, 299)).percent)
        for (n in listOf(300L, 351L)) {
            val result = day(account(300, n))
            assertTrue(result.reached)
            assertEquals(0L, result.remaining)
            assertEquals(100, result.percent)
        }
    }
    @Test fun tweetMetricAndExplicitWeeklyLimitRemainIndependent() {
        val result = summarizeGoal(listOf(account(0, null, tweets = 4, weekly = 9)),
            GoalMetric.TWEETS, GoalPeriod.WEEK, today)
        assertEquals(9L, result.target)
        assertEquals(5L, result.remaining)
        assertEquals(44, result.percent)
    }
    @Test fun onlyConfirmedFirstSetupCanOfferAccessibilityPermission() {
        val cold = AccessibilityHealth()
        assertFalse(cold.needsInitialSetup)
        assertTrue(cold.copy(checked = true).needsInitialSetup)
        assertFalse(cold.copy(checked = true, enabled = true, connected = false).needsInitialSetup)
        assertFalse(cold.copy(checked = true, connected = true).needsInitialSetup)
        assertFalse(cold.copy(checked = true, revoked = true).needsInitialSetup)
    }
}
