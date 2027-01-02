package ranarth.kagiri

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.images.KagiriImageBounds
import ranarth.kagiri.images.SourceImageLane
import ranarth.kagiri.images.declaredSourceIcon
import ranarth.kagiri.images.declaredSourceOrigins
import ranarth.kagiri.images.imageLaneHostScore
import ranarth.kagiri.images.imageMemoryTrimTarget
import ranarth.kagiri.images.imageResponseMayBeCached
import ranarth.kagiri.images.mergeCookieHeader
import ranarth.kagiri.images.pickImageLane
import ranarth.kagiri.images.selectImageHeaders

class ImageLanePolicyTest {

    @Test
    fun boundsAreTheShippedBudget() {
        assertEquals(24L * 1024 * 1024, KagiriImageBounds.DISK_BYTES)
        val heap256 = 256L * 1024 * 1024
        assertEquals(16L * 1024 * 1024, KagiriImageBounds.imageMemoryCacheBytes(heap256))
        assertEquals(24L * 1024 * 1024, KagiriImageBounds.tileCacheBytes(heap256))
        assertEquals(heap256 / 6, KagiriImageBounds.visionBitmapBytes(heap256))
        val heap512 = 512L * 1024 * 1024
        assertEquals(16L * 1024 * 1024, KagiriImageBounds.imageMemoryCacheBytes(heap512))
        assertEquals(24L * 1024 * 1024, KagiriImageBounds.tileCacheBytes(heap512))
        assertEquals(48L * 1024 * 1024, KagiriImageBounds.visionBitmapBytes(heap512))
        assertEquals(300, KagiriImageBounds.CROSSFADE_MS)
        assertEquals(
            File("/data/files/image_cache"),
            KagiriImageBounds.diskDir(File("/data/files")),
        )
    }

    @Test
    fun errorTextAndAvifBodiesAreRefusedPermanentCache() {
        assertFalse(imageResponseMayBeCached(404, "image/jpeg"))
        assertFalse(imageResponseMayBeCached(403, "text/html"))
        assertFalse(imageResponseMayBeCached(500, null))
        assertFalse(imageResponseMayBeCached(304, "image/png"))
        assertFalse(imageResponseMayBeCached(200, "text/html; charset=utf-8"))
        assertFalse(imageResponseMayBeCached(200, "TEXT/PLAIN"))
        assertFalse(imageResponseMayBeCached(200, "image/avif"))
        assertFalse(imageResponseMayBeCached(200, "image/AVIF; q=0.9"))
    }

    @Test
    fun realImagesAreCacheable() {
        assertTrue(imageResponseMayBeCached(200, "image/jpeg"))
        assertTrue(imageResponseMayBeCached(200, "image/webp"))
        assertTrue(imageResponseMayBeCached(206, "image/png"))
        assertTrue(imageResponseMayBeCached(200, null))
        assertTrue(imageResponseMayBeCached(200, ""))
        assertTrue(imageResponseMayBeCached(200, "application/octet-stream"))
    }

    @Test
    fun memoryTrimIsGradual() {
        val size = 40_000_000L
        assertNull(imageMemoryTrimTarget(size, 5)) // RUNNING_MODERATE
        assertEquals(size * 3 / 4, imageMemoryTrimTarget(size, 10)) // RUNNING_LOW
        assertEquals(size / 2, imageMemoryTrimTarget(size, 15)) // RUNNING_CRITICAL
        assertEquals(size / 2, imageMemoryTrimTarget(size, 20)) // UI_HIDDEN
        assertEquals(size / 2, imageMemoryTrimTarget(size, 40)) // BACKGROUND
        assertEquals(size / 2, imageMemoryTrimTarget(size, 60)) // MODERATE
        assertEquals(0L, imageMemoryTrimTarget(size, 80)) // COMPLETE clears
        assertNull(imageMemoryTrimTarget(0L, 80))
    }

    @Test
    fun laneHostScoring() {
        assertEquals(3, imageLaneHostScore("komiku.org", "www.komiku.org"))
        assertEquals(2, imageLaneHostScore("image.komiku.to", "komiku.to"))
        assertEquals(2, imageLaneHostScore("komiku.to", "v8.komiku.to"))
        assertEquals(1, imageLaneHostScore("13.voratoon.com", "14.voratoon.com"))
        assertEquals(0, imageLaneHostScore("cdn.other.net", "komiku.org"))
        assertEquals(0, imageLaneHostScore("", "komiku.org"))
    }

    @Test
    fun registeredLaneWinsTiesAndBestScoreWinsOverall() {
        val declared = listOf(SourceImageLane("a", "example.com", "https://example.com/"))
        val registered = listOf(
            SourceImageLane("b", "cdn.example.com", "https://b.example/"),
        )
        assertEquals(
            "b",
            pickImageLane("cdn.example.com", registered, declared)?.sourceId,
        )
        assertEquals(
            "a",
            pickImageLane("example.com", emptyList(), declared)?.sourceId,
        )
        assertNull(pickImageLane("unrelated.net", registered, declared))
    }

    @Test
    fun headersFillOnlyGapsAndCookiesNeedALane() {
        val lane = SourceImageLane("komiku", "image.komiku.to", "https://komiku.org/")
        val filled = selectImageHeaders(emptyMap(), lane, "session=abc")
        assertEquals("https://komiku.org/", filled["Referer"])
        assertEquals("session=abc", filled["Cookie"])
        assertTrue(filled["Accept"].orEmpty().contains("image/webp"))

        val explicit = selectImageHeaders(
            mapOf("Referer" to "https://page.example/", "Cookie" to "own=1"),
            lane,
            "session=abc",
        )
        assertEquals("https://page.example/", explicit["Referer"])
        assertEquals("own=1", explicit["Cookie"])

        val noLane = selectImageHeaders(emptyMap(), null, "session=abc")
        assertNull(noLane["Referer"])
        assertNull(noLane["Cookie"])
    }

    @Test
    fun cookieMergePrefersLaterSource() {
        assertEquals(
            "a=1; cf=webview; b=2",
            mergeCookieHeader("a=1; cf=jar", "cf=webview; b=2"),
        )
        assertNull(mergeCookieHeader(null, ""))
        assertEquals("x=y=z", mergeCookieHeader("x=y=z"))
    }

    @Test
    fun scriptDeclarationsSeedLanes() {
        val script = """
            local info = { id = "westmanga", icon = "https://cdn.westmanga.my/i.png" }
            local BASES = { "https://v1.westmanga.my", "https://v1.westmanga.top" }
            local OTHER = "https://unrelated.example/"
        """.trimIndent()
        assertEquals(
            listOf("https://v1.westmanga.my/", "https://v1.westmanga.top/"),
            declaredSourceOrigins(script),
        )
        assertEquals("https://cdn.westmanga.my/i.png", declaredSourceIcon(script))
    }
}
