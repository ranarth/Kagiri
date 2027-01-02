package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.ui.navigation.KagiriRoute
import ranarth.kagiri.ui.navigation.KagiriTab
import ranarth.kagiri.ui.navigation.bookDetailBackTarget
import ranarth.kagiri.ui.navigation.originForBookDetail

class NavigationBackTest {
    @Test
    fun libraryOriginBacksToLibrary() {
        val origin = originForBookDetail(KagiriRoute.Tab(KagiriTab.LIBRARY), null)
        assertEquals(KagiriRoute.Tab(KagiriTab.LIBRARY), bookDetailBackTarget(origin))
    }

    @Test
    fun sourceCatalogOriginBacksToCatalog() {
        val origin = originForBookDetail(KagiriRoute.SourceBrowse("shinigami"), null)
        assertEquals(KagiriRoute.SourceBrowse("shinigami"), bookDetailBackTarget(origin))
    }

    @Test
    fun anyPluginCatalogOriginBacksToThatCatalog() {
        listOf("manga-plugin", "novel-plugin", "sideloaded.example", "x").forEach { id ->
            val origin = originForBookDetail(KagiriRoute.SourceBrowse(id), null)
            assertEquals(KagiriRoute.SourceBrowse(id), bookDetailBackTarget(origin))
        }
    }

    @Test
    fun finderAndAllUpdatesOriginsAreKept() {
        assertEquals(
            KagiriRoute.Tab(KagiriTab.FINDER),
            bookDetailBackTarget(
                originForBookDetail(KagiriRoute.Tab(KagiriTab.FINDER), null),
            ),
        )
        assertEquals(
            KagiriRoute.AllUpdates("shinigami"),
            bookDetailBackTarget(
                originForBookDetail(KagiriRoute.AllUpdates("shinigami"), null),
            ),
        )
        assertEquals(
            KagiriRoute.Tab(KagiriTab.DASHBOARD),
            bookDetailBackTarget(
                originForBookDetail(KagiriRoute.Tab(KagiriTab.DASHBOARD), null),
            ),
        )
    }

    @Test
    fun readerAndMigrateKeepOriginalOrigin() {
        val catalog = KagiriRoute.SourceBrowse("shinigami")
        assertEquals(
            catalog,
            originForBookDetail(KagiriRoute.MangaReader("1", "Chapter 1"), catalog),
        )
        assertEquals(
            catalog,
            originForBookDetail(KagiriRoute.BookDetail("2"), catalog),
        )
    }

    @Test
    fun missingOriginFallsBackToLibrary() {
        assertEquals(
            KagiriRoute.Tab(KagiriTab.LIBRARY),
            bookDetailBackTarget(null),
        )
        assertEquals(
            KagiriRoute.Tab(KagiriTab.LIBRARY),
            bookDetailBackTarget(KagiriRoute.BookDetail("1")),
        )
    }
}
