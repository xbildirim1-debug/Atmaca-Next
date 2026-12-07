package com.atmacanext.app.data.settings

import android.content.Context
import java.io.Reader
import java.util.Locale

internal data class FollowCandidate(
    val handle: String,
    val reviewedBy: Set<String> = emptySet(),
    val returnsTo: Set<String> = emptySet(),
)

internal data class FollowPoolImport(val added: Int, val duplicates: Int, val invalid: Int)

internal object SharedFollowPool {
    private const val HEADER = "username,reviewed_by,reported_follow_back"
    private val handlePattern = Regex("[a-z0-9_]{1,15}")

    fun handle(raw: String): String? =
        raw.trim().removePrefix("@").lowercase(Locale.ROOT).takeIf(handlePattern::matches)

    private fun accountSet(raw: String): Set<String> =
        raw.split(';').mapNotNull(::handle).toSet()

    @Synchronized
    fun read(context: Context): List<FollowCandidate> {
        val rows = linkedMapOf<String, FollowCandidate>()
        prefs(context).getString("rows", "").orEmpty().lineSequence().forEach { line ->
            val cells = line.split(',')
            val name = handle(cells.first()) ?: return@forEach
            val previous = rows[name] ?: FollowCandidate(name)
            rows[name] = previous.copy(reviewedBy = previous.reviewedBy + accountSet(cells.getOrElse(1) { "" }),
                returnsTo = previous.returnsTo + accountSet(cells.getOrElse(2) { "" }))
        }
        return rows.values.toList()
    }

    @Synchronized
    fun merge(context: Context, inputs: Iterable<Reader>): FollowPoolImport {
        val rows = read(context).associateByTo(linkedMapOf()) { it.handle }
        var added = 0
        var duplicates = 0
        var invalid = 0
        for (input in inputs) {
            var nativeCsv = false
            var firstRow = true
            input.buffered().lineSequence().forEach { raw ->
                val line = raw.trim().removePrefix("\uFEFF")
                if (line.isBlank()) return@forEach
                if (firstRow) {
                    firstRow = false
                    nativeCsv = line.equals(HEADER, true)
                    if (nativeCsv || line.equals("username", true) || line.equals("kullanıcı adı", true)) return@forEach
                }
                val cells = line.split(',', limit = 4)
                val name = handle(cells.first().trim().removeSurrounding("\""))
                if (name == null) {
                    invalid++
                    return@forEach
                }
                val previous = rows[name]
                if (previous == null) added++ else duplicates++
                val current = previous ?: FollowCandidate(name)
                rows[name] = if (nativeCsv) current.copy(
                    reviewedBy = current.reviewedBy + accountSet(cells.getOrElse(1) { "" }),
                    returnsTo = current.returnsTo + accountSet(cells.getOrElse(2) { "" }),
                ) else current
            }
        }
        save(context, rows.values)
        return FollowPoolImport(added, duplicates, invalid)
    }

    @Synchronized
    fun mark(context: Context, name: String, account: String, returned: Boolean) {
        val owner = requireNotNull(handle(account))
        save(context, read(context).map { candidate ->
            if (candidate.handle != name) candidate
            else if (returned) candidate.copy(returnsTo = candidate.returnsTo + owner)
            else candidate.copy(reviewedBy = candidate.reviewedBy + owner)
        })
    }

    fun csv(rows: List<FollowCandidate>): String = HEADER + "\n" + encode(rows)

    private fun encode(rows: Collection<FollowCandidate>): String = rows.joinToString("\n") {
        "${it.handle},${it.reviewedBy.sorted().joinToString(";")},${it.returnsTo.sorted().joinToString(";")}"
    }

    private fun save(context: Context, rows: Collection<FollowCandidate>) {
        check(prefs(context).edit().putString("rows", encode(rows)).commit()) { "Havuz kaydedilemedi." }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("shared_follow_pool_v1", Context.MODE_PRIVATE)
}
