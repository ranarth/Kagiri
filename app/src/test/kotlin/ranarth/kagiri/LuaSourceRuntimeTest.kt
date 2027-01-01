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
                            (
                                "HTTP/1.1 $code OK\r\nContent-Length: ${bytes.size}\r\n" +
                                    "Connection: close\r\n\r\n"
                                ).toByteArray(),
                        )
                        write(bytes)
                        flush()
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
}
