package ranarth.kagiri

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ranarth.kagiri.sourceapi.MediaType
import ranarth.kagiri.sourceapi.SourceInfo
import ranarth.kagiri.sources.LuaSourceRuntime
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class LuaSourceRuntimeTest {

    private fun serveOnce(body: String, code: Int = 200): String {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            server.use { socket ->
                socket.accept().use { client ->
                    val reader = client.getInputStream().bufferedReader()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    client.getOutputStream().apply {
                        write(
                            ("HTTP/1.1 $code OK\r\nContent-Length: ${bytes.size}\r\n" +
                                "Connection: close\r\n\r\n").toByteArray(),
                        )
                        write(bytes)
                        flush()
                    }
                }
            }
        }
        return "http://127.0.0.1:${server.localPort}"
    }


    private fun serveBytes(
        responses: List<ByteArray>,
        contentType: String,
        captured: MutableList<String>,
    ): String {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            server.use { socket ->
                for (body in responses) {
                    socket.accept().use { client ->
                        val input = client.getInputStream().buffered()
                        val header = StringBuilder()
                        var contentLength = 0
                        while (true) {
                            val line = buildString {
                                while (true) {
                                    val b = input.read()
                                    if (b < 0 || b == '\n'.code) break
                                    if (b != '\r'.code) append(b.toChar())
                                }
                            }
                            if (line.isEmpty()) break
                            header.append(line).append('\n')
                            if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                contentLength =
                                    line.substringAfter(':').trim().toIntOrNull() ?: 0
                            }
                        }
                        val requestBody = ByteArray(contentLength)
                        var read = 0
                        while (read < contentLength) {
                            val n = input.read(requestBody, read, contentLength - read)
                            if (n < 0) break
                            read += n
                        }
                        synchronized(captured) {
                            captured += header.toString() +
                                String(requestBody, Charsets.ISO_8859_1)
                        }
                        client.getOutputStream().apply {
                            write(
                                ("HTTP/1.1 200 OK\r\nContent-Type: $contentType\r\n" +
                                    "Content-Length: ${body.size}\r\n" +
                                    "Connection: close\r\n\r\n").toByteArray(),
                            )
                            write(body)
                            flush()
                        }
                    }
                }
            }
        }
        return "http://127.0.0.1:${server.localPort}"
    }

    private fun runtime(script: String): LuaSourceRuntime {
        val dir = Files.createTempDirectory("kagiri-lua").toFile()
        val file = File(dir, "fixture.lua").apply { writeText(script) }
        return LuaSourceRuntime(
            scriptFile = file,
            clientProvider = { OkHttpClient() },
            fallbackInfo = SourceInfo(
                id = "fixture",
                name = "Fixture",
                lang = "id",
                baseUrl = "",
                version = "1.0.0",
                mediaTypes = setOf(MediaType.MANGA),
            ),
        )
    }

    @Test
    fun catalogHtmlJsonAndRegexShapesParse() = runBlocking {
        val base = serveOnce(
            """
            <html><body>
            <article class="card"><a class="card-title" href="/series/one">One Title</a>
            <a class="card-image-wrapper"><img src="/cover.jpg"/></a></article>
            <article class="card"><a class="card-title" href="/series/two">Two Title</a></article>
            </body></html>
            """.trimIndent(),
        )
        val runtime = runtime(
            """
            local BASE = "$base"
            function getCatalogList(page0)
                local res = http_get(BASE .. "/browse?page=" .. ((tonumber(page0) or 0) + 1))
                local items = {}
                local cards = html_select(res.body, "article.card")
                for i = 1, #cards do
                    local titleEl = html_select_first(cards[i].html or "", "a.card-title")
                    if titleEl then
                        items[#items + 1] = {
                            title = string_clean(titleEl.text),
                            url = url_resolve(BASE .. "/", titleEl.href),
                            cover = "/cover.jpg",
                            rating = json_parse("7.6"),
                        }
                    end
                end
                local decoded = json_parse('"hello"')
                if decoded ~= "hello" then error("json scalar") end
                local m = regex_match("Chapter 12.5", "([0-9]+(?:\\.[0-9]+)?)")
                if not m or m[1] ~= "12.5" then error("regex group") end
                return { items = items, hasNext = true }
            end
            function getCatalogSearch(page, query) return getCatalogList(page) end
            function getChapterList(url)
                return {
                    { title = "Chapter 2", url = BASE .. "/c2", number = 2, date = "2026-12-27" },
                    { title = "Chapter 1", url = BASE .. "/c1", number = 1 },
                }
            end
            function getPageList(html, chapterUrl)
                return { "/p1.jpg", { url = "/p2.jpg" } }
            end
            """.trimIndent(),
        )
        val catalog = runtime.popular(1)
        assertEquals(2, catalog.items.size)
        assertEquals("One Title", catalog.items[0].title)
        assertEquals("$base/series/one", catalog.items[0].url)
        assertTrue(catalog.hasNextPage)
        val chapters = runtime.getChapters("$base/series/one")
        assertEquals(2, chapters.size)
        assertTrue(chapters[0].releaseDate != null)
    }

    @Test
    fun emptyCatalogWithHttpFailureSurfacesError() {
        val base = serveOnce("blocked", code = 403)
        val runtime = runtime(
            """
            function getCatalogList(page)
                local res = http_get("$base/browse")
                if not res or not res.body or res.body == "blocked" then
                    return { items = {}, hasNext = false }
                end
                return { items = {}, hasNext = false }
            end
            function getCatalogSearch(page, query) return getCatalogList(page) end
            """.trimIndent(),
        )
        val error = assertThrows(IllegalStateException::class.java) {
            runBlocking { runtime.popular(1) }
        }
        assertTrue(error.message.orEmpty().contains("HTTP 403"))
    }

    @Test
    fun gbkSiteDecodesAndSearchPostsGbkBytes() = runBlocking {
        val gbk = charset("GBK")
        val page = "<html><body><a class=\"t\" href=\"/book/1\">"
            .toByteArray(Charsets.US_ASCII) +
            "飘天文学".toByteArray(gbk) +
            "</a></body></html>".toByteArray(Charsets.US_ASCII)
        val captured = mutableListOf<String>()
        // No charset in the header and no <meta>: plugin declaration and
        // the per-call charset are the only signals.
        val base = serveBytes(listOf(page, page), "text/html", captured)
        val runtime = runtime(
            """
            local info = {
                id = "fixture",
                charset = "GBK",
            }
            local function parse(body)
                local items = {}
                for i, el in ipairs(html_select(body, "a.t")) do
                    items[#items + 1] = {
                        title = string_clean(el.text),
                        url = url_resolve("$base/", el.href),
                    }
                end
                return { items = items, hasNext = false }
            end
            function getCatalogList(page)
                local res = http_get("$base/list")
                if res.charset ~= "GBK" then error("charset " .. tostring(res.charset)) end
                return parse(res.body)
            end
            function getCatalogSearch(page, query)
                local res = http_post(
                    "$base/search",
                    "searchkey=" .. url_encode(query, "GBK"),
                    nil,
                    "GBK"
                )
                return parse(res.body)
            end
            """.trimIndent(),
        )
        assertEquals("飘天文学", runtime.popular(1).items.single().title)
        assertEquals("飘天文学", runtime.search("飘天", 1).items.single().title)
        val post = synchronized(captured) { captured[1] }
        assertTrue(post, post.contains("searchkey=%C6%AE%CC%EC"))
        assertTrue(post, post.contains("charset=GBK", ignoreCase = true))
    }
}
