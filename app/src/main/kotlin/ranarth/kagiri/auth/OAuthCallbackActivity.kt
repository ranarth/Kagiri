package ranarth.kagiri.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.net.URLEncoder
import java.security.SecureRandom
import kotlin.concurrent.thread

enum class TrackerAuthKind {
    OAUTH_PKCE,
    OAUTH_IMPLICIT,
    CREDENTIALS,
    UNSUPPORTED,
}

enum class TrackerId(
    val slug: String,
    val badge: String,
    val displayName: String,
    val authKind: TrackerAuthKind,
) {
    MYANIMELIST("myanimelist", "MAL", "MyAnimeList", TrackerAuthKind.OAUTH_PKCE),
    MANGABAKA("mangabaka", "MB", "MangaBaka", TrackerAuthKind.UNSUPPORTED),
    ANILIST("anilist", "AL", "AniList", TrackerAuthKind.OAUTH_IMPLICIT),
    KITSU("kitsu", "K", "Kitsu", TrackerAuthKind.UNSUPPORTED),
    MANGAUPDATES("mangaupdates", "MU", "MangaUpdates", TrackerAuthKind.CREDENTIALS),
    SHIKIMORI("shikimori", "SH", "Shikimori", TrackerAuthKind.UNSUPPORTED),
    BANGUMI("bangumi", "BGM", "Bangumi", TrackerAuthKind.UNSUPPORTED),
    HIKKA("hikka", "HK", "Hikka", TrackerAuthKind.UNSUPPORTED),
    COMICK("comick", "CK", "Comick", TrackerAuthKind.UNSUPPORTED),
    ;

    val redirectUri: String get() = "kagiri://auth/$slug"

    companion object {
        fun fromSlug(slug: String?): TrackerId? = entries.firstOrNull { it.slug == slug }
    }
}

data class TrackerSession(
    val tracker: TrackerId,
    val accessToken: String,
    val refreshToken: String = "",
    val expiresAtEpochMs: Long = 0L,
    val username: String = "",
) {
    val isExpired: Boolean
        get() = expiresAtEpochMs > 0L && System.currentTimeMillis() >= expiresAtEpochMs
}

class TrackerAuthStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("kagiri_tracker_auth", Context.MODE_PRIVATE)

    fun userClientId(tracker: TrackerId): String =
        prefs.getString("${tracker.slug}_client_id", "") ?: ""

    fun setUserClientId(tracker: TrackerId, clientId: String) {
        prefs.edit().putString("${tracker.slug}_client_id", clientId.trim()).apply()
    }

    fun session(tracker: TrackerId): TrackerSession? {
        val token = prefs.getString("${tracker.slug}_access_token", "") ?: ""
        if (token.isBlank()) return null
        return TrackerSession(
            tracker = tracker,
            accessToken = token,
            refreshToken = prefs.getString("${tracker.slug}_refresh_token", "") ?: "",
            expiresAtEpochMs = prefs.getLong("${tracker.slug}_expires_at", 0L),
            username = prefs.getString("${tracker.slug}_username", "") ?: "",
        )
    }

    fun saveSession(session: TrackerSession) {
        val slug = session.tracker.slug
        prefs.edit()
            .putString("${slug}_access_token", session.accessToken)
            .putString("${slug}_refresh_token", session.refreshToken)
            .putLong("${slug}_expires_at", session.expiresAtEpochMs)
            .putString("${slug}_username", session.username)
            .apply()
    }

    fun clearSession(tracker: TrackerId) {
        val slug = tracker.slug
        prefs.edit()
            .remove("${slug}_access_token")
            .remove("${slug}_refresh_token")
            .remove("${slug}_expires_at")
            .remove("${slug}_username")
            .remove("${slug}_pending_state")
            .remove("${slug}_pending_verifier")
            .apply()
    }

    fun savePending(tracker: TrackerId, state: String, codeVerifier: String) {
        prefs.edit()
            .putString("${tracker.slug}_pending_state", state)
            .putString("${tracker.slug}_pending_verifier", codeVerifier)
            .apply()
    }

    fun pendingState(tracker: TrackerId): String =
        prefs.getString("${tracker.slug}_pending_state", "") ?: ""

    fun pendingVerifier(tracker: TrackerId): String =
        prefs.getString("${tracker.slug}_pending_verifier", "") ?: ""

    fun clearPending(tracker: TrackerId) {
        prefs.edit()
            .remove("${tracker.slug}_pending_state")
            .remove("${tracker.slug}_pending_verifier")
            .apply()
    }

    var lastAuthMessage: String
        get() = prefs.getString("last_auth_message", "") ?: ""
        set(value) = prefs.edit().putString("last_auth_message", value).apply()
}

object TrackerPkce {
    private val random = SecureRandom()

    fun newState(): String = randomToken(24)

    fun newCodeVerifier(): String = randomToken(64)

    fun s256Challenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun randomToken(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        random.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}

sealed interface TrackerCallback {
    data class AuthorizationCode(val tracker: TrackerId, val code: String, val state: String) : TrackerCallback
    data class ImplicitToken(val tracker: TrackerId, val accessToken: String, val expiresInSeconds: Long) : TrackerCallback
    data class Failure(val tracker: TrackerId?, val message: String) : TrackerCallback
}

object TrackerOAuth {
    fun buildAuthorizeUrl(store: TrackerAuthStore, tracker: TrackerId): Result<String> {
        val clientId = store.userClientId(tracker)
        if (clientId.isBlank()) {
            return Result.failure(
                IllegalStateException("Add your own ${tracker.displayName} client ID first. Kagiri does not bundle one."),
            )
        }
        val state = TrackerPkce.newState()
        return when (tracker) {
            TrackerId.MYANIMELIST -> {
                val verifier = TrackerPkce.newCodeVerifier()
                store.savePending(tracker, state, verifier)
                val url = Uri.parse("https://myanimelist.net/v1/oauth2/authorize").buildUpon()
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("redirect_uri", tracker.redirectUri)
                    .appendQueryParameter("code_challenge", verifier)
                    .appendQueryParameter("code_challenge_method", "plain")
                    .appendQueryParameter("state", state)
                    .build()
                Result.success(url.toString())
            }
            TrackerId.ANILIST -> {
                store.savePending(tracker, state, "")
                val url = Uri.parse("https://anilist.co/api/v2/oauth/authorize").buildUpon()
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("redirect_uri", tracker.redirectUri)
                    .appendQueryParameter("response_type", "token")
                    .build()
                Result.success(url.toString())
            }
            else -> Result.failure(
                IllegalStateException("${tracker.displayName} login is not implemented yet."),
            )
        }
    }

    fun parseCallback(uri: Uri?): TrackerCallback {
        if (uri == null || uri.scheme != "kagiri" || uri.host != "auth") {
            return TrackerCallback.Failure(null, "Unrecognized tracker callback.")
        }
        val tracker = TrackerId.fromSlug(uri.pathSegments.firstOrNull())
            ?: return TrackerCallback.Failure(null, "Unknown tracker in callback.")
        val error = uri.getQueryParameter("error")
            ?: fragmentParams(uri)["error"]
        if (!error.isNullOrBlank()) {
            return TrackerCallback.Failure(tracker, "${tracker.displayName} login failed: $error")
        }
        val fragment = fragmentParams(uri)
        val implicitToken = fragment["access_token"]
        if (!implicitToken.isNullOrBlank()) {
            return TrackerCallback.ImplicitToken(
                tracker = tracker,
                accessToken = implicitToken,
                expiresInSeconds = fragment["expires_in"]?.toLongOrNull() ?: 0L,
            )
        }
        val code = uri.getQueryParameter("code")
        if (!code.isNullOrBlank()) {
            return TrackerCallback.AuthorizationCode(
                tracker = tracker,
                code = code,
                state = uri.getQueryParameter("state") ?: "",
            )
        }
        return TrackerCallback.Failure(tracker, "${tracker.displayName} callback carried no code or token.")
    }

    private fun fragmentParams(uri: Uri): Map<String, String> {
        val fragment = uri.fragment ?: return emptyMap()
        return fragment.split('&').mapNotNull { pair ->
            val parts = pair.split('=', limit = 2)
            if (parts.size == 2) Uri.decode(parts[0]) to Uri.decode(parts[1]) else null
        }.toMap()
    }
}

class TrackerAuthClient(
    private val store: TrackerAuthStore,
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    fun handleCallbackBlocking(uri: Uri?): Result<TrackerSession> {
        return when (val callback = TrackerOAuth.parseCallback(uri)) {
            is TrackerCallback.Failure -> Result.failure(IOException(callback.message))
            is TrackerCallback.ImplicitToken -> {
                store.clearPending(callback.tracker)
                val session = TrackerSession(
                    tracker = callback.tracker,
                    accessToken = callback.accessToken,
                    expiresAtEpochMs = if (callback.expiresInSeconds > 0) {
                        System.currentTimeMillis() + callback.expiresInSeconds * 1000L
                    } else {
                        0L
                    },
                )
                val named = session.copy(username = fetchUsernameBlocking(session))
                store.saveSession(named)
                Result.success(named)
            }
            is TrackerCallback.AuthorizationCode -> exchangeCodeBlocking(callback)
        }
    }

    private fun exchangeCodeBlocking(callback: TrackerCallback.AuthorizationCode): Result<TrackerSession> {
        val tracker = callback.tracker
        if (tracker != TrackerId.MYANIMELIST) {
            return Result.failure(IOException("${tracker.displayName} code exchange is not implemented yet."))
        }
        val expectedState = store.pendingState(tracker)
        if (expectedState.isNotBlank() && expectedState != callback.state) {
            store.clearPending(tracker)
            return Result.failure(IOException("MyAnimeList login state mismatch. Try logging in again."))
        }
        val clientId = store.userClientId(tracker)
        val verifier = store.pendingVerifier(tracker)
        if (clientId.isBlank() || verifier.isBlank()) {
            store.clearPending(tracker)
            return Result.failure(IOException("MyAnimeList login session expired. Try logging in again."))
        }
        val body = FormBody.Builder()
            .add("client_id", clientId)
            .add("grant_type", "authorization_code")
            .add("code", callback.code)
            .add("code_verifier", verifier)
            .add("redirect_uri", tracker.redirectUri)
            .build()
        val result = postFormForSession("https://myanimelist.net/v1/oauth2/token", body, tracker)
        store.clearPending(tracker)
        return result.map { session ->
            val named = session.copy(username = fetchUsernameBlocking(session))
            store.saveSession(named)
            named
        }
    }

    fun refreshBlocking(tracker: TrackerId): Result<TrackerSession> {
        val session = store.session(tracker)
            ?: return Result.failure(IOException("Not connected to ${tracker.displayName}."))
        if (tracker != TrackerId.MYANIMELIST || session.refreshToken.isBlank()) {
            return Result.failure(IOException("${tracker.displayName} token refresh is not available. Log in again."))
        }
        val body = FormBody.Builder()
            .add("client_id", store.userClientId(tracker))
            .add("grant_type", "refresh_token")
            .add("refresh_token", session.refreshToken)
            .build()
        return postFormForSession("https://myanimelist.net/v1/oauth2/token", body, tracker)
            .map { refreshed ->
                val named = refreshed.copy(username = session.username.ifBlank { fetchUsernameBlocking(refreshed) })
                store.saveSession(named)
                named
            }
    }

    fun loginMangaUpdatesBlocking(username: String, password: String): Result<TrackerSession> {
        if (username.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter your MangaUpdates username and password."))
        }
        val payload = JSONObject()
            .put("username", username.trim())
            .put("password", password)
        val request = Request.Builder()
            .url("https://api.mangaupdates.com/v1/account/login")
            .put(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("MangaUpdates login failed: HTTP ${response.code}")
                }
                val root = JSONObject(text)
                val token = root.optJSONObject("context")?.optString("session_token").orEmpty()
                    .ifBlank { root.optString("session_token") }
                if (token.isBlank()) throw IOException("MangaUpdates login returned no session token.")
                val session = TrackerSession(
                    tracker = TrackerId.MANGAUPDATES,
                    accessToken = token,
                    username = username.trim(),
                )
                store.saveSession(session)
                session
            }
        }
    }

    fun fetchUsernameBlocking(session: TrackerSession): String {
        val request = when (session.tracker) {
            TrackerId.MYANIMELIST -> Request.Builder()
                .url("https://api.myanimelist.net/v2/users/@me?fields=name")
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
                .build()
            TrackerId.ANILIST -> Request.Builder()
                .url("https://graphql.anilist.co")
                .header("Authorization", "Bearer ${session.accessToken}")
                .post(
                    JSONObject().put("query", "query { Viewer { name } }")
                        .toString().toRequestBody(JSON_MEDIA_TYPE),
                )
                .build()
            else -> return session.username
        }
        return runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use ""
                val root = JSONObject(response.body?.string().orEmpty())
                when (session.tracker) {
                    TrackerId.MYANIMELIST -> root.optString("name")
                    TrackerId.ANILIST -> root.optJSONObject("data")
                        ?.optJSONObject("Viewer")?.optString("name").orEmpty()
                    else -> ""
                }
            }
        }.getOrDefault("")
    }

    private fun postFormForSession(url: String, body: FormBody, tracker: TrackerId): Result<TrackerSession> =
        runCatching {
            val request = Request.Builder().url(url).post(body).build()
            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("${tracker.displayName} token request failed: HTTP ${response.code}")
                }
                val root = JSONObject(text)
                val accessToken = root.optString("access_token")
                if (accessToken.isBlank()) {
                    throw IOException("${tracker.displayName} token response had no access token.")
                }
                val expiresIn = root.optLong("expires_in", 0L)
                TrackerSession(
                    tracker = tracker,
                    accessToken = accessToken,
                    refreshToken = root.optString("refresh_token"),
                    expiresAtEpochMs = if (expiresIn > 0) System.currentTimeMillis() + expiresIn * 1000L else 0L,
                )
            }
        }

    companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}

enum class TrackerListStatus(
    val malValue: String,
    val anilistValue: String,
    val label: String,
    val mangaUpdatesListId: Int,
) {
    READING("reading", "CURRENT", "Reading", 0),
    COMPLETED("completed", "COMPLETED", "Completed", 2),
    ON_HOLD("on_hold", "PAUSED", "On hold", 4),
    DROPPED("dropped", "DROPPED", "Dropped", 3),
    PLAN_TO_READ("plan_to_read", "PLANNING", "Plan to read", 1),
    ;

    companion object {
        fun fromName(name: String?): TrackerListStatus? =
            entries.firstOrNull { it.name == name }
    }
}

data class TrackerSearchResult(
    val tracker: TrackerId,
    val remoteId: Long,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
)

val TrackerId.supportsLinking: Boolean
    get() = this == TrackerId.MYANIMELIST ||
        this == TrackerId.ANILIST ||
        this == TrackerId.MANGAUPDATES

data class TrackerProgressUpdate(
    val tracker: TrackerId,
    val remoteId: Long,
    val chaptersRead: Int? = null,
    val status: TrackerListStatus? = null,
    val score: Double? = null,
)

class TrackerSyncClient(
    private val store: TrackerAuthStore,
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    fun pushProgressBlocking(update: TrackerProgressUpdate): Result<Unit> =
        withSession(update.tracker) { session -> pushWithSession(update, session) }

    fun searchBlocking(tracker: TrackerId, query: String): Result<List<TrackerSearchResult>> {
        if (!tracker.supportsLinking) {
            return Result.failure(
                IOException("${tracker.displayName} linking is not implemented yet."),
            )
        }
        if (query.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter a title to search."))
        }
        return withSession(tracker) { session ->
            when (tracker) {
                TrackerId.MYANIMELIST -> searchMyAnimeList(query.trim(), session)
                TrackerId.ANILIST -> searchAniList(query.trim(), session)
                TrackerId.MANGAUPDATES -> searchMangaUpdates(query.trim(), session)
                else -> Result.failure(
                    IOException("${tracker.displayName} linking is not implemented yet."),
                )
            }
        }
    }

    fun removeRemoteBlocking(tracker: TrackerId, remoteId: Long): Result<Unit> {
        if (!tracker.supportsLinking) {
            return Result.failure(
                IOException("${tracker.displayName} linking is not implemented yet."),
            )
        }
        return withSession(tracker) { session ->
            when (tracker) {
                TrackerId.MYANIMELIST -> removeMyAnimeList(remoteId, session)
                TrackerId.ANILIST -> removeAniList(remoteId, session)
                TrackerId.MANGAUPDATES -> removeMangaUpdates(remoteId, session)
                else -> Result.failure(
                    IOException("${tracker.displayName} linking is not implemented yet."),
                )
            }
        }
    }

    private fun <T> withSession(
        tracker: TrackerId,
        block: (TrackerSession) -> Result<T>,
    ): Result<T> {
        val session = store.session(tracker)
            ?: return Result.failure(IOException("Not connected to ${tracker.displayName}."))
        if (session.isExpired) {
            val refreshed = TrackerAuthClient(store, httpClient).refreshBlocking(tracker)
            if (refreshed.isFailure) {
                return Result.failure(
                    IOException("${tracker.displayName} session expired. Log in again."),
                )
            }
            return block(refreshed.getOrThrow())
        }
        return block(session)
    }

    private fun pushWithSession(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        when (update.tracker) {
            TrackerId.MYANIMELIST -> pushMyAnimeList(update, session)
            TrackerId.ANILIST -> pushAniList(update, session)
            TrackerId.MANGAUPDATES -> pushMangaUpdates(update, session)
            else -> Result.failure(
                IOException("${update.tracker.displayName} progress sync is not implemented yet."),
            )
        }

    private fun pushMyAnimeList(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val form = FormBody.Builder()
            update.chaptersRead?.let { form.add("num_chapters_read", it.coerceAtLeast(0).toString()) }
            update.status?.let { form.add("status", it.malValue) }
            update.score?.let { form.add("score", Math.round(it).toInt().coerceIn(0, 10).toString()) }
            val request = Request.Builder()
                .url("https://api.myanimelist.net/v2/manga/${update.remoteId}/my_list_status")
                .header("Authorization", "Bearer ${session.accessToken}")
                .patch(form.build())
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("MyAnimeList sync failed: HTTP ${response.code}")
                }
            }
        }

    private fun pushAniList(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val variables = JSONObject().put("mediaId", update.remoteId)
            update.chaptersRead?.let { variables.put("progress", it.coerceAtLeast(0)) }
            update.status?.let { variables.put("status", it.anilistValue) }
            update.score?.let { variables.put("scoreRaw", Math.round(it * 10).toInt().coerceIn(0, 100)) }
            val payload = JSONObject()
                .put(
                    "query",
                    "mutation (\$mediaId: Int, \$progress: Int, \$status: MediaListStatus, \$scoreRaw: Int) " +
                        "{ SaveMediaListEntry(mediaId: \$mediaId, progress: \$progress, status: \$status, scoreRaw: \$scoreRaw) { id } }",
                )
                .put("variables", variables)
            val request = Request.Builder()
                .url("https://graphql.anilist.co")
                .header("Authorization", "Bearer ${session.accessToken}")
                .post(payload.toString().toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE))
                .build()
            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("AniList sync failed: HTTP ${response.code}")
                }
                val errors = JSONObject(text).optJSONArray("errors")
                if (errors != null && errors.length() > 0) {
                    throw IOException(
                        "AniList sync failed: " + errors.optJSONObject(0)?.optString("message").orEmpty(),
                    )
                }
            }
        }
    private fun pushMangaUpdates(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            if (update.status != null || update.chaptersRead != null) {
                val listId = update.status?.mangaUpdatesListId
                    ?: if ((update.chaptersRead ?: 0) > 0) {
                        TrackerListStatus.READING.mangaUpdatesListId
                    } else {
                        TrackerListStatus.PLAN_TO_READ.mangaUpdatesListId
                    }
                val item = JSONObject()
                    .put("series_id", update.remoteId)
                    .put("list_id", listId)
                update.chaptersRead?.let { chapters ->
                    item.put(
                        "status",
                        JSONObject().put("chapter", chapters.coerceAtLeast(0)),
                    )
                }
                val body = JSONArray().put(item).toString()
                val updated = mangaUpdatesPost(
                    "https://api.mangaupdates.com/v1/lists/series/update",
                    body,
                    session,
                )
                if (!updated) {
                    val added = mangaUpdatesPost(
                        "https://api.mangaupdates.com/v1/lists/series",
                        body,
                        session,
                    )
                    if (!added) {
                        throw IOException(
                            "MangaUpdates sync failed. The series could not be " +
                                "added to or updated on your list.",
                        )
                    }
                }
            }
            update.score?.takeIf { it > 0.0 }?.let { score ->
                val payload = JSONObject()
                    .put("rating", score.coerceIn(0.0, 10.0))
                    .toString()
                val request = Request.Builder()
                    .url("https://api.mangaupdates.com/v1/series/${update.remoteId}/rating")
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .put(payload.toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE))
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException(
                            "MangaUpdates rating failed: HTTP ${response.code}",
                        )
                    }
                }
            }
        }

    private fun mangaUpdatesPost(url: String, body: String, session: TrackerSession): Boolean {
        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${session.accessToken}")
            .post(body.toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE))
            .build()
        return httpClient.newCall(request).execute().use { it.isSuccessful }
    }

    private fun searchMyAnimeList(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url(
                "https://api.myanimelist.net/v2/manga?q=$encoded&limit=10" +
                    "&fields=id,title,mean,num_chapters,media_type,status,main_picture",
            )
            .header("Authorization", "Bearer ${session.accessToken}")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("MyAnimeList search failed: HTTP ${response.code}")
            }
            val data = JSONObject(text).optJSONArray("data") ?: JSONArray()
            (0 until data.length()).mapNotNull { index ->
                val node = data.optJSONObject(index)?.optJSONObject("node")
                    ?: return@mapNotNull null
                val id = node.optLong("id", 0L)
                val title = node.optString("title")
                if (id <= 0L || title.isBlank()) return@mapNotNull null
                val parts = listOfNotNull(
                    node.optString("media_type").takeIf { it.isNotBlank() }
                        ?.replace('_', ' '),
                    node.optString("status").takeIf { it.isNotBlank() }
                        ?.replace('_', ' '),
                    node.optInt("num_chapters", 0).takeIf { it > 0 }
                        ?.let { "$it chapters" },
                    node.optDouble("mean", 0.0).takeIf { it > 0.0 }
                        ?.let { "★ ${"%.2f".format(it)}" },
                )
                TrackerSearchResult(
                    tracker = TrackerId.MYANIMELIST,
                    remoteId = id,
                    title = title,
                    subtitle = parts.joinToString(" · "),
                    coverUrl = node.optJSONObject("main_picture")
                        ?.optString("medium")?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private fun searchAniList(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        val payload = JSONObject()
            .put(
                "query",
                "query (\$search: String) { Page(page: 1, perPage: 10) { " +
                    "media(search: \$search, type: MANGA) { id " +
                    "title { romaji english native } format status chapters " +
                    "averageScore coverImage { medium } } } }",
            )
            .put("variables", JSONObject().put("search", query))
        val request = Request.Builder()
            .url("https://graphql.anilist.co")
            .header("Authorization", "Bearer ${session.accessToken}")
            .post(payload.toString().toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE))
            .build()
        httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("AniList search failed: HTTP ${response.code}")
            }
            val root = JSONObject(text)
            val errors = root.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                throw IOException(
                    "AniList search failed: " +
                        errors.optJSONObject(0)?.optString("message").orEmpty(),
                )
            }
            val media = root.optJSONObject("data")?.optJSONObject("Page")
                ?.optJSONArray("media") ?: JSONArray()
            (0 until media.length()).mapNotNull { index ->
                val item = media.optJSONObject(index) ?: return@mapNotNull null
                val id = item.optLong("id", 0L)
                val titles = item.optJSONObject("title")
                val title = listOf("english", "romaji", "native")
                    .firstNotNullOfOrNull { key ->
                        titles?.optString(key)?.takeIf { it.isNotBlank() }
                    } ?: return@mapNotNull null
                if (id <= 0L) return@mapNotNull null
                val parts = listOfNotNull(
                    item.optString("format").takeIf { it.isNotBlank() }
                        ?.lowercase()?.replace('_', ' '),
                    item.optString("status").takeIf { it.isNotBlank() }
                        ?.lowercase()?.replace('_', ' '),
                    item.optInt("chapters", 0).takeIf { it > 0 }
                        ?.let { "$it chapters" },
                    item.optInt("averageScore", 0).takeIf { it > 0 }
                        ?.let { "★ ${it / 10.0}" },
                )
                TrackerSearchResult(
                    tracker = TrackerId.ANILIST,
                    remoteId = id,
                    title = title,
                    subtitle = parts.joinToString(" · "),
                    coverUrl = item.optJSONObject("coverImage")
                        ?.optString("medium")?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private fun searchMangaUpdates(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        val payload = JSONObject()
            .put("search", query)
            .put("perpage", 10)
        val request = Request.Builder()
            .url("https://api.mangaupdates.com/v1/series/search")
            .header("Authorization", "Bearer ${session.accessToken}")
            .post(payload.toString().toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE))
            .build()
        httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("MangaUpdates search failed: HTTP ${response.code}")
            }
            val results = JSONObject(text).optJSONArray("results") ?: JSONArray()
            (0 until results.length()).mapNotNull { index ->
                val record = results.optJSONObject(index)?.optJSONObject("record")
                    ?: return@mapNotNull null
                val id = record.optLong("series_id", 0L)
                val title = record.optString("title")
                if (id <= 0L || title.isBlank()) return@mapNotNull null
                val parts = listOfNotNull(
                    record.optString("type").takeIf { it.isNotBlank() },
                    record.optString("year").takeIf { it.isNotBlank() },
                    record.optDouble("bayesian_rating", 0.0).takeIf { it > 0.0 }
                        ?.let { "★ ${"%.2f".format(it)}" },
                )
                TrackerSearchResult(
                    tracker = TrackerId.MANGAUPDATES,
                    remoteId = id,
                    title = title,
                    subtitle = parts.joinToString(" · "),
                    coverUrl = record.optJSONObject("image")
                        ?.optJSONObject("url")?.optString("original")
                        ?.takeIf { it.isNotBlank() },
                )
            }
        }
    }

    private fun removeMyAnimeList(remoteId: Long, session: TrackerSession): Result<Unit> =
        runCatching {
            val request = Request.Builder()
                .url("https://api.myanimelist.net/v2/manga/$remoteId/my_list_status")
                .header("Authorization", "Bearer ${session.accessToken}")
                .delete()
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful && response.code != 404) {
                    throw IOException("MyAnimeList removal failed: HTTP ${response.code}")
                }
            }
        }

    private fun removeAniList(remoteId: Long, session: TrackerSession): Result<Unit> =
        runCatching {
            fun graphql(query: String, variables: JSONObject): JSONObject {
                val payload = JSONObject().put("query", query).put("variables", variables)
                val request = Request.Builder()
                    .url("https://graphql.anilist.co")
                    .header("Authorization", "Bearer ${session.accessToken}")
                    .post(
                        payload.toString()
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build()
                return httpClient.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException("AniList removal failed: HTTP ${response.code}")
                    }
                    val root = JSONObject(text)
                    val errors = root.optJSONArray("errors")
                    if (errors != null && errors.length() > 0) {
                        throw IOException(
                            "AniList removal failed: " +
                                errors.optJSONObject(0)?.optString("message").orEmpty(),
                        )
                    }
                    root
                }
            }
            val entry = graphql(
                "query (\$mediaId: Int) { MediaList(mediaId: \$mediaId, type: MANGA) { id } }",
                JSONObject().put("mediaId", remoteId),
            ).optJSONObject("data")?.optJSONObject("MediaList")
            val entryId = entry?.optLong("id", 0L) ?: 0L
            if (entryId > 0L) {
                graphql(
                    "mutation (\$id: Int) { DeleteMediaListEntry(id: \$id) { deleted } }",
                    JSONObject().put("id", entryId),
                )
            }
        }

    private fun removeMangaUpdates(remoteId: Long, session: TrackerSession): Result<Unit> =
        runCatching {
            val body = JSONArray()
                .put(JSONObject().put("series_id", remoteId))
                .toString()
            if (!mangaUpdatesPost(
                    "https://api.mangaupdates.com/v1/lists/series/delete",
                    body,
                    session,
                )
            ) {
                throw IOException("MangaUpdates removal failed.")
            }
        }

}

class OAuthCallbackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val store = TrackerAuthStore(this)
        val data = intent?.data
        thread(name = "tracker-oauth-callback") {
            val result = TrackerAuthClient(store).handleCallbackBlocking(data)
            val message = result.fold(
                onSuccess = { session ->
                    val who = session.username.takeIf { it.isNotBlank() }?.let { " as $it" } ?: ""
                    "Connected to ${session.tracker.displayName}$who."
                },
                onFailure = { error -> error.message ?: "Tracker login failed." },
            )
            store.lastAuthMessage = message
            runOnUiThread {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
