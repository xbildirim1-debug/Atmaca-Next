package com.atmacanext.app.data.settings

import android.content.Context
import com.atmacanext.app.ai.PublicationProfile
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

    fun languageOverride(context: Context, id: String): String? = settings(context, id).getString("explicitLanguage", null)
    fun setLanguageOverride(context: Context, id: String, value: String) =
        settings(context, id).edit().putString("explicitLanguage", PublicationProfile.languageCode(value)).apply()

    internal fun rememberPublication(context: Context, id: String, profile: PublicationProfile) {
        settings(context, id).edit().putString("aiConcept", profile.concept).putString("edition", profile.language)
            .putBoolean("news", profile.news).apply()
    }
    internal fun publication(context: Context, account: Account): PublicationProfile {
        val prefs = settings(context, account.id)
        val concept = autoConcept(context, account.id).ifBlank { concept(context, account.id).ifBlank { account.displayName } }
        val previousNews = if (prefs.contains("news")) prefs.getBoolean("news", false)
            else true.takeIf { Regex("""(?i)\b(?:haber sayfası|haber hesabı|haberleri|news coverage|news outlet)\b""").containsMatchIn(concept) }
        return PublicationProfile.resolve(account, languageOverride(context, account.id), prefs.getString("edition", null), previousNews, concept)
    }

    internal fun sentQuestions(context: Context, id: String): List<String> =
        settings(context, id).getString("postForms", "").orEmpty().map(Char::toString)

    internal fun noteForm(context: Context, id: String, question: Boolean) {
        val p = settings(context, id)
        val forms = p.getString("postForms", "").orEmpty() + if (question) "?" else "."
        p.edit().putString("postForms", forms.takeLast(4)).apply()
    }
    internal fun rememberProfile(context: Context, id: String, profile: PilotProfileContent) {
        val edit = settings(context, id).edit()
        if (profile.bio.isNotBlank()) edit.putString("profileBio", profile.bio)
        if (profile.posts.isNotEmpty()) {
            val old = JSONArray(settings(context, id).getString("profilePosts", "[]"))
            val examples = (profile.posts + List(old.length()) { old.getString(it) }).distinct().take(8)
            edit.putString("profilePosts", JSONArray(examples).toString())
        }
        edit.apply()
    }

    internal fun generationContext(context: Context, account: Account): AccountTweetContext {
        val prefs = settings(context, account.id)
        val stored = JSONArray(prefs.getString("profilePosts", "[]"))
        return AccountTweetContext(account, prefs.getString("profileBio", "").orEmpty(),
            List(stored.length()) { stored.getString(it) }, lines(context, account.id),
            concept(context, account.id), autoConcept(context, account.id), languageOverride(context, account.id))
    }
    fun lines(context: Context, id: String) = ContentPoolStore.lines(context, pool, id)
    fun count(context: Context, id: String) = ContentPoolStore.count(context, pool, id)
    fun cursor(context: Context, id: String) = ContentPoolStore.cursor(context, pool, id)
    fun advance(context: Context, id: String, afterIndex: Int? = null) = ContentPoolStore.advance(context, pool, id, afterIndex)
}
