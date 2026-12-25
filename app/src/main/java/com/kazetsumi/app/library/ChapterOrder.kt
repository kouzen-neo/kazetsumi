package com.kazetsumi.app.library

import java.math.BigDecimal

/** Keeps Library chapters in series order; the reader, exports, and Continue reading rely on it. */
object ChapterOrder {
    /** Matches the head of a chapter label: "Vol. 2 · Chapter 12.5: Title" or "Chapter 7". */
    private val LABEL = Regex("""^(?:Vol\. (\d+(?:\.\d+)?))?(?:(?:^| · )Chapter (\d+(?:\.\d+)?))?""")

    private data class Position(
        val volume: BigDecimal?,
        val number: BigDecimal,
    )

    /**
     * [chapters] newest first by chapter number, whatever order they were downloaded in. A chapter
     * without a number stays right after the chapter downloaded before it. Volumes only count when
     * the series starts numbering again in each volume.
     */
    fun newestFirst(chapters: List<LibraryChapter>): List<LibraryChapter> {
        val downloaded = chapters.sortedByDescending { it.downloadedAt }.reversed()
        val positions = downloaded.map { positionOf(it.label) }
        val byVolume = numberingRestarts(positions.filterNotNull())
        var last: Position? = null
        return downloaded
            .zip(positions) { chapter, position -> chapter to (position ?: last).also { last = it } }
            .sortedWith { (_, a), (_, b) -> compare(a, b, byVolume) }
            .map { it.first }
            .reversed()
    }

    /** The chapter number in [label], or "" when it has none. */
    fun numberOf(label: String): String =
        LABEL
            .find(label)
            ?.groupValues
            ?.get(2)
            .orEmpty()

    private fun positionOf(label: String): Position? {
        val (volume, number) = LABEL.find(label)?.destructured ?: return null
        return number.toBigDecimalOrNull()?.let { Position(volume.toBigDecimalOrNull(), it) }
    }

    private fun numberingRestarts(positions: List<Position>): Boolean =
        positions
            .filter { it.volume != null }
            .groupBy({ it.number.stripTrailingZeros() }, { it.volume?.stripTrailingZeros() })
            .values
            .any { it.distinct().size > 1 }

    /** Chapters before the first numbered one come first; chapters not in a volume yet come last. */
    private fun compare(
        a: Position?,
        b: Position?,
        byVolume: Boolean,
    ): Int {
        if (a == null || b == null) return compareValues(a?.number, b?.number)
        val volumes = if (byVolume) compareValuesBy(a, b, nullsLast<BigDecimal>()) { it.volume } else 0
        return if (volumes != 0) volumes else a.number.compareTo(b.number)
    }
}
