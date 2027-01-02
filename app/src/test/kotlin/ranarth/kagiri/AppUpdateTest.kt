package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.AppUpdateAvailable
import ranarth.kagiri.core.AppVersion
import ranarth.kagiri.core.ReleaseAsset
import ranarth.kagiri.core.appUpdateAssetSize
import ranarth.kagiri.core.appUpdateCheckDue
import ranarth.kagiri.core.appUpdateShouldNotify
import ranarth.kagiri.core.appUpdateShouldShow
import ranarth.kagiri.core.appUpdateWhatsNew

class AppUpdateTest {
    @Test
    fun semverComparison() {
        assertTrue(AppVersion.isNewer("v0.2.0", "0.1.0"))
        assertTrue(AppVersion.isNewer("0.1.1", "v0.1.0"))
        assertTrue(AppVersion.isNewer("1.0", "0.9.9"))
        assertFalse(AppVersion.isNewer("v0.1.0", "0.1.0"))
        assertFalse(AppVersion.isNewer("0.1.0", "0.2.0"))
        assertFalse(AppVersion.isNewer("0.1", "0.1.0"))
    }

    @Test
    fun liteSuffixIsBuildMarkerNotPrerelease() {
        assertFalse(AppVersion.isNewer("v0.1.0", "0.1.0-lite"))
        assertTrue(AppVersion.isNewer("v0.2.0", "0.1.0-lite"))
    }

    @Test
    fun prereleaseSortsBelowRelease() {
        assertTrue(AppVersion.isNewer("1.0.0", "1.0.0-beta"))
        assertFalse(AppVersion.isNewer("1.0.0-beta", "1.0.0"))
        assertFalse(AppVersion.isNewer("garbage", "0.1.0"))
        assertFalse(AppVersion.isNewer("v1.0.0", "garbage"))
    }

    @Test
    fun checkThrottledToOnceADay() {
        val now = 10L * 24 * 60 * 60 * 1000
        assertTrue(appUpdateCheckDue(0L, now))
        assertFalse(appUpdateCheckDue(now - 60_000, now))
        assertFalse(appUpdateCheckDue(now - 23L * 60 * 60 * 1000, now))
        assertTrue(appUpdateCheckDue(now - 24L * 60 * 60 * 1000, now))
    }

    @Test
    fun dismissedVersionDoesNotShowOrNotifyAgain() {
        val update = AppUpdateAvailable("v0.2.0", "https://example.invalid")
        assertTrue(appUpdateShouldShow(update, null))
        assertTrue(appUpdateShouldShow(update, "v0.1.5"))
        assertFalse(appUpdateShouldShow(update, "v0.2.0"))
        assertFalse(appUpdateShouldShow(null, null))
        assertTrue(appUpdateShouldNotify(update, null, null))
        assertFalse(appUpdateShouldNotify(update, "v0.2.0", null))
        assertFalse(appUpdateShouldNotify(update, null, "v0.2.0"))
        assertTrue(appUpdateShouldNotify(update, null, "v0.1.5"))
        assertFalse(appUpdateShouldNotify(null, null, null))
    }

    @Test
    fun settingsTogglesGateShowAndNotify() {
        val update = AppUpdateAvailable("v0.2.0", "https://example.invalid")
        assertTrue(appUpdateShouldShow(update, null, informationEnabled = true))
        assertFalse(appUpdateShouldShow(update, null, informationEnabled = false))
        assertTrue(
            appUpdateShouldNotify(update, null, null, notificationEnabled = true),
        )
        assertFalse(
            appUpdateShouldNotify(update, null, null, notificationEnabled = false),
        )
    }

    @Test
    fun whatsNewTakesThreeRealLines() {
        val body = """
            ## What's New
            - Faster library loading
            - **Glossary** language pairs are now free
            * Fixed chapter progress
            - Fourth line is dropped
            Full changelog: https://example.invalid
        """.trimIndent()
        assertEquals(
            listOf(
                "Faster library loading",
                "Glossary language pairs are now free",
                "Fixed chapter progress",
            ),
            appUpdateWhatsNew(body),
        )
        assertEquals(emptyList<String>(), appUpdateWhatsNew(null))
        assertEquals(emptyList<String>(), appUpdateWhatsNew("  "))
    }

    @Test
    fun assetSizeMatchesFlavor() {
        val assets = listOf(
            ReleaseAsset("kagiri-0.2.0.apk", 80_000_000),
            ReleaseAsset("kagiri-lite-0.2.0.apk", 16_000_000),
            ReleaseAsset("source.zip", 1_000_000),
        )
        assertEquals(80_000_000L, appUpdateAssetSize(assets, "0.1.0"))
        assertEquals(16_000_000L, appUpdateAssetSize(assets, "0.1.0-lite"))
        assertNull(appUpdateAssetSize(emptyList(), "0.1.0"))
        assertNull(
            appUpdateAssetSize(
                listOf(ReleaseAsset("notes.txt", 10)),
                "0.1.0",
            ),
        )
    }
}
