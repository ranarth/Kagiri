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
    val entryPaths: List<String> = listOf(entryPath),
    val endFragment: String? = null,
    val number: Double? = null,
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

/**
 * Author line from dc:creator entries: authors first, then illustrators.
 * Translators, editors and other contributor roles never appear; creators
 * without a role are used only when no credited role exists.
 */
internal fun epubAuthorLine(creators: List<Pair<String, String>>): String? {
    fun normalized(role: String): String = when (role.trim().lowercase()) {
        "aut", "author" -> "aut"
        "ill", "illustrator", "art", "artist" -> "ill"
        else -> role.trim().lowercase()
    }
    val credited = creators
        .map { it.first to normalized(it.second) }
        .filter { it.second == "aut" || it.second == "ill" }
        .sortedBy { if (it.second == "aut") 0 else 1 }
    val chosen = credited.ifEmpty {
        creators.filter { it.second.isBlank() }
    }
    return chosen.map { it.first }.distinct()
        .joinToString(", ")
        .takeIf { it.isNotBlank() }
}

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
            val creators = mutableListOf<Triple<String, String, String>>()
            val refinedRoles = mutableMapOf<String, String>()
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
                            val id = parser.getAttributeValue(null, "id").orEmpty()
                            parser.nextText().trim()
                                .takeIf { it.isNotBlank() }
                                ?.let { creators += Triple(it, role, id) }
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
                            if (idref.isNotBlank()) spineIds += idref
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

            // Spine documents keep their book order, including
            // linear="no" documents: the nav/contents page and
            // illustration pages are real content readers show in
            // sequence, not metadata to drop.
            val navPath = navItem?.let { normalizePath(opfDir, it.href) }
                ?.takeIf { it in nameSet }
            val firstTocIsFrontMatter = tocChapters
                .firstOrNull { it.entryPath in spinePaths.toSet() }
                ?.let { epubChapterNumber(it.title) == null } == true
            val contentSpine = if (
                navPath != null && navPath !in spinePaths &&
                spinePaths.isNotEmpty() && firstTocIsFrontMatter
            ) {
                // Contents page outside the spine still belongs after
                // the cover in the opening front-matter chapter.
                spinePaths.toMutableList().apply { add(1, navPath) }
            } else {
                spinePaths
            }
            val spineIndex = contentSpine.withIndex()
                .associate { (index, path) -> path to index }
            val tocInSpine = tocChapters
                .filter { it.entryPath in spineIndex }
                .distinctBy { it.entryPath to it.fragment }
                .sortedBy { spineIndex[it.entryPath] }
            val chapters = if (tocInSpine.size >= 2) {
                // A TOC entry owns every spine document until the next TOC
                // entry. Documents between entries (title pages,
                // illustration pages, split scenes) belong to the chapter
                // instead of being dropped; documents before the first
                // entry (cover/front matter) join the first chapter.
                tocInSpine.mapIndexed { index, chapter ->
                    val start = spineIndex.getValue(chapter.entryPath)
                    val next = tocInSpine.getOrNull(index + 1)
                    val nextStart = next?.let { spineIndex.getValue(it.entryPath) }
                    val from = if (index == 0) 0 else start
                    val until = when {
                        nextStart == null -> contentSpine.size
                        nextStart > start -> nextStart
                        else -> start + 1
                    }
                    val paths = contentSpine.subList(from, until)
                    chapter.copy(
                        entryPaths = paths,
                        endFragment = next?.fragment
                            ?.takeIf { nextStart == start },
                        number = epubChapterNumber(chapter.title),
                    )
                }
            } else {
                contentSpine.mapIndexed { index, path ->
                    val title = chapterTitleFromDocument(zip, path)
                        ?: "Chapter ${index + 1}"
                    EpubChapter(
                        title = title,
                        entryPath = path,
                        entryPaths = listOf(path),
                        number = epubChapterNumber(title),
                    )
                }
            }

            val sizedChapters = assignChapterNumbers(chapters).map { chapter ->
                val sizes = chapter.entryPaths.distinct()
                    .mapNotNull { entrySizes[it] }
                chapter.copy(
                    sizeBytes = sizes.takeIf { it.isNotEmpty() }?.sum(),
                )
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
            val author = epubAuthorLine(
                creators.map { (name, role, id) ->
                    name to role.ifBlank { refinedRoles[id].orEmpty() }
                },
            )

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
                val entry = zip.getEntry(entryPath)
                    ?: zip.entries().toList().firstOrNull {
                        it.name.equals(entryPath, ignoreCase = true)
                    }
                    ?: return false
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
            val parsedBook = parse(file)
            val chapter = parsedBook?.chapters?.firstOrNull {
                it.entryPath == entryPath && it.fragment == fragment
            } ?: parsedBook?.chapters?.firstOrNull {
                it.entryPath.equals(entryPath, ignoreCase = true)
            }
            val entryPaths = chapter?.entryPaths?.takeIf { it.isNotEmpty() }
                ?: listOf(entryPath)
            ZipFile(file).use { zip ->
                val blocks = mutableListOf<NovelBlock>()
                entryPaths.forEachIndexed { index, path ->
                    val startFragment = fragment
                        ?.takeIf { path == entryPath }
                    val endFragment = chapter?.endFragment
                        ?.takeIf { index == entryPaths.lastIndex }
                    blocks += documentBlocks(
                        zip = zip,
                        entryPath = path,
                        startFragment = startFragment,
                        endFragment = endFragment,
                        imageDir = imageDir,
                    )
                }
                val looksLikeCoverChapter = chapter?.title
                    ?.contains("cover", ignoreCase = true) == true ||
                    entryPath.contains("cover", ignoreCase = true) ||
                    parsedBook?.chapters?.firstOrNull() == chapter
                if (blocks.isEmpty() && looksLikeCoverChapter) {
                    // Image-only front matter whose markup yielded no
                    // blocks still shows the book cover instead of an
                    // empty chapter.
                    parsedBook?.coverEntryPath?.let { coverPath ->
                        resolveEpubImage(
                            zip = zip,
                            baseDir = "",
                            rawUrl = "/$coverPath",
                            imageDir = imageDir,
                        )?.let { url -> blocks += NovelBlock.Image(url, "Cover") }
                    }
                }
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

    private fun documentBlocks(
        zip: ZipFile,
        entryPath: String,
        startFragment: String?,
        endFragment: String?,
        imageDir: File?,
    ): List<NovelBlock> {
        val bytes = readEntry(zip, entryPath, maxBytes = 8_000_000)
            ?: return emptyList()
        val document = Jsoup.parse(bytes.toString(Charsets.UTF_8))
        val baseDir = entryPath.substringBeforeLast('/', "")
        applyCssBackgroundImages(zip, document, baseDir)
        document.select("script, style").remove()
        // Unwrap nav instead of dropping it: an EPUB contents page is
        // a nav element whose list must stay readable in the chapter.
        document.select("nav").forEach { it.unwrap() }
        var root: org.jsoup.nodes.Element = document.body()
        startFragment?.takeIf { it.isNotBlank() }
            ?.let { document.getElementById(it) }
            ?.let { element -> root = sliceFrom(element) }
        endFragment?.takeIf { it.isNotBlank() }
            ?.let { root.getElementById(it) }
            ?.let { element -> root = sliceUntil(root, element) }
        root.select("img, image, object, picture, source, input, embed").forEach { element ->
            val raw = imageUrlFromElement(element) ?: return@forEach
            val resolved = resolveEpubImage(
                zip = zip,
                baseDir = baseDir,
                rawUrl = raw,
                imageDir = imageDir,
            ) ?: return@forEach
            when (element.tagName().lowercase()) {
                "img", "source", "input" -> {
                    element.attr("src", resolved)
                    element.removeAttr("srcset")
                }
                "image" -> {
                    element.attr("href", resolved)
                    element.attr("xlink:href", resolved)
                }
                "object" -> element.attr("data", resolved)
                "embed" -> element.attr("src", resolved)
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
        return htmlToNovelBlocks(root.outerHtml())
    }

    private fun sliceFrom(
        element: org.jsoup.nodes.Element,
    ): org.jsoup.nodes.Element {
        // The fragment element, then everything after it in document
        // order: following siblings at each ancestor level up to body.
        val wrapper = org.jsoup.nodes.Element("div")
        var current: org.jsoup.nodes.Node = element
        var first = true
        while (true) {
            val parent = current.parent()
            if (parent == null || parent is org.jsoup.nodes.Document) break
            val siblings = parent.childNodes()
            val index = siblings.indexOf(current)
            if (index < 0) break
            val from = if (first) index else index + 1
            siblings.drop(from).forEach { sibling ->
                wrapper.appendChild(sibling.clone())
            }
            first = false
            if (parent.nodeName().lowercase() == "body") break
            current = parent
        }
        return if (wrapper.childNodeSize() == 0) element else wrapper
    }

    private fun sliceUntil(
        root: org.jsoup.nodes.Element,
        element: org.jsoup.nodes.Element,
    ): org.jsoup.nodes.Element {
        var current: org.jsoup.nodes.Node? = element
        while (current != null && current != root) {
            val parent = current.parent() ?: break
            val siblings = parent.childNodes()
            val index = siblings.indexOf(current)
            if (index >= 0) {
                siblings.drop(index).forEach { it.remove() }
            }
            current = parent
        }
        return root
    }

    private fun applyCssBackgroundImages(
        zip: ZipFile,
        document: org.jsoup.nodes.Document,
        baseDir: String,
    ) {
        val cssTexts = mutableListOf<Pair<String, String>>()
        document.select("style").forEach { style ->
            cssTexts += baseDir to style.data()
        }
        document.select("link[href]").forEach { link ->
            if (!link.attr("rel").contains("stylesheet", ignoreCase = true)) {
                return@forEach
            }
            val cssPath = normalizePath(
                baseDir,
                link.attr("href").substringBefore('#').substringBefore('?'),
            )
            readEntry(zip, cssPath)?.let { bytes ->
                cssTexts += cssPath.substringBeforeLast('/', "") to
                    bytes.toString(Charsets.UTF_8)
            }
        }
        val urlPattern = Regex(
            """url\(\s*['"]?([^'")]+)['"]?\s*\)""",
        )
        cssTexts.forEach { (cssDir, css) ->
            Regex("""([^{}]+)\{([^{}]*)}""").findAll(css).forEach { rule ->
                val declarations = rule.groupValues[2]
                if (!declarations.contains("background", ignoreCase = true)) {
                    return@forEach
                }
                val raw = urlPattern.find(declarations)
                    ?.groupValues?.get(1)?.trim() ?: return@forEach
                if (!isImagePath(raw.substringBefore('?').substringBefore('#'))) {
                    return@forEach
                }
                val resolved = if (cssDir == baseDir) {
                    raw
                } else {
                    // Rebase onto the document directory for the
                    // resolver that runs afterwards.
                    val absolute = normalizePath(
                        cssDir,
                        raw.substringBefore('#').substringBefore('?'),
                    )
                    "/" + absolute
                }
                rule.groupValues[1].split(',').forEach { selector ->
                    val clean = selector.trim()
                    if (!clean.matches(
                            Regex("""^[a-zA-Z][\w-]*(\.[\w-]+)?$|^\.[\w-]+$|^#[\w-]+$"""),
                        )
                    ) {
                        return@forEach
                    }
                    runCatching { document.select(clean) }
                        .getOrDefault(emptyList())
                        .forEach { element ->
                            if (element.select("img, image, object, picture")
                                    .isEmpty()
                            ) {
                                element.prependElement("img")
                                    .attr("src", resolved)
                                    .attr("alt", "")
                            }
                        }
                }
            }
        }
        document.select("[style]").forEach { element ->
            val style = element.attr("style")
            if (!style.contains("background", ignoreCase = true)) {
                return@forEach
            }
            val raw = urlPattern.find(style)?.groupValues?.get(1)?.trim()
                ?: return@forEach
            if (isImagePath(raw.substringBefore('?').substringBefore('#')) &&
                element.select("img, image, object, picture").isEmpty()
            ) {
                element.prependElement("img").attr("src", raw).attr("alt", "")
            }
        }
    }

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
        val path = if (raw.startsWith("/")) {
            normalizePath("", raw.substringBefore('#').substringBefore('?'))
        } else {
            normalizePath(baseDir, raw.substringBefore('#').substringBefore('?'))
        }
        if (!isImagePath(path)) return null
        val entry = zip.getEntry(path) ?: zip.entries().toList().firstOrNull {
            it.name.equals(path, ignoreCase = true)
        } ?: return null
        if (imageDir == null) return entry.name
        imageDir.mkdirs()
        val extension = entry.name.substringAfterLast('.', "jpg").lowercase()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(entry.name.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val destination = File(imageDir, "$digest.$extension")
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
        fun actualEntry(path: String): String? =
            path.takeIf { it in nameSet }
                ?: nameSet.firstOrNull { it.equals(path, ignoreCase = true) }

        fun imagePath(item: ManifestItem?): String? {
            if (item == null) return null
            val path = normalizePath(opfDir, item.href.substringBefore('#'))
            if (!isImagePath(path)) return null
            return actualEntry(path)
        }

        imagePath(manifest.firstOrNull { "cover-image" in it.properties.split(' ') })
            ?.let { return it }
        imagePath(manifest.firstOrNull { it.id == coverMetaId })?.let { return it }

        if (!guideCoverHref.isNullOrBlank()) {
            val guidePath = normalizePath(opfDir, guideCoverHref.substringBefore('#'))
            if (isImagePath(guidePath)) actualEntry(guidePath)?.let { return it }
            coverImageFromPage(zip, guidePath, nameSet)?.let { return it }
        }

        imagePath(
            manifest.firstOrNull { item ->
                (item.id.contains("cover", ignoreCase = true) ||
                    item.href.contains("cover", ignoreCase = true)) &&
                    (item.mediaType.startsWith("image/", ignoreCase = true) ||
                        isImagePath(item.href.substringBefore('#')))
            },
        )?.let { return it }

        // A Cover chapter page (cover.xhtml wrapping an <img> or an
        // SVG <image>) is how many light-novel EPUBs ship the cover
        // when no cover-image property or guide reference exists.
        manifest
            .filter { item ->
                (item.id.contains("cover", ignoreCase = true) ||
                    item.href.contains("cover", ignoreCase = true)) &&
                    !isImagePath(item.href.substringBefore('#'))
            }
            .forEach { item ->
                val pagePath = normalizePath(opfDir, item.href.substringBefore('#'))
                coverImageFromPage(zip, pagePath, nameSet)?.let { return it }
            }

        spinePaths.take(3).forEach { page ->
            coverImageFromPage(zip, page, nameSet)?.let { return it }
        }

        return manifest
            .filter { item ->
                item.mediaType.startsWith("image/", ignoreCase = true) ||
                    isImagePath(item.href.substringBefore('#'))
            }
            .map { normalizePath(opfDir, it.href.substringBefore('#')) }
            .firstNotNullOfOrNull { actualEntry(it) }
    }

    private fun coverImageFromPage(
        zip: ZipFile,
        pagePath: String,
        nameSet: Set<String>,
    ): String? {
        val actualPage = pagePath.takeIf { it in nameSet }
            ?: nameSet.firstOrNull { it.equals(pagePath, ignoreCase = true) }
            ?: return null
        val bytes = readEntry(zip, actualPage) ?: return null
        val document = Jsoup.parse(bytes.toString(Charsets.UTF_8))
        val baseDir = actualPage.substringBeforeLast('/', "")
        return document.select("img, image, object, picture, source, embed")
            .mapNotNull { element -> imageUrlFromElement(element) }
            .firstNotNullOfOrNull { src ->
                val path = normalizePath(
                    baseDir,
                    src.substringBefore('#').substringBefore('?'),
                )
                if (!isImagePath(path)) {
                    null
                } else {
                    path.takeIf { it in nameSet }
                        ?: nameSet.firstOrNull {
                            it.equals(path, ignoreCase = true)
                        }
                }
            }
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
        val entry = zip.getEntry(path)
            ?: zip.entries().toList().firstOrNull { candidate ->
                candidate.name.equals(path, ignoreCase = true) ||
                    runCatching {
                        URLDecoder.decode(candidate.name, "UTF-8")
                    }.getOrDefault(candidate.name)
                        .equals(path, ignoreCase = true)
            }
            ?: return null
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

    // Unnumbered front/back matter (Cover, Color Illustrations,
    // Copyright, Epilogue) keeps its spine position through a
    // fractional number interpolated between numbered neighbours,
    // so sorting never dumps it after the last chapter. The UI
    // hides these synthetic thousandths labels.
    private fun assignChapterNumbers(
        chapters: List<EpubChapter>,
    ): List<EpubChapter> {
        if (chapters.isEmpty()) return chapters
        val anchors = chapters.withIndex()
            .filter { it.value.number != null }
        if (anchors.isEmpty()) {
            return chapters.mapIndexed { index, chapter ->
                chapter.copy(number = (index + 1).toDouble())
            }
        }
        return chapters.mapIndexed { index, chapter ->
            if (chapter.number != null) return@mapIndexed chapter
            val previous = anchors.lastOrNull { it.index < index }
            val next = anchors.firstOrNull { it.index > index }
            val number = when {
                previous != null && next != null -> {
                    val start = previous.value.number!!
                    val end = next.value.number!!
                    if (end > start) {
                        start + (end - start) *
                            (index - previous.index).toDouble() /
                            (next.index - previous.index).toDouble()
                    } else {
                        start + 0.001 * (index - previous.index)
                    }
                }
                next != null ->
                    next.value.number!! - 0.001 * (next.index - index)
                else ->
                    previous!!.value.number!! +
                        0.001 * (index - previous.index)
            }
            chapter.copy(number = number)
        }
    }

    private fun epubChapterNumber(title: String): Double? {
        val named = Regex(
            """(?i)\b(?:chapter|chap\.?|ch\.?|bab)\s*(\d+(?:\.\d+)?)""",
        ).find(title)?.groupValues?.get(1)?.toDoubleOrNull()
        if (named != null) return named
        return Regex("""^\s*(\d+(?:\.\d+)?)\b""")
            .find(title)?.groupValues?.get(1)?.toDoubleOrNull()
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
