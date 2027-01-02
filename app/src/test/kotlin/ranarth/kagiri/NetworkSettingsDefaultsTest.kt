package ranarth.kagiri

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.snapRequestTimeoutSeconds
import ranarth.kagiri.network.NetworkRetryPolicy

@RunWith(RobolectricTestRunner::class)
class NetworkSettingsDefaultsTest {
    @Test
    fun cloudflareBypassAndCoverBackfillDefaultOnAndKeepSavedOff() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)
            .edit()
            .remove("cloudflare_bypass")
            .remove("cover_backfill")
            .commit()

        val fresh = KagiriSettingsStore(context)
        assertTrue(fresh.cloudflareBypass)
        assertTrue(fresh.coverBackfill)

        fresh.cloudflareBypass = false
        fresh.coverBackfill = false
        val reopened = KagiriSettingsStore(context)
        assertFalse(reopened.cloudflareBypass)
        assertFalse(reopened.coverBackfill)
    }

    @Test
    fun requestTimeoutDefaultsTo60SnapsAndAutoRetryDefaultsOn() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)
        prefs.edit()
            .remove("request_timeout_seconds")
            .remove("auto_retry")
            .commit()

        val fresh = KagiriSettingsStore(context)
        assertEquals(60, fresh.requestTimeoutSeconds)
        assertTrue(fresh.autoRetry)

        prefs.edit().putInt("request_timeout_seconds", 40).commit()
        assertEquals(45, KagiriSettingsStore(context).requestTimeoutSeconds)
        prefs.edit().putInt("request_timeout_seconds", 20).commit()
        assertEquals(15, KagiriSettingsStore(context).requestTimeoutSeconds)

        fresh.requestTimeoutSeconds = 100
        assertEquals(60, fresh.requestTimeoutSeconds)
        fresh.autoRetry = false
        assertFalse(KagiriSettingsStore(context).autoRetry)
    }

    @Test
    fun snapRequestTimeoutPicksNearestOption() {
        assertEquals(60, snapRequestTimeoutSeconds(0))
        assertEquals(15, snapRequestTimeoutSeconds(1))
        assertEquals(30, snapRequestTimeoutSeconds(23))
        assertEquals(45, snapRequestTimeoutSeconds(38))
        assertEquals(60, snapRequestTimeoutSeconds(90))
    }

    @Test
    fun retryPolicyRetriesGetNetworkAnd5xxOnly() {
        assertTrue(NetworkRetryPolicy.shouldRetry("GET", null, attempt = 0))
        assertTrue(NetworkRetryPolicy.shouldRetry("GET", 503, attempt = 1))
        assertFalse(NetworkRetryPolicy.shouldRetry("GET", 503, attempt = 2))
        assertFalse(NetworkRetryPolicy.shouldRetry("GET", 404, attempt = 0))
        assertFalse(NetworkRetryPolicy.shouldRetry("POST", 503, attempt = 0))
        assertEquals(400L, NetworkRetryPolicy.backoffMs(1))
        assertEquals(800L, NetworkRetryPolicy.backoffMs(2))
    }
}
