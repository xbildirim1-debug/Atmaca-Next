package com.atmacanext.app.automation

import android.graphics.Rect

/** Accessed only on the automation thread. A screenshot must match the next live frame. */
internal class LinkedToolbarCapture {
    private var area: Rect? = null
    private var window: Int? = null
    private var generation = 0L
    private var started = 0L
    private var finished: Long? = null
    private var consumed = false
    private var icons = emptyList<NodeSnapshot>()

    fun invalidate() {
        area = null
        generation++
    }

    fun frame(bounds: Rect, windowId: Int, now: Long,
              capture: (Long) -> Unit): List<NodeSnapshot>? {
        if (bounds == area && window == windowId) {
            val end = finished
            if (end == null && now - started < 1300L) return null
            if (end == null) {
                generation++
                finished = now
                return emptyList()
            }
            // A fresh X accessibility snapshot can take longer than one second on device.
            // Let its first read consume the finished capture while its window and bounds match.
            val maxAge = if (consumed || icons.isEmpty()) 1000L else 3000L
            if (now - end < maxAge) {
                consumed = true
                return icons
            }
        }
        area = Rect(bounds)
        window = windowId
        started = now
        finished = null
        consumed = false
        icons = emptyList()
        capture(++generation)
        return null
    }

    fun complete(token: Long, result: List<NodeSnapshot>, now: Long) {
        if (token == generation && area != null) {
            icons = result
            finished = now
        }
    }
}
