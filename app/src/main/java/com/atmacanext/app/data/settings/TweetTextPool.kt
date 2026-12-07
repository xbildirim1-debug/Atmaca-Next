package com.atmacanext.app.data.settings

import android.content.Context
import com.atmacanext.app.ai.PublicationProfile
import com.atmacanext.app.ai.ContentPool
import com.atmacanext.app.ai.AccountTweetContext
import com.atmacanext.app.automation.PilotProfileContent
import com.atmacanext.app.domain.model.Account
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

object TweetTextPool {
    private val pool = ContentPool.TWEET
    private fun settings(context: Context, id: String) = context.getSharedPreferences("tweet_concept_$id", Context.MODE_PRIVATE)
    fun concept(context: Context, id: String): String = settings(context, id).getString("concept", "").orEmpty()
    private val changes = MutableStateFlow(0L)
    val revision = changes.asStateFlow()

    fun activeConcept(context: Context, id: String) = concept(context, id).ifBlank { autoConcept(context, id) }

    @Synchronized fun setConcept(context: Context, id: String, value: String) {
        val text = value.trim()
        require(text.length in 1..1500) { "Konsept 1–1500 karakter olmalı." }
        val prefs = settings(context, id)
        prefs.edit().putString("concept", text).remove("classifiedManual").remove("news").remove("category")
            .putLong("conceptVersion", prefs.getLong("conceptVersion", 0) + 1).apply()
        changes.value++
    }
    @Synchronized fun clearConcept(context: Context, id: String) {
        val prefs = settings(context, id)
        check(prefs.edit().remove("concept").remove("aiConcept").remove("classifiedManual")
            .remove("edition").remove("news").remove("category")
            .putLong("conceptVersion", prefs.getLong("conceptVersion", 0L) + 1).commit()) {
            "Hesap konsepti silinemedi."
        }
        changes.value++
    }

    fun category(context: Context, id: String): String = settings(context, id).getString("category", "").orEmpty()

    fun autoConcept(context: Context, id: String): String = settings(context, id).getString("aiConcept", "").orEmpty()
    fun setAutoConcept(context: Context, id: String, value: String) = settings(context, id).edit().putString("aiConcept", value).apply()

    fun languageOverride(context: Context, id: String): String? = settings(context, id).getString("explicitLanguage", null)
    fun setLanguageOverride(context: Context, id: String, value: String) =
        settings(context, id).edit().putString("explicitLanguage", PublicationProfile.languageCode(value)).apply()

    @Synchronized internal fun rememberPublication(context: Context, id: String, profile: PublicationProfile) {
        val manual = concept(context, id)
        val edit = settings(context, id).edit().putString("edition", profile.language).putBoolean("news", profile.news)
        if (profile.category.isNotBlank()) edit.putString("category", profile.category)
        if (manual.isBlank()) edit.putString("aiConcept", profile.concept)
        else edit.putString("classifiedManual", manual)
        edit.apply()
        changes.value++
    }

    internal suspend fun reassess(
        context: Context,
        account: Account,
        keepManual: Boolean = false,
        infer: suspend (String) -> String,
    ): PublicationProfile {
        val prefs = settings(context, account.id)
        val version = prefs.getLong("conceptVersion", 0)
        val manual = concept(context, account.id).takeIf { keepManual }.orEmpty()
        val evidence = generationContext(context, account).forReassessment().copy(manualConcept = manual)
        val profile = PublicationProfile.fromResponse(infer(evidence.prompt()), evidence)
        if (keepManual) require(profile.category.isNotBlank()) { "Gemini geçerli bir kategori döndürmedi." }
        currentCoroutineContext().ensureActive()
        synchronized(this) {
            check(prefs.getLong("conceptVersion", 0) == version) { "Bu sırada hesap konsepti değişti. Son tercihin korundu." }
            val edit = prefs.edit().putString("edition", profile.language).putBoolean("news", profile.news)
                .putLong("conceptVersion", version + 1)
            if (profile.category.isNotBlank()) edit.putString("category", profile.category)
            if (manual.isNotBlank()) edit.putString("classifiedManual", manual)
            else edit.remove("concept").remove("classifiedManual").putString("aiConcept", profile.concept)
            edit.apply()
            changes.value++
        }
        return profile
    }

    internal fun publication(context: Context, account: Account): PublicationProfile {
        val prefs = settings(context, account.id)
        val concept = activeConcept(context, account.id).ifBlank { account.displayName }
        val previousNews = if (prefs.contains("news")) prefs.getBoolean("news", false)
            else true.takeIf { Regex("""(?i)\b(?:haber sayfası|haber hesabı|haberleri|news coverage|news outlet)\b""").containsMatchIn(concept) }
        return PublicationProfile.resolve(account, languageOverride(context, account.id), prefs.getString("edition", null), previousNews, concept)
            .copy(category = category(context, account.id))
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
            val examples = (profile.posts + List(old.length()) { old.getString(it) }).distinct().take(PilotProfileContent.MAX_POSTS)
            edit.putString("profilePosts", JSONArray(examples).toString())
        }
        edit.apply()
    }

    internal fun generationContext(context: Context, account: Account): AccountTweetContext {
        val prefs = settings(context, account.id)
        val stored = JSONArray(prefs.getString("profilePosts", "[]"))
        val manual = concept(context, account.id)
        val hasProfile = prefs.contains("edition") && prefs.contains("news") &&
            if (manual.isEmpty()) autoConcept(context, account.id).isNotBlank() else prefs.getString("classifiedManual", null) == manual
        return AccountTweetContext(account, prefs.getString("profileBio", "").orEmpty(),
            List(stored.length()) { stored.getString(it) }, lines(context, account.id),
            manual, autoConcept(context, account.id), languageOverride(context, account.id),
            if (hasProfile) publication(context, account) else null)
    }
    fun lines(context: Context, id: String) = ContentPoolStore.lines(context, pool, id)
    fun count(context: Context, id: String) = ContentPoolStore.count(context, pool, id)
    fun cursor(context: Context, id: String) = ContentPoolStore.cursor(context, pool, id)
    fun advance(context: Context, id: String, afterIndex: Int? = null) = ContentPoolStore.advance(context, pool, id, afterIndex)
}
