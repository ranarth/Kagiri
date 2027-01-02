package ranarth.kagiri.core

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

sealed interface NovelBlock {
    data class Text(val text: String) : NovelBlock
    data class Image(val url: String, val alt: String = "") : NovelBlock
}

fun htmlToNovelBlocks(html: String): List<NovelBlock> {
    if (html.isBlank()) return emptyList()
    val document = Jsoup.parse(html)
    document.select("script, style, nav, iframe, video, audio").remove()
    val blocks = mutableListOf<NovelBlock>()
    appendNovelBlocks(document.body(), blocks)
    return blocks.filter {
        when (it) {
            is NovelBlock.Text -> it.text.isNotBlank()
            is NovelBlock.Image -> it.url.isNotBlank()
        }
    }
}

private val novelBlockTags = setOf(
    "p", "h1", "h2", "h3", "h4", "h5", "h6", "li", "blockquote",
    "pre", "figcaption", "td", "th", "div", "section", "article",
)

private fun appendNovelBlocks(node: Node, blocks: MutableList<NovelBlock>) {
    if (node is TextNode) {
        val text = node.text().replace(Regex("\\s+"), " ").trim()
        if (text.isNotBlank()) blocks += NovelBlock.Text(text)
        return
    }
    if (node !is Element) return
    val tag = node.tagName().lowercase()
    imageUrlFromElement(node)?.let { url ->
        blocks += NovelBlock.Image(url, node.attr("alt").trim())
        return
    }
    backgroundImageUrl(node)?.let { url ->
        val duplicate = node.select("img, image, object, picture")
            .any { imageUrlFromElement(it) == url }
        if (!duplicate) blocks += NovelBlock.Image(url, node.attr("alt").trim())
    }
    if (tag == "br") return
    val hasBlockOrImageChild = node.children().any { child ->
        child.tagName().lowercase() in novelBlockTags ||
            imageUrlFromElement(child) != null ||
            child.select("img, image, object, picture, input, embed").isNotEmpty() ||
            backgroundImageUrl(child) != null
    }
    if (tag in novelBlockTags && !hasBlockOrImageChild) {
        val text = node.text().replace(Regex("\\s+"), " ").trim()
        if (text.isNotBlank()) blocks += NovelBlock.Text(text)
        return
    }
    if (tag in novelBlockTags && node.children().isEmpty()) {
        val text = node.text().replace(Regex("\\s+"), " ").trim()
        if (text.isNotBlank()) blocks += NovelBlock.Text(text)
        return
    }
    node.childNodes().forEach { child -> appendNovelBlocks(child, blocks) }
}

internal fun imageUrlFromElement(element: Element): String? {
    return when (element.tagName().lowercase()) {
        "img" -> element.attr("src").ifBlank {
            srcsetUrl(element.attr("srcset"))
        }.ifBlank {
            element.attr("data-src")
        }
        "image" -> element.attr("href").ifBlank {
            element.attr("xlink:href")
        }.ifBlank {
            element.attr("src")
        }
        "object" -> element.attr("data").takeIf {
            element.attr("type").startsWith("image/", ignoreCase = true) ||
                isNovelImagePath(it)
        }.orEmpty()
        "picture" -> {
            val img = element.selectFirst("img")
            val source = element.select("source").firstOrNull {
                it.attr("srcset").isNotBlank() || it.attr("src").isNotBlank()
            }
            img?.let { imageUrlFromElement(it) }
                ?: source?.let {
                    it.attr("src").ifBlank { srcsetUrl(it.attr("srcset")) }
                }
                .orEmpty()
        }
        "source" -> element.attr("src").ifBlank { srcsetUrl(element.attr("srcset")) }
        "embed" -> element.attr("src").takeIf {
            element.attr("type").startsWith("image/", ignoreCase = true) ||
                isNovelImagePath(it)
        }.orEmpty()
        "input" -> element.attr("src").takeIf {
            element.attr("type").equals("image", ignoreCase = true)
        }.orEmpty()
        else -> null
    }?.trim()?.takeIf { it.isNotBlank() }
}

internal fun srcsetUrl(srcset: String): String {
    if (srcset.isBlank()) return ""
    return srcset.split(',')
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .maxByOrNull { candidate ->
            val descriptor = candidate.substringAfterLast(' ', "")
            when {
                descriptor.endsWith("w") -> descriptor.dropLast(1).toIntOrNull() ?: 0
                descriptor.endsWith("x") ->
                    ((descriptor.dropLast(1).toFloatOrNull() ?: 0f) * 1000).toInt()
                else -> 0
            }
        }
        ?.substringBefore(' ')
        .orEmpty()
}

internal fun isNovelImagePath(path: String): Boolean {
    val clean = path.substringBefore('?').substringBefore('#').lowercase()
    return clean.endsWith(".jpg") || clean.endsWith(".jpeg") ||
        clean.endsWith(".png") || clean.endsWith(".webp") ||
        clean.endsWith(".gif") || clean.endsWith(".svg") ||
        clean.endsWith(".avif") || clean.endsWith(".bmp")
}

internal fun backgroundImageUrl(element: Element): String? {
    val style = element.attr("style")
    if (!style.contains("background", ignoreCase = true)) return null
    val url = Regex("""url\(\s*['"]?([^'")]+)['"]?\s*\)""")
        .find(style)?.groupValues?.get(1)?.trim() ?: return null
    return url.takeIf { isNovelImagePath(it) || it.startsWith("data:image/") }
}
