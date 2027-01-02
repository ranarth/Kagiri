package ranarth.kagiri.core

import java.net.URI

/** Current and plugin-default link address for one installed source. */
data class SourceLinkAddress(
    val current: String,
    val default: String,
    val overridden: Boolean,
)

/**
 * A user-entered source address: http/https with a real host. A bare host
 * gains https. Query and fragment are dropped; a path prefix is kept.
 */
fun normalizeSourceLinkAddress(raw: String): String? {
    var value = raw.trim()
    if (value.isEmpty() || value.any { it.isWhitespace() }) return null
    if (!value.contains("://")) value = "https://$value"
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    if (!uri.rawUserInfo.isNullOrBlank()) return null
    val host = uri.host?.lowercase()?.trimEnd('.') ?: return null
    if (host.startsWith(".") || host.endsWith(".")) return null
    if (!host.contains('.') && host != "localhost") return null
    val path = uri.rawPath.orEmpty().trimEnd('/')
    return URI(scheme, null, host, uri.port, path, null, null).toASCIIString()
}

/** First address a plugin declares for itself, or "" when it declares none. */
fun pluginDefaultLinkAddress(script: String): String {
    val assignment = Regex(
        """(?m)^local\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$""",
    )
    val hostVar = Regex(
        """(?i)^(base|main|site|host|domain|web|fallback|alt|mirror)$""",
    )
    val candidates = mutableListOf<String>()
    for (match in assignment.findAll(script)) {
        if (!hostVar.matches(match.groupValues[1])) continue
        Regex("""["'](https?://[^"']+)["']""")
            .findAll(match.groupValues[2])
            .forEach { candidates += it.groupValues[1] }
    }
    Regex("""\bbase_?url\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        .findAll(script)
        .forEach { candidates += it.groupValues[1] }
    Regex("""\bsite_?url\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        .findAll(script)
        .forEach { candidates += it.groupValues[1] }
    // Prefer a non-API address: the site itself, not its JSON endpoint.
    val ordered = candidates.sortedBy { url ->
        val host = runCatching { URI(url).host }.getOrNull().orEmpty()
        if (host.startsWith("api.") || host.contains(".api.")) 1 else 0
    }
    return ordered.firstNotNullOfOrNull { normalizeSourceLinkAddress(it) }.orEmpty()
}

private fun bareLinkHost(host: String): String =
    host.lowercase().trim().trimEnd('.').removePrefix("www.")

/**
 * True when [host] is one of the plugin's own hosts: exact/www, or a
 * numbered/regional mirror of one (13.example.com vs 14.example.com).
 * CDN subdomains deliberately do not match.
 */
fun isPluginLinkHost(host: String, pluginHosts: Set<String>): Boolean {
    val link = bareLinkHost(host)
    if (link.isBlank()) return false
    return pluginHosts.any { declared ->
        val plugin = bareLinkHost(declared)
        if (link == plugin) return@any true
        val linkLabels = link.split('.')
        val pluginLabels = plugin.split('.')
        linkLabels.size >= 3 && pluginLabels.size >= 3 &&
            linkLabels.drop(1) == pluginLabels.drop(1)
    }
}

/**
 * Point [url] at the edited link address when it belongs to the plugin's
 * own hosts. Other hosts (covers on a CDN, trackers) pass through.
 */
fun rewriteUrlToLinkAddress(
    url: String,
    pluginHosts: Set<String>,
    linkAddress: String?,
): String {
    val override = linkAddress?.takeIf { it.isNotBlank() } ?: return url
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return url
    val host = uri.host ?: return url
    if (!isPluginLinkHost(host, pluginHosts)) return url
    val target = runCatching { URI(override) }.getOrNull() ?: return url
    val targetHost = target.host ?: return url
    val prefix = target.rawPath.orEmpty().trimEnd('/')
    val path = uri.rawPath.orEmpty().ifBlank { "/" }
    val mergedPath = when {
        prefix.isEmpty() -> path
        path == prefix || path.startsWith("$prefix/") -> path
        else -> prefix + if (path.startsWith("/")) path else "/$path"
    }
    return runCatching {
        URI(
            target.scheme?.lowercase() ?: "https",
            null,
            targetHost.lowercase(),
            target.port,
            mergedPath,
            uri.rawQuery,
            uri.rawFragment,
        ).toASCIIString()
    }.getOrDefault(url)
}

/** Rewrite src/href addresses inside novel HTML the same way. */
fun rewriteHtmlToLinkAddress(
    html: String,
    pluginHosts: Set<String>,
    linkAddress: String?,
): String {
    if (linkAddress.isNullOrBlank() || html.isBlank()) return html
    return Regex("""(https?://[^\s"'<>]+)""").replace(html) { match ->
        rewriteUrlToLinkAddress(match.value, pluginHosts, linkAddress)
    }
}
