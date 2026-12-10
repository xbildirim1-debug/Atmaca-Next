package com.atmacanext.app.automation

/** A bounded prefix, joined only across overlapping follower viewports. */
internal class FollowerScanWindow(private val checkpoint: List<String>, private val includeVisible: Boolean = false) {
    sealed interface Result {
        data object More : Result
        data class Finished(val next: List<String>, val newFollowers: List<String>) : Result
        data class Invalid(val reason: String) : Result
    }

    private val seen = mutableListOf<String>()
    private var previous = emptyList<String>()

    fun candidatesBeforeCheckpoint(): List<String> =
        if (checkpoint.isEmpty()) emptyList() else seen.takeWhile { it !in checkpoint }

    fun accept(visible: List<String>): Result {
        val page = visible.distinct()
        if (page.isEmpty()) return Result.More
        if (seen.isNotEmpty() && page != previous) {
            val overlap = (minOf(previous.size, page.size) downTo 1)
                .firstOrNull { previous.takeLast(it) == page.take(it) }
            if (overlap == null) return Result.Invalid("Takipçi sayfaları arasında kesintisiz sıra doğrulanamadı.")
            val tail = page.drop(overlap)
            if (tail.any { it in seen }) return Result.Invalid("X takipçi sırasını değiştirdi.")
            seen.addAll(tail)
        } else if (seen.isEmpty()) seen.addAll(page)
        previous = page

        if (includeVisible) return Result.Finished(checkpoint.ifEmpty { page.take(8) }, page)
        if (checkpoint.isEmpty()) return Result.Finished(seen.take(8), emptyList())
        val matches = seen.withIndex().filter { it.value in checkpoint }
        if (matches.size < minOf(2, checkpoint.size)) return Result.More
        val oldPositions = matches.map { checkpoint.indexOf(it.value) }
        if (oldPositions.zipWithNext().any { (a, b) -> a >= b }) return Result.Invalid("Önceki takipçilerin sırası değişti.")
        val first = matches.first().index
        if (seen.drop(first).take(matches.last().index - first + 1).any { it !in checkpoint })
            return Result.Invalid("Önceki tarama sınırı karışık görünüyor.")
        return Result.Finished(seen.take(8), seen.take(first))
    }
}
