package ranarth.kagiri.screenshots

import ranarth.kagiri.data.ReadingStats
import ranarth.kagiri.data.SourceCatalogEntry
import ranarth.kagiri.ui.SampleBookUi
import ranarth.kagiri.ui.SampleChapterUi

object ScreenshotFixtures {
    private val now: Long = System.currentTimeMillis()
    private const val HOUR: Long = 3_600_000L
    private const val DAY: Long = 86_400_000L

    val emptyStats = ReadingStats(
        todayMinutes = 0,
        goalMinutes = 0,
        yesterdayMinutes = 0,
        weekMinutes = listOf(0, 0, 0, 0, 0, 0, 0),
        chaptersReadToday = 0,
    )

    val activeStats = ReadingStats(
        todayMinutes = 29,
        goalMinutes = 45,
        yesterdayMinutes = 11,
        weekMinutes = listOf(12, 20, 8, 25, 16, 31, 29),
        chaptersReadToday = 3,
    )

    private fun chapters(count: Int, readUpTo: Int): List<SampleChapterUi> =
        (count downTo 1).map { number ->
            SampleChapterUi(
                number = number.toString(),
                title = "Chapter $number",
                releaseDate = "",
                isRead = number <= readUpTo,
                dbId = number.toLong(),
                releaseDateMillis = now - (count - number) * DAY,
                progressPercent = if (number == readUpTo + 1) 23 else 0,
                isTranslated = number == readUpTo,
                isCurrent = number == readUpTo + 1,
                isDownloaded = number == readUpTo - 1,
                downloadStatus = if (number == readUpTo - 1) "COMPLETED" else null,
            )
        }

    val books: List<SampleBookUi> = listOf(
        SampleBookUi(
            id = "fixture-1",
            title = "Fixture Blade of the Glass Sea",
            author = "Fixture Author",
            source = "Komiku",
            status = "Ongoing",
            isCompleted = false,
            isLightNovel = false,
            genres = listOf("Action", "Fantasy", "Martial Arts"),
            description = "Fixture synopsis used only by screenshot tests to check " +
                "how the detail screen lays out a multi-line description under the " +
                "genre pills without overlapping the chapter list.",
            chapters = chapters(count = 14, readUpTo = 13),
            dbId = 1L,
            lastReadAt = now - 2 * HOUR,
            lastChapterId = 14L,
            progressPercent = 23,
            sourceId = "komiku",
            rating = 4.7f,
            ratingCount = 128,
        ),
        SampleBookUi(
            id = "fixture-2",
            title = "Fixture Notes from a Rainy Observatory",
            author = "Fixture Writer",
            source = "BacaKomik",
            status = "Ongoing",
            isCompleted = false,
            isLightNovel = false,
            genres = listOf("Drama", "Romance"),
            description = "Fixture synopsis.",
            chapters = chapters(count = 9, readUpTo = 9),
            dbId = 2L,
            lastReadAt = now - 5 * HOUR,
            progressPercent = 100,
            sourceId = "bacakomik",
        ),
        SampleBookUi(
            id = "fixture-3",
            title = "Fixture Midnight Courier",
            author = "Fixture Novelist",
            source = "AsuraScans",
            status = "Completed",
            isCompleted = true,
            isLightNovel = true,
            genres = listOf("Mystery", "Supernatural"),
            description = "Fixture synopsis.",
            chapters = chapters(count = 42, readUpTo = 40),
            dbId = 3L,
            lastReadAt = now - DAY,
            progressPercent = 95,
            sourceId = "asurascans",
        ),
        SampleBookUi(
            id = "fixture-4",
            title = "Fixture Sword Saint Returns",
            author = "Fixture Author",
            source = "Komiku",
            status = "Ongoing",
            isCompleted = false,
            isLightNovel = false,
            genres = listOf("Action", "Adventure"),
            description = "Fixture synopsis.",
            chapters = chapters(count = 120, readUpTo = 118),
            dbId = 4L,
            lastReadAt = now - 2 * DAY,
            progressPercent = 98,
            sourceId = "komiku",
        ),
        SampleBookUi(
            id = "fixture-5",
            title = "Fixture Quiet Library at Dusk",
            author = "Fixture Writer",
            source = "BacaKomik",
            status = "Ongoing",
            isCompleted = false,
            isLightNovel = true,
            genres = listOf("Slice of Life"),
            description = "Fixture synopsis.",
            chapters = chapters(count = 6, readUpTo = 2),
            dbId = 5L,
            lastReadAt = now - 3 * DAY,
            progressPercent = 33,
            sourceId = "bacakomik",
        ),
        SampleBookUi(
            id = "fixture-6",
            title = "Fixture Emperor of Embers",
            author = "Fixture Novelist",
            source = "AsuraScans",
            status = "Ongoing",
            isCompleted = false,
            isLightNovel = false,
            genres = listOf("Fantasy", "Action"),
            description = "Fixture synopsis.",
            chapters = chapters(count = 77, readUpTo = 70),
            dbId = 6L,
            lastReadAt = now - 4 * DAY,
            progressPercent = 90,
            sourceId = "asurascans",
        ),
    )

    val sources: List<SourceCatalogEntry> = listOf(
        SourceCatalogEntry(
            id = "komiku",
            name = "Komiku",
            language = "id",
            version = "0.1.0",
            url = "",
            icon = "",
            contentType = "manga",
        ),
        SourceCatalogEntry(
            id = "bacakomik",
            name = "BacaKomik",
            language = "id",
            version = "0.1.0",
            url = "",
            icon = "",
            contentType = "manga",
        ),
        SourceCatalogEntry(
            id = "asurascans",
            name = "AsuraScans",
            language = "en",
            version = "0.1.0",
            url = "",
            icon = "",
            contentType = "manga",
        ),
    )

    val savedCounts: Map<String, Int> = mapOf(
        "komiku" to 2,
        "bacakomik" to 2,
        "asurascans" to 2,
    )
}
