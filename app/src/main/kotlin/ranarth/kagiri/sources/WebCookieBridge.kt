package ranarth.kagiri.sources

import android.content.Context
import android.webkit.CookieManager
import java.io.File
import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private fun webCookieJar(context: Context, sourceId: String): PersistentSourceCookieJar =
    PersistentSourceCookieJar(
        sourceCookieStoreFile(File(context.filesDir, "sources/placeholder.lua"), sourceId),
    )

private val secondLevelSuffixes = setOf(
    "ac.id", "co.id", "go.id", "my.id", "or.id", "sch.id", "web.id",
    "co.uk", "org.uk", "com.au", "net.au", "co.jp", "or.jp", "com.br",
    "co.kr", "com.sg", "com.my", "co.th", "com.ph", "com.vn", "co.nz",
    "com.tw", "com.hk", "com.cn", "co.in", "com.mx", "com.ar", "com.co",
    "co.za", "com.tr", "com.pl", "co.il", "com.eg", "com.ng", "com.pk",
    "com.bd", "com.np", "com.kh", "com.mm", "co.ke", "com.gh", "com.ua",
)

/** Domain a Cloudflare cookie is stored for, so sibling hosts can use it. */
internal fun challengeCookieDomain(host: String): String {
    val labels = host.lowercase().trim('.').split('.').filter { it.isNotBlank() }
    if (labels.size < 3 || labels.all { label -> label.all { it.isDigit() } }) {
        return labels.joinToString(".")
    }
    val lastTwo = labels.takeLast(2).joinToString(".")
    if (labels.size == 3 && lastTwo in secondLevelSuffixes) {
        return labels.joinToString(".")
    }
    return labels.drop(1).joinToString(".")
}

internal fun isChallengeCookie(name: String): Boolean =
    name == "cf_clearance" || name == "__cf_bm" || name.startsWith("cf_chl_")

internal fun seedWebViewCookies(context: Context, sourceId: String?, url: String) {
    if (sourceId.isNullOrBlank()) return
    val httpUrl = url.toHttpUrlOrNull() ?: return
    val manager = CookieManager.getInstance()
    webCookieJar(context, sourceId).snapshot(httpUrl).forEach { cookie ->
        val header = buildString {
            append(cookie.name).append('=').append(cookie.value)
            append("; Domain=").append(cookie.domain)
            append("; Path=").append(cookie.path)
            if (cookie.secure) append("; Secure")
        }
        manager.setCookie(url, header)
    }
    manager.flush()
}

internal fun webViewCookieValue(url: String, name: String): String? {
    val header = runCatching { CookieManager.getInstance().getCookie(url) }
        .getOrNull() ?: return null
    return header.split(';').firstNotNullOfOrNull { part ->
        val pair = part.trim()
        if (pair.substringBefore('=').trim() == name) {
            pair.substringAfter('=', "").trim().takeIf { it.isNotEmpty() }
        } else {
            null
        }
    }
}

/** Copies WebView cookies for [url] into the source jar; returns cf_clearance. */
internal fun harvestWebViewCookies(
    context: Context,
    sourceId: String?,
    url: String?,
): String? {
    if (sourceId.isNullOrBlank() || url.isNullOrBlank()) return null
    val httpUrl = url.toHttpUrlOrNull() ?: return null
    val header = CookieManager.getInstance().getCookie(url) ?: return null
    val jar = webCookieJar(context, sourceId)
    val expiresAt = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000
    var clearance: String? = null
    header.split(';').forEach { part ->
        val pair = part.trim()
        val name = pair.substringBefore('=').trim()
        val value = pair.substringAfter('=', "").trim()
        if (name.isEmpty()) return@forEach
        if (name == "cf_clearance" && value.isNotEmpty()) clearance = value
        val cookie = runCatching {
            Cookie.Builder()
                .name(name)
                .value(value)
                .apply {
                    if (isChallengeCookie(name)) {
                        domain(challengeCookieDomain(httpUrl.host))
                    } else {
                        hostOnlyDomain(httpUrl.host)
                    }
                }
                .path("/")
                .expiresAt(expiresAt)
                .apply { if (httpUrl.isHttps) secure() }
                .build()
        }.getOrNull() ?: return@forEach
        jar.set(cookie)
    }
    CookieManager.getInstance().flush()
    return clearance
}

internal fun exportWebViewCookies(context: Context, sourceId: String?, url: String?) {
    harvestWebViewCookies(context, sourceId, url)
}
