package com.atmacanext.app.ai

import android.app.Application
import com.atmacanext.app.automation.PilotProfileContent
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.AccountAccent
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class PilotConcept27_93Test {
    private val app get() = RuntimeEnvironment.getApplication()
    private val owner = account("rota")
    private fun account(id: String) = Account(id, "@$id", id, "", "", "", 0, AccountAccent.BLUE)
    private fun response(topic: String) = JSONObject().put("konsept", topic).put("haber", false).put("dil", "tr").toString()

    @Test fun clearingOneAccountRemovesItsConceptAndPoolMetadata() {
        val other = account("komsu")
        val line = "Apollo 11 landed in 1969."
        TweetTextPool.setConcept(app, owner.id, "Tarih")
        TweetTextPool.setAutoConcept(app, owner.id, "Bilim")
        TweetTextPool.setLanguageOverride(app, owner.id, "en")
        TweetTextPool.setConcept(app, other.id, "Tiyatro")
        ContentPoolStore.appendCredited(app, ContentPool.TWEET, listOf(line), owner.id,
            mapOf(line to HistoryCredit("en", 123)))
        ContentPoolStore.append(app, ContentPool.TWEET, listOf(line), other.id)

        TweetTextPool.deleteConcept(app, owner.id)
        assertEquals("", TweetTextPool.activeConcept(app, owner.id))
        assertEquals("en", TweetTextPool.languageOverride(app, owner.id))
        assertEquals(listOf(line), TweetTextPool.lines(app, owner.id))

        ContentPoolStore.replace(app, ContentPool.TWEET, "", owner.id)
        assertEquals(0, TweetTextPool.count(app, owner.id))
        assertEquals(0, TweetTextPool.cursor(app, owner.id))
        assertTrue(ContentPoolStore.historyCredits(app, owner.id, listOf(line)).isEmpty())
        assertEquals("Tiyatro", TweetTextPool.activeConcept(app, other.id))
        assertEquals(listOf(line), TweetTextPool.lines(app, other.id))
    }

    @Test fun manualEditOverridesLegacyAIInPublicationAndInGeneratedBrief() = runBlocking {
        TweetTextPool.rememberPublication(app, owner.id, PublicationProfile("Eski spor", "tr", true))
        TweetTextPool.setConcept(app, owner.id, "Deniz biyolojisi")
        assertEquals("Deniz biyolojisi", TweetTextPool.publication(app, owner).concept)
        val context = TweetTextPool.generationContext(app, owner)
        assertNull(context.savedProfile)
        AccountTweetWriter.generate(context, 1, "", { response("Yanlış model konusu") }, {},
            { brief, _, _, _ ->
                assertTrue(brief.contains("Deniz biyolojisi"))
                assertFalse(brief.contains("Yanlış model konusu"))
                listOf("Mercan resifleri pek çok türe barınak sağlar.")
            }, { _, rows -> rows }, { _, _ -> }, onProfile = { TweetTextPool.rememberPublication(app, owner.id, it) })
        assertEquals("Deniz biyolojisi", TweetTextPool.generationContext(app, owner).savedProfile?.concept)
    }

    @Test fun assessmentReadsOnlyIndependentEvidenceAndReplacesOneAccountWithoutAddingTweets() = runBlocking {
        val old = "Havuzdan eski bir gönderi"
        val other = account("komsu")
        TweetTextPool.setConcept(app, other.id, "Başka hesabın konusu")
        TweetTextPool.setAutoConcept(app, owner.id, "Eski otomatik")
        TweetTextPool.setConcept(app, owner.id, "Eski elle seçim")
        ContentPoolStore.append(app, ContentPool.TWEET, listOf(old), owner.id)
        TweetTextPool.rememberProfile(app, owner.id, PilotProfileContent("Sualtı fotoğrafları", listOf(old, "Mercan kolonileri")))
        val p = TweetTextPool.reassess(app, owner) { prompt ->
            for (stale in listOf(old, "Eski otomatik", "Eski elle seçim", "Başka hesabın konusu")) assertFalse(prompt.contains(stale))
            assertTrue(prompt.contains("Sualtı fotoğrafları")); assertTrue(prompt.contains("Mercan kolonileri"))
            response("Okyanus yaşamı")
        }
        assertEquals(p, TweetTextPool.generationContext(app, owner).savedProfile)
        assertEquals("", TweetTextPool.concept(app, owner.id))
        assertEquals("Başka hesabın konusu", TweetTextPool.activeConcept(app, other.id))
        assertEquals(listOf(old), TweetTextPool.lines(app, owner.id))
    }

    @Test fun failedAnalysisPreservesSavedChoice() = runBlocking {
        TweetTextPool.setConcept(app, owner.id, "Tiyatro")
        for (invalid in listOf("", "{}", """{"konsept":"Başka","haber":"evet","dil":"tr"}""")) {
            assertTrue(runCatching { TweetTextPool.reassess(app, owner) { invalid } }.isFailure)
            assertEquals("Tiyatro", TweetTextPool.activeConcept(app, owner.id))
        }
        assertTrue(runCatching { TweetTextPool.reassess(app, owner) { error("Bağlantı kesildi") } }.isFailure)
        assertEquals("Tiyatro", TweetTextPool.concept(app, owner.id))
        assertEquals(0, TweetTextPool.count(app, owner.id))
    }

    @Test fun staleReviewCannotReplaceNewerEdit() = runBlocking {
        val attempt = runCatching {
            TweetTextPool.reassess(app, owner) {
                TweetTextPool.setConcept(app, owner.id, "Yeni kullanıcı seçimi")
                response("Geciken öneri")
            }
        }
        assertTrue(attempt.isFailure)
        assertEquals("Yeni kullanıcı seçimi", TweetTextPool.activeConcept(app, owner.id))
    }

    @Test fun explicitReviewRunsAgainEvenWhenTheSameThemeIsReturnedAndProductionUsesAcceptedProfile() = runBlocking {
        val news = account("NotifNews1")
        var calls = 0
        repeat(2) { TweetTextPool.reassess(app, news) { calls++; response("Keşifler tarihi") } }
        assertEquals(2, calls)
        val saved = TweetTextPool.generationContext(app, news)
        assertEquals("en", saved.savedProfile?.language)
        assertEquals(true, saved.savedProfile?.news)
        AccountTweetWriter.generate(saved, 1, "", { error("Üretim kayıtlı konsepti kullanmalı") }, {},
            { brief, _, _, _ ->
                assertTrue(brief.contains("Keşifler tarihi")); assertTrue(brief.contains("Tarihe yön veren"))
                listOf("In 1969 the Apollo crew landed on the Moon.")
            }, { _, rows -> rows }, { _, _ -> })
        Unit
    }

    @Test fun chatRoutesExplicitCommandsAndLeavesQuestionsAndNegationsAlone() {
        assertEquals(PilotConceptRequest(null, null, true), PilotConceptRequest.parse("Konsepti tekrar değerlendir"))
        assertEquals(PilotConceptRequest("rota", "Deniz tarihi", false), PilotConceptRequest.parse("@rota için konsepti Deniz tarihi olarak değiştir"))
        assertEquals(PilotConceptRequest(null, null, false), PilotConceptRequest.parse("Konsepti değiştir"))
        assertEquals(PilotConceptRequest(null, "Tarih", false), PilotConceptRequest.parse("Konsepti değiştir: Tarih"))
        for (raw in listOf("Konsepti yeniden değerlendirme", "Konsepti nasıl değiştirebilirim?", "Her hesaba 10 tweet hazırla", "Konsepti eskisi gibi bırak"))
            assertNull(PilotConceptRequest.parse(raw))
    }
}
