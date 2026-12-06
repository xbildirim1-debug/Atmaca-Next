package com.atmacanext.app.data.settings

import android.content.Context
import com.atmacanext.app.ai.ContentPool
import com.atmacanext.app.ai.AccountTweetContext
import com.atmacanext.app.automation.PilotProfileContent
import com.atmacanext.app.domain.model.Account
import org.json.JSONArray

object TweetTextPool {
    private val pool = ContentPool.TWEET
    private fun settings(context: Context, id: String) = context.getSharedPreferences("tweet_concept_$id", Context.MODE_PRIVATE)
    fun concept(context: Context, id: String): String = settings(context, id).getString("concept", "").orEmpty()
    fun setConcept(context: Context, id: String, value: String) = settings(context, id).edit().putString("concept", value.trim().take(1500)).apply()
    fun autoConcept(context: Context, id: String): String = settings(context, id).getString("aiConcept", "").orEmpty()
    fun setAutoConcept(context: Context, id: String, value: String) = settings(context, id).edit().putString("aiConcept", value).apply()

    internal fun rememberProfile(context: Context, id: String, profile: PilotProfileContent) {
        val edit = settings(context, id).edit()
        if (profile.bio.isNotBlank()) edit.putString("profileBio", profile.bio)
        if (profile.posts.isNotEmpty()) edit.putString("profilePosts", JSONArray(profile.posts).toString())
        edit.apply()
    }

    internal fun generationContext(context: Context, account: Account): AccountTweetContext {
        val prefs = settings(context, account.id)
        val stored = JSONArray(prefs.getString("profilePosts", "[]"))
        return AccountTweetContext(account, prefs.getString("profileBio", "").orEmpty(),
            List(stored.length()) { stored.getString(it) }, lines(context, account.id),
            concept(context, account.id), autoConcept(context, account.id))
    }
    fun lines(context: Context, id: String) = ContentPoolStore.lines(context, pool, id)
    fun count(context: Context, id: String) = ContentPoolStore.count(context, pool, id)
    fun cursor(context: Context, id: String) = ContentPoolStore.cursor(context, pool, id)
    fun advance(context: Context, id: String) = ContentPoolStore.advance(context, pool, id)
}
