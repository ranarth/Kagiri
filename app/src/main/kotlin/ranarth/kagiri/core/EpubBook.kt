package ranarth.kagiri.core

import org.jsoup.Jsoup
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.File
import java.net.URLDecoder
import java.util.zip.ZipFile

data class EpubChapter(
    val title: String,
    val entryPath: String,
    val fragment: String? = null,
    val sizeBytes: Long? = null,
)

data class EpubBook(
    val title: String?,
    val author: String?,
    val description: String?,
    val languageCode: String?,
    val genres: List<String>,
    val coverEntryPath: String?,
    val chapters: List<EpubChapter>,
)

object EpubParser {
    private data class ManifestItem(
        val id: String,
        val href: String,
        val mediaType: String,
        val properties: String,
    )

    fun parse(file: File): EpubBook? = runCatching {
        ZipFile(file).use { zip ->
            val zipEntries = zip.entries().toList().filter { !it.isDirectory }
            val entryNames = zipEntries.map { it.name }
            val entrySizes = zipEntries.associate { entry ->
                entry.name to when {
                    entry.size >= 0L -> entry.size
                    entry.compressedSize >= 0L -> entry.compressedSize
                    else -> null
                }
            }
            val nameSet = entryNames.toSet()
            val container = readEntry(zip, "META-INF/container.xml")
                ?.toString(Charsets.UTF_8)
            val opfPath = container?.let { xml ->
                Regex("""full-path\s*=\s*"([^"]+)"""").find(xml)?.groupValues?.get(1)
            }?.let { normalizePath("", it) }
                ?: entryNames.firstOrNull { it.endsWith(".opf", ignoreCase = true) }
                ?: return null
            val opfBytes = readEntry(zip, opfPath) ?: return null
            val opfDir = opfPath.substringBeforeLast('/', "")

            val titles = mutableListOf<String>()
            val creators = mutableListOf<Pair<String, String>>()
            var description: String? = null
            var language: String? = null
            val subjects = mutableListOf<String>()
            var coverMetaId: String? = null
            val manifest = linkedMapOf<String, ManifestItem>()
            val spineIds = mutableListOf<String>()
            var spineTocId: String? = null
            var guideCoverHref: String? = null

            val parser = XmlPullParserFactory.newInstance()
                .apply { isNamespaceAware = true }
                .newPullParser()
            parser.setInput(ByteArrayInputStream(opfBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "title" -> parser.nextText().trim()
                            .takeIf { it.isNotBlank() }?.let { titles += it }
                        "creator" -> {
                            val role = parser.getAttributeValue(
                                "http://www.idpf.org/2007/opf",
                                "role",
                            ) ?: parser.getAttributeValue(null, "role") ?: ""
                            parser.nextText().trim()
                                .takeIf { it.isNotBlank() }
                                ?.let { creators += it to role }
                        }
                        "description" -> if (description == null) {
                            description = parser.nextText().trim()
                                .takeIf { it.isNotBlank() }
                                ?.let { Jsoup.parse(it).text().trim() }
                                ?.takeIf { it.isNotBlank() }
                        }
                        "language" -> if (language == null) {
                            language = parser.nextText().trim().takeIf { it.isNotBlank() }
                        }
                        "subject" -> parser.nextText().trim()
                            .takeIf { it.isNotBlank() }?.let { subjects += it }
                        "meta" -> {
                            val name = parser.getAttributeValue(null, "name")
                            val content = parser.getAttributeValue(null, "content")
                            if (name == "cover" && !content.isNullOrBlank()) {
                                coverMetaId = content
                            }
                        }
                        "item" -> {
                            val id = parser.getAttributeValue(null, "id").orEmpty()
                            val href = parser.getAttributeValue(null, "href").orEmpty()
                            if (id.isNotBlank() && href.isNotBlank()) {
                                manifest[id] = ManifestItem(
                                    id = id,
                                    href = href,
                                    mediaType = parser.getAttributeValue(null, "media-type")
                                        .orEmpty(),
                                    properties = parser.getAttributeValue(null, "properties")
                                        .orEmpty(),
                                )
                            }
                        }
                        "spine" -> {
                            spineTocId = parser.getAttributeValue(null, "toc")
                        }
                        "itemref" -> {
                            val idref = parser.getAttributeValue(null, "idref").orEmpty()
                            val linear = parser.getAttributeValue(null, "linear")
                            if (idref.isNotBlank() && linear != "no") spineIds += idref
                        }
                        "reference" -> {
                            val type = parser.getAttributeValue(null, "type").orEmpty()
                            val href = parser.getAttributeValue(null, "href").orEmpty()
                            if (type == "cover" && href.isNotBlank()) guideCoverHref = href
                        }
                    }
                }
                event = parser.next()
            }

            val spinePaths = spineIds.mapNotNull { id ->
                manifest[id]?.takeIf { item ->
                    item.mediaType.contains("html", ignoreCase = true) ||
                        item.href.endsWith(".xhtml", ignoreCase = true) ||
                        item.href.endsWith(".html", ignoreCase = true) ||
                        item.href.endsWith(".htm", ignoreCase = true)
                }?.let { normalizePath(opfDir, it.href) }
            }.filter { it in nameSet }

            val navItem = manifest.values.firstOrNull { "nav" in it.properties.split(' ') }
            val ncxItem = spineTocId?.let { manifest[it] }
                ?: manifest.values.firstOrNull {
                    it.mediaType.contains("ncx", ignoreCase = true) ||
                        it.href.endsWith(".ncx", ignoreCase = true)
                }

            val tocChapters = mutableListOf<EpubChapter>()
            if (navItem != null) {
                val navPath = normalizePath(opfDir, navItem.href)
                readEntry(zip, navPath)?.let { bytes ->
                    tocChapters += parseNavToc(bytes, navPath.substringBeforeLast('/', ""))
                }
            }
            if (tocChapters.isEmpty() && ncxItem != null) {
                val ncxPath = normalizePath(opfDir, ncxItem.href)
                readEntry(zip, ncxPath)?.let { bytes ->
                    tocChapters += parseNcxToc(bytes, ncxPath.substringBeforeLast('/', ""))
                }
            }

            val spineSet = spinePaths.toSet()
            val tocInSpine = tocChapters
                .filter { it.entryPath in spineSet }
                .distinctBy { it.entryPath to it.fragment }
            val chapters = if (tocInSpine.size >= 2) {
                tocInSpine
            } else {
                spinePaths.mapIndexed { index, path ->
                    EpubChapter(
                        title = chapterTitleFromDocument(zip, path)
                            ?: "Chapter ${index + 1}",
                        entryPath = path,
                    )
                }
            }

            val sizedChapters = chapters.map { chapter ->
                chapter.copy(sizeBytes = entrySizes[chapter.entryPath])
            }

            val coverEntry = findCoverEntry(
                zip = zip,
                manifest = manifest.values.toList(),
                opfDir = opfDir,
                coverMetaId = coverMetaId,
                guideCoverHref = guideCoverHref,
                nameSet = nameSet,
                spinePaths = spinePaths,
            )

            val title = titles.firstOrNull()?.let { main ->
                val extra = titles.drop(1).firstOrNull { candidate ->
                    candidate.isNotBlank() &&
                        !main.contains(candidate, ignoreCase = true) &&
                        !candidate.contains(main, ignoreCase = true)
                }
                if (extra != null) "$main: $extra" else main
            }
            val author = creators
                .sortedBy { if (it.second == "aut") 0 else 1 }
                .map { it.first }
                .distinct()
                .joinToString(", ")
                .takeIf { it.isNotBlank() }

            EpubBook(
                title = title,
                author = author,
                description = description,
                languageCode = language,
                genres = subjects.distinct(),
                coverEntryPath = coverEntry,
                chapters = sizedChapters,
            )
        }
    }.getOrNull()

    fun extractEntry(file: File, entryPath: String, destination: File): Boolean =
        runCatching {
            ZipFile(file).use { zip ->
                val entry = zip.getEntry(entryPath) ?: return false
                destination.parentFile?.mkdirs()
                zip.getInputStream(entry).use { input ->
                    destination.outputStream().use { output -> input.copyTo(output) }
                }
                destination.isFile && destination.length() > 0L
            }
        }.getOrDefault(false)

    fun chapterHtml(
        file: File,
        entryPath: String,
        fragment: String?,
        imageDir: File? = null,
    ): String? =
        runCatching {
            ZipFile(file).use { zip ->
                val bytes = readEntry(zip, entryPath, maxBytes = 8_000_000)
                    ?: return null
                val document = Jsoup.parse(bytes.toString(Charsets.UTF_8))
                document.select("script, style, nav").remove()
                val root = fragment?.takeIf { it.isNotBlank() }
                    ?.let { document.getElementById(it) }
                    ?.takeIf { element ->
                        element.text().trim().length > 200 ||
                            element.select("img, image, object, picture").isNotEmpty() ||
                            element.tagName() in setOf("section", "article", "div")
                    }
                    ?: document.body()
                val baseDir = entryPath.substringBeforeLast('/', "")
                root.select("img, image, object, picture, source").forEach { element ->
                    val raw = imageUrlFromElement(element) ?: return@forEach
                    val resolved = resolveEpubImage(
                        zip = zip,
                        baseDir = baseDir,
                        rawUrl = raw,
                        imageDir = imageDir,
                    ) ?: return@forEach
                    when (element.tagName().lowercase()) {
                        "img", "source" -> {
                            element.attr("src", resolved)
                            element.removeAttr("srcset")
                        }
                        "image" -> {
                            element.attr("href", resolved)
                            element.attr("xlink:href", resolved)
                        }
                        "object" -> element.attr("data", resolved)
                        "picture" -> {
                            val img = element.selectFirst("img")
                            if (img != null) {
                                img.attr("src", resolved)
                                img.removeAttr("srcset")
                            } else {
                                element.html(
                                    "<img src=\"${escapeHtmlAttribute(resolved)}\" alt=\"\">",
                                )
                            }
                        }
                    }
                }
                val blocks = htmlToNovelBlocks(root.outerHtml())
                blocks.joinToString("\n") { block ->
                    when (block) {
                        is NovelBlock.Text -> "<p>${escapeHtml(block.text)}</p>"
                        is NovelBlock.Image ->
                            "<p><img src=\"${escapeHtmlAttribute(block.url)}\" " +
                                "alt=\"${escapeHtmlAttribute(block.alt)}\"></p>"
                    }
                }.takeIf { it.isNotBlank() }
            }
        }.getOrNull()

    private fun resolveEpubImage(
        zip: ZipFile,
        baseDir: String,
        rawUrl: String,
        imageDir: File?,
    ): String? {
        val raw = rawUrl.trim()
        if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true) ||
            raw.startsWith("data:image/", ignoreCase = true)
        ) {
            return raw
        }
        val path = normalizePath(baseDir, raw.substringBefore('#').substringBefore('?'))
        if (!isImagePath(path)) return null
        val entry = zip.getEntry(path) ?: zip.entries().toList().firstOrNull {
            it.name.equals(path, ignoreCase = true)
        } ?: return null
        if (imageDir == null) return entry.name
        imageDir.mkdirs()
        val extension = entry.name.substringAfterLast('.', "jpg").lowercase()
        val destination = File(
            imageDir,
            "${entry.name.hashCode().toUInt().toString(16)}.$extension",
        )
        if (!destination.isFile || destination.length() == 0L) {
            zip.getInputStream(entry).use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
        }
        return if (destination.isFile && destination.length() > 0L) {
            destination.toURI().toString()
        } else {
            null
        }
    }

    private fun escapeHtmlAttribute(text: String): String =
        escapeHtml(text).replace("\"", "&quot;")

    private fun findCoverEntry(
        zip: ZipFile,
        manifest: List<ManifestItem>,
        opfDir: String,
        coverMetaId: String?,
        guideCoverHref: String?,
        nameSet: Set<String>,
        spinePaths: List<String>,
    ): String? {
        fun imagePath(item: ManifestItem?): String? {
            if (item == null) return null
            val path = normalizePath(opfDir, item.href)
            return path.takeIf { it in nameSet && isImagePath(it) }
        }

        imagePath(manifest.firstOrNull { "cover-image" in it.properties.split(' ') })
            ?.let { return it }
        imagePath(manifest.firstOrNull { it.id == coverMetaId })?.let { return it }

        if (!guideCoverHref.isNullOrBlank()) {
            val guidePath = normalizePath(opfDir, guideCoverHref.substringBefore('#'))
            if (isImagePath(guidePath) && guidePath in nameSet) return guidePath
            coverImageFromPage(zip, guidePath)?.let { return it }
        }

        imagePath(
            manifest.firstOrNull { item ->
                (item.id.contains("cover", ignoreCase = true) ||
                    item.href.contains("cover", ignoreCase = true)) &&
                    item.mediaType.startsWith("image/", ignoreCase = true)
            },
        )?.let { return it }

        spinePaths.firstOrNull()?.let { firstPage ->
            coverImageFromPage(zip, firstPage)?.let { return it }
        }

        return manifest
            .filter { it.mediaType.startsWith("image/", ignoreCase = true) }
            .map { normalizePath(opfDir, it.href) }
            .firstOrNull { it in nameSet }
    }

    private fun coverImageFromPage(zip: ZipFile, pagePath: String): String? {
        val bytes = readEntry(zip, pagePath) ?: return null
        val document = Jsoup.parse(bytes.toString(Charsets.UTF_8))
        val src = document.select("img, image, object, picture, source")
            .firstNotNullOfOrNull { element -> imageUrlFromElement(element) }
            ?: return null
        val path = normalizePath(pagePath.substringBeforeLast('/', ""), src.substringBefore('#'))
        return path.takeIf { isImagePath(it) }
    }

    private fun parseNavToc(bytes: ByteArray, baseDir: String): List<EpubChapter> {
        val document = Jsoup.parse(bytes.toString(Charsets.UTF_8))
        val tocNav = document.select("nav").firstOrNull { nav ->
            nav.attr("epub:type").contains("toc") || nav.attr("type").contains("toc")
        } ?: document.body()
        return tocNav.select("a[href]").mapNotNull { anchor ->
            val href = anchor.attr("href").trim()
            val title = anchor.text().trim()
            if (href.isBlank() || title.isBlank()) {
                null
            } else {
                EpubChapter(
                    title = title,
                    entryPath = normalizePath(baseDir, href.substringBefore('#')),
                    fragment = href.substringAfter('#', "").takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private fun parseNcxToc(bytes: ByteArray, baseDir: String): List<EpubChapter> {
        val chapters = mutableListOf<EpubChapter>()
        runCatching {
            val parser = XmlPullParserFactory.newInstance()
                .apply { isNamespaceAware = true }
                .newPullParser()
            parser.setInput(ByteArrayInputStream(bytes), "UTF-8")
            var pendingTitle: String? = null
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "text" -> pendingTitle = parser.nextText().trim()
                            .takeIf { it.isNotBlank() } ?: pendingTitle
                        "content" -> {
                            val src = parser.getAttributeValue(null, "src").orEmpty()
                            val title = pendingTitle
                            if (src.isNotBlank() && !title.isNullOrBlank()) {
                                chapters += EpubChapter(
                                    title = title,
                                    entryPath = normalizePath(
                                        baseDir,
                                        src.substringBefore('#'),
                                    ),
                                    fragment = src.substringAfter('#', "")
                                        .takeIf { it.isNotBlank() },
                                )
                            }
                            pendingTitle = null
                        }
                    }
                }
                event = parser.next()
            }
        }
        return chapters
    }

    private fun chapterTitleFromDocument(zip: ZipFile, path: String): String? {
        val bytes = readEntry(zip, path) ?: return null
        val document = Jsoup.parse(bytes.toString(Charsets.UTF_8))
        return document.select("h1, h2, title").firstOrNull()
            ?.text()?.trim()?.takeIf { it.isNotBlank() && it.length <= 120 }
    }

    private fun readEntry(
        zip: ZipFile,
        path: String,
        maxBytes: Int = 4_000_000,
    ): ByteArray? {
        val entry = zip.getEntry(path) ?: return null
        if (entry.size > maxBytes) return null
        return zip.getInputStream(entry).use { it.readBytes() }
    }

    private fun isImagePath(path: String): Boolean =
        path.substringAfterLast('.', "").lowercase() in
            setOf("jpg", "jpeg", "png", "webp", "gif", "avif", "bmp", "svg")

    private fun normalizePath(baseDir: String, href: String): String {
        val decoded = runCatching {
            URLDecoder.decode(href, "UTF-8")
        }.getOrDefault(href).replace('\\', '/')
        val combined = when {
            decoded.startsWith("/") -> decoded.trimStart('/')
            baseDir.isBlank() -> decoded
            else -> "$baseDir/$decoded"
        }
        val parts = mutableListOf<String>()
        for (part in combined.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return parts.joinToString("/")
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
