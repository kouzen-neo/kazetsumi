package com.kazetsumi.app.ui.reader

import android.graphics.Bitmap
import coil.size.Size
import coil.transform.Transformation

/** Crop box in pixels: [left] and [top] inclusive, [right] and [bottom] exclusive. */
data class TrimBounds(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
)

/** Finds and removes plain white or black borders around a page. */
object BorderTrim {
    /** Channel distance from the border colour that still counts as border. */
    private const val TOLERANCE = 24

    /** Borders are only near-white or near-black; anything else is artwork. */
    private const val LIGHT_MIN = 225
    private const val DARK_MAX = 30

    /** Never cut more than this share of a side, so pages with dark panels at the edge keep them. */
    private const val MAX_SHARE = 0.25f

    /** Pixels checked along a row or column, for speed. */
    private const val SAMPLE_STEP = 4

    private const val CHANNEL_MASK = 0xFF
    private const val RED_SHIFT = 16
    private const val GREEN_SHIFT = 8

    /** Bounds without the border, or null when there is nothing to trim. [pixel] returns ARGB. */
    fun bounds(
        width: Int,
        height: Int,
        pixel: (x: Int, y: Int) -> Int,
    ): TrimBounds? {
        if (width < 2 || height < 2) return null
        val reference = pixel(0, 0)
        if (!isPlain(reference)) return null

        fun rowPlain(y: Int) = (0 until width step SAMPLE_STEP).all { close(pixel(it, y), reference) }

        fun colPlain(x: Int) = (0 until height step SAMPLE_STEP).all { close(pixel(x, it), reference) }
        val maxX = (width * MAX_SHARE).toInt()
        val maxY = (height * MAX_SHARE).toInt()
        var top = 0
        while (top < maxY && rowPlain(top)) top++
        var bottom = height
        while (height - bottom < maxY && rowPlain(bottom - 1)) bottom--
        var left = 0
        while (left < maxX && colPlain(left)) left++
        var right = width
        while (width - right < maxX && colPlain(right - 1)) right--
        if (top == 0 && left == 0 && bottom == height && right == width) return null
        return TrimBounds(left, top, right, bottom)
    }

    fun trim(bitmap: Bitmap): Bitmap {
        val box = bounds(bitmap.width, bitmap.height) { x, y -> bitmap.getPixel(x, y) } ?: return bitmap
        return Bitmap.createBitmap(bitmap, box.left, box.top, box.right - box.left, box.bottom - box.top)
    }

    private fun channels(argb: Int) =
        Triple(argb shr RED_SHIFT and CHANNEL_MASK, argb shr GREEN_SHIFT and CHANNEL_MASK, argb and CHANNEL_MASK)

    private fun isPlain(argb: Int): Boolean {
        val (r, g, b) = channels(argb)
        return (r >= LIGHT_MIN && g >= LIGHT_MIN && b >= LIGHT_MIN) || (r <= DARK_MAX && g <= DARK_MAX && b <= DARK_MAX)
    }

    private fun close(
        a: Int,
        b: Int,
    ): Boolean {
        val (r1, g1, b1) = channels(a)
        val (r2, g2, b2) = channels(b)
        return kotlin.math.abs(r1 - r2) <= TOLERANCE && kotlin.math.abs(g1 - g2) <= TOLERANCE && kotlin.math.abs(b1 - b2) <= TOLERANCE
    }
}

/** Coil transformation that applies [BorderTrim]. */
class TrimBordersTransformation : Transformation {
    override val cacheKey: String = "kazetsumi-trim-borders"

    override suspend fun transform(
        input: Bitmap,
        size: Size,
    ): Bitmap = BorderTrim.trim(input)
}
