package ranarth.kagiri.sources

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import org.luaj.vm2.lib.VarargsFunction
import org.luaj.vm2.lib.jse.JsePlatform
import ranarth.kagiri.sourceapi.ChapterContent
import ranarth.kagiri.sourceapi.KagiriSource
import ranarth.kagiri.sourceapi.MediaType
import ranarth.kagiri.sourceapi.PagedResult
import ranarth.kagiri.sourceapi.PublicationStatus
import ranarth.kagiri.sourceapi.SourceBook
import ranarth.kagiri.sourceapi.SourceChapter
import ranarth.kagiri.sourceapi.SourceInfo
import ranarth.kagiri.sourceapi.SourcePage
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class LuaSourceRuntime(
    private val scriptFile: File,
    private val clientProvider: () -> OkHttpClient,
    fallbackInfo: SourceInfo,
) : KagiriSource {

    @Volatile
    private var globals: Globals? = null
    @Volatile
    var lastPluginError: String? = null
        private set

    private val elements = ConcurrentHashMap<Long, Element>()
    private val elementIds = AtomicLong(1)

    override val info: SourceInfo = fallbackInfo

    private suspend fun engine(): Globals = withContext(Dispatchers.IO) {
        globals ?: synchronized(this@LuaSourceRuntime) {
            globals ?: buildGlobals().also { globals = it }
        }
    }

    private fun buildGlobals(): Globals {
        val g = JsePlatform.standardGlobals()
        g.set("io", LuaValue.NIL)
        g.set("luajava", LuaValue.NIL)
        g.set("dofile", LuaValue.NIL)
        g.set("loadfile", LuaValue.NIL)
        g.get("os").let { os ->
            if (os.istable()) {
                listOf("execute", "remove", "rename", "exit", "getenv", "tmpname")
                    .forEach { os.set(it, LuaValue.NIL) }
            }
        }
        g.get("package").let { pkg ->
            if (pkg.istable()) {
                pkg.set("loadlib", LuaValue.NIL)
                pkg.set("cpath", LuaValue.valueOf(""))
                pkg.set("path", LuaValue.valueOf(""))
            }
        }
        installHostFunctions(g)
        val script = scriptFile.readText(Charsets.UTF_8)
        g.load(script, "@${scriptFile.name}").call()
        return g
    }

    private fun fn(block: (Varargs) -> Varargs): VarargsFunction =
        object : VarargsFunction() {
            override fun invoke(args: Varargs): Varargs = block(args)
        }

    private fun installHostFunctions(g: Globals) {
        g.set("http_get", fn { args ->
            httpResult(args.arg1().optjstring(""), null, args.arg(2))
        })
        g.set("http_post", fn { args ->
            httpResult(args.arg1().optjstring(""), args.arg(2).optjstring(""), args.arg(3))
        })
        g.set("html_select", fn { args ->
            val root = rootElement(args.arg1())
            val selector = args.arg(2).optjstring("")
            val table = LuaTable()
            if (root != null && selector.isNotBlank()) {
                root.select(selector).forEachIndexed { index, element ->
                    table.set(index + 1, wrapElement(element))
                }
            }
            table
        })
        g.set("html_select_first", fn { args ->
            val root = rootElement(args.arg1())
            val selector = args.arg(2).optjstring("")
            val found = if (root != null && selector.isNotBlank()) {
                runCatching { root.selectFirst(selector) }.getOrNull()
            } else {
                null
            }
            found?.let { wrapElement(it) } ?: LuaValue.NIL
        })
        g.set("html_text", fn { args ->
            val value = args.arg1()
            val text = when {
                value.istable() -> elementOf(value)?.text().orEmpty()
                value.isstring() -> Jsoup.parseBodyFragment(value.tojstring()).text()
                else -> ""
            }
            LuaValue.valueOf(cleanText(text))
        })
        g.set("html_attr", fn { args ->
            val element = elementOf(args.arg1())
            val name = args.arg(2).optjstring("")
            LuaValue.valueOf(element?.attr(name).orEmpty())
        })
        g.set("string_clean", fn { args ->
            LuaValue.valueOf(cleanText(args.arg1().optjstring("")))
        })
        g.set("string_trim", fn { args ->
            LuaValue.valueOf(args.arg1().optjstring("").trim())
        })
        g.set("trim", fn { args ->
            LuaValue.valueOf(args.arg1().optjstring("").trim())
        })
        g.set("regex_replace", fn { args ->
            val text = args.arg1().optjstring("")
            val pattern = args.arg(2).optjstring("")
            var replacement = args.arg(3).optjstring("")
            if (!replacement.contains('$')) {
                replacement = replacement.replace(Regex("%(\\d)"), "\\$$1")
            }
            LuaValue.valueOf(
                runCatching { Regex(pattern).replace(text, replacement) }
                    .getOrDefault(text),
            )
        })
        g.set("regex_match", fn { args ->
            val text = args.arg1().optjstring("")
            val pattern = args.arg(2).optjstring("")
            val match = runCatching { Regex(pattern).find(text) }.getOrNull()
            if (match == null) {
                LuaValue.NIL
            } else {
                val table = LuaTable()
                match.groupValues.forEachIndexed { index, value ->
                    table.set(index, LuaValue.valueOf(value))
                }
                table
            }
        })
        g.set("url_encode", fn { args ->
            LuaValue.valueOf(
                URLEncoder.encode(args.arg1().optjstring(""), Charsets.UTF_8.name())
                    .replace("+", "%20"),
            )
        })
        g.set("url_decode", fn { args ->
            LuaValue.valueOf(
                runCatching {
                    URLDecoder.decode(args.arg1().optjstring(""), Charsets.UTF_8.name())
                }.getOrDefault(args.arg1().optjstring("")),
            )
        })
        g.set("url_resolve", fn { args ->
            LuaValue.valueOf(resolveUrl(args.arg1().optjstring(""), args.arg(2).optjstring("")))
        })
        g.set("base64_decode", fn { args ->
            val decoded = runCatching {
                String(Base64.getDecoder().decode(args.arg1().optjstring("")), Charsets.UTF_8)
            }.getOrDefault("")
            LuaValue.valueOf(decoded)
        })
        g.set("base64_encode", fn { args ->
            LuaValue.valueOf(
                Base64.getEncoder().encodeToString(
                    args.arg1().optjstring("").toByteArray(Charsets.UTF_8),
                ),
            )
        })
        g.set("json_parse", fn { args ->
            val raw = args.arg1().optjstring("").trim()
            runCatching {
                when {
                    raw.startsWith("{") -> jsonToLua(JSONObject(raw))
                    raw.startsWith("[") -> jsonToLua(JSONArray(raw))
                    else -> LuaValue.NIL
                }
            }.getOrDefault(LuaValue.NIL)
        })
        g.set("json_stringify", fn { args ->
            LuaValue.valueOf(luaToJson(args.arg1()).toString())
        })
        g.set("sleep", fn { args ->
            val ms = args.arg1().optlong(0L).coerceIn(0L, 10_000L)
            if (ms > 0) Thread.sleep(ms)
            LuaValue.NIL
        })
        g.set("show_error", fn { args ->
            lastPluginError = listOf(args.arg1().optjstring(""), args.arg(2).optjstring(""))
                .filter { it.isNotBlank() }.joinToString(": ")
            LuaValue.NIL
        })
        g.set("log", fn { LuaValue.NIL })
        g.set("os_time", fn { LuaValue.valueOf((System.currentTimeMillis() / 1000).toDouble()) })
        g.set("detect_pagination", fn { args ->
            val html = args.arg1().optjstring("")
            val table = LuaTable()
            table.set("hasNext", LuaValue.valueOf(hasNextPage(html)))
            table
        })
        g.set("unpack_packed", fn {
            throw IllegalStateException("unpack_packed is not supported by Kagiri yet")
        })
        g.set("require_lib", fn { args ->
            when (val name = args.arg1().optjstring("")) {
                "catalog" -> catalogLib()
                "text" -> textLib()
                "urls" -> urlsLib()
                else -> throw IllegalStateException("Shared library '$name' is not available in Kagiri yet")
            }
        })
    }

    private fun catalogLib(): LuaTable {
        val lib = LuaTable()
        lib.set("nextIndex", fn { args -> LuaValue.valueOf(args.arg1().optint(0) + 1) })
        lib.set("hasNextPage", fn { args ->
            LuaValue.valueOf(hasNextPage(args.arg1().optjstring("")))
        })
        lib.set("urlEncode", fn { args ->
            LuaValue.valueOf(
                URLEncoder.encode(args.arg1().optjstring(""), Charsets.UTF_8.name())
                    .replace("+", "%20"),
            )
        })
        return lib
    }

    private fun textLib(): LuaTable {
        val lib = LuaTable()
        lib.set("clean", fn { args -> LuaValue.valueOf(cleanText(args.arg1().optjstring(""))) })
        lib.set("trim", fn { args -> LuaValue.valueOf(args.arg1().optjstring("").trim()) })
        lib.set("stripTags", fn { args ->
            LuaValue.valueOf(Jsoup.parseBodyFragment(args.arg1().optjstring("")).text())
        })
        return lib
    }

    private fun urlsLib(): LuaTable {
        val lib = LuaTable()
        lib.set("resolve", fn { args ->
            LuaValue.valueOf(resolveUrl(args.arg1().optjstring(""), args.arg(2).optjstring("")))
        })
        lib.set("encode", fn { args ->
            LuaValue.valueOf(
                URLEncoder.encode(args.arg1().optjstring(""), Charsets.UTF_8.name())
                    .replace("+", "%20"),
            )
        })
        lib.set("origin", fn { args ->
            val uri = runCatching { URI(args.arg1().optjstring("")) }.getOrNull()
            LuaValue.valueOf(
                if (uri?.host != null) "${uri.scheme}://${uri.host}/" else "",
            )
        })
        lib.set("hostOf", fn { args ->
            val uri = runCatching { URI(args.arg1().optjstring("")) }.getOrNull()
            LuaValue.valueOf(uri?.host.orEmpty())
        })
        return lib
    }

    private fun httpResult(url: String, postBody: String?, headersArg: LuaValue): LuaTable {
        val table = LuaTable()
        if (url.isBlank()) {
            table.set("success", LuaValue.FALSE)
            table.set("body", LuaValue.valueOf(""))
            table.set("code", LuaValue.valueOf(0))
            return table
        }
        return try {
            val builder = Request.Builder().url(url)
            if (headersArg.istable()) {
                val headers = headersArg.checktable()
                var key = headers.next(LuaValue.NIL).arg1()
                while (!key.isnil()) {
                    builder.header(key.tojstring(), headers.get(key).optjstring(""))
                    key = headers.next(key).arg1()
                }
            }
            if (postBody == null) {
                builder.get()
            } else {
                val contentType = if (postBody.trimStart().startsWith("{")) {
                    "application/json; charset=utf-8"
                } else {
                    "application/x-www-form-urlencoded; charset=utf-8"
                }
                builder.post(postBody.toRequestBody(contentType.toMediaType()))
            }
            clientProvider().newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                table.set("success", LuaValue.valueOf(response.isSuccessful))
                table.set("body", LuaValue.valueOf(body))
                table.set("code", LuaValue.valueOf(response.code))
                table.set("url", LuaValue.valueOf(response.request.url.toString()))
            }
            table
        } catch (e: Exception) {
            table.set("success", LuaValue.FALSE)
            table.set("body", LuaValue.valueOf(""))
            table.set("code", LuaValue.valueOf(0))
            table.set("error", LuaValue.valueOf(e.message.orEmpty()))
            table
        }
    }

    private fun rootElement(value: LuaValue): Element? = when {
        value.istable() -> elementOf(value)
        value.isstring() -> Jsoup.parse(value.tojstring(), info.baseUrl)
        else -> null
    }

    private fun elementOf(value: LuaValue): Element? {
        if (!value.istable()) return null
        val id = value.checktable().get("_eid").optlong(0L)
        return elements[id]
    }

    private fun wrapElement(element: Element): LuaTable {
        val id = elementIds.getAndIncrement()
        elements[id] = element
        val table = LuaTable()
        table.set("_eid", LuaValue.valueOf(id.toDouble()))
        table.set("text", LuaValue.valueOf(element.text()))
        table.set("html", LuaValue.valueOf(element.html()))
        table.set("outerHtml", LuaValue.valueOf(element.outerHtml()))
        table.set("tag", LuaValue.valueOf(element.tagName()))
        table.set("href", LuaValue.valueOf(element.attr("abs:href").ifBlank { element.attr("href") }))
        table.set("src", LuaValue.valueOf(element.attr("abs:src").ifBlank { element.attr("src") }))
        table.set("attr", fn { args ->
            val name = when {
                args.narg() >= 2 -> args.arg(2).optjstring("")
                else -> args.arg1().optjstring("")
            }
            LuaValue.valueOf(element.attr(name))
        })
        return table
    }

    private fun hasNextPage(html: String): Boolean {
        if (html.isBlank()) return false
        val doc = runCatching { Jsoup.parse(html) }.getOrNull() ?: return false
        val next = doc.select(
            "a[rel=next], .pagination a.next, .nav-links a.next, a.nextpostslink, " +
                ".pagination .next a, li.next a",
        )
        return next.isNotEmpty()
    }

    private fun cleanText(text: String): String =
        text.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

    private fun resolveUrl(base: String, href: String): String {
        if (href.isBlank()) return ""
        if (href.startsWith("http://") || href.startsWith("https://")) return href
        return runCatching { URI(base).resolve(href).toString() }.getOrDefault(href)
    }

    private fun jsonToLua(value: Any?): LuaValue = when (value) {
        null, JSONObject.NULL -> LuaValue.NIL
        is JSONObject -> LuaTable().also { table ->
            value.keys().forEach { key -> table.set(key, jsonToLua(value.opt(key))) }
        }
        is JSONArray -> LuaTable().also { table ->
            for (i in 0 until value.length()) table.set(i + 1, jsonToLua(value.opt(i)))
        }
        is Boolean -> LuaValue.valueOf(value)
        is Number -> LuaValue.valueOf(value.toDouble())
        else -> LuaValue.valueOf(value.toString())
    }

    private fun luaToJson(value: LuaValue): Any = when {
        value.isnil() -> JSONObject.NULL
        value.isboolean() -> value.toboolean()
        value.isnumber() -> value.todouble()
        value.isstring() -> value.tojstring()
        value.istable() -> {
            val table = value.checktable()
            if (table.length() > 0) {
                JSONArray().also { array ->
                    for (i in 1..table.length()) array.put(luaToJson(table.get(i)))
                }
            } else {
                JSONObject().also { obj ->
                    var key = table.next(LuaValue.NIL).arg1()
                    while (!key.isnil()) {
                        obj.put(key.tojstring(), luaToJson(table.get(key)))
                        key = table.next(key).arg1()
                    }
                }
            }
        }
        else -> value.tojstring()
    }

    private suspend fun callPlugin(name: String, vararg args: LuaValue): LuaValue =
        withContext(Dispatchers.IO) {
            val fn = engine().get(name)
            if (!fn.isfunction()) {
                throw IllegalStateException("Source ${info.name} does not provide $name")
            }
            fn.invoke(LuaValue.varargsOf(args.copyOf())).arg1()
        }

    private fun parseBookTable(table: LuaTable): SourceBook? {
        val title = cleanText(table.get("title").optjstring(""))
        val url = table.get("url").optjstring("")
        if (title.isBlank() || url.isBlank()) return null
        val cover = listOf("cover", "coverUrl", "image", "thumbnail")
            .firstNotNullOfOrNull { table.get(it).optjstring("").takeIf { v -> v.isNotBlank() } }
        return SourceBook(
            id = url,
            title = title,
            url = resolveUrl(info.baseUrl, url),
            coverUrl = cover?.let { resolveUrl(info.baseUrl, it) },
            author = table.get("author").optjstring("").takeIf { it.isNotBlank() },
            description = table.get("description").optjstring("").takeIf { it.isNotBlank() },
            mediaType = info.mediaTypes.firstOrNull() ?: MediaType.MANGA,
        )
    }

    private fun parseCatalogResult(result: LuaValue): PagedResult<SourceBook> {
        val items = mutableListOf<SourceBook>()
        var hasNext = false
        if (result.istable()) {
            val table = result.checktable()
            val itemsValue = table.get("items")
            val list = if (itemsValue.istable()) itemsValue.checktable() else table
            for (i in 1..list.length()) {
                val item = list.get(i)
                if (item.istable()) parseBookTable(item.checktable())?.let { items += it }
            }
            hasNext = table.get("hasNext").optboolean(false) ||
                table.get("hasNextPage").optboolean(false)
        }
        return PagedResult(items.distinctBy { it.url }, hasNext)
    }

    override suspend fun search(query: String, page: Int): PagedResult<SourceBook> =
        parseCatalogResult(
            callPlugin(
                "getCatalogSearch",
                LuaValue.valueOf(page - 1),
                LuaValue.valueOf(query),
            ),
        )

    override suspend fun popular(page: Int): PagedResult<SourceBook> =
        parseCatalogResult(callPlugin("getCatalogList", LuaValue.valueOf(page - 1)))

    override suspend fun latest(page: Int): PagedResult<SourceBook> = popular(page)

    override suspend fun getBookDetail(bookUrl: String): SourceBook {
        val g = engine()
        suspend fun textFn(name: String): String? {
            if (!g.get(name).isfunction()) return null
            return runCatching {
                callPlugin(name, LuaValue.valueOf(bookUrl)).optjstring("")
            }.getOrNull()?.let { cleanText(it) }?.takeIf { it.isNotBlank() }
        }
        val genresValue = if (g.get("getBookGenres").isfunction()) {
            runCatching { callPlugin("getBookGenres", LuaValue.valueOf(bookUrl)) }.getOrNull()
        } else {
            null
        }
        val genres = when {
            genresValue == null -> emptyList()
            genresValue.istable() -> {
                val table = genresValue.checktable()
                (1..table.length()).map { cleanText(table.get(it).optjstring("")) }
                    .filter { it.isNotBlank() }
            }
            genresValue.isstring() -> genresValue.tojstring()
                .split(",").map { it.trim() }.filter { it.isNotBlank() }
            else -> emptyList()
        }
        val statusText = textFn("getBookStatus")?.lowercase().orEmpty()
        return SourceBook(
            id = bookUrl,
            title = textFn("getBookTitle") ?: bookUrl,
            url = bookUrl,
            coverUrl = textFn("getBookCoverImageUrl"),
            author = textFn("getBookAuthor"),
            description = textFn("getBookDescription"),
            genres = genres,
            status = when {
                "complet" in statusText || "tamat" in statusText -> PublicationStatus.COMPLETED
                "ongoing" in statusText || "berjalan" in statusText -> PublicationStatus.ONGOING
                "hiatus" in statusText -> PublicationStatus.HIATUS
                "cancel" in statusText || "drop" in statusText -> PublicationStatus.CANCELLED
                else -> PublicationStatus.UNKNOWN
            },
            mediaType = info.mediaTypes.firstOrNull() ?: MediaType.MANGA,
        )
    }

    override suspend fun getChapters(bookUrl: String): List<SourceChapter> {
        val result = callPlugin("getChapterList", LuaValue.valueOf(bookUrl))
        if (!result.istable()) return emptyList()
        val table = result.checktable()
        val chapters = mutableListOf<SourceChapter>()
        for (i in 1..table.length()) {
            val item = table.get(i)
            if (!item.istable()) continue
            val chapter = item.checktable()
            val url = chapter.get("url").optjstring("")
            if (url.isBlank()) continue
            val title = cleanText(chapter.get("title").optjstring(""))
            chapters += SourceChapter(
                id = resolveUrl(info.baseUrl, url),
                title = title.ifBlank { "Chapter ${chapters.size + 1}" },
                url = resolveUrl(info.baseUrl, url),
                number = chapter.get("number").optdouble(Double.NaN)
                    .takeIf { !it.isNaN() }
                    ?: Regex("""(\d+(?:\.\d+)?)""").find(title)?.groupValues?.get(1)?.toDoubleOrNull(),
                releaseDate = chapter.get("releaseDate").optlong(0L).takeIf { it > 0L }
                    ?: chapter.get("date").optlong(0L).takeIf { it > 0L },
            )
        }
        return chapters.distinctBy { it.url }
    }

    override suspend fun getChapterContent(chapterUrl: String): ChapterContent {
        val html = withContext(Dispatchers.IO) {
            val request = Request.Builder().url(chapterUrl).get().build()
            clientProvider().newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code} for chapter")
                }
                response.body?.string().orEmpty()
            }
        }
        val g = engine()
        if (info.mediaTypes.contains(MediaType.LIGHT_NOVEL) &&
            g.get("getChapterText").isfunction()
        ) {
            val text = callPlugin(
                "getChapterText",
                LuaValue.valueOf(html),
                LuaValue.valueOf(chapterUrl),
            ).optjstring("")
            if (text.isNotBlank()) return ChapterContent.NovelHtml(text)
        }
        if (g.get("getPageList").isfunction()) {
            val result = callPlugin(
                "getPageList",
                LuaValue.valueOf(html),
                LuaValue.valueOf(chapterUrl),
            )
            if (result.istable()) {
                val table = result.checktable()
                val pages = mutableListOf<SourcePage>()
                for (i in 1..table.length()) {
                    val item = table.get(i)
                    val url = when {
                        item.isstring() -> item.tojstring()
                        item.istable() -> listOf("url", "imageUrl", "src")
                            .firstNotNullOfOrNull {
                                item.checktable().get(it).optjstring("")
                                    .takeIf { v -> v.isNotBlank() }
                            }.orEmpty()
                        else -> ""
                    }
                    if (url.isNotBlank()) {
                        pages += SourcePage(pages.size, resolveUrl(chapterUrl, url))
                    }
                }
                if (pages.isNotEmpty()) return ChapterContent.MangaPages(pages)
            }
        }
        if (g.get("getChapterText").isfunction()) {
            val text = callPlugin(
                "getChapterText",
                LuaValue.valueOf(html),
                LuaValue.valueOf(chapterUrl),
            ).optjstring("")
            if (text.isNotBlank()) return ChapterContent.NovelHtml(text)
        }
        throw IllegalStateException("Source ${info.name} returned no chapter content")
    }
}
