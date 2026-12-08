package com.atmacanext.app.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ListPickerCheckmarkTest {
    @Test fun separatesPlainBackgroundCheckedCircleAndAnObscuredRegion() {
        val width = 67
        val height = 44
        val centerX = 34
        val centerY = 22
        val white = -1
        val dark = 0xff10151a.toInt()
        val pixels = IntArray(width * height) { white }
        assertEquals(false, ListPickerCheckmark.read(pixels, width, height, 540))
        for (y in 0 until height) for (x in 0 until width) {
            val dx = x - centerX
            val dy = y - centerY
            if (dx * dx + dy * dy <= 13 * 13) pixels[y * width + x] = dark
        }
        assertNull(ListPickerCheckmark.read(pixels, width, height, 540))
        for (y in 19..25) for (x in 32..36) pixels[y * width + x] = white
        assertEquals(true, ListPickerCheckmark.read(pixels, width, height, 540))
        pixels[0] = dark
        assertNull(ListPickerCheckmark.read(pixels, width, height, 540))
    }
}
