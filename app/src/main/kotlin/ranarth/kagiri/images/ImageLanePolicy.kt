package ranarth.kagiri.images

import java.io.File
import java.net.URI

/**
 * Bounds for the one app-wide image loader. Covers and icons are small and
 * numerous, so they decode as RGB565 and share a modest durable disk cache;
 * reader pages opt out per request and stay full colour.
 */
object KagiriImageBounds {
    const val DISK_DIR_NAME = "image_cache"
    const val DISK_BYTES = 24L * 1024 * 1024
    const val CROSSFADE_MS = 300

    // Heap-relative budgets: the phone that OOM'd reports a 256 MB heap,
    // so caches must scale with Runtime.maxMemory(), never total RAM.
    // At 256 MB: image cache 16 MB, tile cache 24 MB, Vision bitmaps 42 MB.
    fun imageMemoryCacheBytes(maxHeapBytes: Long): Long =
        minOf(16L * 1024 * 1024, maxHeapBytes / 16).coerceAtLeast(4L * 1024 * 1024)

    fun tileCacheBytes(maxHeapBytes: Long): Long =
        minOf(24L * 1024 * 1024, maxHeapBytes / 10).coerceAtLeast(8L * 1024 * 1024)

    fun visionBitmapBytes(maxHeapBytes: Long): Long =
        minOf(48L * 1024 * 1024, maxHeapBytes / 6).coerceAtLeast(16L * 1024 * 1024)

    fun diskDir(filesDir: File): File = File(filesDir, DISK_DIR_NAME)
}

/**
 * Whether a network response may become a permanent disk-cache entry.
 * Error statuses, text bodies (block/challenge pages) and AVIF (not
 * decodable everywhere) must be retried next time, never replayed.
 */
fun imageResponseMayBeCached(statusCode: Int, contentType: String?): Boolean {
    if (statusCode !in 200..299) return false
    val type = contentType?.substringBefore(';')?.trim()?.lowercase()
        ?: return true
    if (type.isEmpty()) return true
    return !type.startsWith("text/") && type != "image/avif"
}

/**
 * Memory-cache size to shrink to for an onTrimMemory level, or null to
 * leave it alone. 0 means clear. Gradual on purpose: backgrounding the app
 * should not force the first screen to re-decode everything on return.
 * Level values are ComponentCallbacks2 constants, inlined so this stays
 * pure and unit-testable.
 */
fun imageMemoryTrimTarget(currentBytes: Long, level: Int): Long? {
    if (currentBytes <= 0L) return null
    return when {
        level >= 80 -> 0L // TRIM_MEMORY_COMPLETE
        level >= 20 -> currentBytes / 2 // UI_HIDDEN and worse
        level >= 15 -> currentBytes / 2 // RUNNING_CRITICAL
        level >= 10 -> currentBytes * 3 / 4 // RUNNING_LOW
        else -> null // RUNNING_MODERATE and below: keep covers warm
    }
}

/** One source's claim on an image host: who it is and what Referer to send. */
data class SourceImageLane(
    val sourceId: String,
    val host: String,
    val referer: String,
)

fun normalizedImageHost(raw: String?): String =
    raw?.trim()?.lowercase()?.trimEnd('.')?.removePrefix("www.").orEmpty()

fun imageHostOf(url: String): String? =
    runCatching { URI(url.trim()).host }.getOrNull()
        ?.let(::normalizedImageHost)
        ?.takeIf { it.isNotEmpty() }

fun imageOriginOf(url: String): String? {
    val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
    val scheme = uri.scheme?.lowercase() ?: return null
    if (scheme != "http" && scheme != "https") return null
    val host = uri.host?.lowercase() ?: return null
    val port = if (uri.port > 0) ":${uri.port}" else ""
    return "$scheme://$host$port/"
}

/**
 * How strongly [laneHost] claims [imageHost]: 3 exact, 2 parent/child
 * domain, 1 sibling mirror (13.example.com vs 14.example.com), 0 none.
 */
fun imageLaneHostScore(imageHost: String, laneHost: String): Int {
    val image = normalizedImageHost(imageHost)
    val lane = normalizedImageHost(laneHost)
    if (image.isEmpty() || lane.isEmpty()) return 0
    if (image == lane) return 3
    if (image.endsWith(".$lane") || lane.endsWith(".$image")) return 2
    val imageLabels = image.split('.')
    val laneLabels = lane.split('.')
    if (imageLabels.size >= 3 && laneLabels.size >= 3 &&
        imageLabels.drop(1) == laneLabels.drop(1)
    ) {
        return 1
    }
    return 0
}

/** Best lane for [imageHost]; runtime-registered lanes win ties. */
fun pickImageLane(
    imageHost: String,
    registered: Collection<SourceImageLane>,
    declared: Collection<SourceImageLane>,
): SourceImageLane? {
    fun best(lanes: Collection<SourceImageLane>): Pair<Int, SourceImageLane>? =
        lanes.map { lane -> imageLaneHostScore(imageHost, lane.host) to lane }
            .filter { it.first > 0 }
            .maxWithOrNull(
                compareBy<Pair<Int, SourceImageLane>> { it.first }
                    .thenBy { it.second.host.length },
            )
    val fromRegistered = best(registered)
    val fromDeclared = best(declared)
    return when {
        fromRegistered == null -> fromDeclared?.second
        fromDeclared == null -> fromRegistered.second
        fromRegistered.first >= fromDeclared.first -> fromRegistered.second
        else -> fromDeclared.second
    }
}

/**
 * Site origins a plugin script declares for itself (BASE-style locals and a
 * base_url field), plus its icon URL. These seed the per-host lanes before
 * any book from the source has been seen.
 */
fun declaredSourceOrigins(script: String): List<String> {
    val origins = linkedSetOf<String>()
    val siteVar = Regex(
        """(?i)^(base|bases|fallback|alt|main|api|api_alt|site|host|domain|mirror|web)$""",
    )
    val assignment = Regex("""(?m)^local\s+([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.+)$""")
    for (match in assignment.findAll(script)) {
        if (!siteVar.matches(match.groupValues[1])) continue
        Regex("""["'](https?://[^"']+)["']""")
            .findAll(match.groupValues[2])
            .forEach { url -> imageOriginOf(url.groupValues[1])?.let(origins::add) }
    }
    Regex("""\bbase_?url\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        .findAll(script)
        .forEach { url -> imageOriginOf(url.groupValues[1])?.let(origins::add) }
    return origins.toList()
}

fun declaredSourceIcon(script: String): String? =
    Regex("""\bicon(?:_url)?\s*=\s*["'](https?://[^"']+)["']""")
        .find(script)?.groupValues?.get(1)

/**
 * Headers for one image request. Anything the caller set explicitly wins;
 * the lane only fills Referer/Cookie gaps, and cookies are only ever sent
 * when a source lane claims the host.
 */
fun selectImageHeaders(
    explicit: Map<String, String>,
    lane: SourceImageLane?,
    cookieHeader: String?,
): Map<String, String> {
    val headers = LinkedHashMap<String, String>()
    explicit.forEach { (name, value) ->
        if (value.isNotBlank()) headers[name] = value
    }
    fun has(name: String): Boolean = headers.keys.any { it.equals(name, ignoreCase = true) }
    if (lane != null && lane.referer.isNotBlank() && !has("Referer")) {
        headers["Referer"] = lane.referer
    }
    if (lane != null && !cookieHeader.isNullOrBlank() && !has("Cookie")) {
        headers["Cookie"] = cookieHeader
    }
    if (!has("Accept")) {
        headers["Accept"] = "image/webp,image/png,image/jpeg,image/svg+xml,image/*;q=0.8,*/*;q=0.5"
    }
    return headers
}

/** Merge cookie name=value pairs; later sources win on the same name. */
fun mergeCookieHeader(vararg headers: String?): String? {
    val pairs = LinkedHashMap<String, String>()
    for (header in headers) {
        header?.split(';')?.forEach { part ->
            val pair = part.trim()
            val name = pair.substringBefore('=').trim()
            if (name.isNotEmpty() && pair.contains('=')) {
                pairs[name] = pair.substringAfter('=').trim()
            }
        }
    }
    if (pairs.isEmpty()) return null
    return pairs.entries.joinToString("; ") { "${it.key}=${it.value}" }
}
