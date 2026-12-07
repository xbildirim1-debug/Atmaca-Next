package com.atmacanext.app.data.settings

import android.content.Context
import com.atmacanext.app.ai.HistoryCredit
import com.atmacanext.app.ai.ContentPool
import com.atmacanext.app.ai.PilotPoolPolicy
import com.atmacanext.app.ai.TweetPoolPolicy
import com.atmacanext.app.automation.ReplyTextPoolPolicy
import org.json.JSONObject

/** Migrate legacy pools without changing their contents; keep transfers atomic in a single file. */
object ContentPoolStore {
    private val changes = kotlinx.coroutines.flow.MutableStateFlow(0)
    val revision: kotlinx.coroutines.flow.StateFlow<Int> = changes

    private fun prefs(context: Context, accountId: String?): android.content.SharedPreferences {
        val app = context.applicationContext
        if (accountId != null) {
            require(accountId.isNotBlank())
            return app.getSharedPreferences("account_content_$accountId", Context.MODE_PRIVATE)
        }
        val p = app.getSharedPreferences("atmaca_content_pools_v2767", Context.MODE_PRIVATE)
        if (!p.getBoolean("initialized", false)) {
            val tweet = app.getSharedPreferences("atmaca_tweet_pool_v1", Context.MODE_PRIVATE)
            val reply = app.getSharedPreferences("atmaca_reply_pool_v1", Context.MODE_PRIVATE)
            check(p.edit().putString("TWEET.lines", tweet.getString("lines", ""))
                .putInt("TWEET.cursor", tweet.getInt("cursor", 0))
                .putString("REPLY.lines", reply.getString("lines", ""))
                .putInt("REPLY.cursor", reply.getInt("cursor", 0)).putBoolean("initialized", true).commit()) {
                "Metin havuzları kaydedilemedi; eski kayıtlar korundu"
            }
        }
        return p
    }
    @Synchronized fun lines(context: Context, pool: ContentPool, accountId: String? = null): List<String> =
        ReplyTextPoolPolicy.lines(prefs(context, accountId).getString("${pool.name}.lines", "").orEmpty(), 280, TweetPoolPolicy.MAX_LINES)
    private fun positions(context: Context, id: String) = context.getSharedPreferences("tweet_positions_$id", Context.MODE_PRIVATE)
    @Synchronized fun cursor(context: Context, pool: ContentPool, accountId: String? = null): Int {
        val p = prefs(context, accountId)
        if (accountId != null) {
            val pos = positions(context, accountId)
            if (pos.getLong("$pool.epoch", -1) == p.getLong("$pool.epoch", 0)) return pos.getInt("$pool.next", 0)
        }
        return p.getInt("$pool.cursor", 0)
    }
    @Synchronized fun count(context: Context, pool: ContentPool, accountId: String): Int =
        prefs(context, accountId).getInt("${pool.name}.count", 0)

    @Synchronized fun replace(context: Context, pool: ContentPool, raw: String, accountId: String? = null): Int {
        val values = ReplyTextPoolPolicy.lines(raw, 280, TweetPoolPolicy.MAX_LINES)
        val p = prefs(context, accountId)
        val edit = p.edit()
        if (pool == ContentPool.TWEET && accountId != null) {
            val retained = values.toHashSet()
            p.all.keys.filter { it.startsWith("history:") && it.removePrefix("history:") !in retained }
                .forEach { edit.remove(it) }
        }
        check(edit.putString("${pool.name}.lines", values.joinToString("\n")).putInt("${pool.name}.count", values.size).putInt("${pool.name}.cursor", 0)
            .putLong("$pool.epoch", p.getLong("$pool.epoch", 0) + 1)
            .remove("undo").putLong("revision", p.getLong("revision", 0) + 1).commit()) { "Havuz kaydedilemedi" }
        changes.value += 1
        return values.size
    }
    internal fun historyCredits(context: Context, id: String, lines: List<String>): Map<String, HistoryCredit> {
        val data = prefs(context, id)
        return buildMap {
            for (line in lines) {
                val raw = data.getString("history:$line", null) ?: continue
                val page = raw.substringAfter(':').toIntOrNull() ?: continue
                put(line, HistoryCredit(raw.substringBefore(':'), page))
            }
        }
    }
    @Synchronized fun append(context: Context, pool: ContentPool, values: List<String>, accountId: String? = null): List<String> =
        appendCredited(context, pool, values, accountId, emptyMap())

    @Synchronized internal fun appendCredited(context: Context, pool: ContentPool, values: List<String>, accountId: String?,
                                               credits: Map<String, HistoryCredit>): List<String> {
        val p = prefs(context, accountId); val merged = TweetPoolPolicy.merge(lines(context, pool, accountId), values)
        if (merged.added.isEmpty()) return emptyList()
        val edit = p.edit()
        for (line in merged.added) credits[line]?.let { edit.putString("history:$line", "${it.language}:${it.pageId}") }
        check(edit.putString("${pool.name}.lines", merged.lines.joinToString("\n")).putInt("${pool.name}.count", merged.lines.size)
            .remove("undo").putLong("revision", p.getLong("revision", 0) + 1).commit()) { "Metinler kaydedilemedi" }
        changes.value += 1
        return merged.added
    }
    @Synchronized fun advance(context: Context, pool: ContentPool, accountId: String? = null, afterIndex: Int? = null): Int {
        val size = if (accountId == null) lines(context, pool).size else count(context, pool, accountId); val next = ReplyTextPoolPolicy.slot((afterIndex ?: cursor(context, pool, accountId)) + 1, size)
        val p = prefs(context, accountId)
        if (accountId != null) {
            check(positions(context, accountId).edit().putLong("$pool.epoch", p.getLong("$pool.epoch", 0))
                .putInt("$pool.next", next).commit()) { "Havuz sırası kaydedilemedi" }
            if (p.contains("undo")) p.edit().remove("undo").apply()
            return next
        }
        check(p.edit().putInt("${pool.name}.cursor", next).remove("undo").putLong("revision", p.getLong("revision", 0) + 1).commit()) { "Havuz sırası kaydedilemedi" }
        return next
    }
    @Synchronized fun edit(context: Context, source: ContentPool, destination: ContentPool?, count: Int, copy: Boolean = false, accountId: String? = null): String {
        require(destination != source) { "Kaynak ve hedef havuz aynı" }
        val p = prefs(context, accountId); val from = lines(context, source, accountId)
        val to = destination?.let { lines(context, it, accountId) }.orEmpty()
        val edit = destination?.let { PilotPoolPolicy.transfer(from, to, count, copy) }
        val after = edit?.source ?: PilotPoolPolicy.deleteLast(from, count)
        val backup = JSONObject().put("pool", source.name).put("source", from.joinToString("\n"))
            .put("cursor", cursor(context, source, accountId)).put("after", after.joinToString("\n"))
        val writer = p.edit().putLong("$source.epoch", p.getLong("$source.epoch", 0) + 1).putString("${source.name}.lines", after.joinToString("\n")).putInt("${source.name}.count", after.size)
            .putInt("${source.name}.cursor", PilotPoolPolicy.cursor(cursor(context, source, accountId), after.size))
        if (destination != null && edit != null) {
            writer.putString("${destination.name}.lines", edit.destination.joinToString("\n")).putInt("${destination.name}.count", edit.destination.size)
            backup.put("destinationPool", destination.name).put("destination", to.joinToString("\n"))
                .put("destinationAfter", edit.destination.joinToString("\n"))
        }
        check(writer.putString("undo", backup.toString()).putLong("revision", p.getLong("revision", 0) + 1).commit()) {
            "Havuz işlemi kaydedilemedi"
        }
        changes.value += 1
        return if (destination == null) "${source.title}: son $count metin silindi."
        else "$count metin ${source.title} havuzundan ${destination.title} havuzuna ${if (copy) "kopyalandı" else "taşındı"}. ${edit!!.added} yeni metin eklendi; ${count - edit.added} metin hedefte zaten vardı."
    }
    @Synchronized fun undo(context: Context, accountId: String? = null): String {
        val p = prefs(context, accountId); val raw = p.getString("undo", null) ?: error("Geri alınabilecek son havuz işlemi yok")
        val b = JSONObject(raw); val source = ContentPool.valueOf(b.getString("pool"))
        require(lines(context, source, accountId).joinToString("\n") == b.getString("after")) { "Kaynak değişmiş; yeni metinlerin üzerine yazılmadı" }
        val destination = b.optString("destinationPool").takeIf(String::isNotBlank)?.let(ContentPool::valueOf)
        if (destination != null) require(lines(context, destination, accountId).joinToString("\n") == b.getString("destinationAfter")) {
            "Hedef değişmiş; yeni metinlerin üzerine yazılmadı"
        }
        val writer = p.edit().putLong("$source.epoch", p.getLong("$source.epoch", 0) + 1).putString("${source.name}.lines", b.getString("source")).putInt("${source.name}.cursor", b.getInt("cursor"))
        destination?.let { writer.putString("${it.name}.lines", b.getString("destination")) }
        writer.putInt("${source.name}.count", b.getString("source").lineSequence().count { it.isNotBlank() })
        destination?.let { writer.putInt("${it.name}.count", b.getString("destination").lineSequence().count { it.isNotBlank() }) }
        check(writer.remove("undo").putLong("revision", p.getLong("revision", 0) + 1).commit()) { "Geri alma kaydedilemedi" }
        changes.value += 1
        return "Son havuz işlemi geri alındı; önceki metinler ve sıra korundu."
    }
}
