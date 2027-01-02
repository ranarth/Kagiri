package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.ui.screens.PageTileCache
import ranarth.kagiri.ui.screens.PageTileKey
import ranarth.kagiri.ui.screens.tileSampleSize
import ranarth.kagiri.ui.screens.visibleTileRects

class TiledMangaPageTest {
    @Test
    fun sampleDropsToNativeWhenZoomed() {
        assertEquals(1, tileSampleSize(1.5f))
        assertEquals(1, tileSampleSize(1.0f))
        assertEquals(2, tileSampleSize(0.5f))
        assertEquals(4, tileSampleSize(0.25f))
        assertEquals(1, tileSampleSize(0f))
    }

    @Test
    fun tallStripTilesCoverOnlyVisibleBand() {
        val rects = visibleTileRects(
            imageWidth = 800,
            imageHeight = 16000,
            visibleLeft = 0f,
            visibleTop = 8000f,
            visibleRight = 800f,
            visibleBottom = 9800f,
            sample = 1,
        )
        assertTrue(rects.isNotEmpty())
        assertTrue(rects.all { it.top >= 7000 && it.bottom <= 11000 })
        assertTrue(rects.any { it.top <= 8000 && it.bottom > 8000 })
        assertTrue(rects.any { it.top < 9800 && it.bottom >= 9800 })
    }

    @Test
    fun tileRectsClampToImageEdges() {
        val rects = visibleTileRects(
            imageWidth = 700,
            imageHeight = 900,
            visibleLeft = 0f,
            visibleTop = 0f,
            visibleRight = 700f,
            visibleBottom = 900f,
            sample = 1,
        )
        assertTrue(rects.all { it.right <= 700 && it.bottom <= 900 })
        assertEquals(700, rects.maxOf { it.right })
        assertEquals(900, rects.maxOf { it.bottom })
    }

    @Test
    fun cacheEvictsOnlyUnreferencedTiles() {
        val recycled = mutableListOf<String>()
        val cache = PageTileCache<String>(
            maxBytes = 100,
            sizeOf = { 60 },
            recycle = { recycled += it },
        )
        val first = PageTileKey("a", 0, 0, 1, false)
        val second = PageTileKey("a", 0, 512, 1, false)
        assertEquals("one", cache.acquire(first) { "one" })
        assertEquals("two", cache.acquire(second) { "two" })
        // Both held: over cap but nothing may be recycled.
        assertTrue(recycled.isEmpty())
        cache.release(first)
        assertEquals(listOf("one"), recycled)
        assertEquals(60, cache.cachedBytes())
        cache.release(second)
    }

}
