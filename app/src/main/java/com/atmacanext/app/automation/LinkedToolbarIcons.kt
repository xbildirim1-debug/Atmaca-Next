package com.atmacanext.app.automation

import android.graphics.Bitmap
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Read the five glyphs in the main post's bounded toolbar when X omits accessibility labels. */
internal object LinkedToolbarIcons {
    const val ROW_ID = "atmaca:observed_post_toolbar"
    private enum class Icon(val label: String, val activeLabel: String, val outline: String) {
        REPLY("Yanıtla", "Yanıtla", "3fc 70e 403 c03 c01 c01 c03 403 73e 3b8 0f0 030"),
        REPOST("Yeniden gönder", "Yeniden göndermeyi geri al", "3e6 3ce 20f 20f 606 606 606 606 f06 f06 67c 27c"),
        LIKE("Beğen", "Beğenmekten vazgeç", "39e 6f7 c63 c01 c01 c03 403 606 30c 198 0f0 060"),
        BOOKMARK("Kaydet", "Yer işaretlerinden kaldır", "7fe e03 c01 c01 c01 c01 c01 c01 c71 dfd f0f c01"),
        SHARE("Paylaş", "Paylaş", "700 d80 c80 fc4 77f 019 019 7ff dc0 c80 f80 700");
        val mask = outline.split(" ").map { it.toInt(16) }

        fun score(bits: List<Int>, filled: Boolean): Double {
            var intersection = 0
            var union = 0
            for (y in mask.indices) {
                var expected = mask[y]
                if (filled && expected != 0 && (this == BOOKMARK || this == LIKE && y > 0))
                    expected = (Integer.highestOneBit(expected) * 2 - Integer.lowestOneBit(expected))
                intersection += Integer.bitCount(expected and bits[y])
                union += Integer.bitCount(expected or bits[y])
            }
            return intersection.toDouble() / union.coerceAtLeast(1)
        }
    }

    private val actionIcons = listOf(Icon.REPOST, Icon.LIKE, Icon.BOOKMARK)

    private data class Glyph(val icon: Icon, val box: Rect, val selected: Boolean)

    fun read(bitmap: Bitmap, area: Rect, allowActionTrio: Boolean = false): List<NodeSnapshot> {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 100 || h < 8 || w.toLong() * h > 4_000_000 || area.isEmpty) return emptyList()
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val ink = BooleanArray(w * h)
        val rows = BooleanArray(h)
        for (y in 0 until h) {
            val base = y * w
            val background = rowBackground(pixels, base, w)
            var count = 0
            for (x in 0 until w) {
                val p = pixels[base + x]
                if (maxOf(abs((p shr 16 and 255) - (background shr 16 and 255)),
                        abs((p shr 8 and 255) - (background shr 8 and 255)),
                        abs((p and 255) - (background and 255))) >= 64) {
                    ink[base + x] = true
                    count++
                }
            }
            rows[y] = count in max(3, w / 120)..w / 2
        }
        val matches = runs(rows).mapNotNull { band ->
            if (band.first == 0 || band.last == h - 1 || band.count() !in max(6, w / 65)..w / 9) return@mapNotNull null
            val columns = BooleanArray(w) { x -> band.any { y -> ink[y * w + x] } }
            val shapes = runs(columns).mapNotNull column@{ segment ->
                val width = segment.count()
                if (width !in max(5, w / 60)..w / 9) return@column null
                val occupied = band.filter { y -> segment.any { x -> ink[y * w + x] } }
                if (occupied.isEmpty()) return@column null
                val box = Rect(segment.first, occupied.first(), segment.last + 1, occupied.last() + 1)
                if (box.height() * 2 < box.width() || box.width() * 2 < box.height()) return@column null
                recognize(ink, pixels, w, box)
            }
            val glyphs = shapes.map { it.icon }
            val full = glyphs == Icon.entries.toList()
            val actions = shapes.filter { it.icon in actionIcons }
            if (!full && (!allowActionTrio || actions.map { it.icon } != actionIcons)) return@mapNotNull null
            val row = if (full) shapes else actions
            val centres = row.map { it.box.centerX() }
            val gaps = centres.zipWithNext { a, b -> b - a }
            val span = centres.last() - centres.first()
            if (full && span < w * .60 || !full && (span.toDouble() !in w * .32..w * .65 ||
                    centres[1].toDouble() !in w * .35..w * .65) || gaps.min() < gaps.max() * .48) return@mapNotNull null
            row
        }.singleOrNull() ?: return emptyList()

        return matches.map { g ->
            val b = g.box
            val bounds = Rect(area.left + b.left * area.width() / w, area.top + b.top * area.height() / h,
                area.left + b.right * area.width() / w, area.top + b.bottom * area.height() / h)
            NodeSnapshot(null, if (g.selected) g.icon.activeLabel else g.icon.label, ROW_ID, "ImageButton",
                true, true, bounds, selected = g.selected)
        }
    }

    // The backdrop occupies at least half of each eligible scanline. Fixed sample
    // columns can instead land on the heart, bookmark and their colored counts.
    private fun rowBackground(pixels: IntArray, start: Int, width: Int): Int {
        var candidate = pixels[start]
        var balance = 0
        for (i in start until start + width) {
            val pixel = pixels[i]
            if (balance == 0) candidate = pixel
            // Group near-identical background shades before voting.
            balance += if (((pixel xor candidate) and 0x00f0f0f0) == 0) 1 else -1
        }
        return candidate
    }

    private fun runs(values: BooleanArray): List<IntRange> = buildList {
        var x = 0
        while (x < values.size) {
            if (!values[x]) { x++; continue }
            val start = x
            while (x < values.size && values[x]) x++
            add(start until x)
        }
    }

    private fun recognize(ink: BooleanArray, pixels: IntArray, width: Int, b: Rect): Glyph? {
        var tinted = 0
        var total = 0
        val bins = IntArray(144)
        val counts = IntArray(144)
        for (y in b.top until b.bottom) for (x in b.left until b.right) {
            val bin = (y - b.top) * 12 / b.height() * 12 + (x - b.left) * 12 / b.width()
            counts[bin]++
            val i = y * width + x
            if (!ink[i]) continue
            bins[bin]++
            total++
            val color = pixels[i]
            val r = color shr 16 and 255
            val g = color shr 8 and 255
            val blue = color and 255
            if (maxOf(r, g, blue) - minOf(r, g, blue) > 62) tinted++
        }
        val bits = (0 until 12).map { y -> (0 until 12).fold(0) { row, x ->
            val i = y * 12 + x
            if (bins[i] > 0 && bins[i] * 3 >= counts[i]) row or (1 shl x) else row
        } }
        val colored = tinted * 2 > total
        val scores = Icon.entries.map { icon ->
            val outline = icon.score(bits, false)
            val fill = if (icon == Icon.LIKE || icon == Icon.BOOKMARK) icon.score(bits, true) else 0.0
            Triple(icon, max(outline, fill), colored || fill > outline && fill >= .78)
        }.sortedByDescending { it.second }
        val best = scores.first()
        if (best.second < .67 || best.second - scores[1].second < .055) return null
        return Glyph(best.first, b, best.third)
    }
}
