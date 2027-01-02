package ranarth.kagiri.auth

import ranarth.kagiri.BuildConfig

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
import ranarth.kagiri.ui.KagiriLocale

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
    MANGABAKA("mangabaka", "MB", "MangaBaka", TrackerAuthKind.OAUTH_PKCE),
    ANILIST("anilist", "AL", "AniList", TrackerAuthKind.OAUTH_IMPLICIT),
    KITSU("kitsu", "K", "Kitsu", TrackerAuthKind.CREDENTIALS),
    MANGAUPDATES("mangaupdates", "MU", "MangaUpdates", TrackerAuthKind.CREDENTIALS),
    SHIKIMORI("shikimori", "SH", "Shikimori", TrackerAuthKind.OAUTH_PKCE),
    BANGUMI("bangumi", "BGM", "Bangumi", TrackerAuthKind.OAUTH_PKCE),
    HIKKA("hikka", "HK", "Hikka", TrackerAuthKind.OAUTH_PKCE),
    COMICK("comick", "CK", "Comick", TrackerAuthKind.OAUTH_PKCE),
    ;

    val redirectUri: String get() = if (this == COMICK) "ranarth.kagiri:/comick-auth" else "kagiri://auth/$slug"

    companion object {
        fun fromSlug(slug: String?): TrackerId? = if (slug == "comick-auth") COMICK else entries.firstOrNull { it.slug == slug }
    }
}

data class TrackerSession(
    val tracker: TrackerId,
    val accessToken: String,
    val refreshToken: String = "",
    val expiresAtEpochMs: Long = 0L,
    val username: String = "",
    val remoteUserId: String = "",
) {
    val isExpired: Boolean
        get() = expiresAtEpochMs > 0L && System.currentTimeMillis() >= expiresAtEpochMs
}

class TrackerAuthStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("kagiri_tracker_auth", Context.MODE_PRIVATE)

    fun userClientId(tracker: TrackerId): String =
        (prefs.getString("${tracker.slug}_client_id", "") ?: "").ifBlank {
            when (tracker) {
                TrackerId.MYANIMELIST -> BuildConfig.MAL_CLIENT_ID
                TrackerId.MANGABAKA -> BuildConfig.MANGABAKA_CLIENT_ID
                TrackerId.ANILIST -> BuildConfig.ANILIST_CLIENT_ID
                TrackerId.SHIKIMORI -> BuildConfig.SHIKIMORI_CLIENT_ID
                TrackerId.BANGUMI -> BuildConfig.BANGUMI_CLIENT_ID
                TrackerId.HIKKA -> BuildConfig.HIKKA_CLIENT_ID
                TrackerId.COMICK -> BuildConfig.COMICK_CLIENT_ID
                else -> ""
            }
        }

    fun setUserClientId(tracker: TrackerId, clientId: String) {
        prefs.edit().putString("${tracker.slug}_client_id", clientId.trim()).apply()
    }

    fun userClientSecret(tracker: TrackerId): String =
        (prefs.getString("${tracker.slug}_client_secret", "") ?: "").ifBlank {
            when (tracker) {
                TrackerId.ANILIST -> BuildConfig.ANILIST_CLIENT_SECRET
                TrackerId.SHIKIMORI -> BuildConfig.SHIKIMORI_CLIENT_SECRET
                TrackerId.BANGUMI -> BuildConfig.BANGUMI_CLIENT_SECRET
                TrackerId.HIKKA -> BuildConfig.HIKKA_CLIENT_SECRET
                else -> ""
            }
        }

    fun setUserClientSecret(tracker: TrackerId, clientSecret: String) {
        prefs.edit().putString("${tracker.slug}_client_secret", clientSecret.trim()).apply()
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
            remoteUserId = prefs.getString("${tracker.slug}_remote_user_id", "") ?: "",
        )
    }

    fun saveSession(session: TrackerSession) {
        val slug = session.tracker.slug
        prefs.edit()
            .putString("${slug}_access_token", session.accessToken)
            .putString("${slug}_refresh_token", session.refreshToken)
            .putLong("${slug}_expires_at", session.expiresAtEpochMs)
            .putString("${slug}_username", session.username)
            .putString("${slug}_remote_user_id", session.remoteUserId)
            .apply()
    }

    fun clearSession(tracker: TrackerId) {
        val slug = tracker.slug
        prefs.edit()
            .remove("${slug}_access_token")
            .remove("${slug}_refresh_token")
            .remove("${slug}_expires_at")
            .remove("${slug}_username")
            .remove("${slug}_remote_user_id")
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
        if (tracker.authKind == TrackerAuthKind.CREDENTIALS ||
            tracker.authKind == TrackerAuthKind.UNSUPPORTED
        ) {
            return Result.failure(
                IllegalStateException(
                    KagiriLocale.tr("%s uses username and password login, not a browser redirect.").format(tracker.displayName),
                ),
            )
        }
        val clientId = store.userClientId(tracker)
        if (clientId.isBlank()) {
            return Result.failure(
                IllegalStateException(KagiriLocale.tr("Add your own %s client ID first. Kagiri does not bundle one.").format(tracker.displayName)),
            )
        }
        if (tracker.authMetadata.needsClientSecret && store.userClientSecret(tracker).isBlank()) {
            return Result.failure(
                IllegalStateException(
                    KagiriLocale.tr("Add your own %s client secret first. Kagiri does not bundle one.").format(tracker.displayName),
                ),
            )
        }
        val state = TrackerPkce.newState()
        fun pkceUrl(base: String, scope: String?, extra: Map<String, String> = emptyMap()): String {
            val verifier = TrackerPkce.newCodeVerifier()
            store.savePending(tracker, state, verifier)
            val builder = Uri.parse(base).buildUpon()
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("client_id", clientId)
                .appendQueryParameter("redirect_uri", tracker.redirectUri)
                .appendQueryParameter("state", state)
                .appendQueryParameter("code_challenge", TrackerPkce.s256Challenge(verifier))
                .appendQueryParameter("code_challenge_method", "S256")
            scope?.let { builder.appendQueryParameter("scope", it) }
            extra.forEach { (key, value) -> builder.appendQueryParameter(key, value) }
            return builder.build().toString()
        }
        val url = when (tracker) {
            TrackerId.MYANIMELIST -> {
                val verifier = TrackerPkce.newCodeVerifier()
                store.savePending(tracker, state, verifier)
                Uri.parse("https://myanimelist.net/v1/oauth2/authorize").buildUpon()
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("redirect_uri", tracker.redirectUri)
                    .appendQueryParameter("code_challenge", verifier)
                    .appendQueryParameter("code_challenge_method", "plain")
                    .appendQueryParameter("state", state)
                    .build().toString()
            }
            TrackerId.ANILIST -> {
                store.savePending(tracker, state, "")
                Uri.parse("https://anilist.co/api/v2/oauth/authorize").buildUpon()
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("redirect_uri", tracker.redirectUri)
                    .appendQueryParameter("response_type", "token")
                    .build().toString()
            }
            TrackerId.MANGABAKA -> pkceUrl(
                "https://mangabaka.org/auth/oauth2/authorize",
                "openid profile library.read library.write offline_access",
            )
            TrackerId.SHIKIMORI -> pkceUrl(
                "https://shiki-mori.com/oauth/authorize",
                "user_rates",
            )
            TrackerId.COMICK -> pkceUrl(
                "https://comick.dev/api/auth/oauth2/authorize",
                "library:read library:write offline_access",
                mapOf("resource" to "https://api.comick.dev/integrations/v1"),
            )
            TrackerId.BANGUMI -> {
                store.savePending(tracker, state, "")
                Uri.parse("https://bgm.tv/oauth/authorize").buildUpon()
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("redirect_uri", tracker.redirectUri)
                    .appendQueryParameter("state", state)
                    .build().toString()
            }
            TrackerId.HIKKA -> {
                store.savePending(tracker, state, "")
                Uri.parse("https://hikka.io/oauth").buildUpon()
                    .appendQueryParameter("reference", clientId)
                    .appendQueryParameter(
                        "scope",
                        "read:user-details,read:readlist,update:readlist",
                    )
                    .build().toString()
            }
            TrackerId.KITSU, TrackerId.MANGAUPDATES -> return Result.failure(
                IllegalStateException(
                    KagiriLocale.tr("%s uses username and password login, not a browser redirect.").format(tracker.displayName),
                ),
            )
        }
        return Result.success(url)
    }

    fun parseCallback(uri: Uri?): TrackerCallback {
        if (uri == null || uri.scheme != "kagiri" || uri.host != "auth") {
            return TrackerCallback.Failure(null, KagiriLocale.tr("Unrecognized tracker callback."))
        }
        val tracker = TrackerId.fromSlug(uri.pathSegments.firstOrNull())
            ?: return TrackerCallback.Failure(null, KagiriLocale.tr("Unknown tracker in callback."))
        val error = uri.getQueryParameter("error")
            ?: fragmentParams(uri)["error"]
        if (!error.isNullOrBlank()) {
            val description = uri.getQueryParameter("error_description")
                ?: fragmentParams(uri)["error_description"]
            return TrackerCallback.Failure(
                tracker,
                KagiriLocale.tr("%s login failed: %s").format(tracker.displayName, description?.takeIf { it.isNotBlank() } ?: error),
            )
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
        if (tracker == TrackerId.HIKKA) {
            val reference = uri.getQueryParameter("reference")
            if (!reference.isNullOrBlank()) {
                return TrackerCallback.AuthorizationCode(tracker, reference, "")
            }
        }
        val code = uri.getQueryParameter("code")
        if (!code.isNullOrBlank()) {
            return TrackerCallback.AuthorizationCode(
                tracker = tracker,
                code = code,
                state = uri.getQueryParameter("state") ?: "",
            )
        }
        return TrackerCallback.Failure(tracker, KagiriLocale.tr("%s callback carried no code or token.").format(tracker.displayName))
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
                val named = namedSession(session)
                store.saveSession(named)
                Result.success(named)
            }
            is TrackerCallback.AuthorizationCode -> exchangeCodeBlocking(callback)
        }
    }

    private fun namedSession(session: TrackerSession): TrackerSession {
        val identity = fetchIdentityBlocking(session)
        return session.copy(
            username = identity.first.ifBlank { session.username },
            remoteUserId = identity.second.ifBlank { session.remoteUserId },
        )
    }

    private fun exchangeCodeBlocking(callback: TrackerCallback.AuthorizationCode): Result<TrackerSession> {
        val tracker = callback.tracker
        val expectedState = store.pendingState(tracker)
        if (expectedState.isNotBlank() && callback.state.isNotBlank() &&
            expectedState != callback.state
        ) {
            store.clearPending(tracker)
            return Result.failure(
                IOException(KagiriLocale.tr("%s login state mismatch. Try logging in again.").format(tracker.displayName)),
            )
        }
        val clientId = store.userClientId(tracker)
        val clientSecret = store.userClientSecret(tracker)
        val verifier = store.pendingVerifier(tracker)
        if (clientId.isBlank()) {
            store.clearPending(tracker)
            return Result.failure(
                IOException(KagiriLocale.tr("%s login session expired. Try logging in again.").format(tracker.displayName)),
            )
        }
        if (tracker.authMetadata.needsClientSecret && clientSecret.isBlank()) {
            store.clearPending(tracker)
            return Result.failure(
                IOException(KagiriLocale.tr("Add your own %s client secret first.").format(tracker.displayName)),
            )
        }
        val result: Result<TrackerSession> = when (tracker) {
            TrackerId.HIKKA -> exchangeHikka(callback.code, clientSecret)
            TrackerId.MYANIMELIST, TrackerId.MANGABAKA, TrackerId.SHIKIMORI,
            TrackerId.COMICK, TrackerId.BANGUMI -> {
                val (url, form) = tokenForm(
                    tracker = tracker,
                    grantType = "authorization_code",
                    clientId = clientId,
                    clientSecret = clientSecret,
                    code = callback.code,
                    codeVerifier = verifier,
                    refreshToken = null,
                )
                postFormForSession(url, form, tracker)
            }
            else -> Result.failure(
                IOException(KagiriLocale.tr("%s code exchange is not available.").format(tracker.displayName)),
            )
        }
        store.clearPending(tracker)
        return result.map { session ->
            val named = namedSession(session)
            store.saveSession(named)
            named
        }
    }

    private fun exchangeHikka(requestReference: String, clientSecret: String): Result<TrackerSession> =
        runCatching {
            val payload = JSONObject()
                .put("request_reference", requestReference)
                .put("client_secret", clientSecret)
            val request = Request.Builder()
                .url("https://api.hikka.io/auth/token")
                .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()
            httpClient.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException(KagiriLocale.tr("Hikka token request failed: HTTP %s").format(response.code))
                }
                val root = JSONObject(text)
                val secret = root.optString("secret")
                if (secret.isBlank()) throw IOException(KagiriLocale.tr("Hikka token response had no secret."))
                val expiration = root.optLong("expiration", 0L)
                TrackerSession(
                    tracker = TrackerId.HIKKA,
                    accessToken = secret,
                    expiresAtEpochMs = if (expiration > 0L) expiration * 1000L else 0L,
                )
            }
        }

    private fun tokenForm(
        tracker: TrackerId,
        grantType: String,
        clientId: String,
        clientSecret: String,
        code: String?,
        codeVerifier: String,
        refreshToken: String?,
    ): Pair<String, FormBody> {
        val form = FormBody.Builder()
            .add("grant_type", grantType)
            .add("client_id", clientId)
        val url = when (tracker) {
            TrackerId.MYANIMELIST -> "https://myanimelist.net/v1/oauth2/token"
            TrackerId.MANGABAKA -> "https://mangabaka.org/auth/oauth2/token"
            TrackerId.SHIKIMORI -> "https://shiki-mori.com/oauth/token"
            TrackerId.COMICK -> "https://comick.dev/api/auth/oauth2/token"
            TrackerId.BANGUMI -> "https://bgm.tv/oauth/access_token"
            TrackerId.KITSU -> "https://kitsu.io/api/oauth/token"
            else -> ""
        }
        if (tracker == TrackerId.BANGUMI && clientSecret.isNotBlank()) {
            form.add("client_secret", clientSecret)
        }
        if (tracker == TrackerId.KITSU && clientSecret.isNotBlank()) {
            form.add("client_secret", clientSecret)
        }
        code?.let { form.add("code", it) }
        if (code != null && tracker != TrackerId.BANGUMI) {
            form.add("redirect_uri", tracker.redirectUri)
        }
        if (code != null && tracker == TrackerId.BANGUMI) {
            form.add("redirect_uri", tracker.redirectUri)
        }
        if (codeVerifier.isNotBlank() && tracker != TrackerId.BANGUMI) {
            form.add("code_verifier", codeVerifier)
        }
        refreshToken?.let { form.add("refresh_token", it) }
        if (tracker == TrackerId.BANGUMI && grantType == "refresh_token") {
            form.add("redirect_uri", tracker.redirectUri)
        }
        if (tracker == TrackerId.COMICK) {
            form.add("resource", "https://api.comick.dev/integrations/v1")
        }
        return url to form.build()
    }

    fun refreshBlocking(tracker: TrackerId): Result<TrackerSession> {
        val session = store.session(tracker)
            ?: return Result.failure(IOException(KagiriLocale.tr("Not connected to %s.").format(tracker.displayName)))
        if (tracker == TrackerId.HIKKA) {
            val identity = fetchIdentityBlocking(session)
            if (identity.first.isBlank() && identity.second.isBlank()) {
                return Result.failure(
                    IOException(KagiriLocale.tr("Hikka session expired. Log in again.")),
                )
            }
            val extended = session.copy(
                username = identity.first.ifBlank { session.username },
                remoteUserId = identity.second.ifBlank { session.remoteUserId },
                expiresAtEpochMs = System.currentTimeMillis() + 30L * 60L * 1000L,
            )
            store.saveSession(extended)
            return Result.success(extended)
        }
        if (!tracker.authMetadata.supportsRefresh || session.refreshToken.isBlank()) {
            return Result.failure(
                IOException(KagiriLocale.tr("%s token refresh is not available. Log in again.").format(tracker.displayName)),
            )
        }
        if (tracker.authMetadata.needsClientSecret &&
            store.userClientSecret(tracker).isBlank()
        ) {
            return Result.failure(
                IOException(
                    KagiriLocale.tr("Add your own %s client secret to refresh, or log in again.").format(tracker.displayName),
                ),
            )
        }
        val (url, form) = tokenForm(
            tracker = tracker,
            grantType = "refresh_token",
            clientId = store.userClientId(tracker),
            clientSecret = store.userClientSecret(tracker),
            code = null,
            codeVerifier = "",
            refreshToken = session.refreshToken,
        )
        if (url.isBlank()) {
            return Result.failure(
                IOException(KagiriLocale.tr("%s token refresh is not available. Log in again.").format(tracker.displayName)),
            )
        }
        return postFormForSession(url, form, tracker).map { refreshed ->
            val merged = refreshed.copy(
                refreshToken = refreshed.refreshToken.ifBlank { session.refreshToken },
                username = session.username,
                remoteUserId = session.remoteUserId,
            )
            val named = namedSession(merged)
            store.saveSession(named)
            named
        }
    }

    fun loginCredentialsBlocking(
        tracker: TrackerId,
        username: String,
        password: String,
    ): Result<TrackerSession> = when (tracker) {
        TrackerId.MANGAUPDATES -> loginMangaUpdatesBlocking(username, password)
        TrackerId.KITSU -> loginKitsuBlocking(username, password)
        else -> Result.failure(
            IllegalArgumentException(KagiriLocale.tr("%s does not use password login.").format(tracker.displayName)),
        )
    }

    fun loginKitsuBlocking(username: String, password: String): Result<TrackerSession> {
        if (username.isBlank() || password.isBlank()) {
            return Result.failure(
                IllegalArgumentException(KagiriLocale.tr("Enter your Kitsu username or email and password.")),
            )
        }
        val form = FormBody.Builder()
            .add("grant_type", "password")
            .add("username", username.trim())
            .add("password", password)
        store.userClientId(TrackerId.KITSU).takeIf { it.isNotBlank() }
            ?.let { form.add("client_id", it) }
        store.userClientSecret(TrackerId.KITSU).takeIf { it.isNotBlank() }
            ?.let { form.add("client_secret", it) }
        return postFormForSession(
            "https://kitsu.io/api/oauth/token",
            form.build(),
            TrackerId.KITSU,
        ).map { session ->
            val named = namedSession(session.copy(username = username.trim()))
            store.saveSession(named)
            named
        }
    }

    fun loginWithTokenBlocking(tracker: TrackerId, token: String): Result<TrackerSession> {
        if (token.isBlank()) {
            return Result.failure(
                IllegalArgumentException(KagiriLocale.tr("Paste your %s access token.").format(tracker.displayName)),
            )
        }
        val session = TrackerSession(tracker = tracker, accessToken = token.trim())
        val named = namedSession(session)
        if (named.username.isBlank() && named.remoteUserId.isBlank()) {
            return Result.failure(
                IOException(
                    KagiriLocale.tr("%s token was not accepted. Check the token and try again.").format(tracker.displayName),
                ),
            )
        }
        store.saveSession(named)
        return Result.success(named)
    }

    fun loginMangaUpdatesBlocking(username: String, password: String): Result<TrackerSession> {
        if (username.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException(KagiriLocale.tr("Enter your MangaUpdates username and password.")))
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
                    throw IOException(KagiriLocale.tr("MangaUpdates login failed: HTTP %s").format(response.code))
                }
                val root = JSONObject(text)
                val token = root.optJSONObject("context")?.optString("session_token").orEmpty()
                    .ifBlank { root.optString("session_token") }
                if (token.isBlank()) throw IOException(KagiriLocale.tr("MangaUpdates login returned no session token."))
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

    fun fetchUsernameBlocking(session: TrackerSession): String =
        fetchIdentityBlocking(session).first

    fun fetchIdentityBlocking(session: TrackerSession): Pair<String, String> {
        val builder = Request.Builder()
        when (session.tracker) {
            TrackerId.MYANIMELIST -> builder
                .url("https://api.myanimelist.net/v2/users/@me?fields=name")
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
            TrackerId.ANILIST -> builder
                .url("https://graphql.anilist.co")
                .header("Authorization", "Bearer ${session.accessToken}")
                .post(
                    JSONObject().put("query", "query { Viewer { id name } }")
                        .toString().toRequestBody(JSON_MEDIA_TYPE),
                )
            TrackerId.MANGABAKA -> builder
                .url("https://mangabaka.org/auth/oauth2/userinfo")
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
            TrackerId.KITSU -> builder
                .url("https://kitsu.io/api/edge/users?filter[self]=true")
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("Accept", "application/vnd.api+json")
                .get()
            TrackerId.SHIKIMORI -> builder
                .url("https://shiki-mori.com/api/users/whoami")
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("User-Agent", "Kagiri")
                .get()
            TrackerId.BANGUMI -> builder
                .url("https://api.bgm.tv/v0/me")
                .header("Authorization", "Bearer ${session.accessToken}")
                .header("User-Agent", "ranarth/Kagiri")
                .get()
            TrackerId.HIKKA -> builder
                .url("https://api.hikka.io/user/me")
                .header("auth", session.accessToken)
                .get()
            TrackerId.COMICK -> builder
                .url("https://api.comick.dev/integrations/v1/me")
                .header("Authorization", "Bearer ${session.accessToken}")
                .get()
            TrackerId.MANGAUPDATES -> return session.username to session.remoteUserId
        }
        return runCatching {
            httpClient.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use "" to ""
                val root = JSONObject(response.body?.string().orEmpty())
                when (session.tracker) {
                    TrackerId.MYANIMELIST ->
                        root.optString("name") to root.optLong("id", 0L)
                            .takeIf { it > 0L }?.toString().orEmpty()
                    TrackerId.ANILIST -> {
                        val viewer = root.optJSONObject("data")?.optJSONObject("Viewer")
                        (viewer?.optString("name").orEmpty()) to
                            (viewer?.optLong("id", 0L)?.takeIf { it > 0L }?.toString().orEmpty())
                    }
                    TrackerId.MANGABAKA -> {
                        val name = listOf("preferred_username", "nickname", "name")
                            .firstNotNullOfOrNull {
                                root.optString(it).takeIf { value -> value.isNotBlank() }
                            }.orEmpty()
                        name to root.optString("sub")
                    }
                    TrackerId.KITSU -> {
                        val user = root.optJSONArray("data")?.optJSONObject(0)
                        val attributes = user?.optJSONObject("attributes")
                        val name = attributes?.optString("name").orEmpty()
                            .ifBlank { attributes?.optString("slug").orEmpty() }
                        name to user?.optString("id").orEmpty()
                    }
                    TrackerId.SHIKIMORI ->
                        root.optString("nickname") to root.optLong("id", 0L)
                            .takeIf { it > 0L }?.toString().orEmpty()
                    TrackerId.BANGUMI -> {
                        val name = root.optString("username")
                            .ifBlank { root.optString("nickname") }
                        name to root.optLong("id", 0L)
                            .takeIf { it > 0L }?.toString().orEmpty()
                    }
                    TrackerId.HIKKA ->
                        root.optString("username") to root.optString("reference")
                    TrackerId.COMICK ->
                        root.optString("username") to root.optString("id")
                    TrackerId.MANGAUPDATES -> session.username to session.remoteUserId
                }
            }
        }.getOrDefault("" to "")
    }

    private fun postFormForSession(url: String, body: FormBody, tracker: TrackerId): Result<TrackerSession> =
        runCatching {
            val builder = Request.Builder().url(url).post(body)
            if (tracker == TrackerId.SHIKIMORI) builder.header("User-Agent", "Kagiri")
            if (tracker == TrackerId.BANGUMI) builder.header("User-Agent", "ranarth/Kagiri")
            httpClient.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val detail = runCatching {
                        val root = JSONObject(text)
                        root.optString("error_description")
                            .ifBlank { root.optString("error") }
                            .ifBlank { root.optString("message") }
                    }.getOrDefault("")
                    throw IOException(
                        KagiriLocale.tr("%s token request failed: HTTP %s").format(
                            tracker.displayName,
                            response.code,
                        ) + if (detail.isNotBlank()) " ($detail)" else "",
                    )
                }
                val root = JSONObject(text)
                val accessToken = root.optString("access_token")
                if (accessToken.isBlank()) {
                    throw IOException(KagiriLocale.tr("%s token response had no access token.").format(tracker.displayName))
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
    private val labelEn: String,
    val mangaUpdatesListId: Int,
) {
    READING("reading", "CURRENT", "Reading", 0),
    COMPLETED("completed", "COMPLETED", "Completed", 2),
    ON_HOLD("on_hold", "PAUSED", "On hold", 4),
    DROPPED("dropped", "DROPPED", "Dropped", 3),
    PLAN_TO_READ("plan_to_read", "PLANNING", "Plan to read", 1),
    ;

    val label: String
        get() = KagiriLocale.tr(labelEn)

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
    val remoteIdText: String = "",
) {
    val effectiveRemoteIdText: String
        get() = remoteIdText.ifBlank { remoteId.toString() }
}

val TrackerId.supportsLinking: Boolean
    get() = true

data class TrackerProgressUpdate(
    val tracker: TrackerId,
    val remoteId: Long,
    val chaptersRead: Int? = null,
    val status: TrackerListStatus? = null,
    val score: Double? = null,
    val remoteIdText: String = "",
) {
    val effectiveRemoteIdText: String
        get() = remoteIdText.ifBlank { remoteId.toString() }
}

class TrackerSyncClient(
    private val store: TrackerAuthStore,
    private val httpClient: OkHttpClient = OkHttpClient(),
) {
    fun pushProgressBlocking(update: TrackerProgressUpdate): Result<Unit> =
        withSession(update.tracker) { session -> pushWithSession(update, session) }

    fun searchBlocking(tracker: TrackerId, query: String): Result<List<TrackerSearchResult>> {
        if (query.isBlank()) {
            return Result.failure(IllegalArgumentException(KagiriLocale.tr("Enter a title to search.")))
        }
        return withSession(tracker) { session ->
            when (tracker) {
                TrackerId.MYANIMELIST -> searchMyAnimeList(query.trim(), session)
                TrackerId.ANILIST -> searchAniList(query.trim(), session)
                TrackerId.MANGAUPDATES -> searchMangaUpdates(query.trim(), session)
                TrackerId.MANGABAKA -> searchMangaBaka(query.trim(), session)
                TrackerId.KITSU -> searchKitsu(query.trim(), session)
                TrackerId.SHIKIMORI -> searchShikimori(query.trim(), session)
                TrackerId.BANGUMI -> searchBangumi(query.trim(), session)
                TrackerId.HIKKA -> searchHikka(query.trim(), session)
                TrackerId.COMICK -> searchComick(query.trim(), session)
            }
        }
    }

    fun removeRemoteBlocking(tracker: TrackerId, remoteId: Long): Result<Unit> =
        removeRemoteBlocking(tracker, remoteId, remoteId.toString())

    fun removeRemoteBlocking(
        tracker: TrackerId,
        remoteId: Long,
        remoteIdText: String,
    ): Result<Unit> {
        val text = remoteIdText.ifBlank { remoteId.toString() }
        return withSession(tracker) { session ->
            when (tracker) {
                TrackerId.MYANIMELIST -> removeMyAnimeList(remoteId, session)
                TrackerId.ANILIST -> removeAniList(remoteId, session)
                TrackerId.MANGAUPDATES -> removeMangaUpdates(remoteId, session)
                TrackerId.MANGABAKA -> removeMangaBaka(remoteId, session)
                TrackerId.KITSU -> removeKitsu(text, session)
                TrackerId.SHIKIMORI -> removeShikimori(remoteId, session)
                TrackerId.BANGUMI -> Result.failure(
                    IOException(
                        KagiriLocale.tr(
                            "Bangumi's API has no collection delete endpoint, so Kagiri cannot " +
                                "remove it remotely. Remove it on bgm.tv instead.",
                        ),
                    ),
                )
                TrackerId.HIKKA -> removeHikka(text, session)
                TrackerId.COMICK -> removeComick(text, session)
            }
        }
    }

    private fun <T> withSession(
        tracker: TrackerId,
        block: (TrackerSession) -> Result<T>,
    ): Result<T> {
        val session = store.session(tracker)
            ?: return Result.failure(IOException(KagiriLocale.tr("Not connected to %s.").format(tracker.displayName)))
        if (session.isExpired) {
            val refreshed = TrackerAuthClient(store, httpClient).refreshBlocking(tracker)
            if (refreshed.isFailure) {
                return Result.failure(
                    IOException(KagiriLocale.tr("%s session expired. Log in again.").format(tracker.displayName)),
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
            TrackerId.MANGABAKA -> pushMangaBaka(update, session)
            TrackerId.KITSU -> pushKitsu(update, session)
            TrackerId.SHIKIMORI -> pushShikimori(update, session)
            TrackerId.BANGUMI -> pushBangumi(update, session)
            TrackerId.HIKKA -> pushHikka(update, session)
            TrackerId.COMICK -> pushComick(update, session)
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
                    throw IOException(KagiriLocale.tr("MyAnimeList sync failed: HTTP %s").format(response.code))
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
                    throw IOException(KagiriLocale.tr("AniList sync failed: HTTP %s").format(response.code))
                }
                val errors = JSONObject(text).optJSONArray("errors")
                if (errors != null && errors.length() > 0) {
                    throw IOException(
                        KagiriLocale.tr("AniList sync failed: %s").format(
                        errors.optJSONObject(0)?.optString("message").orEmpty(),
                    ),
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
                            KagiriLocale.tr(
                                "MangaUpdates sync failed. The series could not be " +
                                    "added to or updated on your list.",
                            ),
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
                            KagiriLocale.tr("MangaUpdates rating failed: HTTP %s").format(response.code),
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
                throw IOException(KagiriLocale.tr("MyAnimeList search failed: HTTP %s").format(response.code))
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
                        ?.let { KagiriLocale.tr("%s chapters").format(it) },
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
                throw IOException(KagiriLocale.tr("AniList search failed: HTTP %s").format(response.code))
            }
            val root = JSONObject(text)
            val errors = root.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                throw IOException(
                    KagiriLocale.tr("AniList search failed: %s").format(
                        errors.optJSONObject(0)?.optString("message").orEmpty(),
                    ),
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
                        ?.let { KagiriLocale.tr("%s chapters").format(it) },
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
                throw IOException(KagiriLocale.tr("MangaUpdates search failed: HTTP %s").format(response.code))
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
                    throw IOException(KagiriLocale.tr("MyAnimeList removal failed: HTTP %s").format(response.code))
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
                        throw IOException(KagiriLocale.tr("AniList removal failed: HTTP %s").format(response.code))
                    }
                    val root = JSONObject(text)
                    val errors = root.optJSONArray("errors")
                    if (errors != null && errors.length() > 0) {
                        throw IOException(
                            KagiriLocale.tr("AniList removal failed: %s").format(
                        errors.optJSONObject(0)?.optString("message").orEmpty(),
                    ),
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
                throw IOException(KagiriLocale.tr("MangaUpdates removal failed."))
            }
        }

    private fun authorized(
        session: TrackerSession,
        url: String,
    ): Request.Builder {
        val builder = Request.Builder().url(url)
        if (session.tracker == TrackerId.HIKKA) {
            builder.header("auth", session.accessToken)
        } else {
            builder.header("Authorization", "Bearer ${session.accessToken}")
        }
        when (session.tracker) {
            TrackerId.SHIKIMORI -> builder.header("User-Agent", "Kagiri")
            TrackerId.BANGUMI -> builder.header("User-Agent", "ranarth/Kagiri")
            TrackerId.KITSU -> builder
                .header("Accept", "application/vnd.api+json")
                .header("Content-Type", "application/vnd.api+json")
            else -> Unit
        }
        return builder
    }

    private fun executeText(request: Request, action: String): String =
        httpClient.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = runCatching {
                    val root = JSONObject(text)
                    root.optString("message")
                        .ifBlank { root.optString("error_description") }
                        .ifBlank { root.optString("error") }
                        .ifBlank {
                            root.optJSONArray("errors")?.optJSONObject(0)
                                ?.optString("detail").orEmpty()
                        }
                        .ifBlank {
                            root.optJSONArray("errors")?.optJSONObject(0)
                                ?.optString("title").orEmpty()
                        }
                }.getOrDefault("")
                throw IOException(
                    KagiriLocale.tr("%s failed: HTTP %s").format(
                        KagiriLocale.tr(action),
                        response.code,
                    ) + if (detail.isNotBlank()) " ($detail)" else "",
                )
            }
            text
        }

    private fun executeOptional(request: Request): Pair<Int, String> =
        httpClient.newCall(request).execute().use { response ->
            response.code to response.body?.string().orEmpty()
        }

    private fun ensureRemoteUserId(session: TrackerSession): TrackerSession {
        if (session.remoteUserId.isNotBlank()) return session
        val identity = TrackerAuthClient(store, httpClient).fetchIdentityBlocking(session)
        if (identity.second.isBlank()) return session
        val updated = session.copy(
            username = identity.first.ifBlank { session.username },
            remoteUserId = identity.second,
        )
        store.saveSession(updated)
        return updated
    }

    private fun pushMangaBaka(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            executeText(
                authorized(session, "https://api.mangabaka.org/v1/my/library/batch")
                    .post(
                        TrackerPayloads.mangaBakaBatch(update)
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build(),
                "MangaBaka sync",
            )
        }

    private fun searchMangaBaka(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        TrackerParsers.parseMangaBakaSearch(
            executeText(
                authorized(session, TrackerUrls.mangaBakaSearch(query)).get().build(),
                "MangaBaka search",
            ),
        )
    }

    private fun removeMangaBaka(remoteId: Long, session: TrackerSession): Result<Unit> =
        runCatching {
            executeText(
                authorized(session, "https://api.mangabaka.org/v2/my/library/bulk")
                    .post(
                        TrackerPayloads.mangaBakaBulkDelete(remoteId)
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build(),
                "MangaBaka removal",
            )
        }

    private fun kitsuEntryId(mangaId: String, session: TrackerSession): String? {
        val userId = ensureRemoteUserId(session).remoteUserId
        if (userId.isBlank()) {
            throw IOException(KagiriLocale.tr("Kitsu user id is unknown. Log in to Kitsu again."))
        }
        val url = "https://kitsu.io/api/edge/library-entries" +
            "?filter[userId]=${URLEncoder.encode(userId, "UTF-8")}" +
            "&filter[mangaId]=${URLEncoder.encode(mangaId, "UTF-8")}"
        val text = executeText(authorized(session, url).get().build(), "Kitsu library lookup")
        return JSONObject(text).optJSONArray("data")?.optJSONObject(0)
            ?.optString("id")?.takeIf { it.isNotBlank() }
    }

    private fun pushKitsu(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val withUser = ensureRemoteUserId(session)
            val entryId = kitsuEntryId(update.effectiveRemoteIdText, withUser)
            if (entryId == null) {
                if (withUser.remoteUserId.isBlank()) {
                    throw IOException(KagiriLocale.tr("Kitsu user id is unknown. Log in to Kitsu again."))
                }
                executeText(
                    authorized(withUser, "https://kitsu.io/api/edge/library-entries")
                        .post(
                            TrackerPayloads.kitsuCreate(update, withUser.remoteUserId)
                                .toRequestBody(KITSU_MEDIA_TYPE),
                        )
                        .build(),
                    "Kitsu sync",
                )
            } else {
                executeText(
                    authorized(withUser, "https://kitsu.io/api/edge/library-entries/$entryId")
                        .patch(
                            TrackerPayloads.kitsuUpdate(update, entryId)
                                .toRequestBody(KITSU_MEDIA_TYPE),
                        )
                        .build(),
                    "Kitsu sync",
                )
            }
        }

    private fun searchKitsu(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        TrackerParsers.parseKitsuSearch(
            executeText(
                authorized(session, TrackerUrls.kitsuSearch(query)).get().build(),
                "Kitsu search",
            ),
        )
    }

    private fun removeKitsu(mangaId: String, session: TrackerSession): Result<Unit> =
        runCatching {
            val entryId = kitsuEntryId(mangaId, session) ?: return@runCatching
            executeText(
                authorized(session, "https://kitsu.io/api/edge/library-entries/$entryId")
                    .delete()
                    .build(),
                "Kitsu removal",
            )
        }

    private fun shikimoriRateId(remoteId: Long, session: TrackerSession): Long? {
        val userId = ensureRemoteUserId(session).remoteUserId
        if (userId.isBlank()) {
            throw IOException(KagiriLocale.tr("Shikimori user id is unknown. Log in to Shikimori again."))
        }
        val url = "https://shiki-mori.com/api/v2/user_rates" +
            "?user_id=${URLEncoder.encode(userId, "UTF-8")}" +
            "&target_id=$remoteId&target_type=Manga"
        val text = executeText(authorized(session, url).get().build(), "Shikimori list lookup")
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return null
        return array.optJSONObject(0)?.optLong("id", 0L)?.takeIf { it > 0L }
    }

    private fun pushShikimori(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val withUser = ensureRemoteUserId(session)
            val rateId = shikimoriRateId(update.remoteId, withUser)
            if (rateId == null) {
                executeText(
                    authorized(withUser, "https://shiki-mori.com/api/v2/user_rates")
                        .post(
                            TrackerPayloads.shikimoriUserRate(update, withUser.remoteUserId)
                                .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                        )
                        .build(),
                    "Shikimori sync",
                )
            } else {
                executeText(
                    authorized(withUser, "https://shiki-mori.com/api/v2/user_rates/$rateId")
                        .patch(
                            TrackerPayloads.shikimoriUserRate(update, null)
                                .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                        )
                        .build(),
                    "Shikimori sync",
                )
            }
        }

    private fun searchShikimori(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        TrackerParsers.parseShikimoriSearch(
            executeText(
                authorized(session, TrackerUrls.shikimoriSearch(query)).get().build(),
                "Shikimori search",
            ),
        )
    }

    private fun removeShikimori(remoteId: Long, session: TrackerSession): Result<Unit> =
        runCatching {
            val rateId = shikimoriRateId(remoteId, session) ?: return@runCatching
            executeText(
                authorized(session, "https://shiki-mori.com/api/v2/user_rates/$rateId")
                    .delete()
                    .build(),
                "Shikimori removal",
            )
        }

    private fun pushBangumi(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val url = "https://api.bgm.tv/v0/users/-/collections/${update.remoteId}"
            if (update.status != null) {
                executeText(
                    authorized(session, url)
                        .post(
                            TrackerPayloads.bangumiCollection(update, includeType = true)
                                .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                        )
                        .build(),
                    "Bangumi sync",
                )
            } else {
                val (code, _) = executeOptional(
                    authorized(session, url)
                        .patch(
                            TrackerPayloads.bangumiCollection(update, includeType = false)
                                .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                        )
                        .build(),
                )
                if (code == 404) {
                    executeText(
                        authorized(session, url)
                            .post(
                                TrackerPayloads.bangumiCollection(update, includeType = true)
                                    .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                            )
                            .build(),
                        "Bangumi sync",
                    )
                } else if (code !in 200..299) {
                    throw IOException(KagiriLocale.tr("Bangumi sync failed: HTTP %s").format(code))
                }
            }
        }

    private fun searchBangumi(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        TrackerParsers.parseBangumiSearch(
            executeText(
                authorized(session, "https://api.bgm.tv/v0/search/subjects?limit=10")
                    .post(
                        TrackerPayloads.bangumiSearch(query)
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build(),
                "Bangumi search",
            ),
        )
    }

    private fun pushHikka(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val slug = URLEncoder.encode(update.effectiveRemoteIdText, "UTF-8")
            val url = "https://api.hikka.io/read/manga/$slug"
            var existingChapters: Int? = null
            var existingScore: Int? = null
            val (code, text) = executeOptional(authorized(session, url).get().build())
            if (code in 200..299) {
                val existing = runCatching { JSONObject(text) }.getOrNull()
                existingChapters = existing?.optInt("chapters")
                existingScore = existing?.optInt("score")
            }
            executeText(
                authorized(session, url)
                    .put(
                        TrackerPayloads.hikkaRead(update, existingChapters, existingScore)
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build(),
                "Hikka sync",
            )
        }

    private fun searchHikka(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        if (query.length < 2) {
            throw IllegalArgumentException(KagiriLocale.tr("Hikka search needs at least 2 characters."))
        }
        TrackerParsers.parseHikkaSearch(
            executeText(
                authorized(session, "https://api.hikka.io/manga?page=1&size=10")
                    .post(
                        TrackerPayloads.hikkaSearch(query)
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build(),
                "Hikka search",
            ),
        )
    }

    private fun removeHikka(slug: String, session: TrackerSession): Result<Unit> =
        runCatching {
            val encoded = URLEncoder.encode(slug, "UTF-8")
            val (code, _) = executeOptional(
                authorized(session, "https://api.hikka.io/read/manga/$encoded")
                    .delete()
                    .build(),
            )
            if (code !in 200..299 && code != 404) {
                throw IOException(KagiriLocale.tr("Hikka removal failed: HTTP %s").format(code))
            }
        }

    private fun pushComick(update: TrackerProgressUpdate, session: TrackerSession): Result<Unit> =
        runCatching {
            val hid = URLEncoder.encode(update.effectiveRemoteIdText, "UTF-8")
            executeText(
                authorized(session, "https://api.comick.dev/integrations/v1/me/library/$hid")
                    .put(
                        TrackerPayloads.comickLibrary(update)
                            .toRequestBody(TrackerAuthClient.JSON_MEDIA_TYPE),
                    )
                    .build(),
                "Comick sync",
            )
        }

    private fun searchComick(
        query: String,
        session: TrackerSession,
    ): Result<List<TrackerSearchResult>> = runCatching {
        if (query.length < 2) {
            throw IllegalArgumentException(KagiriLocale.tr("Comick search needs at least 2 characters."))
        }
        TrackerParsers.parseComickSearch(
            executeText(
                authorized(session, TrackerUrls.comickSearch(query)).get().build(),
                "Comick search",
            ),
        )
    }

    private fun removeComick(hid: String, session: TrackerSession): Result<Unit> =
        runCatching {
            val encoded = URLEncoder.encode(hid, "UTF-8")
            executeText(
                authorized(
                    session,
                    "https://api.comick.dev/integrations/v1/me/library/$encoded",
                ).delete().build(),
                "Comick removal",
            )
        }

    companion object {
        val KITSU_MEDIA_TYPE = "application/vnd.api+json".toMediaType()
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
                    val who = session.username.takeIf { it.isNotBlank() }
                        ?.let { KagiriLocale.tr(" as %s").format(it) } ?: ""
                    KagiriLocale.tr("Connected to %s%s.").format(
                        session.tracker.displayName,
                        who,
                    )
                },
                onFailure = { error -> error.message ?: KagiriLocale.tr("Tracker login failed.") },
            )
            store.lastAuthMessage = message
            runOnUiThread {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                finish()
            }
        }
    }
}
