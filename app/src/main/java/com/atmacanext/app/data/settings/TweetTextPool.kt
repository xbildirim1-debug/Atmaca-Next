package com.atmacanext.app.data.settings

import android.content.Context
import com.atmacanext.app.ai.ContentPool
import com.atmacanext.app.automation.ReplyTextPoolPolicy

object TweetTextPool {
    private val pool = ContentPool.TWEET
    private fun settings(context: Context, id: String) = context.getSharedPreferences("tweet_concept_$id", Context.MODE_PRIVATE)
    fun concept(context: Context, id: String): String = settings(context, id).getString("concept", "").orEmpty()
    fun setConcept(context: Context, id: String, value: String) = settings(context, id).edit().putString("concept", value.trim().take(1500)).apply()
    fun lines(context: Context, id: String) = ContentPoolStore.lines(context, pool, id)
    fun count(context: Context, id: String) = ContentPoolStore.count(context, pool, id)
    fun cursor(context: Context, id: String) = ContentPoolStore.cursor(context, pool, id)
    fun advance(context: Context, id: String) = ContentPoolStore.advance(context, pool, id)
}
