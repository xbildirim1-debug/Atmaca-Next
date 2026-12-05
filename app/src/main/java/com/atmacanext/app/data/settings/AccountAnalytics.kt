package com.atmacanext.app.data.settings

import android.content.Context
import com.atmacanext.app.automation.AnalyticsValues
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class AccountAnalyticsSnapshot(val views: String?, val rate: String?, val sampled: Long, val attempted: Long)

object AccountAnalytics {
    private val changes = MutableStateFlow(0)
    val revision = changes.asStateFlow()
    private fun prefs(context: Context, username: String) =
        context.getSharedPreferences("x_analytics_" + username.trim().removePrefix("@").lowercase(Locale.ROOT), Context.MODE_PRIVATE)

    fun read(context: Context, username: String): AccountAnalyticsSnapshot {
        val p = prefs(context, username)
        return AccountAnalyticsSnapshot(p.getString("views", null), p.getString("rate", null), p.getLong("sampled", 0), p.getLong("attempted", 0))
    }

    fun record(context: Context, username: String, sample: AnalyticsValues?) {
        val time = System.currentTimeMillis()
        val edit = prefs(context, username).edit().putLong("attempted", time)
        if (sample != null) edit.putString("views", sample.impressions).putString("rate", sample.engagementRate).putLong("sampled", time)
        edit.apply()
        changes.update { it + 1 }
    }
}
