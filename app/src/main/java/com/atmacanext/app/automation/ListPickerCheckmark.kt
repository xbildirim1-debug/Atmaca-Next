package com.atmacanext.app.automation

import android.graphics.Rect
import kotlin.math.abs

internal object ListPickerCheckmark {
    fun indicatorArea(viewport: Rect, row: Rect): Rect? {
        val width = viewport.width()
        if (width <= 0 || row.isEmpty || !viewport.contains(row)) return null
        val fullRow = row.width() >= width * 0.75
        val height = row.height()
        if (fullRow && height !in (width * 0.085).toInt()..(width * 0.24).toInt()) return null
        if (!fullRow && (row.left > viewport.left + width * 0.5 || height > width * 0.18)) return null
        val center = if (fullRow || height > width * 0.075) row.centerY()
            else row.bottom + (width * 0.012).toInt()
        val padding = (width * 0.057).toInt()
        return Rect(viewport.left + (width * 0.845).toInt(), center - padding,
            viewport.left + (width * 0.97).toInt(), center + padding)
            .takeIf { viewport.contains(it) && !it.isEmpty }
    }

    fun read(pixels: IntArray, width: Int, height: Int, viewportWidth: Int): Boolean? {
        if (width < 8 || height < 8 || pixels.size != width * height) return null
        fun luma(color: Int): Int =
            (((color ushr 16 and 255) * 54) + ((color ushr 8 and 255) * 183) + ((color and 255) * 19)) / 256
        val corners = listOf(pixels[0], pixels[width - 1], pixels[pixels.size - width], pixels.last()).map(::luma)
        if (corners.max() - corners.min() > 10) return null
        val background = corners.sum() / corners.size
        if (background in 44..210) return null
        var left = width
        var right = -1
        var top = height
        var bottom = -1
        var foreground = 0
        for (y in 0 until height) for (x in 0 until width) {
            val distance = abs(luma(pixels[y * width + x]) - background)
            if (distance <= 95) continue
            foreground++
            left = minOf(left, x)
            right = maxOf(right, x)
            top = minOf(top, y)
            bottom = maxOf(bottom, y)
        }
        if (foreground == 0)
            return if (pixels.all { abs(luma(it) - background) < 12 }) false else null
        if (left <= 0 || top <= 0 || right >= width - 1 || bottom >= height - 1) return null
        val diameter = right - left + 1
        val vertical = bottom - top + 1
        if (diameter !in (viewportWidth * 0.031).toInt()..(viewportWidth * 0.065).toInt() ||
            vertical !in (diameter * 0.8).toInt()..(diameter * 1.2).toInt()) return null
        val density = foreground.toDouble() / (diameter * vertical)
        if (density !in 0.46..0.83) return null
        var holes = 0
        val margin = diameter / 4
        for (y in top + margin..bottom - margin) for (x in left + margin..right - margin) {
            if (abs(luma(pixels[y * width + x]) - background) < 20) holes++
        }
        return true.takeIf { holes >= diameter * vertical * 0.03 }
    }
}
