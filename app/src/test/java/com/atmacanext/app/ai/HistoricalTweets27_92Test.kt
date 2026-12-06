package com.atmacanext.app.ai

import android.app.Application
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.AccountAccent
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class HistoricalTweets27_92Test {
    private val app get() = RuntimeEnvironment.getApplication()
    private val oldTr = "Günün öne çıkan başlıklarını hızlıca taradık. İşte bilmeniz gereken tüm detaylar."
    private val oldRate = "Merkez Bankası faiz kararını açıkladı: Politika faizi %50 seviyesinde sabit tutuldu."
    private val source = "In 1969 Apollo 11 landed on the Moon and humans walked on its surface for the first time."
    private val page = HistoryPage(553, "Apollo 11", source)
    private val tweet = "In 1969, Apollo 11 landed on the Moon. Its crew made the first human steps on the lunar surface."
    private val profile = PublicationProfile("Dünya tarihindeki dönüm noktaları", "en", true)
    private fun account(handle: String, name: String = handle) = Account(handle, "@$handle", name, "", "", "", 0, AccountAccent.BLUE)
    private fun edition(lang: String, news: Boolean) = JSONObject().put("konsept","Dünya olayları").put("dil",lang).put("haber",news).toString()
    private fun row(text: String = tweet, evidence: String = source, year: Int = 1969, id: Int = page.id) =
        JSONObject().put("text",text).put("evidence",evidence).put("year",year).put("id",id)
    private fun list(vararg value: Any) = JSONArray(value.toList()).toString()

    @Test fun knownEnglishEditionOverridesLegacyTurkishAndWrongPoolEvidence() {
        val a = account("NotifNews1", "Notif News")
        val context = AccountTweetContext(a,"",listOf(oldTr,oldRate),listOf(oldTr,oldRate),"","Türkçe haber")
        assertTrue(context.independentPosts.isEmpty())
        val resolved = PublicationProfile.fromResponse(edition("tr",false),context)
        assertTrue(resolved.news)
        assertEquals("en",resolved.language)
        assertFalse(EditorialText.fitsLanguage(oldTr,"en"))
        assertEquals("tr",PublicationProfile.fromResponse(edition("en",true),context.copy(explicitLanguage="Türkçe")).language)
    }

    @Test fun differentAccountsUseTheirOwnProfileAndManualEdition() {
        val a = account("museum")
        val c = AccountTweetContext(a,"Curated exhibits",listOf("The museum is on the hill.", "The guides are in the hall."),emptyList(),"","")
        assertEquals("en", PublicationProfile.fromResponse(edition("tr",false),c).language)
        assertEquals("de",PublicationProfile.fromResponse(edition("en",false),c.copy(explicitLanguage="Almanca")).language)
        assertFalse(PublicationProfile.fromResponse(edition("en",false),c).news)
        assertTrue(TweetTextPool.publication(app, account("Haber17483","Haber")).news)
        assertTrue(runCatching { PublicationProfile.fromResponse("""{"konsept":"x"}""",c) }.isFailure)
    }

    @Test fun generatedPostMustMatchFetchedPageYearLanguageAndHaveNoQuestion() {
        val rows = list(row(text = oldTr),row(text = oldRate),row(id=0),row(evidence="Invented source fragment about 1969."),
            row(text=tweet.replace("1969","1970")),row(year=2026),row(text="$tweet?"),
            row(text="In 1969 the crew landed with 500 people."),row(text="Breaking news: $tweet"),row(),row())
        assertEquals(listOf(HistoryDraft(tweet,HistoryCredit("en",page.id))),HistoricalTweets.validate(rows,listOf(page),"en",2026))
    }

    @Test fun bceCannotBecomeCommonEra() {
        val quote = "In 44 BC Julius Caesar was assassinated in Rome."
        val date = list(row("In 44 the assassination of Caesar took place in Rome.", quote,44),
            row("In 44 BC Caesar was assassinated in Rome.",quote,-44))
        assertEquals(1, HistoricalTweets.validate(date,listOf(page.copy(extract=quote)),"en",2026).size)
    }

    @Test fun semanticReviewRejectsUnsupportedClaimWithCorrectYear() = runBlocking {
        val prompts = mutableListOf<String>()
        val lookup: suspend (List<String>) -> List<HistoryPage> = { titles -> assertEquals(listOf("Apollo 11"),titles);listOf(page) }
        val result = HistoricalTweets.batch(profile,"",1,1,emptySet(),emptyList(),ask = { prompt ->
            prompts += prompt
            when (prompts.size) {
                1 -> list("Apollo 11")
                2 -> list(row("In 1969 the Apollo crew founded a city on the Moon."))
                else -> "[]"
            }
        },lookup=lookup)
        assertEquals(3,prompts.size)
        assertTrue(result.isEmpty())
    }

    @Test fun olderPoolEntriesStayStoredAndOnlyCreditedCorrectLanguageIsPublishable() = runBlocking {
        val a = account("NotifNews1","Notif News")
        val other = account("Haber17483","Haber")
        ContentPoolStore.append(app,ContentPool.TWEET,listOf(oldTr,oldRate),a.id)
        val answers = ArrayDeque(listOf(list("Apollo 11"),list(row()),list(page.id)))
        val drafts = HistoricalTweets.batch(profile,"",1,1,emptySet(),emptyList(), { answers.removeFirst() }, { listOf(page) })
        val credits = drafts.associate { it.text to it.credit }
        val inserted = ContentPoolStore.appendCredited(app,ContentPool.TWEET, drafts.map { it.text },a.id,credits)
        assertEquals(listOf(tweet),inserted)
        val lines = TweetTextPool.lines(app,a.id)
        assertEquals(listOf(oldTr,oldRate,tweet),lines)
        val stored = ContentPoolStore.historyCredits(app,a.id,lines)
        assertEquals("https://en.wikipedia.org/?curid=553",stored.getValue(tweet).link)
        val i = requireNotNull(profile.nextIndex(lines,0,stored,emptyList()))
        assertEquals(tweet,lines[i])
        assertEquals(0,TweetTextPool.advance(app,a.id,i))
        assertNull(profile.copy(language="tr").nextIndex(lines,0,stored,emptyList()))
        assertTrue(ContentPoolStore.historyCredits(app,other.id,lines).isEmpty())
    }

    @Test fun unavailableSourceAndPreviouslyUsedEventAreNeverUsedAsDrafts() = runBlocking {
        var calls = 0
        val titles: suspend(String)->String = { calls++;list("Apollo 11") }
        assertTrue(HistoricalTweets.batch(profile,"",4,1,setOf(page.id),emptyList(),titles,{ listOf(page) }).isEmpty())
        assertEquals(1,calls)
        assertTrue(HistoricalTweets.batch(profile,"",4,1,emptySet(),emptyList(),titles,{ emptyList() }).isEmpty())
        assertEquals(2,calls)
    }

    @Test fun otherAccountsLimitQuestionsAcrossBatchesAndWhenPublishingAnOldPool() = runBlocking {
        val a = account("doga")
        val ctx = AccountTweetContext(a,"",emptyList(),emptyList(),"","")
        val values = mutableListOf<String>()
        val result = AccountTweetWriter.generate(ctx,10,"",{edition("tr",false)},{},
            { _,_,batch,_ -> (1..12).map { if (it % 2 != 0) "Gördün mü $batch.$it?" else "Bir doğa gözlemi $batch.$it." } },
            { _, texts -> values.addAll(texts);texts }, { _,_ -> })
        assertEquals(10,result.saved)
        assertTrue(values.windowed(5).all { it.count(EditorialText::question) <= 1 })
        assertTrue(EditorialText.question("What do you think about this"))
        assertTrue(EditorialText.question("Sizce bu doğru mu"))
        val old = listOf("Gördün mü?", "Kıyıda çiçekler açtı.")
        val normal = PublicationProfile("Doğa","tr",false)
        assertEquals(1,normal.nextIndex(old,0,emptyMap(),listOf("." ,"." ,"." ,"?")))
        assertEquals(0,normal.nextIndex(old,0,emptyMap(),List(4){"."}))
    }
}
