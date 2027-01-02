package ranarth.kagiri

import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlinx.coroutines.runBlocking
import okhttp3.Cookie
import okhttp3.OkHttpClient
import ranarth.kagiri.sourceapi.MediaType
import ranarth.kagiri.sourceapi.SourceInfo
import ranarth.kagiri.sources.LuaSourceRuntime
import ranarth.kagiri.sources.PersistentSourceCookieJar
import java.io.File
import java.net.ServerSocket
import java.nio.file.Files
import kotlin.concurrent.thread
import ranarth.kagiri.sources.ChallengeAsk
import ranarth.kagiri.sources.ChallengeDetection
import ranarth.kagiri.sources.ChallengeGate
import ranarth.kagiri.sources.ChallengeOutcome
import ranarth.kagiri.sources.ChallengeVerdict
import ranarth.kagiri.sources.PresentedChallenge
import ranarth.kagiri.sources.challengeCookieDomain

@RunWith(RobolectricTestRunner::class)
class ChallengeGateTest {

    private fun classify(
        status: Int,
        headers: Map<String, String> = emptyMap(),
        body: String? = null,
        expectImage: Boolean = false,
    ) = ChallengeDetection.classify(status, headers, body, expectImage)

    @Test
    fun detectionNeedsRealEvidence() {
        assertEquals(ChallengeVerdict.NONE, classify(200, body = "cf-turnstile widget"))
        assertEquals(ChallengeVerdict.NONE, classify(403, body = "Forbidden"))
        assertEquals(
            ChallengeVerdict.NONE,
            classify(403, mapOf("Server" to "cloudflare"), "Hotlink protection"),
        )
        assertEquals(
            ChallengeVerdict.NONE,
            classify(429, mapOf("Server" to "cloudflare"), "Slow down"),
        )
        assertEquals(
            ChallengeVerdict.NONE,
            classify(503, mapOf("Server" to "nginx"), "Just a moment, the server is busy"),
        )
        assertEquals(
            ChallengeVerdict.CHALLENGE,
            classify(403, mapOf("cf-mitigated" to "challenge"), ""),
        )
        assertEquals(
            ChallengeVerdict.CHALLENGE,
            classify(
                503,
                mapOf("Server" to "cloudflare"),
                "<title>Just a moment...</title><script src=\"/cdn-cgi/challenge-platform/x\">",
            ),
        )
        assertEquals(
            ChallengeVerdict.CHALLENGE,
            classify(
                403,
                mapOf("Server" to "cloudflare", "cf-ray" to "abc"),
                "Verify you are human",
            ),
        )
        assertEquals(
            ChallengeVerdict.CHALLENGE,
            classify(
                429,
                emptyMap(),
                "<div class=\"cf-turnstile\" data-sitekey=\"x\"></div>",
            ),
        )
        assertEquals(
            ChallengeVerdict.BLOCKED,
            classify(
                403,
                mapOf("Server" to "cloudflare"),
                "Sorry, you have been blocked. Error 1020",
            ),
        )
    }

    @Test
    fun imageDetectionUsesHeadersOnly() {
        assertEquals(
            ChallengeVerdict.NONE,
            classify(403, mapOf("Server" to "cloudflare"), null, expectImage = true),
        )
        assertEquals(
            ChallengeVerdict.CHALLENGE,
            classify(
                403,
                mapOf("Server" to "cloudflare", "Content-Type" to "text/html; charset=utf-8"),
                null,
                expectImage = true,
            ),
        )
        assertEquals(
            ChallengeVerdict.CHALLENGE,
            classify(503, mapOf("cf-mitigated" to "challenge"), null, expectImage = true),
        )
        assertEquals(
            ChallengeVerdict.NONE,
            classify(
                403,
                mapOf("Server" to "cloudflare", "Content-Type" to "image/jpeg"),
                null,
                expectImage = true,
            ),
        )
    }

    @Test
    fun cookieDomainCoversSiblingsButNotPublicSuffixes() {
        assertEquals("example.com", challengeCookieDomain("www.example.com"))
        assertEquals("example.com", challengeCookieDomain("api.example.com"))
        assertEquals("example.com", challengeCookieDomain("example.com"))
        assertEquals("example.co.id", challengeCookieDomain("www.example.co.id"))
        assertEquals("example.co.id", challengeCookieDomain("example.co.id"))
        assertEquals("b.example.com", challengeCookieDomain("a.b.example.com"))
    }

    @Test
    fun concurrentSameSourceSharesOneSolve() {
        val presented = ConcurrentLinkedQueue<PresentedChallenge?>()
        val gate = ChallengeGate(budgetMs = 5_000L, presenter = { presented += it })
        gate.setHostAvailable(true)
        val ask = ChallengeAsk("src", "Source", "https://example.com/catalog")
        val pool = Executors.newFixedThreadPool(4)
        val started = CountDownLatch(4)
        val futures = (1..4).map {
            pool.submit<ChallengeOutcome> {
                started.countDown()
                gate.solveBlocking(ask)
            }
        }
        assertTrue(started.await(2, TimeUnit.SECONDS))
        val challenge = awaitPresented(presented)
        gate.complete(challenge.id, ChallengeOutcome.SOLVED)
        futures.forEach {
            assertEquals(ChallengeOutcome.SOLVED, it.get(2, TimeUnit.SECONDS))
        }
        pool.shutdownNow()
        assertEquals(1, presented.filterNotNull().size)
    }

    @Test
    fun differentSourcesQueueAndCancelCoolsDown() {
        val presented = ConcurrentLinkedQueue<PresentedChallenge?>()
        val gate = ChallengeGate(
            budgetMs = 5_000L,
            cancelCooldownMs = 60_000L,
            presenter = { presented += it },
        )
        gate.setHostAvailable(true)
        val first = ChallengeAsk("one", "One", "https://one.example.com/")
        val second = ChallengeAsk("two", "Two", "https://two.example.com/")
        val pool = Executors.newFixedThreadPool(2)
        val firstFuture = pool.submit<ChallengeOutcome> { gate.solveBlocking(first) }
        val firstPresented = awaitPresented(presented)
        val secondFuture = pool.submit<ChallengeOutcome> { gate.solveBlocking(second) }
        Thread.sleep(150L)
        assertEquals(1, presented.filterNotNull().size)
        gate.complete(firstPresented.id, ChallengeOutcome.CANCELLED)
        assertEquals(ChallengeOutcome.CANCELLED, firstFuture.get(2, TimeUnit.SECONDS))
        val secondPresented = awaitPresented(presented, skip = 1)
        assertEquals("two", secondPresented.ask.sourceId)
        gate.complete(secondPresented.id, ChallengeOutcome.SOLVED)
        assertEquals(ChallengeOutcome.SOLVED, secondFuture.get(2, TimeUnit.SECONDS))
        pool.shutdownNow()
        assertEquals(ChallengeOutcome.COOLDOWN, gate.solveBlocking(first))
        gate.noteRetrySucceeded(first)
        assertTrue(gate.cooldownRemainingMs(first) == 0L)
    }

    @Test
    fun noHostQueuesUntilDeadlineThenUnavailableWithoutCooldown() {
        val presented = ConcurrentLinkedQueue<PresentedChallenge?>()
        val gate = ChallengeGate(budgetMs = 300L, presenter = { presented += it })
        val ask = ChallengeAsk("src", "Source", "https://example.com/")
        assertEquals(ChallengeOutcome.UNAVAILABLE, gate.solveBlocking(ask))
        assertTrue(presented.filterNotNull().isEmpty())
        assertEquals(0L, gate.cooldownRemainingMs(ask))

        gate.setHostAvailable(true)
        val pool = Executors.newSingleThreadExecutor()
        val future = pool.submit<ChallengeOutcome> { gate.solveBlocking(ask) }
        val challenge = awaitPresented(presented)
        gate.complete(challenge.id, ChallengeOutcome.SOLVED)
        assertEquals(ChallengeOutcome.SOLVED, future.get(2, TimeUnit.SECONDS))
        pool.shutdownNow()
    }

    @Test
    fun presentedSolveTimesOutAndStillChallengedCoolsDown() {
        val presented = ConcurrentLinkedQueue<PresentedChallenge?>()
        val gate = ChallengeGate(
            budgetMs = 300L,
            timeoutCooldownMs = 60_000L,
            stillChallengedCooldownMs = 60_000L,
            presenter = { presented += it },
        )
        gate.setHostAvailable(true)
        val ask = ChallengeAsk("src", "Source", "https://example.com/")
        assertEquals(ChallengeOutcome.TIMED_OUT, gate.solveBlocking(ask))
        assertEquals(ChallengeOutcome.COOLDOWN, gate.solveBlocking(ask))
        gate.noteStillChallenged(ask)
        assertTrue(gate.cooldownRemainingMs(ask) > 0L)
    }

    @Test
    fun luaRequestSolvesOnceAndRetriesWithClearance() {
        val cookiesSeen = ConcurrentLinkedQueue<String>()
        val base = serveSequence(cookiesSeen) { attempt ->
            if (attempt < 3) {
                403 to "<title>Just a moment...</title>" +
                    "<script src=\"/cdn-cgi/challenge-platform/x\"></script>"
            } else {
                200 to "<article class=\"card\"><a class=\"card-title\" " +
                    "href=\"/series/one\">One Title</a></article>"
            }
        }
        val dir = Files.createTempDirectory("kagiri-challenge").toFile()
        val script = File(dir, "fixture.lua").apply {
            writeText(
                """
                function getCatalogList(page)
                    local res = http_get("$base/browse")
                    local items = {}
                    for i, card in ipairs(html_select(res.body, "article.card")) do
                        local titleEl = html_select_first(card.html or "", "a.card-title")
                        items[#items + 1] = {
                            title = string_clean(titleEl.text),
                            url = url_resolve("$base/", titleEl.href),
                        }
                    end
                    return { items = items, hasNext = false }
                end
                function getCatalogSearch(page, query) return getCatalogList(page) end
                """.trimIndent(),
            )
        }
        var solves = 0
        val runtime = LuaSourceRuntime(
            scriptFile = script,
            clientProvider = { OkHttpClient() },
            fallbackInfo = SourceInfo(
                id = "fixture", name = "Fixture", lang = "id", baseUrl = "",
                version = "1.0.0", mediaTypes = setOf(MediaType.MANGA),
            ),
            cloudflareBypassProvider = { true },
            challengeSolver = {
                solves++
                PersistentSourceCookieJar(File(dir, "cookies/fixture.json")).set(
                    Cookie.Builder()
                        .name("cf_clearance").value("solved-token")
                        .hostOnlyDomain("127.0.0.1").path("/")
                        .expiresAt(System.currentTimeMillis() + 60_000L)
                        .build(),
                )
                ChallengeOutcome.SOLVED
            },
        )
        val catalog = runBlocking { runtime.popular(1) }
        assertEquals(1, catalog.items.size)
        assertEquals(1, solves)
        assertEquals(3, cookiesSeen.size)
        assertTrue(cookiesSeen.last().contains("cf_clearance=solved-token"))
    }

    @Test
    fun luaRequestWithBypassOffNeverSolves() {
        val cookiesSeen = ConcurrentLinkedQueue<String>()
        val base = serveSequence(cookiesSeen) {
            403 to "<script src=\"/cdn-cgi/challenge-platform/x\"></script>"
        }
        val dir = Files.createTempDirectory("kagiri-challenge-off").toFile()
        val script = File(dir, "fixture.lua").apply {
            writeText(
                """
                function getCatalogList(page)
                    local res = http_get("$base/browse")
                    return { items = {}, hasNext = false }
                end
                function getCatalogSearch(page, query) return getCatalogList(page) end
                """.trimIndent(),
            )
        }
        var solves = 0
        val runtime = LuaSourceRuntime(
            scriptFile = script,
            clientProvider = { OkHttpClient() },
            fallbackInfo = SourceInfo(
                id = "fixture", name = "Fixture", lang = "id", baseUrl = "",
                version = "1.0.0", mediaTypes = setOf(MediaType.MANGA),
            ),
            cloudflareBypassProvider = { false },
            challengeSolver = { solves++; ChallengeOutcome.SOLVED },
        )
        runCatching { runBlocking { runtime.popular(1) } }
        assertEquals(0, solves)
        assertEquals(1, cookiesSeen.size)
    }

    private fun serveSequence(
        cookiesSeen: ConcurrentLinkedQueue<String>,
        responder: (Int) -> Pair<Int, String>,
    ): String {
        val server = ServerSocket(0)
        thread(isDaemon = true) {
            var attempt = 0
            server.use { socket ->
                while (true) {
                    val client = runCatching { socket.accept() }.getOrNull() ?: break
                    client.use {
                        val reader = it.getInputStream().bufferedReader()
                        var cookie = ""
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            if (line.startsWith("Cookie:", ignoreCase = true)) {
                                cookie = line.substringAfter(':').trim()
                            }
                        }
                        cookiesSeen += cookie
                        attempt++
                        val (code, body) = responder(attempt)
                        val bytes = body.toByteArray(Charsets.UTF_8)
                        it.getOutputStream().apply {
                            write(
                                ("HTTP/1.1 $code X\r\nContent-Length: ${bytes.size}\r\n" +
                                    "Server: cloudflare\r\nConnection: close\r\n\r\n")
                                    .toByteArray(),
                            )
                            write(bytes)
                            flush()
                        }
                    }
                }
            }
        }
        return "http://127.0.0.1:${server.localPort}"
    }

    private fun awaitPresented(
        presented: ConcurrentLinkedQueue<PresentedChallenge?>,
        skip: Int = 0,
    ): PresentedChallenge {
        val deadline = System.currentTimeMillis() + 2_000L
        while (System.currentTimeMillis() < deadline) {
            val items = presented.filterNotNull()
            if (items.size > skip) return items[skip]
            Thread.sleep(10L)
        }
        error("challenge was not presented")
    }
}
