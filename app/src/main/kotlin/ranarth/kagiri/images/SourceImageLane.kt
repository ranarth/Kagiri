package ranarth.kagiri.images

import android.content.Context
import android.webkit.CookieManager
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.network.KagiriHttpClient
import ranarth.kagiri.sources.ChallengeAsk
import ranarth.kagiri.sources.ChallengeDetection
import ranarth.kagiri.sources.ChallengeOutcome
import ranarth.kagiri.sources.ChallengeVerdict
import ranarth.kagiri.sources.KagiriChallengeSolver
import ranarth.kagiri.sources.PersistentSourceCookieJar

/**
 * The source lane for image traffic: covers, icons, reader pages and novel
 * illustrations go out with the owning source's Referer and cookies (its
 * persistent jar plus whatever the WebView holds for that host), on the
 * shared settings client (User-Agent, DoH, timeout, retry). Hosts no
 * installed source claims get no cookies and no Referer.
 */
object KagiriImageLane {

    @Volatile
    private var appContext: Context? = null

    private val registered = ConcurrentHashMap<String, SourceImageLane>()
    private val registeredHeaders = ConcurrentHashMap<String, Map<String, String>>()
    private val cookieJars = ConcurrentHashMap<String, PersistentSourceCookieJar>()

    @Volatile
    private var declaredLanes: List<SourceImageLane> = emptyList()

    @Volatile
    private var declaredSignature: String = ""

    @Volatile
    private var declaredScannedAt: Long = 0L

    @Volatile
    private var cachedClient: Pair<String, OkHttpClient>? = null

    @Volatile
    private var bypassCache: Pair<Long, Boolean>? = null

    internal var challengeSolver: (ChallengeAsk) -> ChallengeOutcome =
        { ask -> KagiriChallengeSolver.solveBlocking(ask) }

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun context(): Context? = appContext

    /**
     * Remember that [urls] belong to [sourceId]. [refererHint] is any page
     * of the source (book/chapter address); the script-declared site origin
     * is preferred when known.
     */
    fun register(sourceId: String, refererHint: String?, urls: Iterable<String?>) {
        if (sourceId.isBlank()) return
        val referer = declaredRefererFor(sourceId)
            ?: refererHint?.let(::imageOriginOf)
            ?: return
        for (url in urls) {
            val host = url?.let(::imageHostOf) ?: continue
            registered[host] = SourceImageLane(sourceId, host, referer)
        }
    }

    /** Headers a source attached to its page URLs, keyed by image host. */
    fun registerHeaders(url: String, headers: Map<String, String>) {
        if (headers.isEmpty()) return
        val host = imageHostOf(url) ?: return
        registeredHeaders[host] = headers.filterValues { it.isNotBlank() }
    }

    fun laneFor(url: String): SourceImageLane? {
        val host = imageHostOf(url) ?: return null
        return pickImageLane(host, registered.values, declared())
    }

    fun headersFor(url: String, explicit: Map<String, String> = emptyMap()): Map<String, String> {
        val lane = laneFor(url)
        val merged = LinkedHashMap<String, String>()
        imageHostOf(url)?.let { host -> registeredHeaders[host]?.let(merged::putAll) }
        merged.putAll(explicit)
        return selectImageHeaders(merged, lane, lane?.let { cookieHeader(it, url) })
    }

    /** Settings client (UA/DoH/timeout/retry) with the lane interceptor. */
    fun client(): OkHttpClient {
        val context = context() ?: return OkHttpClient()
        val settings = KagiriSettingsStore(context)
        val fingerprint = listOf(
            settings.dohProvider.name,
            settings.customDohUrl,
            settings.scraperUserAgent,
            settings.requestTimeoutSeconds.toString(),
            settings.autoRetry.toString(),
        ).joinToString("|")
        cachedClient?.let { (key, client) -> if (key == fingerprint) return client }
        val client = KagiriHttpClient.fromSettings(settings).newBuilder()
            .addInterceptor(laneInterceptor())
            .build()
        cachedClient = fingerprint to client
        return client
    }

    fun laneInterceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request()
        val url = request.url.toString()
        val lane = laneFor(url)
        val explicit = LinkedHashMap<String, String>()
        imageHostOf(url)?.let { host -> registeredHeaders[host]?.let(explicit::putAll) }
        request.headers.names().forEach { name ->
            explicit[name] = request.header(name).orEmpty()
        }
        val selected = selectImageHeaders(
            explicit = explicit,
            lane = lane,
            cookieHeader = lane?.let { cookieHeader(it, url) },
        )
        val builder = request.newBuilder()
        selected.forEach { (name, value) ->
            if (request.header(name) == null) builder.header(name, value)
        }
        val laneRequest = builder.build()
        var response = chain.proceed(laneRequest)
        if (lane != null) {
            val setCookies = Cookie.parseAll(response.request.url, response.headers)
            if (setCookies.isNotEmpty()) {
                runCatching {
                    jarFor(lane.sourceId).saveFromResponse(response.request.url, setCookies)
                }
            }
            response = solveChallengeOnce(chain, lane, laneRequest, response)
        }
        response
    }

    private fun bypassEnabled(): Boolean {
        val now = System.currentTimeMillis()
        bypassCache?.let { (at, value) -> if (now - at < 2_000L) return value }
        val value = context()?.let {
            runCatching { KagiriSettingsStore(it).cloudflareBypass }.getOrDefault(false)
        } ?: false
        bypassCache = now to value
        return value
    }

    private fun verdictOf(response: okhttp3.Response): ChallengeVerdict =
        ChallengeDetection.classify(
            status = response.code,
            headers = response.headers.names().associateWith {
                response.header(it).orEmpty()
            },
            body = null,
            expectImage = true,
        )

    private fun solveChallengeOnce(
        chain: Interceptor.Chain,
        lane: SourceImageLane,
        request: okhttp3.Request,
        response: okhttp3.Response,
    ): okhttp3.Response {
        if (verdictOf(response) != ChallengeVerdict.CHALLENGE || !bypassEnabled()) {
            return response
        }
        val ask = ChallengeAsk(lane.sourceId, lane.sourceId, request.url.toString())
        if (challengeSolver(ask) != ChallengeOutcome.SOLVED) return response
        response.close()
        jarFor(lane.sourceId).reload()
        val retryBuilder = request.newBuilder().removeHeader("Cookie")
        cookieHeader(lane, request.url.toString())?.let { cookies ->
            retryBuilder.header("Cookie", cookies)
        }
        val retry = chain.proceed(retryBuilder.build())
        val setCookies = Cookie.parseAll(retry.request.url, retry.headers)
        if (setCookies.isNotEmpty()) {
            runCatching {
                jarFor(lane.sourceId).saveFromResponse(retry.request.url, setCookies)
            }
        }
        if (verdictOf(retry) == ChallengeVerdict.CHALLENGE) {
            KagiriChallengeSolver.noteStillChallenged(ask)
        } else {
            KagiriChallengeSolver.noteRetrySucceeded(ask)
        }
        return retry
    }

    private fun cookieHeader(lane: SourceImageLane, url: String): String? {
        val httpUrl = url.toHttpUrlOrNull() ?: return null
        val jarCookies = runCatching {
            jarFor(lane.sourceId).snapshot(httpUrl)
                .joinToString("; ") { "${it.name}=${it.value}" }
        }.getOrNull()
        val webViewCookies = runCatching {
            CookieManager.getInstance().getCookie(url)
        }.getOrNull()
        return mergeCookieHeader(jarCookies, webViewCookies)
    }

    private fun jarFor(sourceId: String): PersistentSourceCookieJar =
        cookieJars.getOrPut(sourceId) {
            val safeId = sourceId.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('.', '_').take(80).ifBlank { "source" }
            val dir = context()?.let { File(it.filesDir, "sources/cookies") }
                ?: File("sources/cookies")
            PersistentSourceCookieJar(File(dir, "$safeId.json"))
        }

    private fun declaredRefererFor(sourceId: String): String? =
        declared().firstOrNull { it.sourceId == sourceId }?.referer

    /**
     * Lanes from installed plugin scripts, rescanned when the sources
     * folder changes. Runs on the caller's (network) thread.
     */
    private fun declared(): List<SourceImageLane> {
        val context = context() ?: return emptyList()
        val now = System.currentTimeMillis()
        if (now - declaredScannedAt < 3_000L) return declaredLanes
        declaredScannedAt = now
        val dir = File(context.filesDir, "sources")
        val scripts = dir.listFiles { file ->
            file.isFile && file.name.endsWith(".lua", ignoreCase = true)
        }?.sortedBy { it.name }.orEmpty()
        val signature = scripts.joinToString(";") {
            "${it.name}:${it.length()}:${it.lastModified()}"
        }
        if (signature == declaredSignature) return declaredLanes
        val lanes = mutableListOf<SourceImageLane>()
        for (script in scripts) {
            val sourceId = script.nameWithoutExtension
            val text = runCatching { script.readText(Charsets.UTF_8) }.getOrNull()
                ?: continue
            val origins = declaredSourceOrigins(text)
            val referer = origins.firstOrNull() ?: continue
            for (origin in origins) {
                imageHostOf(origin)?.let { host ->
                    lanes += SourceImageLane(sourceId, host, origin)
                }
            }
            declaredSourceIcon(text)?.let { icon ->
                imageHostOf(icon)?.let { host ->
                    lanes += SourceImageLane(sourceId, host, referer)
                }
            }
        }
        declaredLanes = lanes
        declaredSignature = signature
        return lanes
    }
}
