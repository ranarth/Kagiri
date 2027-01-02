package ranarth.kagiri.core

enum class LibraryCardStyle(val storageValue: String, val label: String) {
    MAT("mat", "Classic"),
    STATUS_ABOVE("status_above", "Header"),
    ON_COVER("on_cover", "Overlay"),
    ON_COVER_ABOVE("on_cover_above", "Overlay + Header"),
    PROGRESS_ABOVE("progress_above", "Progress"),
}

fun normalizeLibraryCardStyle(raw: String?): LibraryCardStyle =
    when (raw?.trim()?.lowercase()) {
        "above", "statusabove", "status_above" -> LibraryCardStyle.STATUS_ABOVE
        "oncover", "on_cover", "covertitle", "cover_title" -> LibraryCardStyle.ON_COVER
        "oncoverabove", "on_cover_above" -> LibraryCardStyle.ON_COVER_ABOVE
        "progressabove", "progress_above", "stats" -> LibraryCardStyle.PROGRESS_ABOVE
        else -> LibraryCardStyle.MAT
    }

fun normalizeLibraryColumns(raw: Int): Int = raw.coerceIn(2, 6)

fun <T> orderChapters(
    chapters: List<T>,
    newestFirst: Boolean,
    number: (T) -> Double?,
    tieBreaker: (T) -> Long,
): List<T> {
    // Books with unnumbered front matter (EPUB Cover/Contents) keep
    // their stored spine order instead of pushing those entries last.
    val oldestFirst = if (chapters.any { number(it) == null }) {
        chapters
    } else {
        chapters.sortedWith(
            compareBy<T> { number(it) ?: Double.MAX_VALUE }
                .thenBy(tieBreaker),
        )
    }
    return if (newestFirst) oldestFirst.reversed() else oldestFirst
}
