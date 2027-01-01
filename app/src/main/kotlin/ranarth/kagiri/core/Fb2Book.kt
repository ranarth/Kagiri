package ranarth.kagiri.core

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.File
import java.util.Base64

data class Fb2Chapter(
    val title: String,
    val html: String,
    val sizeBytes: Long,
)

data class Fb2Book(
    val title: String?,
    val author: String?,
    val description: String?,
    val languageCode: String?,
    val genres: List<String>,
    val coverBytes: ByteArray?,
    val coverExtension: String?,
    val chapters: List<Fb2Chapter>,
)

object Fb2Parser {
    fun parse(file: File): Fb2Book? = runCatching {
        parse(file.readBytes())
    }.getOrNull()

    fun parse(bytes: ByteArray): Fb2Book? = runCatching {
        val document = Jsoup.parse(
            bytes.inputStream(),
            null,
            "",
            Parser.xmlParser(),
        )
        val titleInfo = document.selectFirst("title-info")
        val title = titleInfo?.selectFirst("book-title")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
        val authors = titleInfo?.select("author")?.mapNotNull { author ->
            listOf("first-name", "middle-name", "last-name", "nickname")
                .mapNotNull { author.selectFirst(it)?.text()?.trim() }
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .takeIf { it.isNotBlank() }
        }.orEmpty()
        val description = titleInfo?.selectFirst("annotation")
            ?.select("p")?.joinToString("\n\n") { it.text().trim() }
            ?.takeIf { it.isNotBlank() }
        val language = titleInfo?.selectFirst("lang")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
        val genres = titleInfo?.select("genre")
            ?.map { it.text().trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
        val coverId = titleInfo?.selectFirst("coverpage image")
            ?.let { image ->
                image.attr("l:href").ifBlank { image.attr("xlink:href") }
                    .ifBlank { image.attr("href") }
            }
            ?.removePrefix("#")
            ?.takeIf { it.isNotBlank() }
        val coverBinary = coverId?.let { id ->
            document.select("binary").firstOrNull { it.attr("id") == id }
        }
        val coverBytes = coverBinary?.text()
            ?.replace(Regex("\\s+"), "")
            ?.takeIf { it.isNotBlank() }
            ?.let { encoded -> runCatching { Base64.getDecoder().decode(encoded) }.getOrNull() }
        val coverExtension = coverBinary?.attr("content-type")
            ?.substringAfterLast('/')
            ?.lowercase()
            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp", "gif") }
            ?.replace("jpeg", "jpg")

        val chapters = mutableListOf<Fb2Chapter>()
        document.select("body").forEach { body ->
            val topSections = body.children().filter { it.tagName() == "section" }
            if (topSections.isEmpty()) {
                val html = bodyHtml(body)
                if (html.isNotBlank()) {
                    chapters += Fb2Chapter(
                        title = title ?: "Chapter 1",
                        html = html,
                        sizeBytes = html.toByteArray(Charsets.UTF_8).size.toLong(),
                    )
                }
            } else {
                topSections.forEach { section -> collectSection(section, chapters) }
            }
        }
        Fb2Book(
            title = title,
            author = authors.joinToString(", ").takeIf { it.isNotBlank() },
            description = description,
            languageCode = language,
            genres = genres,
            coverBytes = coverBytes,
            coverExtension = coverExtension,
            chapters = chapters,
        )
    }.getOrNull()

    private fun collectSection(section: Element, chapters: MutableList<Fb2Chapter>) {
        val childSections = section.children().filter { it.tagName() == "section" }
        val ownHtml = bodyHtml(section)
        if (childSections.isEmpty() || ownHtml.isNotBlank()) {
            if (ownHtml.isNotBlank() || childSections.isEmpty()) {
                val html = ownHtml.ifBlank { "<p></p>" }
                chapters += Fb2Chapter(
                    title = sectionTitle(section) ?: "Chapter ${chapters.size + 1}",
                    html = html,
                    sizeBytes = html.toByteArray(Charsets.UTF_8).size.toLong(),
                )
            }
        }
        childSections.forEach { collectSection(it, chapters) }
    }

    private fun sectionTitle(section: Element): String? =
        section.children().firstOrNull { it.tagName() == "title" }
            ?.select("p")?.joinToString(" ") { it.text().trim() }
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    private fun bodyHtml(container: Element): String {
        val blocks = mutableListOf<String>()
        container.children().forEach { child ->
            when (child.tagName()) {
                "section", "title", "image", "epigraph" -> Unit
                "p", "subtitle", "text-author" -> {
                    val text = child.text().trim()
                    if (text.isNotBlank()) {
                        val tag = if (child.tagName() == "subtitle") "h3" else "p"
                        blocks += "<$tag>${escapeHtml(text)}</$tag>"
                    }
                }
                "poem", "cite" -> {
                    child.select("p, v").forEach { line ->
                        val text = line.text().trim()
                        if (text.isNotBlank()) blocks += "<p>${escapeHtml(text)}</p>"
                    }
                }
                "empty-line" -> Unit
                else -> {
                    val text = child.text().trim()
                    if (text.isNotBlank()) blocks += "<p>${escapeHtml(text)}</p>"
                }
            }
        }
        return blocks.joinToString("\n")
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
