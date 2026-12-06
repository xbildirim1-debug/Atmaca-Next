package com.atmacanext.app.ai

import android.app.Application
import android.graphics.Rect
import com.atmacanext.app.automation.NodeSnapshot
import com.atmacanext.app.automation.PilotProfileContent
import com.atmacanext.app.data.settings.ContentPoolStore
import com.atmacanext.app.data.settings.TweetTextPool
import com.atmacanext.app.domain.model.Account
import com.atmacanext.app.domain.model.AccountAccent
import kotlinx.coroutines.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], manifest = Config.NONE, application = Application::class)
class PilotAccountPool27_91Test {
    private val app get() = RuntimeEnvironment.getApplication()
    private val pool = ContentPool.TWEET
    private fun account(id: String) = Account(id, "@$id", id, "", "", "", 0, AccountAccent.BLUE)
    private fun theme(name: String) = JSONObject().put("konsept", name).put("dil", "tr").put("haber", false).toString()

    @Test fun eachSelectedAccountGetsExactNewCountWithOnlyItsOwnEvidence() = runBlocking {
        val topics = mapOf(account("kahve") to "çekirdek", account("kayak") to "pist")
        val others = listOf("seçilmeyen hesaptaki metin")
        ContentPoolStore.append(app, pool, others, "else")
        ContentPoolStore.append(app, pool, listOf("ortak metin"))
        for ((account, topic) in topics) {
            TweetTextPool.rememberProfile(app, account.id, PilotProfileContent("$topic biyografisi", listOf("$topic gözlemi")))
            TweetTextPool.setConcept(app, account.id, "$topic tercihi")
            ContentPoolStore.append(app, pool, listOf("$topic eski kayıt"), account.id)
        }
        for ((owner, topic) in topics) {
            var requests = 0
            val result = AccountTweetWriter.generate(TweetTextPool.generationContext(app, owner), 53, "",
                infer = { prompt ->
                    assertTrue(prompt.contains(owner.username))
                    for (suffix in listOf("biyografisi", "gözlemi", "eski kayıt", "tercihi")) assertTrue(prompt.contains("$topic $suffix"))
                    val foreign = topics.entries.single { it.key.id != owner.id }.value
                    assertFalse(prompt.contains(foreign))
                    assertFalse(prompt.contains("ortak metin"))
                    theme("$topic yayınları")
                }, onConcept = { TweetTextPool.setAutoConcept(app, owner.id, it) },
                produce = { brief, wanted, batch, _ ->
                    requests++
                    assertTrue(brief.contains("$topic yayınları"))
                    listOf("$topic eski kayıt", "x".repeat(281)) + List(wanted + 1) { "$topic parti $batch metin ${it / 2}" }
                }, save = { id, lines ->
                    assertEquals(owner.id, id)
                    ContentPoolStore.append(app, pool, lines, id)
                }, progress = { _, _ -> })
            assertEquals(53, result.saved)
            assertTrue(requests > 2)
            val lines = TweetTextPool.lines(app, owner.id)
            assertEquals(54, lines.distinct().size)
            assertTrue(lines.all { it.startsWith(topic) })
            assertEquals("$topic yayınları", TweetTextPool.autoConcept(app, owner.id))
        }
        assertEquals(others, TweetTextPool.lines(app, "else"))
        assertEquals(listOf("ortak metin"), ContentPoolStore.lines(app, pool))
    }

    @Test fun emptyProfileReceivesAProposedThemeWithoutManualSetup() = runBlocking {
        val owner = account("yeni")
        val context = TweetTextPool.generationContext(app, owner)
        assertFalse(context.hasContent)
        val result = AccountTweetWriter.generate(context, 1, "", { theme("Şehirde yürüyüş") },
            { TweetTextPool.setAutoConcept(app, owner.id, it) }, { brief, n, _, _ ->
                assertTrue(brief.contains("Şehirde yürüyüş"))
                assertEquals(1, n)
                listOf("Sokakların tarihini yürüyerek keşfet.")
            }, { id, values -> ContentPoolStore.append(app, pool, values, id) }, { _, _ -> })
        assertEquals(1, result.saved)
        assertEquals("Şehirde yürüyüş", TweetTextPool.generationContext(app, owner).previousConcept)
    }

    @Test fun scopeComesFromCurrentDestinationWordsOrSelectedAccount() {
        val owners = listOf(account("kayak"), account("kahve"), account("rota"))
        fun ids(command: String) = AccountTweetWriter.targetIds(command, "rota", owners)
        assertEquals(setOf("rota"), ids("@kahve hakkında 3 tweet üret"))
        assertEquals(setOf("rota"), ids("Havuzuma 3 tweet ekle"))
        assertEquals(setOf("kahve"), ids("@kahve için 3 tweet hazırla"))
        assertEquals(setOf("kayak", "kahve"), ids("@kayak ve @kahve için 3 tweet hazırla"))
        assertEquals(owners.map { it.id }.toSet(), ids("Her hesaba 3’er tweet hazırla"))
        assertTrue(runCatching { ids("@eksik için 3 tweet hazırla") }.isFailure)
    }

    @Test fun chatQuantityRequiresTheUsersCount() {
        fun action(text: String) = requireNotNull(PilotIntentPolicy.local(text)).actions.single()
        val raw = "Her hesaba 10’ar tweet hazırla"
        assertEquals(10, action(raw).count)
        assertTrue(PilotIntentPolicy.authorized(raw, action(raw)))
        assertEquals(12, action("Havuza 12 adet ekle").count)
        assertFalse(PilotIntentPolicy.authorized("Havuza 12 adet ekle", action(raw)))
        assertFalse(PilotIntentPolicy.authorized("Tweet üret", action(raw)))
        assertFalse(PilotIntentPolicy.authorized("Her hesaba 10 tweet ekleme", action(raw)))
    }

    @Test fun unreadableThemeNeverProducesOrSavesTweets() = runBlocking {
        val context = TweetTextPool.generationContext(app, account("spor"))
        val result = runCatching { AccountTweetWriter.generate(context, 4, "", { "{}" },
            { error("unexpected concept") }, { _, _, _, _ -> error("unexpected production") },
            { _, _ -> error("unexpected write") }, { _, _ -> }) }
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertEquals(0, TweetTextPool.count(app, context.account.id))
    }

    @Test fun quotaErrorAfterFirstBatchPreservesActualCountAndOwner() = runBlocking {
        val owner = account("muzik")
        val error = runCatching { AccountTweetWriter.generate(TweetTextPool.generationContext(app, owner), 55, "",
            { theme("Caz") }, {}, { _, wanted, batch, _ ->
                if (batch == 2) error("kota")
                List(wanted) { "Caz metni $it" }
            }, { id, values -> ContentPoolStore.append(app, pool, values, id) }, { _, _ -> }) }.exceptionOrNull()
        assertEquals("kota", error?.message)
        assertEquals(50, TweetTextPool.count(app, owner.id))
        assertEquals(0, TweetTextPool.count(app, "else"))
    }

    @Test fun cancellationWhileInferringNeverWritesAPool() = runBlocking {
        val owner = account("sanat")
        val entered = CompletableDeferred<Unit>()
        val job = launch {
            AccountTweetWriter.generate(TweetTextPool.generationContext(app, owner), 3, "",
                { entered.complete(Unit); awaitCancellation() }, { fail() }, { _, _, _, _ -> error("unexpected") },
                { _, _ -> error("unexpected") }, { _, _ -> })
        }
        entered.await()
        job.cancelAndJoin()
        assertEquals(0, TweetTextPool.count(app, owner.id))
    }

    @Test fun onlyVerifiedHeaderBioAndOwnRowsBecomeProfileExamples() {
        fun node(text: String, y: Int, x: Int = 10, id: String? = null) =
            NodeSnapshot(text, null, id, "TextView", false, true, Rect(x, y, x + 200, y + 26))
        val nodes = listOf(node("@kayak", 100), node("Dağda yaşam", 160, id = "com.twitter.android:id/user_bio"),
            node("120 Takip ediliyor", 300), node("240 Takipçi", 300, 250),
            node("Kayak @kayak · 2 sa", 430), node("Bugün pistte kar vardı.", 470),
            node("Diğer @baska · 1 sa", 580), node("Başka hesabın yazısı", 620))
        assertNull(PilotProfileContent.read(nodes, "@baska"))
        val extracted = requireNotNull(PilotProfileContent.read(nodes, "@kayak"))
        assertEquals("Dağda yaşam", extracted.bio)
        assertEquals(listOf("Bugün pistte kar vardı."), extracted.posts)
    }
}
