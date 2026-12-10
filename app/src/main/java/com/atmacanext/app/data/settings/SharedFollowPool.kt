package com.atmacanext.app.data.settings

import android.content.Context
import java.io.Reader
import java.util.Locale

internal data class FollowCandidate(
    val handle: String,
    val reviewedBy: Set<String> = emptySet(),
    val returnsTo: Set<String> = emptySet(),
    val followsAccounts: Set<String> = emptySet(),
)

internal data class FollowPoolImport(val added: Int, val duplicates: Int, val invalid: Int)

internal data class PoolFollowStats(val followed: Int, val returned: Int)

internal object SharedFollowPool {
    private const val LEGACY_HEADER = "username,reviewed_by,reported_follow_back"
    private const val HEADER = "$LEGACY_HEADER,new_follower_of"
    private const val VERIFIED_TRANSFERS = "verified_members_screen"
    private const val TRANSFERRED = "confirmed_transfers"
    private const val LEGACY_MIGRATED = "confirmed_transfers_migrated"
    private val profile = Regex("""https?://(?:www\.)?(?:x\.com|twitter\.com)/([a-z0-9_]{1,15})/?(?:[?#][^\s]*)?""", RegexOption.IGNORE_CASE)
    private val headers = setOf("username", "user_name", "screen_name", "handle", "kullanıcı adı", "kullanici_adi", "profile_url")
    private val handlePattern = Regex("[a-z0-9_]{1,15}")

    fun handle(raw: String): String? =
        raw.trim().removePrefix("@").lowercase(Locale.ROOT).takeIf(handlePattern::matches)

    private fun accountSet(raw: String): Set<String> =
        raw.split(';').mapNotNull(::handle).toSet()

    @Synchronized
    fun read(context: Context): List<FollowCandidate> {
        transferred(context)
        return readRows(context)
    }

    private fun readRows(context: Context): List<FollowCandidate> {
        val rows = linkedMapOf<String, FollowCandidate>()
        prefs(context).getString("rows", "").orEmpty().lineSequence().forEach { line ->
            val cells = line.split(',')
            val name = handle(cells.first()) ?: return@forEach
            val previous = rows[name] ?: FollowCandidate(name)
            rows[name] = previous.copy(reviewedBy = previous.reviewedBy + accountSet(cells.getOrElse(1) { "" }),
                returnsTo = previous.returnsTo + accountSet(cells.getOrElse(2) { "" }),
                followsAccounts = previous.followsAccounts + accountSet(cells.getOrElse(3) { "" }))
        }
        return rows.values.toList()
    }

    @Synchronized
    fun transferred(context: Context): Set<String> {
        val store = prefs(context)
        val current = store.getStringSet(TRANSFERRED, emptySet()).orEmpty().toSet()
        if (store.getBoolean(LEGACY_MIGRATED, false)) return current
        val old = context.applicationContext.getSharedPreferences("x_list_transfer", Context.MODE_PRIVATE)
        val migrated = current + old.all.entries.asSequence()
            .filter { (key, _) -> key.matches(Regex("[0-9]{1,24}")) }
            .flatMap { (_, value) -> (value as? Set<*>)?.asSequence().orEmpty() }
            .mapNotNull { (it as? String)?.let(::handle) }.toSet()
        val remaining = readRows(context).filterNot { it.handle in migrated }
        check(store.edit().putStringSet(TRANSFERRED, migrated)
            .putString("rows", encode(remaining)).putBoolean(LEGACY_MIGRATED, true).commit()) {
            "Doğrulanmış aktarım kayıtları taşınamadı."
        }
        return migrated
    }

    @Synchronized
    fun deleteCandidate(context: Context, rawHandle: String): List<FollowCandidate> {
        val name = requireNotNull(handle(rawHandle))
        val rows = readRows(context)
        val remaining = rows.filterNot { it.handle == name }
        if (remaining.size != rows.size) {
            check(prefs(context).edit().putString("rows", encode(remaining)).commit()) {
                "Aday havuzdan silinemedi."
            }
        }
        return remaining
    }

    @Synchronized
    fun recordTransfer(context: Context, rawHandle: String) {
        val name = requireNotNull(handle(rawHandle))
        val done = transferred(context) + name
        val remaining = readRows(context).filterNot { it.handle == name }
        check(prefs(context).edit().putStringSet(TRANSFERRED, done)
            .putString("rows", encode(remaining)).commit()) { "Aktarım sonucu havuza kaydedilemedi." }
    }

    @Synchronized
    fun verifiedTransfers(context: Context): Set<String> =
        prefs(context).getStringSet(VERIFIED_TRANSFERS, emptySet()).orEmpty().toSet()

    @Synchronized
    fun recordVerifiedTransfer(context: Context, rawHandle: String) {
        val name = requireNotNull(handle(rawHandle))
        val done = transferred(context) + name
        val verified = verifiedTransfers(context) + name
        val remaining = readRows(context).filterNot { it.handle == name }
        check(prefs(context).edit().putStringSet(TRANSFERRED, done)
            .putStringSet(VERIFIED_TRANSFERS, verified)
            .putString("rows", encode(remaining)).commit()) { "Doğrulanan üyelik kaydedilemedi." }
    }

    @Synchronized
    fun merge(context: Context, inputs: Iterable<Reader>, recheckOldTransfers: Boolean = false): FollowPoolImport {
        val historical = transferred(context)
        val done = if (recheckOldTransfers) verifiedTransfers(context) else historical
        val rows = readRows(context).associateByTo(linkedMapOf()) { it.handle }
        var added = 0
        var duplicates = 0
        var invalid = 0
        for (input in inputs) {
            var nativeCsv = false
            var firstRow = true
            var column = 0
            var delimiter: Char? = null
            input.buffered().lineSequence().forEach { raw ->
                val line = raw.trim().removePrefix("\uFEFF")
                if (line.isBlank()) return@forEach
                if (firstRow) {
                    firstRow = false
                    nativeCsv = line.equals(HEADER, true) || line.equals(LEGACY_HEADER, true)
                    delimiter = listOf('\t', ';', ',').firstOrNull { separator -> line.contains(separator) }
                    val header = cells(line, delimiter).indexOfFirst { it.lowercase(Locale.ROOT) in headers }
                    if (nativeCsv || header >= 0) {
                        column = header.coerceAtLeast(0)
                        return@forEach
                    }
                }
                val cells = if (nativeCsv) line.split(',', limit = 4) else cells(line, delimiter)
                val value = cells.getOrNull(column).orEmpty().trim().removeSurrounding("\"")
                val name = handle(value) ?: profile.matchEntire(value)?.groupValues?.get(1)?.let(::handle)
                if (name == null) {
                    invalid++
                    return@forEach
                }
                if (name in done) {
                    duplicates++
                    return@forEach
                }
                val previous = rows[name]
                if (previous == null) added++ else duplicates++
                val current = previous ?: FollowCandidate(name)
                rows[name] = if (nativeCsv) current.copy(
                    reviewedBy = current.reviewedBy + accountSet(cells.getOrElse(1) { "" }),
                    returnsTo = current.returnsTo + accountSet(cells.getOrElse(2) { "" }),
                    followsAccounts = current.followsAccounts + accountSet(cells.getOrElse(3) { "" }),
                ) else current
            }
        }
        save(context, rows.values)
        return FollowPoolImport(added, duplicates, invalid)
    }

    private fun cells(line: String, delimiter: Char?): List<String> {
        if (delimiter == null) return listOf(line.removeSurrounding("\""))
        val values = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        line.forEach { char ->
            when {
                char == '"' -> quoted = !quoted
                char == delimiter && !quoted -> {
                    values += cell.toString().trim()
                    cell.clear()
                }
                else -> cell.append(char)
            }
        }
        values += cell.toString().trim()
        return values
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

    @Synchronized
    fun recordVerifiedFollow(context: Context, account: String, candidate: String, alreadyFollower: Boolean) {
        val owner = handle(account) ?: return
        val name = handle(candidate) ?: return
        val prefs = prefs(context)
        val followed = prefs.getStringSet("followed:$owner", emptySet()).orEmpty()
        if (name in followed) return
        val knownFollower = alreadyFollower || name in checkpoint(context, owner) ||
            read(context).any { it.handle == name && owner in it.followsAccounts }
        val edit = prefs.edit().putStringSet("followed:$owner", followed + name)
        if (!knownFollower) {
            val eligible = prefs.getStringSet("eligible:$owner", emptySet()).orEmpty()
            edit.putStringSet("eligible:$owner", eligible + name)
        }
        check(edit.commit()) { "Listeden takip istatistiği kaydedilemedi." }
    }

    @Synchronized
    fun followStats(context: Context, account: String): PoolFollowStats {
        val owner = handle(account) ?: return PoolFollowStats(0, 0)
        val prefs = prefs(context)
        return PoolFollowStats(
            prefs.getStringSet("followed:$owner", emptySet()).orEmpty().size,
            prefs.getStringSet("returned:$owner", emptySet()).orEmpty().size,
        )
    }

    @Synchronized
    fun checkpoint(context: Context, account: String): List<String> =
        prefs(context).getString("checkpoint:$account", "").orEmpty().split(';').mapNotNull(::handle).distinct()

    @Synchronized
    fun scanCursor(context: Context, account: String): List<String> =
        prefs(context).getString("scan_cursor:$account", "").orEmpty().split(';').mapNotNull(::handle).distinct()

    fun checkpointCount(context: Context, account: String): String? =
        prefs(context).getString("checkpoint_count:$account", null)

    @Synchronized
    fun recordScan(context: Context, account: String, checkpoint: List<String>, newFollowers: List<String>, creditReturns: Boolean = true, cursor: List<String>? = null,
                   clearCursor: Boolean = false, checkpointCount: String? = null): Int {
        val done = transferred(context)
        val rows = readRows(context).associateByTo(linkedMapOf()) { it.handle }
        var added = 0
        for (name in newFollowers) {
            if (name in done) continue
            val previous = rows[name]
            if (previous == null) added++
            val value = previous ?: FollowCandidate(name)
            rows[name] = value.copy(followsAccounts = value.followsAccounts + account)
        }
        val prefs = prefs(context)
        val eligible = prefs.getStringSet("eligible:$account", emptySet()).orEmpty()
        val returned = prefs.getStringSet("returned:$account", emptySet()).orEmpty()
        val edit = prefs.edit().putString("rows", encode(rows.values))
            .putStringSet("returned:$account", if (creditReturns) returned + newFollowers.filter { it in eligible } else returned)
            .putString("checkpoint:$account", checkpoint.joinToString(";"))
        if (checkpointCount != null) edit.putString("checkpoint_count:$account", checkpointCount)
        if (clearCursor) edit.remove("scan_cursor:$account")
        else if (cursor != null) edit.putString("scan_cursor:$account", cursor.joinToString(";"))
        check(edit.commit()) {
            "Takipçi taraması kaydedilemedi."
        }
        return added
    }

    fun csv(rows: List<FollowCandidate>): String = HEADER + "\n" + encode(rows)

    private fun encode(rows: Collection<FollowCandidate>): String = rows.joinToString("\n") {
        "${it.handle},${it.reviewedBy.sorted().joinToString(";")},${it.returnsTo.sorted().joinToString(";")},${it.followsAccounts.sorted().joinToString(";")}"
    }

    private fun save(context: Context, rows: Collection<FollowCandidate>) {
        check(prefs(context).edit().putString("rows", encode(rows)).commit()) { "Havuz kaydedilemedi." }
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("shared_follow_pool_v1", Context.MODE_PRIVATE)
}
