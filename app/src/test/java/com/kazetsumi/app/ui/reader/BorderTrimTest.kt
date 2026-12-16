package com.kazetsumi.app.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BorderTrimTest {
    private val white = 0xFFFFFFFF.toInt()
    private val ink = 0xFF404040.toInt()

    /** A [width] x [height] white page with ink inside the given box. */
    private fun page(
        width: Int,
        height: Int,
        box: TrimBounds,
    ): (Int, Int) -> Int = { x, y -> if (x in box.left until box.right && y in box.top until box.bottom) ink else white }

    @Test
    fun trimsWhiteMargins() {
        val inside = TrimBounds(10, 12, 90, 88)
        assertEquals(inside, BorderTrim.bounds(100, 100, page(100, 100, inside)))
    }

    @Test
    fun keepsPagesWithoutPlainBorder() {
        assertNull(BorderTrim.bounds(50, 50) { _, _ -> ink })
    }

    @Test
    fun neverCutsMoreThanAQuarter() {
        val tiny = TrimBounds(45, 45, 55, 55)
        val bounds = BorderTrim.bounds(100, 100, page(100, 100, tiny))!!
        assertEquals(TrimBounds(25, 25, 75, 75), bounds)
    }
}
