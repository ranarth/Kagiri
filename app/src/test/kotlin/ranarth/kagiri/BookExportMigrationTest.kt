package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.BookExportFormat
import ranarth.kagiri.core.BookExporter
import ranarth.kagiri.core.ExportBook
import ranarth.kagiri.core.ExportChapter
import ranarth.kagiri.core.ExportImage
import ranarth.kagiri.data.db.ChapterEntity
import ranarth.kagiri.data.matchMigrationChapters
import ranarth.kagiri.data.migrationTitleScore
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

class BookExportMigrationTest {
    @Test
    fun cbzContainsComicInfoCoverAndChapterPages() {
        val output = ByteArrayOutputStream()
        val summary = BookExporter.write(
            format = BookExportFormat.CBZ,
            book = ExportBook(
                title = "Test & Title",
                author = "Author",
                genres = listOf("Action"),
                cover = ExportImage("cover.png", bytes = byteArrayOf(1, 2, 3)),
            ),
            chapters = listOf(
                ExportChapter(
                    title = "Chapter 1",
                    number = 1.0,
                    images = listOf(
                        ExportImage("001.jpg", bytes = byteArrayOf(4)),
                        ExportImage("002.webp", bytes = byteArrayOf(5)),
                    ),
                ),
                ExportChapter(title = "Chapter 2", number = 2.0),
            ),
            totalChapters = 2,
            output = output,
        )

        assertEquals(1, summary.exportedChapters)
        assertEquals(1, summary.skippedChapters)
        assertEquals(2, summary.exportedPages)
        val entries = zipEntries(output.toByteArray())
        assertTrue(entries.containsKey("ComicInfo.xml"))
        assertTrue(entries.containsKey("000-cover.png"))
        assertTrue(entries.keys.any { it.endsWith("/001.jpg") })
        assertTrue(
            entries.getValue("ComicInfo.xml").toString(Charsets.UTF_8)
                .contains("Test &amp; Title"),
        )
    }

    @Test
    fun epubHasStoredMimetypeAndSanitizedChapterText() {
        val output = ByteArrayOutputStream()
        BookExporter.write(
            format = BookExportFormat.EPUB,
            book = ExportBook(title = "Novel", author = "Writer"),
            chapters = listOf(
                ExportChapter(
                    title = "Chapter 1",
                    number = 1.0,
                    html = "<p>Hello &amp; welcome</p><script>alert(1)</script>" +
                        "<p>Second<br>line</p>",
                ),
            ),
            totalChapters = 1,
            output = output,
        )

        val entries = zipEntries(output.toByteArray())
        assertEquals(
            "application/epub+zip",
            entries.getValue("mimetype").toString(Charsets.UTF_8),
        )
        assertTrue(entries.containsKey("META-INF/container.xml"))
        assertTrue(entries.containsKey("OEBPS/content.opf"))
        assertTrue(entries.containsKey("OEBPS/nav.xhtml"))
        val chapter = entries.getValue("OEBPS/chapter-0001.xhtml")
            .toString(Charsets.UTF_8)
        assertTrue(chapter.contains("Hello &amp; welcome"))
        assertTrue(chapter.contains("Second<br/>line"))
        assertTrue(!chapter.contains("alert"))
    }

    @Test
    fun migrationMatchesByNumberThenUniqueTitle() {
        val old = listOf(
            chapter(id = 1, bookId = 10, number = 1.0, title = "Start"),
            chapter(id = 2, bookId = 10, number = null, title = "Side Story!"),
            chapter(id = 3, bookId = 10, number = 3.0, title = "Missing"),
        )
        val target = listOf(
            chapter(id = 21, bookId = 20, number = 1.0, title = "Beginning"),
            chapter(id = 22, bookId = 20, number = 1.5, title = "Side story"),
            chapter(id = 23, bookId = 20, number = 4.0, title = "Later"),
        )

        val matches = matchMigrationChapters(old, target)

        assertEquals(21L, matches.getValue(1L).id)
        assertEquals(22L, matches.getValue(2L).id)
        assertTrue(3L !in matches)
        assertEquals(100, migrationTitleScore("A Title!", "a title"))
    }

    private fun chapter(
        id: Long,
        bookId: Long,
        number: Double?,
        title: String,
    ) = ChapterEntity(
        id = id,
        bookId = bookId,
        externalId = "chapter-$id",
        title = title,
        chapterNumber = number,
        url = "https://example.invalid/$id",
    )

    private fun zipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry: ZipEntry? = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes()
                entry = zip.nextEntry
            }
        }
        return entries
    }
}
