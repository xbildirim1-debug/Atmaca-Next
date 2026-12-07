package com.atmacanext.app.ai

import com.atmacanext.app.domain.model.Account
import org.json.JSONObject
import java.util.Locale

internal data class PublicationProfile(val concept: String, val language: String, val news: Boolean, val category: String = "") {
    fun nextIndex(lines: List<String>, cursor: Int, credits: Map<String, HistoryCredit>, recent: List<String>): Int? {
        for (offset in lines.indices) {
            val index = Math.floorMod(cursor + offset, lines.size)
            val text = lines[index]
            if (news && credits[text]?.language != language) continue
            if (EditorialText.fitsLanguage(text, language) &&
                (!EditorialText.question(text) || (!news && EditorialText.questionAllowed(recent)))) return index
        }
        return null
    }

    companion object {
        private val languages by lazy {
            buildMap {
                for (code in Locale.getISOLanguages()) {
                    val locale = Locale.forLanguageTag(code)
                    for (name in listOf(code, locale.getDisplayLanguage(Locale.ENGLISH),
                        locale.getDisplayLanguage(Locale.forLanguageTag("tr")), locale.getDisplayLanguage(locale))) {
                        put(PilotIntentPolicy.normalized(name), code)
                    }
                }
            }
        }
        fun languageCode(value: String): String? = languages[PilotIntentPolicy.normalized(value.trim()).substringBefore('-')]

        // The owner identified this edition explicitly, including on existing installations.
        fun knownEnglish(account: Account) = account.username.trim().removePrefix("@").equals("NotifNews1", true)

        fun newsroom(account: Account): Boolean {
            val handle = account.username.removePrefix("@").lowercase(Locale.ROOT)
            val name = PilotIntentPolicy.normalized(account.displayName)
            return knownEnglish(account) || Regex("""\b(?:haber|haberler|news|newsroom)\b""").containsMatchIn(name) ||
                Regex("""(?:haber|news)\d*$|^(?:haber|news)\d+""").containsMatchIn(handle)
        }

        fun resolve(account: Account, explicit: String?, inferred: String?, news: Boolean?, concept: String,
                    posts: List<String> = emptyList()): PublicationProfile {
            val language = languageCode(explicit.orEmpty())
                ?: (if (knownEnglish(account)) "en" else null)
                ?: languageCode(account.aiLanguage).takeUnless { it == "tr" }
                ?: EditorialText.sampleLanguage(posts) ?: languageCode(inferred.orEmpty())
                ?: (if ("news" in account.username.lowercase(Locale.ROOT) && newsroom(account)) "en" else "tr")
            val namedNewsEdition = account.displayName.trim().equals("Haber", true) &&
                account.username.removePrefix("@").matches(Regex("(?i)haber[0-9]*"))
            return PublicationProfile(concept, language, knownEnglish(account) || namedNewsEdition || (news ?: newsroom(account)))
        }

        fun fromResponse(raw: String, context: AccountTweetContext): PublicationProfile {
            val obj = JSONObject(raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim())
            val concept = (obj.opt("konsept") as? String)?.let(TweetPoolPolicy::normalized)
            require(!concept.isNullOrBlank() && concept.length <= 1500) { "Gemini geçerli bir hesap konsepti döndürmedi." }
            val edition = languageCode(obj.optString("dil"))
            val news = obj.opt("haber") as? Boolean
            require(edition != null && news != null) { "Gemini hesap için geçerli yayın dili ve hesap türü döndürmedi." }
            val category = (obj.opt("kategori") as? String)?.let(TweetPoolPolicy::normalized).orEmpty().take(80)
            return resolve(context.account, context.explicitLanguage, edition, news,
                context.manualConcept.ifBlank { concept }, context.independentPosts).copy(category = category)
        }
    }
}

internal object EditorialText {
    private val words = Regex("""[\p{L}]+""")
    private val turkish = setOf("bir","ve","ile","için","olan","bu","bugün","karar","açıkladı","günün","öne","olarak","çıkan","taradık","karşınızda","işte","mi","mı","mu","mü","daha","sonra","göre","kadar")
    private val english = setOf("the","and","to","of","a","an","in","on","for","from","by","with","as","is","are","new","has","was","will","at","after","that","their","its","say","says","over")
    private fun language(text: String): String? {
        val tokens = words.findAll(text.lowercase(Locale.ROOT)).map { it.value }.toList()
        val tr = tokens.count { it in turkish }
        val en = tokens.count { it in english }
        return when {
            tr > en && (tr >= 2 || (tr == 1 && text.any { it in "ğışĞİŞ" })) -> "tr"
            en >= 2 && en > tr -> "en"
            else -> null
        }
    }
    fun sampleLanguage(posts: List<String>): String? {
        val votes = posts.mapNotNull(::language)
        return votes.groupingBy { it }.eachCount().entries.firstOrNull { it.value >= 2 && it.value * 2 > votes.size }?.key
    }
    fun fitsLanguage(text: String, expected: String): Boolean =
        expected !in setOf("en","tr") || language(text)?.let { it == expected } != false

    private val questionOpening = Regex("""^(?:sizce\b|sence\b|(?:what|when|where|why|how|who) (?:do|does|did|can|could|should|would|is|are|was|were)\b|(?:do|did|have|would|could|can) you\b)""", RegexOption.IGNORE_CASE)
    fun question(text: String): Boolean = '?' in text || '？' in text || questionOpening.containsMatchIn(text.trimStart()) ||
        Regex("""\b(?:m[ıiuü](?:s[ıiuü]n[ıiuü]z|s[ıiuü]n|y[ıiuü]z|y[ıiuü]m|d[ıiuü]r)?)\s*[.!…]*$""", RegexOption.IGNORE_CASE).containsMatchIn(text)

    fun questionAllowed(history: List<String>) = history.size >= 4 && history.takeLast(4).none(::question)

}
