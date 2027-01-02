package ranarth.kagiri.sources

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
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
import org.luaj.vm2.lib.VarArgFunction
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
import ranarth.kagiri.sourceapi.SourceCatalogFilters
import ranarth.kagiri.sourceapi.SourceFilterGroup
import ranarth.kagiri.sourceapi.SourceFilterKind
import ranarth.kagiri.sourceapi.SourceFilterOption
import ranarth.kagiri.sourceapi.SourceFilterSelection
import java.io.File
import java.net.URI
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import java.text.SimpleDateFormat
import java.util.Locale
import ranarth.kagiri.core.pluginDefaultLinkAddress
import ranarth.kagiri.core.pluginHostsFromScript
import ranarth.kagiri.core.rewriteHtmlToLinkAddress
import ranarth.kagiri.core.rewriteUrlToLinkAddress
import ranarth.kagiri.ui.KagiriLocale

class LuaSourceRuntime(
    private val scriptFile: File,
    private val clientProvider: () -> OkHttpClient,
    fallbackInfo: SourceInfo,
    private val cloudflareBypassProvider: () -> Boolean = { true },
    private val challengeSolver: (ChallengeAsk) -> ChallengeOutcome =
        { ask -> KagiriChallengeSolver.solveBlocking(ask) },
    private val linkAddressProvider: () -> String? = { null },
) : KagiriSource {

    @Volatile
    private var globals: Globals? = null
    @Volatile
    var lastPluginError: String? = null
        private set
    @Volatile
    private var lastHttpFailure: String? = null

    private val elements = ConcurrentHashMap<Long, Element>()
    private val elementIds = AtomicLong(1)
    private val cookieJar = PersistentSourceCookieJar(
        sourceCookieStoreFile(scriptFile, fallbackInfo.id),
    )

    override val info: SourceInfo = fallbackInfo

    private val scriptText: String by lazy {
        runCatching { scriptFile.readText(Charsets.UTF_8) }.getOrDefault("")
    }
    private val pluginHosts: Set<String> by lazy { pluginHostsFromScript(scriptText) }

    /** Optional `charset = "GBK"` in the plugin info table: decode fallback. */
    private val pluginCharset: String? by lazy {
        Regex("(?m)^\\s*charset\\s*=\\s*[\"']([^\"']+)[\"']")
            .find(scriptText)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** Edited link address when set, else the address the plugin declares. */
    private fun effectiveBaseUrl(): String =
        linkAddressProvider()?.takeIf { it.isNotBlank() }
            ?: pluginDefaultLinkAddress(scriptText)
            .ifBlank { info.baseUrl }

    private fun rewriteLink(url: String): String =
        rewriteUrlToLinkAddress(url, pluginHosts, linkAddressProvider())

    private companion object {
        const val CLOUDFLARE_RETRY_DELAY_MS = 1200L
        val SINGLE_FILTER_GROUPS = setOf("sort", "status", "type", "order")
    }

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

    private fun fn(block: (Varargs) -> Varargs): VarArgFunction =
        object : VarArgFunction() {
            override fun invoke(args: Varargs): Varargs = block(args)
        }

    private fun installHostFunctions(g: Globals) {
        // http_get(url [, headers [, charset]]); the optional charset is
        // the decode fallback when neither header nor <meta> declares one.
        g.set("http_get", fn { args ->
            httpResult(
                args.arg1().optjstring(""), null, args.arg(2),
                args.arg(3).optjstring("").takeIf { it.isNotBlank() },
            )
        })
        // http_post(url, body [, headers [, charset]]); the optional
        // charset also encodes a form body and sets its Content-Type.
        g.set("http_post", fn { args ->
            httpResult(
                args.arg1().optjstring(""), args.arg(2).optjstring(""), args.arg(3),
                args.arg(4).optjstring("").takeIf { it.isNotBlank() },
            )
        })
        g.set("http_cookie", fn { args ->
            val name = args.arg1().optjstring("")
            val urlArg = args.arg(2).optjstring("")
            val value = when {
                name.isBlank() -> null
                urlArg.isBlank() -> cookieJar.value(name, null)
                else -> urlArg.toHttpUrlOrNull()?.let { cookieJar.value(name, it) }
            }
            value?.let { LuaValue.valueOf(it) } ?: LuaValue.NIL
        })
        g.set("http_cookies", fn { args ->
            val urlArg = args.arg1().optjstring("")
            when {
                urlArg.isBlank() -> cookieTable(cookieJar.snapshot(null))
                else -> cookieTable(
                    urlArg.toHttpUrlOrNull()?.let { cookieJar.snapshot(it) }.orEmpty(),
                )
            }
        })
        g.set("http_set_cookie", fn { args ->
            LuaValue.valueOf(
                setCookie(
                    args.arg1().optjstring(""),
                    args.arg(2).optjstring(""),
                    args.arg(3).optjstring(""),
                ),
            )
        })
        g.set("http_clear_cookies", fn { args ->
            LuaValue.valueOf(cookieJar.clear(args.arg1().optjstring("")))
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
        // url_encode(text [, charset]), e.g. url_encode(query, "GBK").
        g.set("url_encode", fn { args ->
            LuaValue.valueOf(
                formUrlEncode(
                    args.arg1().optjstring(""),
                    args.arg(2).optjstring("").takeIf { it.isNotBlank() },
                ),
            )
        })
        g.set("url_decode", fn { args ->
            LuaValue.valueOf(
                formUrlDecode(
                    args.arg1().optjstring(""),
                    args.arg(2).optjstring("").takeIf { it.isNotBlank() },
                ),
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
                    raw.startsWith("\"") -> LuaValue.valueOf(
                        JSONArray("[$raw]").optString(0),
                    )
                    raw == "true" -> LuaValue.TRUE
                    raw == "false" -> LuaValue.FALSE
                    raw == "null" || raw.isEmpty() -> LuaValue.NIL
                    else -> raw.toDoubleOrNull()
                        ?.let { LuaValue.valueOf(it) } ?: LuaValue.NIL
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
            throw IllegalStateException(KagiriLocale.tr("unpack_packed is not supported by Kagiri yet"))
        })
        g.set("require_lib", fn { args ->
            when (val name = args.arg1().optjstring("")) {
                "catalog" -> catalogLib()
                "text" -> textLib()
                "urls" -> urlsLib()
                else -> throw IllegalStateException(KagiriLocale.tr("Shared library '%s' is not available in Kagiri yet").format(name))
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
                formUrlEncode(
                    args.arg1().optjstring(""),
                    args.arg(2).optjstring("").takeIf { it.isNotBlank() },
                ),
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
                formUrlEncode(
                    args.arg1().optjstring(""),
                    args.arg(2).optjstring("").takeIf { it.isNotBlank() },
                ),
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

    private fun cookieTable(cookies: List<Cookie>): LuaTable {
        val table = LuaTable()
        cookies.forEach { cookie ->
            if (table.get(cookie.name).isnil()) {
                table.set(cookie.name, LuaValue.valueOf(cookie.value))
            }
        }
        return table
    }

    private fun fillCookies(table: LuaTable, url: HttpUrl?) {
        val cookies = url?.let { cookieJar.snapshot(it) }.orEmpty()
        table.set("cookies", cookieTable(cookies))
        table.set(
            "cookie_header",
            LuaValue.valueOf(cookies.joinToString("; ") { "${it.name}=${it.value}" }),
        )
    }

    private fun setCookie(name: String, value: String, target: String): Boolean {
        if (name.isBlank()) return false
        val effectiveTarget = rewriteLink(target.trim()).ifBlank { effectiveBaseUrl() }
        if (effectiveTarget.isBlank()) return false
        val cookie = runCatching {
            val builder = Cookie.Builder().name(name).value(value).path("/")
            if (effectiveTarget.contains("://")) {
                val url = effectiveTarget.toHttpUrlOrNull() ?: return false
                builder.hostOnlyDomain(url.host)
                if (url.isHttps) builder.secure()
            } else {
                val domainCookie = effectiveTarget.startsWith(".")
                val host = effectiveTarget.removePrefix(".")
                    .substringBefore("/").substringBefore(":").trim().lowercase()
                if (!host.matches(Regex("[a-z0-9.-]+")) ||
                    (!host.contains(".") && host != "localhost")
                ) {
                    return false
                }
                if (domainCookie) builder.domain(host) else builder.hostOnlyDomain(host)
            }
            builder.build()
        }.getOrNull() ?: return false
        return cookieJar.set(cookie)
    }

    private fun httpClient(useCookieJar: Boolean = true): OkHttpClient =
        if (useCookieJar) {
            clientProvider().newBuilder().cookieJar(cookieJar).build()
        } else {
            clientProvider()
        }

    private fun httpResult(
        url: String,
        postBody: String?,
        headersArg: LuaValue,
        charsetArg: String? = null,
    ): LuaTable {
        val table = LuaTable()
        if (url.isBlank()) {
            table.set("success", LuaValue.FALSE)
            table.set("body", LuaValue.valueOf(""))
            table.set("code", LuaValue.valueOf(0))
            fillCookies(table, null)
            return table
        }
        val requestUrl = rewriteLink(url)
        var finalUrl: HttpUrl? = requestUrl.toHttpUrlOrNull()
        return try {
            val builder = Request.Builder().url(requestUrl)
                .header("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
            var explicitCookieHeader = false
            if (headersArg.istable()) {
                val headers = headersArg.checktable()
                var key = headers.next(LuaValue.NIL).arg1()
                while (!key.isnil()) {
                    val headerName = key.tojstring()
                    val headerValue = headers.get(key).optjstring("")
                    if (headerName.equals("Cookie", ignoreCase = true) &&
                        headerValue.isNotBlank()
                    ) {
                        explicitCookieHeader = true
                    }
                    builder.header(
                        headerName,
                        if (headerName.equals("Referer", true) ||
                            headerName.equals("Origin", true)
                        ) {
                            rewriteLink(headerValue)
                        } else {
                            headerValue
                        },
                    )
                    key = headers.next(key).arg1()
                }
            }
            if (postBody == null) {
                builder.get()
            } else if (postBody.trimStart().startsWith("{")) {
                builder.post(
                    postBody.toRequestBody("application/json; charset=utf-8".toMediaType()),
                )
            } else {
                val formCharset = resolveCharsetLabel(charsetArg ?: pluginCharset)
                    ?: Charsets.UTF_8
                val contentType =
                    "application/x-www-form-urlencoded; charset=${formCharset.name()}"
                builder.post(
                    postBody.toByteArray(formCharset)
                        .toRequestBody(contentType.toMediaType()),
                )
            }
            val request = builder.build()
            val result = executeWithChallenge(
                request, explicitCookieHeader, charsetArg ?: pluginCharset,
            )
            finalUrl = result.finalUrl
            lastHttpFailure = when {
                result.code in 200..299 -> null
                result.failureMessage != null -> result.failureMessage
                else -> KagiriLocale.tr("HTTP %s from %s")
                    .format(result.code, result.finalUrl.host)
            }
            table.set("success", LuaValue.valueOf(result.code in 200..299))
            table.set("body", LuaValue.valueOf(result.body))
            table.set("code", LuaValue.valueOf(result.code))
            table.set("url", LuaValue.valueOf(result.finalUrl.toString()))
            table.set("charset", LuaValue.valueOf(result.charset))
            fillCookies(table, finalUrl)
            table
        } catch (e: Exception) {
            lastHttpFailure = e.message?.takeIf { it.isNotBlank() }
                ?: KagiriLocale.tr("Network request failed")
            table.set("success", LuaValue.FALSE)
            table.set("body", LuaValue.valueOf(""))
            table.set("code", LuaValue.valueOf(0))
            table.set("error", LuaValue.valueOf(e.message.orEmpty()))
            fillCookies(table, finalUrl)
            table
        }
    }

    private data class HttpCallResult(
        val code: Int,
        val body: String,
        val finalUrl: HttpUrl,
        val headers: Map<String, String>,
        val failureMessage: String? = null,
        val charset: String = Charsets.UTF_8.name(),
    ) {
        val verdict: ChallengeVerdict
            get() = ChallengeDetection.classify(code, headers, body)
    }

    private fun executeHttp(
        request: Request,
        explicitCookieHeader: Boolean,
        fallbackCharset: String? = null,
    ): HttpCallResult =
        httpClient(useCookieJar = !explicitCookieHeader)
            .newCall(request).execute().use { response ->
                if (explicitCookieHeader) {
                    cookieJar.saveFromResponse(
                        response.request.url,
                        Cookie.parseAll(response.request.url, response.headers),
                    )
                }
                val decoded = decodeHttpBody(
                    bytes = response.body?.bytes() ?: ByteArray(0),
                    contentType = response.header("Content-Type"),
                    fallbackCharsetLabel = fallbackCharset,
                )
                HttpCallResult(
                    code = response.code,
                    body = decoded.text,
                    finalUrl = response.request.url,
                    headers = response.headers.names().associateWith {
                        response.header(it).orEmpty()
                    },
                    charset = decoded.charsetName,
                )
            }

    /**
     * One solve and one retry per request. A short wait first lets a
     * non-interactive check clear on its own; only then does the sheet open.
     */
    private fun executeWithChallenge(
        request: Request,
        explicitCookieHeader: Boolean,
        fallbackCharset: String? = null,
    ): HttpCallResult {
        var result = executeHttp(request, explicitCookieHeader, fallbackCharset)
        if (result.verdict == ChallengeVerdict.BLOCKED) {
            return result.copy(
                failureMessage = KagiriLocale.tr(
                    "Cloudflare blocked this network for %s. Solving a challenge will not help.",
                ).format(result.finalUrl.host),
            )
        }
        if (result.verdict != ChallengeVerdict.CHALLENGE ||
            !cloudflareBypassProvider()
        ) {
            return result
        }
        Thread.sleep(CLOUDFLARE_RETRY_DELAY_MS)
        result = executeHttp(request, explicitCookieHeader, fallbackCharset)
        if (result.verdict != ChallengeVerdict.CHALLENGE) return result

        val ask = ChallengeAsk(info.id, info.name, result.finalUrl.toString())
        return when (val outcome = challengeSolver(ask)) {
            ChallengeOutcome.SOLVED -> {
                cookieJar.reload()
                val retry = executeHttp(
                    requestWithFreshCookies(request, explicitCookieHeader),
                    explicitCookieHeader,
                    fallbackCharset,
                )
                if (retry.verdict == ChallengeVerdict.CHALLENGE) {
                    KagiriChallengeSolver.noteStillChallenged(ask)
                    retry.copy(
                        failureMessage = KagiriLocale.tr(
                            "Cloudflare verification is still required for %s.",
                        ).format(retry.finalUrl.host),
                    )
                } else {
                    KagiriChallengeSolver.noteRetrySucceeded(ask)
                    retry
                }
            }
            else -> result.copy(failureMessage = challengeFailureMessage(outcome, ask))
        }
    }

    private fun challengeFailureMessage(
        outcome: ChallengeOutcome,
        ask: ChallengeAsk,
    ): String = when (outcome) {
        ChallengeOutcome.CANCELLED -> KagiriLocale.tr(
            "Cloudflare verification for %s was cancelled.",
        ).format(ask.host)
        ChallengeOutcome.TIMED_OUT -> KagiriLocale.tr(
            "Cloudflare verification for %s timed out.",
        ).format(ask.host)
        ChallengeOutcome.UNAVAILABLE -> KagiriLocale.tr(
            "Cloudflare verification for %s needs Kagiri in the foreground. Open Kagiri and try again.",
        ).format(ask.host)
        ChallengeOutcome.COOLDOWN -> KagiriLocale.tr(
            "Cloudflare verification for %s was just attempted. Wait a bit, then try again.",
        ).format(ask.host)
        ChallengeOutcome.SOLVED -> KagiriLocale.tr(
            "Cloudflare verification is still required for %s.",
        ).format(ask.host)
    }

    private fun requestWithFreshCookies(
        request: Request,
        explicitCookieHeader: Boolean,
    ): Request {
        if (!explicitCookieHeader) return request
        val fresh = cookieJar.snapshot(request.url)
        if (fresh.isEmpty()) return request
        val merged = LinkedHashMap<String, String>()
        request.header("Cookie")?.split(';')?.forEach { part ->
            val pair = part.trim()
            val name = pair.substringBefore('=').trim()
            if (name.isNotEmpty()) merged[name] = pair.substringAfter('=', "").trim()
        }
        fresh.forEach { cookie -> merged[cookie.name] = cookie.value }
        return request.newBuilder()
            .header(
                "Cookie",
                merged.entries.joinToString("; ") { (name, value) -> "$name=$value" },
            )
            .build()
    }

    private fun rootElement(value: LuaValue): Element? = when {
        value.istable() -> elementOf(value)
        value.isstring() -> Jsoup.parse(value.tojstring(), effectiveBaseUrl())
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
        table.set("href", LuaValue.valueOf(rewriteLink(element.attr("abs:href").ifBlank { element.attr("href") })))
        table.set("src", LuaValue.valueOf(rewriteLink(element.attr("abs:src").ifBlank { element.attr("src") })))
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
        if (href.startsWith("http://") || href.startsWith("https://")) {
            return rewriteLink(href)
        }
        val effectiveBase = base.ifBlank { effectiveBaseUrl() }
        val resolved = runCatching { URI(effectiveBase).resolve(href).toString() }
            .getOrDefault(href)
        return rewriteLink(resolved)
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
                throw IllegalStateException(KagiriLocale.tr("Source %s does not provide %s").format(info.name, name))
            }
            fn.invoke(LuaValue.varargsOf(args.copyOf())).arg1()
        }

    private fun parseBookTable(table: LuaTable): SourceBook? {
        val title = cleanText(table.get("title").optjstring(""))
        val url = table.get("url").optjstring("")
        if (title.isBlank() || url.isBlank()) return null
        val cover = listOf("cover", "coverUrl", "image", "thumbnail")
            .firstNotNullOfOrNull { table.get(it).optjstring("").takeIf { v -> v.isNotBlank() } }
        val resolvedUrl = resolveUrl(effectiveBaseUrl(), url)
        return SourceBook(
            id = resolvedUrl,
            title = title,
            url = resolvedUrl,
            coverUrl = cover?.let { resolveUrl(effectiveBaseUrl(), it) },
            author = table.get("author").optjstring("").takeIf { it.isNotBlank() },
            description = table.get("description").optjstring("").takeIf { it.isNotBlank() },
            mediaType = info.mediaTypes.firstOrNull() ?: MediaType.MANGA,
            rating = parseRating(
                listOf("rating", "score", "rate")
                    .firstNotNullOfOrNull { table.get(it).takeIf { v -> !v.isnil() } },
            ),
            ratingCount = parseRatingCount(
                listOf("ratingCount", "ratingsCount", "votes", "rating_count")
                    .firstNotNullOfOrNull { table.get(it).takeIf { v -> !v.isnil() } },
            ),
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

    private fun throwIfEmptyWithFailure(empty: Boolean, what: String) {
        if (!empty) return
        val failure = lastPluginError?.takeIf { it.isNotBlank() } ?: lastHttpFailure
        if (failure != null) {
            val message = when (what) {
                "search" -> KagiriLocale.tr("%s search failed: %s")
                "catalog" -> KagiriLocale.tr("%s catalog failed: %s")
                else -> KagiriLocale.tr("%s chapter list failed: %s")
            }
            throw IllegalStateException(message.format(info.name, failure))
        }
    }

    private fun filtersTable(selection: SourceFilterSelection): LuaTable {
        val table = LuaTable()
        for ((group, values) in selection) {
            if (values.size == 1 && group in SINGLE_FILTER_GROUPS) {
                table.set(group, LuaValue.valueOf(values.first()))
            } else {
                val list = LuaTable()
                values.forEachIndexed { index, value ->
                    list.set(index + 1, LuaValue.valueOf(value))
                }
                table.set(group, list)
            }
        }
        return table
    }

    override suspend fun catalogFilters(): SourceCatalogFilters {
        val g = engine()
        if (!g.get("getCatalogFilters").isfunction()) return SourceCatalogFilters()
        val result = runCatching { callPlugin("getCatalogFilters") }.getOrNull()
            ?: return SourceCatalogFilters()
        if (!result.istable()) return SourceCatalogFilters()
        val table = result.checktable()
        val groupsValue = table.get("groups")
        val list = if (groupsValue.istable()) groupsValue.checktable() else table
        val groups = mutableListOf<SourceFilterGroup>()
        for (i in 1..list.length()) {
            val item = list.get(i)
            if (!item.istable()) continue
            val group = item.checktable()
            val id = group.get("id").optjstring("").trim()
            val title = cleanText(group.get("title").optjstring(""))
            if (id.isBlank() || title.isBlank()) continue
            val options = mutableListOf<SourceFilterOption>()
            val optionsValue = group.get("options")
            if (optionsValue.istable()) {
                val optionsTable = optionsValue.checktable()
                for (j in 1..optionsTable.length()) {
                    val option = optionsTable.get(j)
                    if (option.istable()) {
                        val value = option.checktable().get("value").optjstring("").trim()
                        val label = cleanText(option.checktable().get("label").optjstring(""))
                        if (value.isNotBlank() && label.isNotBlank()) {
                            options += SourceFilterOption(value, label)
                        }
                    } else if (option.isstring()) {
                        val label = cleanText(option.tojstring())
                        if (label.isNotBlank()) options += SourceFilterOption(label, label)
                    }
                }
            }
            if (options.isEmpty()) continue
            groups += SourceFilterGroup(
                id = id,
                title = title,
                kind = if (group.get("kind").optjstring("").equals("single", true)) {
                    SourceFilterKind.SINGLE
                } else {
                    SourceFilterKind.MULTI
                },
                options = options.distinctBy { it.value },
                defaultValue = group.get("default").optjstring("").trim()
                    .takeIf { it.isNotBlank() },
                searchable = group.get("searchable").optboolean(false),
            )
        }
        return SourceCatalogFilters(
            siteUrl = rewriteLink(table.get("siteUrl").optjstring("").trim())
                .ifBlank { effectiveBaseUrl() },
            groups = groups,
        )
    }

    override suspend fun search(query: String, page: Int): PagedResult<SourceBook> =
        search(query, page, emptyMap())

    override suspend fun search(
        query: String,
        page: Int,
        filters: SourceFilterSelection,
    ): PagedResult<SourceBook> {
        lastHttpFailure = null
        lastPluginError = null
        val result = parseCatalogResult(
            callPlugin(
                "getCatalogSearch",
                LuaValue.valueOf(page - 1),
                LuaValue.valueOf(query),
                filtersTable(filters),
            ),
        )
        throwIfEmptyWithFailure(result.items.isEmpty(), "search")
        return result
    }

    override suspend fun popular(page: Int): PagedResult<SourceBook> =
        popular(page, emptyMap())

    override suspend fun popular(
        page: Int,
        filters: SourceFilterSelection,
    ): PagedResult<SourceBook> {
        lastHttpFailure = null
        lastPluginError = null
        val result = parseCatalogResult(
            callPlugin(
                "getCatalogList",
                LuaValue.valueOf(page - 1),
                filtersTable(filters),
            ),
        )
        throwIfEmptyWithFailure(result.items.isEmpty(), "catalog")
        return result
    }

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
            id = rewriteLink(bookUrl),
            title = textFn("getBookTitle") ?: bookUrl,
            url = rewriteLink(bookUrl),
            coverUrl = textFn("getBookCoverImageUrl")
                ?.let { resolveUrl(effectiveBaseUrl(), it) }
                ?.takeIf { it.isNotBlank() },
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
            rating = parseRating(textFn("getBookRating")),
            ratingCount = parseRatingCount(textFn("getBookRatingCount")),
        )
    }

    override suspend fun getChapters(bookUrl: String): List<SourceChapter> {
        lastHttpFailure = null
        lastPluginError = null
        val result = callPlugin("getChapterList", LuaValue.valueOf(bookUrl))
        if (!result.istable()) {
            throwIfEmptyWithFailure(true, "chapter list")
            return emptyList()
        }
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
                id = resolveUrl(effectiveBaseUrl(), url),
                title = title.ifBlank { KagiriLocale.tr("Chapter %s").format(chapters.size + 1) },
                url = resolveUrl(effectiveBaseUrl(), url),
                number = chapter.get("number").optdouble(Double.NaN)
                    .takeIf { !it.isNaN() }
                    ?: Regex("""(\d+(?:\.\d+)?)""").find(title)?.groupValues?.get(1)?.toDoubleOrNull(),
                releaseDate = listOf(
                    "releaseDate", "date", "publishedAt", "publishDate",
                    "uploadDate", "uploadedAt", "createdAt", "time", "timestamp",
                    "release_date", "published_at",
                ).firstNotNullOfOrNull { parseChapterDate(chapter.get(it)) },
            )
        }
        val distinct = chapters.distinctBy { it.url }
        throwIfEmptyWithFailure(distinct.isEmpty(), "chapter list")
        return distinct
    }

    private fun parseRating(value: LuaValue?): Float? {
        if (value == null || value.isnil()) return null
        return parseRating(value.optjstring(""))
    }

    private fun parseRating(text: String?): Float? {
        val number = text?.let {
            Regex("""(\d+(?:[.,]\d+)?)""").find(it)?.groupValues?.get(1)
                ?.replace(',', '.')?.toFloatOrNull()
        } ?: return null
        val normalized = when {
            number > 10f && number <= 100f -> number / 20f
            number > 5f && number <= 10f -> number / 2f
            else -> number
        }
        return normalized.takeIf { it > 0f && it <= 5f }
    }

    private fun parseRatingCount(value: LuaValue?): Int? {
        if (value == null || value.isnil()) return null
        return parseRatingCount(value.optjstring(""))
    }

    private fun parseRatingCount(text: String?): Int? =
        text?.replace(Regex("[^0-9]"), "")?.toIntOrNull()?.takeIf { it > 0 }

    private fun parseChapterDate(value: LuaValue): Long? {
        if (value.isnil()) return null
        if (value.isnumber()) {
            val raw = value.optlong(0L)
            return when {
                raw > 1_000_000_000_000L -> raw
                raw > 1_000_000_000L -> raw * 1_000L
                else -> null
            }
        }
        val text = value.optjstring("").trim()
        if (text.isBlank()) return null
        text.toLongOrNull()?.let { raw ->
            return when {
                raw > 1_000_000_000_000L -> raw
                raw > 1_000_000_000L -> raw * 1_000L
                else -> null
            }
        }
        val relative = Regex(
            """(?i)(\d+)\s*(minute|hour|day|week|month|menit|jam|hari|minggu|bulan)s?\s*(ago|lalu)""",
        ).find(text)
        if (relative != null) {
            val amount = relative.groupValues[1].toLongOrNull() ?: return null
            val unitMs = when (relative.groupValues[2].lowercase()) {
                "minute", "menit" -> 60_000L
                "hour", "jam" -> 3_600_000L
                "day", "hari" -> 86_400_000L
                "week", "minggu" -> 604_800_000L
                else -> 2_592_000_000L
            }
            return System.currentTimeMillis() - amount * unitMs
        }
        val normalized = text
            .replace(Regex("(?i)\bJanuari\b"), "January")
            .replace(Regex("(?i)\bFebruari\b"), "February")
            .replace(Regex("(?i)\bMaret\b"), "March")
            .replace(Regex("(?i)\bApril\b"), "April")
            .replace(Regex("(?i)\bMei\b"), "May")
            .replace(Regex("(?i)\bJuni\b"), "June")
            .replace(Regex("(?i)\bJuli\b"), "July")
            .replace(Regex("(?i)\bAgustus\b"), "August")
            .replace(Regex("(?i)\bSeptember\b"), "September")
            .replace(Regex("(?i)\bOktober\b"), "October")
            .replace(Regex("(?i)\bNovember\b"), "November")
            .replace(Regex("(?i)\bDesember\b"), "December")
            .replace(Regex("(?i)\bAgu\b"), "Aug")
            .replace(Regex("(?i)\bOkt\b"), "Oct")
            .replace(Regex("(?i)\bDes\b"), "Dec")
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
            "dd MMM yyyy",
            "d MMM yyyy",
            "MMM dd, yyyy",
            "MMMM dd, yyyy",
            "dd MMMM yyyy",
            "dd/MM/yyyy",
            "MM/dd/yyyy",
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = false
                }.parse(normalized)?.time
            }.getOrNull()
            if (parsed != null && parsed > 0L) return parsed
        }
        return null
    }

    override suspend fun getChapterContent(chapterUrl: String): ChapterContent {
        val html = withContext(Dispatchers.IO) {
            val request = Request.Builder().url(rewriteLink(chapterUrl))
                .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en;q=0.8")
                .get().build()
            val result = executeWithChallenge(
                request, explicitCookieHeader = false, fallbackCharset = pluginCharset,
            )
            if (result.code !in 200..299) {
                throw IllegalStateException(
                    result.failureMessage
                        ?: KagiriLocale.tr("HTTP %s for chapter").format(result.code),
                )
            }
            result.body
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
            if (text.isNotBlank()) return ChapterContent.NovelHtml(
                rewriteHtmlToLinkAddress(text, pluginHosts, linkAddressProvider()),
            )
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
            if (text.isNotBlank()) return ChapterContent.NovelHtml(
                rewriteHtmlToLinkAddress(text, pluginHosts, linkAddressProvider()),
            )
        }
        val failure = lastPluginError?.takeIf { it.isNotBlank() } ?: lastHttpFailure
        throw IllegalStateException(
            if (failure != null) {
                KagiriLocale.tr("Source %s chapter failed: %s").format(info.name, failure)
            } else {
                KagiriLocale.tr("Source %s returned no chapter content").format(info.name)
            },
        )
    }
}

internal fun sourceCookieStoreFile(scriptFile: File, sourceId: String): File {
    fun sanitize(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('.', '_').take(80)
    val safeId = sanitize(sourceId).ifBlank { sanitize(scriptFile.nameWithoutExtension) }
        .ifBlank { "source" }
    val parent = scriptFile.absoluteFile.parentFile ?: File(".")
    return File(File(parent, "cookies"), "$safeId.json")
}

internal class PersistentSourceCookieJar(
    private val storeFile: File,
) : CookieJar {

    private val lock = Any()
    private val cookies = mutableListOf<Cookie>()
    private var loaded = false
    private var loadedModifiedAt = 0L

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        synchronized(lock) {
            ensureLoadedLocked()
            val now = System.currentTimeMillis()
            cookies.forEach { incoming ->
                this.cookies.removeAll { existing ->
                    sameIdentity(existing, incoming) || supersededClearance(existing, incoming)
                }
                if (incoming.expiresAt > now) this.cookies += incoming
            }
            pruneLocked(now)
            persistLocked()
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> = synchronized(lock) {
        ensureLoadedLocked()
        if (pruneLocked(System.currentTimeMillis())) persistLocked()
        sorted(cookies.filter { it.matches(url) })
    }

    fun reload() {
        synchronized(lock) {
            cookies.clear()
            loaded = false
            loadedModifiedAt = 0L
            ensureLoadedLocked()
        }
    }

    fun snapshot(url: HttpUrl?): List<Cookie> = synchronized(lock) {
        ensureLoadedLocked()
        if (pruneLocked(System.currentTimeMillis())) persistLocked()
        sorted(if (url == null) cookies.toList() else cookies.filter { it.matches(url) })
    }

    fun value(name: String, url: HttpUrl?): String? = synchronized(lock) {
        ensureLoadedLocked()
        if (pruneLocked(System.currentTimeMillis())) persistLocked()
        sorted(
            cookies.filter { cookie ->
                cookie.name == name && (url == null || cookie.matches(url))
            },
        ).firstOrNull()?.value
    }

    fun set(cookie: Cookie): Boolean = synchronized(lock) {
        ensureLoadedLocked()
        val now = System.currentTimeMillis()
        cookies.removeAll { existing ->
            sameIdentity(existing, cookie) || supersededClearance(existing, cookie)
        }
        if (cookie.expiresAt <= now) {
            pruneLocked(now)
            persistLocked()
            return@synchronized false
        }
        cookies += cookie
        pruneLocked(now)
        persistLocked()
        true
    }

    fun clear(nameOrUrl: String?): Int = synchronized(lock) {
        ensureLoadedLocked()
        val target = nameOrUrl?.trim().orEmpty()
        val before = cookies.size
        when {
            target.isBlank() -> cookies.clear()
            target.contains("://") -> {
                val host = target.toHttpUrlOrNull()?.host
                if (host != null) {
                    cookies.removeAll { cookie ->
                        host == cookie.domain || host.endsWith(".${cookie.domain}")
                    }
                }
            }
            else -> cookies.removeAll { it.name == target }
        }
        val removed = before - cookies.size
        if (removed > 0) persistLocked()
        removed
    }

    private fun supersededClearance(existing: Cookie, incoming: Cookie): Boolean =
        existing.name == "cf_clearance" && incoming.name == "cf_clearance" &&
            (existing.domain == incoming.domain ||
                existing.domain.endsWith(".${incoming.domain}") ||
                incoming.domain.endsWith(".${existing.domain}"))

    private fun sameIdentity(first: Cookie, second: Cookie): Boolean =
        first.name == second.name && first.domain == second.domain &&
            first.path == second.path

    private fun sorted(values: List<Cookie>): List<Cookie> =
        values.sortedWith(
            compareByDescending<Cookie> { it.path.length }
                .thenByDescending { it.hostOnly }
                .thenBy { it.domain }
                .thenBy { it.name },
        )

    private fun pruneLocked(now: Long): Boolean {
        var changed = cookies.removeAll { it.expiresAt <= now }
        if (cookies.size > MAX_COOKIES) {
            val excess = cookies.sortedBy { it.expiresAt }
                .take(cookies.size - MAX_COOKIES)
            cookies.removeAll(excess.toSet())
            changed = true
        }
        return changed
    }

    private fun ensureLoadedLocked() {
        val modifiedAt = if (storeFile.isFile) storeFile.lastModified() else 0L
        if (loaded && modifiedAt == loadedModifiedAt) return
        loaded = true
        loadedModifiedAt = modifiedAt
        val raw = runCatching {
            if (storeFile.isFile) storeFile.readText(Charsets.UTF_8) else ""
        }.getOrDefault("")
        if (raw.isBlank()) return
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return
        val now = System.currentTimeMillis()
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index) ?: continue
            val cookie = runCatching {
                val builder = Cookie.Builder()
                    .name(item.getString("name"))
                    .value(item.optString("value"))
                    .path(item.optString("path", "/").ifBlank { "/" })
                val domain = item.getString("domain")
                if (item.optBoolean("hostOnly", true)) {
                    builder.hostOnlyDomain(domain)
                } else {
                    builder.domain(domain)
                }
                if (item.optBoolean("persistent", false)) {
                    builder.expiresAt(item.optLong("expiresAt", Long.MAX_VALUE))
                }
                if (item.optBoolean("secure", false)) builder.secure()
                if (item.optBoolean("httpOnly", false)) builder.httpOnly()
                builder.build()
            }.getOrNull() ?: continue
            if (cookie.expiresAt <= now) continue
            cookies.removeAll { existing -> sameIdentity(existing, cookie) }
            cookies += cookie
        }
        pruneLocked(now)
    }

    private fun persistLocked() {
        runCatching {
            val array = JSONArray()
            cookies.forEach { cookie ->
                array.put(
                    JSONObject()
                        .put("name", cookie.name)
                        .put("value", cookie.value)
                        .put("domain", cookie.domain)
                        .put("path", cookie.path)
                        .put("expiresAt", cookie.expiresAt)
                        .put("persistent", cookie.persistent)
                        .put("hostOnly", cookie.hostOnly)
                        .put("secure", cookie.secure)
                        .put("httpOnly", cookie.httpOnly),
                )
            }
            val parent = storeFile.absoluteFile.parentFile
            parent?.mkdirs()
            val tempFile = File(parent, "${storeFile.name}.tmp")
            tempFile.writeText(array.toString(), Charsets.UTF_8)
            if (!tempFile.renameTo(storeFile)) {
                storeFile.writeText(array.toString(), Charsets.UTF_8)
                tempFile.delete()
            }
            loadedModifiedAt = if (storeFile.isFile) storeFile.lastModified() else 0L
        }
    }

    private companion object {
        const val MAX_COOKIES = 300
    }
}
