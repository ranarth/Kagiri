package ranarth.kagiri.core

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

enum class ImportKind {
    EPUB,
    FB2,
    CBZ,
    ZIP_IMAGES,
    TXT,
    PDF,
    UNKNOWN,
}

data class ImportMetadata(
    val kind: ImportKind,
    val title: String,
    val author: String? = null,
    val languageCode: String? = null,
    val series: String? = null,
    val volume: Float? = null,
    val chapter: Float? = null,
    val pageCount: Int? = null,
    val chapterCount: Int? = null,
    val coverEntryName: String? = null,
    val imageEntryNames: List<String> = emptyList(),
)

object ImportMetadataParser {
    private val imageExtensions = setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp")
    private val supportedExtensions = setOf("epub", "fb2", "cbz", "zip", "txt", "pdf")

    fun isSupported(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in supportedExtensions

    fun kindFor(fileName: String): ImportKind =
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "epub" -> ImportKind.EPUB
            "fb2" -> ImportKind.FB2
            "cbz" -> ImportKind.CBZ
            "zip" -> ImportKind.ZIP_IMAGES
            "txt" -> ImportKind.TXT
            "pdf" -> ImportKind.PDF
            else -> ImportKind.UNKNOWN
        }

    fun isNovelKind(kind: ImportKind): Boolean = kind == ImportKind.EPUB || kind == ImportKind.FB2 || kind == ImportKind.TXT

    fun parse(file: File): ImportMetadata =
        file.inputStream().use { parse(file.name, it) }

    fun parse(fileName: String, input: InputStream): ImportMetadata {
        val fromName = parseFileName(fileName)
        val parsed = runCatching {
            when (fromName.kind) {
                ImportKind.EPUB -> parseEpub(input, fromName)
                ImportKind.FB2 -> parseFb2(input, fromName)
                ImportKind.CBZ, ImportKind.ZIP_IMAGES -> parseImageArchive(input, fromName)
                ImportKind.TXT -> parseText(input, fromName)
                ImportKind.PDF, ImportKind.UNKNOWN -> fromName
            }
        }.getOrDefault(fromName)
        return parsed.copy(
            title = parsed.title.ifBlank { fromName.title },
            author = parsed.author ?: fromName.author,
            volume = parsed.volume ?: fromName.volume,
            chapter = parsed.chapter ?: fromName.chapter,
        )
    }

    fun parseFileName(fileName: String): ImportMetadata {
        val stem = fileName.substringBeforeLast('.', fileName).trim()
        var title = stem.replace('_', ' ').replace(Regex("\\s+"), " ").trim()
        var author: String? = null

        val bracketAuthor = Regex("^\\[([^\\]]+)]\\s*(.+)$").find(title)
        if (bracketAuthor != null) {
            author = bracketAuthor.groupValues[1].trim().takeIf { it.isNotBlank() }
            title = bracketAuthor.groupValues[2].trim()
        } else {
            val dashAuthor = Regex("^(.+?)\\s+-\\s+(.+)$").find(title)
            if (dashAuthor != null && dashAuthor.groupValues[1].length <= 40) {
                author = dashAuthor.groupValues[1].trim().takeIf { it.isNotBlank() }
                title = dashAuthor.groupValues[2].trim()
            }
        }

        val volume = Regex("(?i)\\b(?:vol(?:ume)?\\.?|v)\\s*(\\d+(?:\\.\\d+)?)\\b")
            .find(title)?.groupValues?.get(1)?.toFloatOrNull()
        val chapter = Regex("(?i)\\b(?:chapter|chap\\.?|ch\\.?|c)\\s*(\\d+(?:\\.\\d+)?)\\b")
            .find(title)?.groupValues?.get(1)?.toFloatOrNull()

        title = title
            .replace(Regex("(?i)\\b(?:vol(?:ume)?\\.?|v)\\s*\\d+(?:\\.\\d+)?\\b"), "")
            .replace(Regex("(?i)\\b(?:chapter|chap\\.?|ch\\.?|c)\\s*\\d+(?:\\.\\d+)?\\b"), "")
            .replace(Regex("\\s{2,}"), " ")
            .trim(' ', '-', '–', '—', ':', ',')

        return ImportMetadata(
            kind = kindFor(fileName),
            title = title.ifBlank { stem.ifBlank { "Imported book" } },
            author = author,
            volume = volume,
            chapter = chapter,
        )
    }

    val naturalOrder: Comparator<String> = Comparator { a, b -> compareNatural(a, b) }

    private fun compareNatural(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ca = a[i]
            val cb = b[j]
            if (ca.isDigit() && cb.isDigit()) {
                var endA = i
                while (endA < a.length && a[endA].isDigit()) endA++
                var endB = j
                while (endB < b.length && b[endB].isDigit()) endB++
                val numA = a.substring(i, endA).trimStart('0')
                val numB = b.substring(j, endB).trimStart('0')
                if (numA.length != numB.length) return numA.length - numB.length
                val byDigits = numA.compareTo(numB)
                if (byDigits != 0) return byDigits
                i = endA
                j = endB
            } else {
                val byChar = ca.lowercaseChar().compareTo(cb.lowercaseChar())
                if (byChar != 0) return byChar
                i++
                j++
            }
        }
        return (a.length - i) - (b.length - j)
    }

    private fun parseEpub(input: InputStream, fallback: ImportMetadata): ImportMetadata {
        val entries = readZipEntries(input, maxEntryBytes = 2_000_000)
        val container = entries["META-INF/container.xml"]?.toString(Charsets.UTF_8)
        val opfPath = container?.let { xml ->
            Regex("full-path\\s*=\\s*\"([^\"]+)\"").find(xml)?.groupValues?.get(1)
        } ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
        val opf = opfPath?.let { entries[it] } ?: return fallback
        val fields = parseOpf(opf)
        val opfDir = opfPath?.substringBeforeLast('/', "") ?: ""
        val coverHref = fields["coverHref"]
        val coverEntry = coverHref?.let { href ->
            val decoded = runCatching { java.net.URLDecoder.decode(href, "UTF-8") }.getOrDefault(href)
            listOf(decoded, if (opfDir.isBlank()) decoded else "$opfDir/$decoded")
                .firstOrNull { it in entries } ?: decoded
        }
        return fallback.copy(
            title = fields["title"]?.takeIf { it.isNotBlank() } ?: fallback.title,
            author = fields["creator"]?.takeIf { it.isNotBlank() } ?: fallback.author,
            languageCode = fields["language"]?.takeIf { it.isNotBlank() },
            coverEntryName = coverEntry,
        )
    }

    private fun parseOpf(opfBytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val creators = mutableListOf<Triple<String, String, String>>()
        val refinedRoles = mutableMapOf<String, String>()
        val coverItemIds = mutableSetOf<String>()
        var coverMetaId: String? = null
        val itemsById = mutableMapOf<String, Pair<String, String>>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }.newPullParser()
        parser.setInput(ByteArrayInputStream(opfBytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name.lowercase()) {
                    "title" -> if ("title" !in result) result["title"] = parser.nextText().trim()
                    "creator" -> {
                        val role = parser.getAttributeValue(
                            "http://www.idpf.org/2007/opf",
                            "role",
                        ) ?: parser.getAttributeValue(null, "role") ?: ""
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        parser.nextText().trim()
                            .takeIf { it.isNotBlank() }
                            ?.let { creators += Triple(it, role, id) }
                    }
                    "language" -> if ("language" !in result) result["language"] = parser.nextText().trim()
                    "meta" -> {
                        val name = parser.getAttributeValue(null, "name")
                        val content = parser.getAttributeValue(null, "content")
                        if (name == "cover" && !content.isNullOrBlank()) coverMetaId = content
                        val property = parser.getAttributeValue(null, "property")
                        val refines = parser.getAttributeValue(null, "refines")
                        if (property == "role" && refines != null &&
                            refines.startsWith("#")
                        ) {
                            parser.nextText().trim()
                                .takeIf { it.isNotBlank() }
                                ?.let { refinedRoles[refines.removePrefix("#")] = it }
                        }
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id").orEmpty()
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        val properties = parser.getAttributeValue(null, "properties").orEmpty()
                        if (id.isNotBlank() && href.isNotBlank()) {
                            itemsById[id] = href to properties
                            if ("cover-image" in properties) coverItemIds += id
                        }
                    }
                }
            }
            event = parser.next()
        }
        epubAuthorLine(
            creators.map { (name, role, id) ->
                name to role.ifBlank { refinedRoles[id].orEmpty() }
            },
        )?.let { result["creator"] = it }
        val coverId = coverItemIds.firstOrNull() ?: coverMetaId
        coverId?.let { itemsById[it]?.first }?.let { result["coverHref"] = it }
        return result
    }

    private fun parseFb2(input: InputStream, fallback: ImportMetadata): ImportMetadata {
        val fb2 = Fb2Parser.parse(input.readBytes()) ?: return fallback
        return fallback.copy(
            title = fb2.title ?: fallback.title,
            author = fb2.author ?: fallback.author,
            languageCode = fb2.languageCode,
            chapterCount = fb2.chapters.size.takeIf { it > 0 },
        )
    }

    private fun parseImageArchive(input: InputStream, fallback: ImportMetadata): ImportMetadata {
        val imageNames = mutableListOf<String>()
        var comicInfo: ByteArray? = null
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                val extension = name.substringAfterLast('.', "").lowercase()
                when {
                    entry.isDirectory -> Unit
                    name.substringAfterLast('/').equals("ComicInfo.xml", ignoreCase = true) ->
                        comicInfo = zip.readBytesCapped(1_000_000)
                    extension in imageExtensions && "__MACOSX" !in name -> imageNames += name
                    else -> zip.skipEntry()
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val sortedImages = imageNames.sortedWith(naturalOrder)
        val info = comicInfo?.let { parseComicInfo(it) }.orEmpty()
        return fallback.copy(
            title = info["title"]?.takeIf { it.isNotBlank() } ?: fallback.title,
            author = info["writer"]?.takeIf { it.isNotBlank() } ?: fallback.author,
            series = info["series"]?.takeIf { it.isNotBlank() },
            volume = info["volume"]?.toFloatOrNull() ?: fallback.volume,
            chapter = info["number"]?.toFloatOrNull() ?: fallback.chapter,
            languageCode = info["language"]?.takeIf { it.isNotBlank() },
            pageCount = sortedImages.size.takeIf { it > 0 },
            coverEntryName = sortedImages.firstOrNull(),
            imageEntryNames = sortedImages,
        )
    }

    private fun parseComicInfo(bytes: ByteArray): Map<String, String> {
        val wanted = mapOf(
            "title" to "title",
            "series" to "series",
            "writer" to "writer",
            "volume" to "volume",
            "number" to "number",
            "languageiso" to "language",
        )
        val result = mutableMapOf<String, String>()
        val parser = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()
        parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                val key = wanted[parser.name.lowercase()]
                if (key != null && key !in result) {
                    result[key] = parser.nextText().trim()
                }
            }
            event = parser.next()
        }
        return result
    }

    private fun parseText(input: InputStream, fallback: ImportMetadata): ImportMetadata {
        val text = input.readBytesCapped(4_000_000).toString(Charsets.UTF_8)
        val lines = text.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.toList()
        val chapterHeadings = lines.count { line ->
            Regex("(?i)^(chapter|chap\\.?|bab|prologue|epilogue)\\b").containsMatchIn(line)
        }
        val firstLine = lines.firstOrNull()
        val title = if (firstLine != null && firstLine.length in 2..120 && lines.size > 3) {
            firstLine
        } else {
            fallback.title
        }
        return fallback.copy(
            title = title,
            chapterCount = chapterHeadings.takeIf { it > 0 },
        )
    }

    private fun readZipEntries(input: InputStream, maxEntryBytes: Int): Map<String, ByteArray> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val extension = entry.name.substringAfterLast('.', "").lowercase()
                    if (extension in setOf("xml", "opf", "ncx", "xhtml", "html")) {
                        entries[entry.name] = zip.readBytesCapped(maxEntryBytes)
                    } else {
                        entries[entry.name] = ByteArray(0)
                        zip.skipEntry()
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun InputStream.readBytesCapped(maxBytes: Int): ByteArray {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val output = java.io.ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) break
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun ZipInputStream.skipEntry() {
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (read(buffer) > 0) {
            continue
        }
    }
}
