package ranarth.kagiri.core

import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import ranarth.kagiri.ui.KagiriLocale

enum class BookExportFormat(val extension: String, val mimeType: String) {
    CBZ("cbz", "application/x-cbz"),
    EPUB("epub", "application/epub+zip"),
}

data class ExportImage(
    val name: String,
    val file: File? = null,
    val bytes: ByteArray? = null,
) {
    fun readBytes(): ByteArray = bytes ?: file?.takeIf { it.isFile }?.readBytes()
        ?: throw IOException(KagiriLocale.tr("Export image is missing: %s").format(name))
}

data class ExportChapter(
    val title: String,
    val number: Double? = null,
    val html: String? = null,
    val images: List<ExportImage> = emptyList(),
)

data class ExportBook(
    val title: String,
    val author: String? = null,
    val artist: String? = null,
    val description: String? = null,
    val genres: List<String> = emptyList(),
    val status: String? = null,
    val sourceName: String? = null,
    val sourceUrl: String? = null,
    val cover: ExportImage? = null,
    val language: String = "und",
)

data class ExportSummary(
    val exportedChapters: Int,
    val skippedChapters: Int,
    val exportedPages: Int = 0,
)

object BookExporter {
    fun suggestedFileName(title: String, format: BookExportFormat): String =
        "${safeFileName(title).ifBlank { "Kagiri book" }}.${format.extension}"

    fun write(
        format: BookExportFormat,
        book: ExportBook,
        chapters: List<ExportChapter>,
        totalChapters: Int,
        output: OutputStream,
        onProgress: (completed: Int, total: Int, label: String) -> Unit = { _, _, _ -> },
    ): ExportSummary {
        val exportable = chapters.filter { chapter ->
            when (format) {
                BookExportFormat.CBZ -> chapter.images.isNotEmpty()
                BookExportFormat.EPUB -> chapter.images.isNotEmpty() ||
                    !chapter.html.isNullOrBlank()
            }
        }
        if (exportable.isEmpty()) {
            throw IOException(
                when (format) {
                    BookExportFormat.CBZ ->
                        KagiriLocale.tr("No downloaded or local manga chapters are available to export as CBZ.")
                    BookExportFormat.EPUB ->
                        KagiriLocale.tr("No downloaded or local chapters are available to export as EPUB.")
                },
            )
        }
        val pages = when (format) {
            BookExportFormat.CBZ -> writeCbz(book, exportable, output, onProgress)
            BookExportFormat.EPUB -> writeEpub(book, exportable, output, onProgress)
        }
        return ExportSummary(
            exportedChapters = exportable.size,
            skippedChapters = (totalChapters - exportable.size).coerceAtLeast(0),
            exportedPages = pages,
        )
    }

    private fun writeCbz(
        book: ExportBook,
        chapters: List<ExportChapter>,
        output: OutputStream,
        onProgress: (Int, Int, String) -> Unit,
    ): Int {
        var pageCount = 0
        ZipOutputStream(output).use { zip ->
            zip.putText("ComicInfo.xml", comicInfoXml(book, chapters))
            book.cover?.let { cover ->
                val extension = imageExtension(cover.name)
                zip.putBytes("000-cover.$extension", cover.readBytes())
            }
            chapters.forEachIndexed { chapterIndex, chapter ->
                val folder = "%04d - %s".format(
                    chapterIndex + 1,
                    safeFileName(chapterDisplayTitle(chapter, chapterIndex)),
                )
                chapter.images.forEachIndexed { pageIndex, image ->
                    val extension = imageExtension(image.name)
                    zip.putBytes(
                        "$folder/%03d.$extension".format(pageIndex + 1),
                        image.readBytes(),
                    )
                    pageCount++
                }
                onProgress(chapterIndex + 1, chapters.size, chapter.title)
            }
        }
        return pageCount
    }

    private fun writeEpub(
        book: ExportBook,
        chapters: List<ExportChapter>,
        output: OutputStream,
        onProgress: (Int, Int, String) -> Unit,
    ): Int {
        var pageCount = 0
        val identifier = "urn:uuid:${UUID.randomUUID()}"
        val coverExtension = book.cover?.let { imageExtension(it.name) }
        val coverMediaType = coverExtension?.let(::imageMediaType)
        ZipOutputStream(output).use { zip ->
            zip.putStoredText("mimetype", "application/epub+zip")
            zip.putText(
                "META-INF/container.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
  <rootfiles><rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/></rootfiles>
</container>
""",
            )
            zip.putText("OEBPS/styles.css", EPUB_CSS)
            if (book.cover != null && coverExtension != null) {
                zip.putBytes("OEBPS/cover.$coverExtension", book.cover.readBytes())
                zip.putText(
                    "OEBPS/cover.xhtml",
                    xhtml(
                        title = book.title,
                        body = """<div class="cover"><img src="cover.$coverExtension" alt="${escapeXml(book.title)}"/></div>""",
                    ),
                )
            }
            chapters.forEachIndexed { chapterIndex, chapter ->
                val chapterId = "chapter-%04d".format(chapterIndex + 1)
                val body = if (chapter.images.isNotEmpty()) {
                    chapter.images.mapIndexed { pageIndex, image ->
                        val extension = imageExtension(image.name)
                        val imageName = "$chapterId-%03d.$extension".format(pageIndex + 1)
                        zip.putBytes("OEBPS/images/$imageName", image.readBytes())
                        pageCount++
                        """<div class="page"><img src="images/$imageName" alt="Page ${pageIndex + 1}"/></div>"""
                    }.joinToString("\n")
                } else {
                    htmlToXhtmlBody(chapter.html.orEmpty())
                }
                zip.putText(
                    "OEBPS/$chapterId.xhtml",
                    xhtml(
                        title = chapterDisplayTitle(chapter, chapterIndex),
                        body = "<h1>${escapeXml(chapterDisplayTitle(chapter, chapterIndex))}</h1>\n$body",
                    ),
                )
                onProgress(chapterIndex + 1, chapters.size, chapter.title)
            }
            zip.putText(
                "OEBPS/nav.xhtml",
                navXhtml(book, chapters, hasCover = book.cover != null),
            )
            zip.putText(
                "OEBPS/content.opf",
                contentOpf(
                    book = book,
                    chapters = chapters,
                    identifier = identifier,
                    coverExtension = coverExtension,
                    coverMediaType = coverMediaType,
                ),
            )
        }
        return pageCount
    }

    private fun comicInfoXml(book: ExportBook, chapters: List<ExportChapter>): String {
        fun element(name: String, value: String?): String =
            value?.takeIf { it.isNotBlank() }
                ?.let { "  <$name>${escapeXml(it)}</$name>\n" }
                .orEmpty()
        return """<?xml version="1.0" encoding="UTF-8"?>
<ComicInfo xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xmlns:xsd="http://www.w3.org/2001/XMLSchema">
${element("Title", book.title)}${element("Series", book.title)}${element("Writer", book.author)}${element("Penciller", book.artist)}${element("Summary", book.description)}${element("Genre", book.genres.joinToString(", "))}${element("Web", book.sourceUrl)}${element("Publisher", book.sourceName)}  <Count>${chapters.size}</Count>
  <Notes>Exported by Kagiri. Only downloaded or local chapters are included.</Notes>
</ComicInfo>
"""
    }

    private fun contentOpf(
        book: ExportBook,
        chapters: List<ExportChapter>,
        identifier: String,
        coverExtension: String?,
        coverMediaType: String?,
    ): String {
        val manifest = buildString {
            appendLine("""    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>""")
            appendLine("""    <item id="styles" href="styles.css" media-type="text/css"/>""")
            if (coverExtension != null && coverMediaType != null) {
                appendLine(
                    """    <item id="cover-image" href="cover.$coverExtension" media-type="$coverMediaType" properties="cover-image"/>""",
                )
                appendLine(
                    """    <item id="cover" href="cover.xhtml" media-type="application/xhtml+xml"/>""",
                )
            }
            chapters.forEachIndexed { index, chapter ->
                val id = "chapter-%04d".format(index + 1)
                appendLine(
                    """    <item id="$id" href="$id.xhtml" media-type="application/xhtml+xml"/>""",
                )
                chapter.images.forEachIndexed { pageIndex, image ->
                    val extension = imageExtension(image.name)
                    appendLine(
                        """    <item id="$id-image-${pageIndex + 1}" href="images/$id-%03d.$extension" media-type="${imageMediaType(extension)}"/>"""
                            .format(pageIndex + 1),
                    )
                }
            }
        }
        val spine = buildString {
            if (coverExtension != null) appendLine("""    <itemref idref="cover"/>""")
            chapters.indices.forEach { index ->
                appendLine(
                    """    <itemref idref="chapter-%04d"/>""".format(index + 1),
                )
            }
        }
        return """<?xml version="1.0" encoding="UTF-8"?>
<package xmlns="http://www.idpf.org/2007/opf" unique-identifier="book-id" version="3.0">
  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
    <dc:identifier id="book-id">${escapeXml(identifier)}</dc:identifier>
    <dc:title>${escapeXml(book.title)}</dc:title>
    <dc:language>${escapeXml(book.language.ifBlank { "und" })}</dc:language>
${book.author?.takeIf { it.isNotBlank() }?.let { "    <dc:creator>${escapeXml(it)}</dc:creator>\n" }.orEmpty()}${book.description?.takeIf { it.isNotBlank() }?.let { "    <dc:description>${escapeXml(it)}</dc:description>\n" }.orEmpty()}${book.genres.joinToString("") { "    <dc:subject>${escapeXml(it)}</dc:subject>\n" }}${book.sourceUrl?.takeIf { it.isNotBlank() }?.let { "    <dc:source>${escapeXml(it)}</dc:source>\n" }.orEmpty()}    <meta property="dcterms:modified">${java.time.Instant.now()}</meta>
  </metadata>
  <manifest>
$manifest  </manifest>
  <spine>
$spine  </spine>
</package>
"""
    }

    private fun navXhtml(
        book: ExportBook,
        chapters: List<ExportChapter>,
        hasCover: Boolean,
    ): String {
        val items = buildString {
            if (hasCover) appendLine("""      <li><a href="cover.xhtml">Cover</a></li>""")
            chapters.forEachIndexed { index, chapter ->
                appendLine(
                    """      <li><a href="chapter-%04d.xhtml">${escapeXml(chapterDisplayTitle(chapter, index))}</a></li>"""
                        .format(index + 1),
                )
            }
        }
        return xhtml(
            title = book.title,
            body = """<nav epub:type="toc"><h1>${escapeXml(book.title)}</h1><ol>
$items</ol></nav>""",
            epubNamespace = true,
        )
    }

    private fun xhtml(
        title: String,
        body: String,
        epubNamespace: Boolean = false,
    ): String = """<?xml version="1.0" encoding="UTF-8"?>
<html xmlns="http://www.w3.org/1999/xhtml"${if (epubNamespace) " xmlns:epub=\"http://www.idpf.org/2007/ops\"" else ""}>
<head><title>${escapeXml(title)}</title><link rel="stylesheet" type="text/css" href="styles.css"/></head>
<body>
$body
</body>
</html>
"""

    internal fun htmlToXhtmlBody(html: String): String {
        val withoutUnsafe = html
            .replace(Regex("(?is)<(script|style|iframe|object|embed|form)[^>]*>.*?</\\1>"), " ")
            .replace(Regex("(?is)<br\\s*/?>"), "\n")
            .replace(Regex("(?is)</(p|div|section|article|li|blockquote|h[1-6])>"), "\n\n")
            .replace(Regex("(?is)<li[^>]*>"), "• ")
        val text = decodeHtmlEntities(withoutUnsafe.replace(Regex("<[^>]+>"), " "))
            .replace(Regex("[ \\t\\x0B\\f\\r]+"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .trim()
        if (text.isBlank()) return "<p></p>"
        return text.split(Regex("\\n{2,}"))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString("\n") { paragraph ->
                "<p>${escapeXml(paragraph).replace("\n", "<br/>")}</p>"
            }
    }

    private fun decodeHtmlEntities(text: String): String =
        text.replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace(Regex("&#(\\d+);")) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString().orEmpty()
            }
            .replace(Regex("&#x([0-9a-fA-F]+);")) { match ->
                match.groupValues[1].toIntOrNull(16)?.toChar()?.toString().orEmpty()
            }

    private fun chapterDisplayTitle(chapter: ExportChapter, index: Int): String =
        chapter.title.ifBlank {
            chapter.number?.let { "Chapter ${formatNumber(it)}" }
                ?: "Chapter ${index + 1}"
        }

    private fun formatNumber(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()

    internal fun safeFileName(value: String): String = value
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '.')
        .take(120)
        .trim(' ', '.')

    private fun imageExtension(name: String): String =
        name.substringBefore('?').substringAfterLast('.', "jpg")
            .lowercase()
            .takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif", "avif") }
            ?: "jpg"

    private fun imageMediaType(extension: String): String = when (extension) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "avif" -> "image/avif"
        else -> "image/jpeg"
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun ZipOutputStream.putText(name: String, text: String) {
        putBytes(name, text.toByteArray(Charsets.UTF_8))
    }

    private fun ZipOutputStream.putStoredText(name: String, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val crc = CRC32().apply { update(bytes) }
        val entry = ZipEntry(name).apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            this.crc = crc.value
        }
        putNextEntry(entry)
        write(bytes)
        closeEntry()
    }

    private fun ZipOutputStream.putBytes(name: String, bytes: ByteArray) {
        putNextEntry(ZipEntry(name))
        write(bytes)
        closeEntry()
    }

    private const val EPUB_CSS = """
body { font-family: serif; line-height: 1.6; margin: 5%; }
h1 { font-size: 1.4em; line-height: 1.3; }
p { margin: 0 0 1em; }
.cover, .page { text-align: center; page-break-after: always; }
img { max-width: 100%; max-height: 100%; }
"""
}
