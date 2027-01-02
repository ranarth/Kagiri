package ranarth.kagiri.core

import java.net.URI

/** Normalized book address pasted into Finder > Add by link. */
data class AddByLinkAddress(val url: String, val host: String)

fun normalizeAddByLinkUrl(raw: String): AddByLinkAddress? {
    var value = raw.trim()
    if (value.isEmpty() || value.any { it.isWhitespace() }) return null
    if (!value.contains("://")) value = "https://$value"
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
    if (!host.contains('.') || host.startsWith(".") || host.endsWith(".")) return null
    // A bare site root is not a book address.
    val path = uri.rawPath.orEmpty()
    if (path.isBlank() || path == "/") return null
    val normalized = URI(
        scheme,
        uri.rawUserInfo,
        host,
        uri.port,
        path,
        uri.rawQuery,
        null,
    ).toASCIIString()
    return AddByLinkAddress(normalized, host)
}

private fun bareHost(host: String): String =
    host.lowercase().trim().trimEnd('.').removePrefix("www.")

/**
 * Hosts a plugin declares for itself: BASE/BASES/FALLBACK/ALT/MAIN/API style
 * locals plus a base_url info field. Icon/CDN hosts are not book hosts.
 */
fun pluginHostsFromScript(script: String): Set<String> {
    val hosts = linkedSetOf<String>()
    fun addUrl(url: String) {
        runCatching { URI(url.trim()).host }.getOrNull()
            ?.let { hosts += bareHost(it) }
    }
    val assignment = Regex(
        """(?m)^local\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$""",
    )
    val hostVar = Regex(
        """(?i)^(base|bases|fallback|alt|main|api|api_alt|site|host|domain|mirror|web)$""",
    )
    for (match in assignment.findAll(script)) {
        if (!hostVar.matches(match.groupValues[1])) continue
        Regex("""["'](https?://[^"']+)["']""")
            .findAll(match.groupValues[2])
            .forEach { addUrl(it.groupValues[1]) }
    }
    Regex("""\bbase_?url\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        .findAll(script)
        .forEach { addUrl(it.groupValues[1]) }
    return hosts
}

/** 2 = exact/www match, 1 = subdomain alias match, 0 = no match. */
fun addByLinkHostScore(linkHost: String, pluginHost: String): Int {
    val link = bareHost(linkHost)
    val plugin = bareHost(pluginHost)
    if (link.isBlank() || plugin.isBlank()) return 0
    if (link == plugin) return 2
    if (link.endsWith(".$plugin") || plugin.endsWith(".$link")) return 1
    // Numbered/regional mirrors: 13.voratoon.com vs 14.voratoon.com,
    // lite.wuxiaworld.com vs www.wuxiaworld.com.
    val linkLabels = link.split('.')
    val pluginLabels = plugin.split('.')
    if (linkLabels.size >= 3 && pluginLabels.size >= 3 &&
        linkLabels.drop(1) == pluginLabels.drop(1)
    ) {
        return 1
    }
    return 0
}
