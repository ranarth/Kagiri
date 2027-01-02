package ranarth.kagiri.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ranarth.kagiri.MainActivity
import ranarth.kagiri.R
import ranarth.kagiri.ui.KagiriLocale

object KagiriRelease {
    const val RepoUrl = "https://github.com/ranarth/Kagiri"
    const val LatestReleaseApi =
        "https://api.github.com/repos/ranarth/Kagiri/releases/latest"
    const val ReleasesUrl = "$RepoUrl/releases"
}

data class AppUpdateAvailable(
    val version: String,
    val url: String,
    val body: String? = null,
    val sizeBytes: Long? = null,
)

sealed interface AppUpdateResult {
    data class Available(val update: AppUpdateAvailable) : AppUpdateResult
    data class UpToDate(val version: String) : AppUpdateResult
    data object NoReleases : AppUpdateResult
    data class Error(val message: String) : AppUpdateResult
}

/**
 * Dotted numeric comparison. `v` is optional, missing components count as
 * zero, and a prerelease suffix sorts below the release itself. The Lite
 * flavor's `-lite` versionName suffix is a build marker, not a prerelease.
 */
object AppVersion {
    fun isNewer(latest: String, current: String): Boolean {
        val latestParts = parse(latest) ?: return false
        val currentParts = parse(current) ?: return false
        return compare(latestParts, currentParts) > 0
    }

    internal fun parse(raw: String): Pair<List<Int>, String?>? {
        var trimmed = raw.trim().removePrefix("v").removePrefix("V")
        if (trimmed.endsWith("-lite", ignoreCase = true)) {
            trimmed = trimmed.dropLast("-lite".length)
        }
        if (trimmed.isBlank()) return null
        val dash = trimmed.indexOf('-')
        val core = if (dash >= 0) trimmed.substring(0, dash) else trimmed
        val prerelease = if (dash >= 0) {
            trimmed.substring(dash + 1).takeIf { it.isNotBlank() }
        } else {
            null
        }
        val parts = core.split('.').map { token ->
            val digits = token.takeWhile(Char::isDigit)
            if (digits.isEmpty()) return null
            digits.toIntOrNull() ?: return null
        }
        if (parts.isEmpty()) return null
        return parts to prerelease
    }

    private fun compare(
        left: Pair<List<Int>, String?>,
        right: Pair<List<Int>, String?>,
    ): Int {
        val size = maxOf(left.first.size, right.first.size)
        for (index in 0 until size) {
            val a = left.first.getOrElse(index) { 0 }
            val b = right.first.getOrElse(index) { 0 }
            if (a != b) return a.compareTo(b)
        }
        return when {
            left.second == null && right.second == null -> 0
            left.second == null -> 1
            right.second == null -> -1
            else -> left.second!!.compareTo(right.second!!)
        }
    }
}

/** Up to three concise release-note lines for the What's-new box. */
fun appUpdateWhatsNew(body: String?): List<String> {
    if (body.isNullOrBlank()) return emptyList()
    return body.lineSequence()
        .map { line ->
            line.trim()
                .removePrefix("- ").removePrefix("* ").removePrefix("+ ")
                .replace("**", "").replace("`", "")
                .trim()
        }
        .filter { line ->
            line.length > 3 &&
                !line.startsWith("#") &&
                !line.startsWith("Kagiri v", ignoreCase = true) &&
                !line.startsWith("Changes since", ignoreCase = true) &&
                !line.contains("changelog is generated", ignoreCase = true) &&
                !line.contains("Back up", ignoreCase = true) &&
                !line.startsWith("http", ignoreCase = true) &&
                line.lowercase() !in setOf(
                    "what's new", "new", "added", "changed", "fixed",
                    "changelog", "full changelog",
                )
        }
        .map { if (it.length > 120) it.take(117).trimEnd() + "…" else it }
        .take(3)
        .toList()
}

internal data class ReleaseAsset(val name: String, val size: Long)

/**
 * Size shown in the update badge: the APK matching this flavor (Lite vs
 * full), preferring a universal build. Null when no APK asset exists.
 */
internal fun appUpdateAssetSize(
    assets: List<ReleaseAsset>,
    currentVersion: String,
): Long? {
    val apks = assets.filter {
        it.name.endsWith(".apk", ignoreCase = true) && it.size > 0
    }
    if (apks.isEmpty()) return null
    val lite = currentVersion.contains("-lite", ignoreCase = true)
    fun ReleaseAsset.isLite() = name.contains("lite", ignoreCase = true)
    val pool = apks.filter { it.isLite() == lite }.ifEmpty { apks }
    val chosen = pool.firstOrNull {
        it.name.contains("universal", ignoreCase = true)
    } ?: pool.minByOrNull { it.size }
    return chosen?.size
}

fun formatUpdateSize(bytes: Long): String = when {
    bytes >= 1024L * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
    bytes >= 1024 -> "%.0f KB".format(bytes / 1024.0)
    else -> "$bytes B"
}

/** Whether the startup check may hit the network again. */
fun appUpdateCheckDue(lastCheckMs: Long, nowMs: Long): Boolean =
    lastCheckMs <= 0L || nowMs - lastCheckMs >= APP_UPDATE_CHECK_INTERVAL_MS

const val APP_UPDATE_CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000

/** Modal auto-show: only for a version the user has not dismissed. */
fun appUpdateShouldShow(
    update: AppUpdateAvailable?,
    dismissedVersion: String?,
    informationEnabled: Boolean = true,
): Boolean = informationEnabled &&
    update != null && dismissedVersion != update.version

/** Notification: once per version, never for a dismissed version. */
fun appUpdateShouldNotify(
    update: AppUpdateAvailable?,
    dismissedVersion: String?,
    notifiedVersion: String?,
    notificationEnabled: Boolean = true,
): Boolean = notificationEnabled && update != null &&
    dismissedVersion != update.version &&
    notifiedVersion != update.version

/**
 * Persisted update state: dismissed/notified version, last network check,
 * and the cached latest release so the About badge survives restarts
 * inside the throttle window.
 */
class AppUpdateStore(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var dismissedVersion: String?
        get() = prefs.getString(KEY_DISMISSED, null)
        set(value) = prefs.edit().putString(KEY_DISMISSED, value).apply()

    var notifiedVersion: String?
        get() = prefs.getString(KEY_NOTIFIED, null)
        set(value) = prefs.edit().putString(KEY_NOTIFIED, value).apply()

    var lastCheckMs: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHECK, value).apply()

    fun cache(update: AppUpdateAvailable?) {
        prefs.edit().apply {
            if (update == null) {
                remove(KEY_VERSION); remove(KEY_URL)
                remove(KEY_BODY); remove(KEY_SIZE)
            } else {
                putString(KEY_VERSION, update.version)
                putString(KEY_URL, update.url)
                putString(KEY_BODY, update.body)
                putLong(KEY_SIZE, update.sizeBytes ?: -1L)
            }
        }.apply()
    }

    fun cached(currentVersion: String): AppUpdateAvailable? {
        val version = prefs.getString(KEY_VERSION, null) ?: return null
        if (!AppVersion.isNewer(version, currentVersion)) return null
        return AppUpdateAvailable(
            version = version,
            url = prefs.getString(KEY_URL, null) ?: KagiriRelease.ReleasesUrl,
            body = prefs.getString(KEY_BODY, null),
            sizeBytes = prefs.getLong(KEY_SIZE, -1L).takeIf { it > 0 },
        )
    }

    private companion object {
        const val PREFS = "kagiri_app_update"
        const val KEY_DISMISSED = "dismissed_version"
        const val KEY_NOTIFIED = "notified_version"
        const val KEY_LAST_CHECK = "last_check_ms"
        const val KEY_VERSION = "cached_version"
        const val KEY_URL = "cached_url"
        const val KEY_BODY = "cached_body"
        const val KEY_SIZE = "cached_size"
    }
}

/**
 * Real GitHub latest-release check. A failure is an error, never
 * "up to date"; 404 is the honest "no releases yet" state.
 */
suspend fun checkAppUpdate(currentVersion: String): AppUpdateResult =
    withContext(Dispatchers.IO) {
        try {
            val conn = URL(KagiriRelease.LatestReleaseApi)
                .openConnection() as HttpURLConnection
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            conn.setRequestProperty("User-Agent", "Kagiri/$currentVersion")
            conn.connectTimeout = 15_000
            conn.readTimeout = 15_000
            when (val code = conn.responseCode) {
                404 -> AppUpdateResult.NoReleases
                in 200..299 -> {
                    val json = JSONObject(
                        conn.inputStream.bufferedReader().readText(),
                    )
                    val tag = json.optString("tag_name")
                    if (tag.isBlank()) {
                        AppUpdateResult.Error(KagiriLocale.tr("Unreadable release response"))
                    } else if (AppVersion.isNewer(tag, currentVersion)) {
                        val assetsJson = json.optJSONArray("assets")
                        val assets = buildList {
                            if (assetsJson != null) {
                                for (i in 0 until assetsJson.length()) {
                                    val asset = assetsJson.optJSONObject(i)
                                        ?: continue
                                    add(
                                        ReleaseAsset(
                                            name = asset.optString("name"),
                                            size = asset.optLong("size"),
                                        ),
                                    )
                                }
                            }
                        }
                        AppUpdateResult.Available(
                            AppUpdateAvailable(
                                version = tag,
                                url = json.optString("html_url")
                                    .ifBlank { KagiriRelease.ReleasesUrl },
                                body = json.optString("body")
                                    .takeIf { it.isNotBlank() },
                                sizeBytes = appUpdateAssetSize(
                                    assets,
                                    currentVersion,
                                ),
                            ),
                        )
                    } else {
                        AppUpdateResult.UpToDate(tag)
                    }
                }
                else -> AppUpdateResult.Error(KagiriLocale.tr("GitHub returned HTTP %s").format(code))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppUpdateResult.Error(e.message ?: KagiriLocale.tr("Network error"))
        }
    }

object AppUpdateNotifier {
    const val EXTRA_OPEN_APP_UPDATE = "ranarth.kagiri.OPEN_APP_UPDATE"
    private const val CHANNEL_ID = "kagiri_app_updates"
    private const val NOTIFICATION_ID = 4202

    fun notify(context: Context, update: AppUpdateAvailable, currentVersion: String): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        val manager =
            appContext.getSystemService(NotificationManager::class.java) ?: return false
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                KagiriLocale.tr("App updates"),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val intent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_APP_UPDATE, true)
        }
        val pending = PendingIntent.getActivity(
            appContext,
            NOTIFICATION_ID,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = KagiriLocale.tr("Kagiri %s is available. You are on v%s.")
            .format(update.version, currentVersion.removeSuffix("-lite"))
        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(KagiriLocale.tr("Update available"))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        return runCatching {
            NotificationManagerCompat.from(appContext)
                .notify(NOTIFICATION_ID, notification)
        }.isSuccess
    }

    fun cancel(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext)
                .cancel(NOTIFICATION_ID)
        }
    }
}
