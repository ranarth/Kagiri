package ranarth.kagiri.auth

import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import ranarth.kagiri.ui.KagiriLocale

data class TrackerAuthMetadata(
    val needsClientId: Boolean = false,
    val needsClientSecret: Boolean = false,
    val needsAccessToken: Boolean = false,
    val needsUsernamePassword: Boolean = false,
    val supportsRefresh: Boolean = false,
    val setupHint: String = "",
)

val TrackerId.authMetadata: TrackerAuthMetadata
    get() = when (this) {
        TrackerId.MYANIMELIST -> TrackerAuthMetadata(
            needsClientId = true,
            supportsRefresh = true,
            setupHint = KagiriLocale.tr("Create a MyAnimeList API client with redirect URI %s.").format(redirectUri),
        )
        TrackerId.MANGABAKA -> TrackerAuthMetadata(
            needsClientId = true,
            supportsRefresh = true,
            setupHint = KagiriLocale.tr(
                "Create a MangaBaka Native/Other public application with redirect URI " +
                    "%s. No client secret is used.",
            ).format(redirectUri),
        )
        TrackerId.ANILIST -> TrackerAuthMetadata(
            needsClientId = true,
            setupHint = KagiriLocale.tr("Create an AniList API client with redirect URI %s.").format(redirectUri),
        )
        TrackerId.KITSU -> TrackerAuthMetadata(
            needsUsernamePassword = true,
            supportsRefresh = true,
            setupHint = KagiriLocale.tr(
                "Sign in with your Kitsu username or email and password. " +
                    "Client ID and secret fields are optional and only sent if you fill them in.",
            ),
        )
        TrackerId.MANGAUPDATES -> TrackerAuthMetadata(
            needsUsernamePassword = true,
            setupHint = KagiriLocale.tr("Sign in with your MangaUpdates username and password."),
        )
        TrackerId.SHIKIMORI -> TrackerAuthMetadata(
            needsClientId = true,
            supportsRefresh = true,
            setupHint = KagiriLocale.tr(
                "Create a Shikimori public application with redirect URI %s. " +
                    "No client secret is used.",
            ).format(redirectUri),
        )
        TrackerId.BANGUMI -> TrackerAuthMetadata(
            needsClientId = true,
            needsClientSecret = true,
            needsAccessToken = true,
            supportsRefresh = true,
            setupHint = KagiriLocale.tr(
                "Either paste a Bangumi access token, or create a Bangumi application " +
                    "with redirect URI %s and enter its client ID and secret.",
            ).format(redirectUri),
        )
        TrackerId.HIKKA -> TrackerAuthMetadata(
            needsClientId = true,
            needsClientSecret = true,
            setupHint = KagiriLocale.tr(
                "Create a Hikka application in Settings, Applications with redirect " +
                    "URI %s, then enter its identifier and key.",
            ).format(redirectUri),
        )
        TrackerId.COMICK -> TrackerAuthMetadata(
            needsClientId = true,
            supportsRefresh = true,
            setupHint = KagiriLocale.tr(
                "Register a Comick public/native application with library writes " +
                    "enabled and redirect URI %s. No client secret is used.",
            ).format(redirectUri),
        )
    }

object TrackerSyncModes {
    enum class MarkedRead { ALWAYS, ASK_FIRST, NEVER }

    fun afterReadingEnabled(mode: String): Boolean =
        mode == "after_reading" || mode == "always" || mode == "after_reading_ask_first"

    fun markedRead(mode: String): MarkedRead = when (mode) {
        "always", "marked_read" -> MarkedRead.ALWAYS
        "ask_first", "after_reading_ask_first" -> MarkedRead.ASK_FIRST
        else -> MarkedRead.NEVER
    }

    fun encode(afterReading: Boolean, markedRead: MarkedRead): String = when {
        afterReading && markedRead == MarkedRead.ALWAYS -> "always"
        afterReading && markedRead == MarkedRead.ASK_FIRST -> "after_reading_ask_first"
        afterReading -> "after_reading"
        markedRead == MarkedRead.ALWAYS -> "marked_read"
        markedRead == MarkedRead.ASK_FIRST -> "ask_first"
        else -> "never"
    }

    fun allows(mode: String, trigger: String): Boolean = when (trigger) {
        "after_reading" -> afterReadingEnabled(mode)
        "marked_read" -> markedRead(mode) == MarkedRead.ALWAYS
        else -> mode == "always"
    }
}

object TrackerStatusMaps {
    fun mangaBaka(status: TrackerListStatus): String = when (status) {
        TrackerListStatus.READING -> "reading"
        TrackerListStatus.COMPLETED -> "completed"
        TrackerListStatus.ON_HOLD -> "on_hold"
        TrackerListStatus.DROPPED -> "dropped"
        TrackerListStatus.PLAN_TO_READ -> "plan_to_read"
    }

    fun kitsu(status: TrackerListStatus): String = when (status) {
        TrackerListStatus.READING -> "current"
        TrackerListStatus.COMPLETED -> "completed"
        TrackerListStatus.ON_HOLD -> "on_hold"
        TrackerListStatus.DROPPED -> "dropped"
        TrackerListStatus.PLAN_TO_READ -> "planned"
    }

    fun shikimori(status: TrackerListStatus): String = when (status) {
        TrackerListStatus.READING -> "watching"
        TrackerListStatus.COMPLETED -> "completed"
        TrackerListStatus.ON_HOLD -> "on_hold"
        TrackerListStatus.DROPPED -> "dropped"
        TrackerListStatus.PLAN_TO_READ -> "planned"
    }

    fun bangumi(status: TrackerListStatus): Int = when (status) {
        TrackerListStatus.PLAN_TO_READ -> 1
        TrackerListStatus.COMPLETED -> 2
        TrackerListStatus.READING -> 3
        TrackerListStatus.ON_HOLD -> 4
        TrackerListStatus.DROPPED -> 5
    }

    fun hikka(status: TrackerListStatus): String = when (status) {
        TrackerListStatus.READING -> "reading"
        TrackerListStatus.COMPLETED -> "completed"
        TrackerListStatus.ON_HOLD -> "on_hold"
        TrackerListStatus.DROPPED -> "dropped"
        TrackerListStatus.PLAN_TO_READ -> "planned"
    }

    fun comick(status: TrackerListStatus): Int = when (status) {
        TrackerListStatus.READING -> 1
        TrackerListStatus.COMPLETED -> 2
        TrackerListStatus.ON_HOLD -> 3
        TrackerListStatus.DROPPED -> 4
        TrackerListStatus.PLAN_TO_READ -> 5
    }
}

object TrackerUrls {
    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    fun mangaBakaSearch(query: String): String =
        "https://api.mangabaka.org/v2/series/search?q=${encode(query)}&limit=10"

    fun kitsuSearch(query: String): String =
        "https://kitsu.io/api/edge/manga?filter[text]=${encode(query)}&page[limit]=10"

    fun shikimoriSearch(query: String): String =
        "https://shiki-mori.com/api/mangas?search=${encode(query)}&limit=10&order=ranked"

    fun comickSearch(query: String): String =
        "https://api.comick.dev/integrations/v1/titles?q=${encode(query)}&media_type=manga&limit=10"
}

object TrackerPayloads {
    fun mangaBakaBatch(update: TrackerProgressUpdate): String {
        val entry = JSONObject().put("series_id", update.remoteId)
        update.status?.let { entry.put("state", TrackerStatusMaps.mangaBaka(it)) }
        update.chaptersRead?.let { entry.put("progress_chapter", it.coerceAtLeast(0)) }
        update.score?.let { entry.put("rating", Math.round(it * 10).toInt().coerceIn(0, 100)) }
        return JSONArray().put(entry).toString()
    }

    fun mangaBakaBulkDelete(remoteId: Long): String = JSONObject()
        .put("target", JSONObject().put("series_ids", JSONArray().put(remoteId)))
        .put("change", JSONObject().put("action", "delete"))
        .toString()

    fun kitsuAttributes(update: TrackerProgressUpdate): JSONObject {
        val attributes = JSONObject()
        update.status?.let { attributes.put("status", TrackerStatusMaps.kitsu(it)) }
        update.chaptersRead?.let { attributes.put("progress", it.coerceAtLeast(0)) }
        update.score?.let {
            if (it > 0.0) {
                attributes.put("ratingTwenty", Math.round(it * 2).toInt().coerceIn(2, 20))
            } else {
                attributes.put("ratingTwenty", JSONObject.NULL)
            }
        }
        return attributes
    }

    fun kitsuCreate(update: TrackerProgressUpdate, userId: String): String {
        val relationships = JSONObject()
            .put(
                "user",
                JSONObject().put(
                    "data",
                    JSONObject().put("type", "users").put("id", userId),
                ),
            )
            .put(
                "media",
                JSONObject().put(
                    "data",
                    JSONObject().put("type", "manga").put("id", update.effectiveRemoteIdText),
                ),
            )
        return JSONObject()
            .put(
                "data",
                JSONObject()
                    .put("type", "libraryEntries")
                    .put("attributes", kitsuAttributes(update))
                    .put("relationships", relationships),
            )
            .toString()
    }

    fun kitsuUpdate(update: TrackerProgressUpdate, entryId: String): String = JSONObject()
        .put(
            "data",
            JSONObject()
                .put("type", "libraryEntries")
                .put("id", entryId)
                .put("attributes", kitsuAttributes(update)),
        )
        .toString()

    fun shikimoriUserRate(update: TrackerProgressUpdate, userId: String?): String {
        val rate = JSONObject()
        userId?.takeIf { it.isNotBlank() }?.let { rate.put("user_id", it.toLongOrNull() ?: it) }
        if (userId != null) {
            rate.put("target_id", update.remoteId)
            rate.put("target_type", "Manga")
        }
        update.status?.let { rate.put("status", TrackerStatusMaps.shikimori(it)) }
        update.chaptersRead?.let { rate.put("chapters", it.coerceAtLeast(0)) }
        update.score?.let { rate.put("score", Math.round(it).toInt().coerceIn(0, 10)) }
        return JSONObject().put("user_rate", rate).toString()
    }

    fun bangumiCollection(update: TrackerProgressUpdate, includeType: Boolean): String {
        val body = JSONObject()
        if (includeType) {
            val status = update.status
                ?: if ((update.chaptersRead ?: 0) > 0) {
                    TrackerListStatus.READING
                } else {
                    TrackerListStatus.PLAN_TO_READ
                }
            body.put("type", TrackerStatusMaps.bangumi(status))
        }
        update.chaptersRead?.let { body.put("ep_status", it.coerceAtLeast(0)) }
        update.score?.let { body.put("rate", Math.round(it).toInt().coerceIn(0, 10)) }
        return body.toString()
    }

    fun bangumiSearch(query: String): String = JSONObject()
        .put("keyword", query)
        .put("sort", "match")
        .put("filter", JSONObject().put("type", JSONArray().put(1)))
        .toString()

    fun hikkaRead(
        update: TrackerProgressUpdate,
        existingChapters: Int?,
        existingScore: Int?,
    ): String {
        val status = update.status
            ?: if ((update.chaptersRead ?: existingChapters ?: 0) > 0) {
                TrackerListStatus.READING
            } else {
                TrackerListStatus.PLAN_TO_READ
            }
        return JSONObject()
            .put("status", TrackerStatusMaps.hikka(status))
            .put("chapters", (update.chaptersRead ?: existingChapters ?: 0).coerceAtLeast(0))
            .put(
                "score",
                update.score?.let { Math.round(it).toInt().coerceIn(0, 10) }
                    ?: existingScore ?: 0,
            )
            .toString()
    }

    fun hikkaSearch(query: String): String =
        JSONObject().put("query", query).toString()

    fun comickLibrary(update: TrackerProgressUpdate): String {
        val body = JSONObject()
        val status = update.status
            ?: if ((update.chaptersRead ?: 0) > 0) {
                TrackerListStatus.READING
            } else {
                TrackerListStatus.PLAN_TO_READ
            }
        body.put("status", TrackerStatusMaps.comick(status))
        update.chaptersRead?.let {
            body.put("progress", JSONObject().put("number", it.coerceAtLeast(0).toString()))
        }
        update.score?.let {
            if (it > 0.0) {
                body.put("rating", Math.round(it).toInt().coerceIn(1, 10))
            } else {
                body.put("rating", JSONObject.NULL)
            }
        }
        return body.toString()
    }
}

object TrackerParsers {
    private fun JSONObject.text(vararg keys: String): String =
        keys.firstNotNullOfOrNull { key ->
            optString(key).takeIf { it.isNotBlank() && it != "null" }
        } ?: ""

    private fun subtitle(vararg parts: String?): String =
        parts.filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")

    fun parseMangaBakaSearch(body: String): List<TrackerSearchResult> {
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id", 0L)
            if (id <= 0L) return@mapNotNull null
            var title = item.text("title", "name")
            val titles = item.optJSONArray("titles")
            if (titles != null) {
                var fallback = ""
                for (i in 0 until titles.length()) {
                    val entry = titles.optJSONObject(i) ?: continue
                    val value = entry.text("title", "name")
                    if (value.isBlank()) continue
                    val language = entry.text("language", "lang", "locale")
                    if (fallback.isBlank()) fallback = value
                    if (language == "en" && entry.optBoolean("is_primary", false)) {
                        title = value
                        break
                    }
                    if (language == "en" && title.isBlank()) title = value
                }
                if (title.isBlank()) title = fallback
            }
            if (title.isBlank()) return@mapNotNull null
            val cover = item.text("cover_url", "image_url")
                .ifBlank {
                    item.optJSONObject("cover")?.text("url", "medium", "small", "original")
                        ?: item.optJSONObject("image")?.text("url", "medium", "small", "original")
                        ?: ""
                }
            val rating = item.optDouble("rating", 0.0).takeIf { it > 0.0 }
                ?: item.optJSONObject("rating")?.optDouble("average", 0.0)?.takeIf { it > 0.0 }
            TrackerSearchResult(
                tracker = TrackerId.MANGABAKA,
                remoteId = id,
                remoteIdText = id.toString(),
                title = title,
                subtitle = subtitle(
                    item.text("type", "media_type").replace('_', ' ').takeIf { it.isNotBlank() },
                    item.text("status", "publishing_status").replace('_', ' ')
                        .takeIf { it.isNotBlank() },
                    item.optInt("total_chapters", item.optInt("chapters", 0))
                        .takeIf { it > 0 }?.let { KagiriLocale.tr("%s chapters").format(it) },
                    rating?.let { "★ ${"%.2f".format(if (it > 10.0) it / 10.0 else it)}" },
                ),
                coverUrl = cover.takeIf { it.isNotBlank() },
            )
        }
    }

    fun parseKitsuSearch(body: String): List<TrackerSearchResult> {
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val idText = item.text("id")
            val attributes = item.optJSONObject("attributes") ?: return@mapNotNull null
            val titles = attributes.optJSONObject("titles")
            val title = attributes.text("canonicalTitle")
                .ifBlank { titles?.text("en", "en_jp", "ja_jp") ?: "" }
            if (idText.isBlank() || title.isBlank()) return@mapNotNull null
            val rating = attributes.text("averageRating").toDoubleOrNull()
            TrackerSearchResult(
                tracker = TrackerId.KITSU,
                remoteId = idText.toLongOrNull() ?: 0L,
                remoteIdText = idText,
                title = title,
                subtitle = subtitle(
                    attributes.text("subtype").takeIf { it.isNotBlank() },
                    attributes.text("status").takeIf { it.isNotBlank() },
                    attributes.optInt("chapterCount", 0).takeIf { it > 0 }
                        ?.let { KagiriLocale.tr("%s chapters").format(it) },
                    rating?.takeIf { it > 0.0 }?.let { "★ ${"%.2f".format(it / 10.0)}" },
                ),
                coverUrl = attributes.optJSONObject("posterImage")
                    ?.text("small", "medium", "original")?.takeIf { it.isNotBlank() },
            )
        }
    }

    fun parseShikimoriSearch(body: String): List<TrackerSearchResult> {
        val data = JSONArray(body)
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id", 0L)
            val title = item.text("name", "russian", "english")
            if (id <= 0L || title.isBlank()) return@mapNotNull null
            val image = item.optJSONObject("image")?.text("preview", "original") ?: ""
            val cover = when {
                image.isBlank() -> null
                image.startsWith("http") -> image
                else -> "https://shiki-mori.com$image"
            }
            val score = item.text("score").toDoubleOrNull()
            TrackerSearchResult(
                tracker = TrackerId.SHIKIMORI,
                remoteId = id,
                remoteIdText = id.toString(),
                title = title,
                subtitle = subtitle(
                    item.text("kind").replace('_', ' ').takeIf { it.isNotBlank() },
                    item.text("status").takeIf { it.isNotBlank() },
                    item.optInt("chapters", 0).takeIf { it > 0 }?.let { KagiriLocale.tr("%s chapters").format(it) },
                    score?.takeIf { it > 0.0 }?.let { "★ ${"%.2f".format(it)}" },
                ),
                coverUrl = cover,
            )
        }
    }

    fun parseBangumiSearch(body: String): List<TrackerSearchResult> {
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val id = item.optLong("id", 0L)
            val title = item.text("name_cn", "name")
            if (id <= 0L || title.isBlank()) return@mapNotNull null
            val score = item.optJSONObject("rating")?.optDouble("score", 0.0)
                ?.takeIf { it > 0.0 }
            TrackerSearchResult(
                tracker = TrackerId.BANGUMI,
                remoteId = id,
                remoteIdText = id.toString(),
                title = title,
                subtitle = subtitle(
                    item.text("date", "air_date").takeIf { it.isNotBlank() },
                    item.optInt("volumes", 0).takeIf { it > 0 }?.let { KagiriLocale.tr("%s volumes").format(it) },
                    item.optInt("eps", 0).takeIf { it > 0 }?.let { KagiriLocale.tr("%s chapters").format(it) },
                    score?.let { "★ ${"%.2f".format(it)}" },
                ),
                coverUrl = item.optJSONObject("images")
                    ?.text("medium", "small", "common", "large")?.takeIf { it.isNotBlank() },
            )
        }
    }

    fun parseHikkaSearch(body: String): List<TrackerSearchResult> {
        val data = JSONObject(body).optJSONArray("list") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val slug = item.text("slug")
            val title = item.text("title_en", "title_ua", "title_original", "title_native")
            if (slug.isBlank() || title.isBlank()) return@mapNotNull null
            val score = item.optDouble("score", 0.0).takeIf { it > 0.0 }
            TrackerSearchResult(
                tracker = TrackerId.HIKKA,
                remoteId = 0L,
                remoteIdText = slug,
                title = title,
                subtitle = subtitle(
                    item.text("media_type").replace('_', ' ').takeIf { it.isNotBlank() },
                    item.text("status").takeIf { it.isNotBlank() },
                    item.optInt("chapters", 0).takeIf { it > 0 }?.let { KagiriLocale.tr("%s chapters").format(it) },
                    score?.let { "★ ${"%.2f".format(it)}" },
                ),
                coverUrl = item.text("image").takeIf { it.isNotBlank() },
            )
        }
    }

    fun parseComickSearch(body: String): List<TrackerSearchResult> {
        val data = JSONObject(body).optJSONArray("data") ?: JSONArray()
        return (0 until data.length()).mapNotNull { index ->
            val item = data.optJSONObject(index) ?: return@mapNotNull null
            val hid = item.text("hid")
            var title = item.text("title")
            val titles = item.optJSONArray("titles")
            if (titles != null) {
                for (i in 0 until titles.length()) {
                    val entry = titles.optJSONObject(i) ?: continue
                    if (entry.optBoolean("is_default", false)) {
                        entry.text("title").takeIf { it.isNotBlank() }?.let { title = it }
                        break
                    }
                }
            }
            if (hid.isBlank() || title.isBlank()) return@mapNotNull null
            val rating = item.optDouble("bayesian_rating", 0.0).takeIf { it > 0.0 }
            TrackerSearchResult(
                tracker = TrackerId.COMICK,
                remoteId = 0L,
                remoteIdText = hid,
                title = title,
                subtitle = subtitle(
                    item.text("country").uppercase().takeIf { it.isNotBlank() },
                    item.optInt("year", 0).takeIf { it > 0 }?.toString(),
                    item.text("last_released_number").takeIf { it.isNotBlank() }
                        ?.let { KagiriLocale.tr("ch. %s").format(it) },
                    rating?.let { "★ ${"%.2f".format(it)}" },
                ),
                coverUrl = item.text("cover_url").takeIf { it.isNotBlank() },
            )
        }
    }
}
