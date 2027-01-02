package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.MangaVisionSource
import ranarth.kagiri.core.mangaVisionSourceLanguage
import ranarth.kagiri.core.normalizeMangaOcrLanguages
import ranarth.kagiri.ui.screens.MangaReaderSettingsDraft
import ranarth.kagiri.ui.screens.MangaTranslationDraft
import ranarth.kagiri.ui.screens.mangaChapterWebUrl
import ranarth.kagiri.ui.screens.mangaModelSizeLabel
import ranarth.kagiri.ui.screens.mangaVisionModelsLabel

class MangaReaderVideoFeaturesTest {
    @Test
    fun settingsResetDraftIsVideoDefaultsWithDoubleTapZoom() {
        val draft = MangaReaderSettingsDraft()
        assertEquals("Webtoon", draft.readingMode)
        assertEquals("Zoom", draft.doubleTapAction)
        assertEquals("None", draft.margins)
        assertTrue(draft.pageCounterEnabled)
        assertTrue(draft.floatingNavEnabled)
        assertEquals(1f, draft.brightness)
        assertEquals("None", draft.colorFilter)
        assertEquals(false, draft.fullscreen)
    }

    @Test
    fun translationDraftNormalizesModePagesAheadAndOcr() {
        val draft = MangaTranslationDraft(
            enabled = true,
            mode = "something",
            pagesAhead = 99,
            ocrLanguages = setOf("JP", "ko", "xx"),
        ).normalized()
        assertEquals("per_page", draft.mode)
        assertEquals(10, draft.pagesAhead)
        assertEquals(setOf("ja", "ko"), draft.ocrLanguages)
        assertEquals(
            0,
            MangaTranslationDraft(enabled = true, pagesAhead = -3)
                .normalized().pagesAhead,
        )
    }

    @Test
    fun ocrLanguagesDefaultToAllFourWhenUnset() {
        assertEquals(
            setOf("ja", "en", "zh", "ko"),
            normalizeMangaOcrLanguages(null),
        )
        assertEquals(emptySet<String>(), normalizeMangaOcrLanguages(emptySet()))
    }

    @Test
    fun visionSourceGatesDisabledOcrLanguage() {
        assertEquals(
            MangaVisionSource.OcrLanguageDisabled("ja"),
            mangaVisionSourceLanguage("ja", setOf("en"), setOf("ja", "en")),
        )
        assertEquals(
            MangaVisionSource.NoOcrLanguageEnabled,
            mangaVisionSourceLanguage("auto", emptySet(), setOf("ja")),
        )
    }

    @Test
    fun visionSourceAutoPicksReadyEnabledLanguage() {
        assertEquals(
            MangaVisionSource.Ready("ko"),
            mangaVisionSourceLanguage("auto", setOf("en", "ko"), setOf("ko")),
        )
        assertEquals(
            MangaVisionSource.Ready("en"),
            mangaVisionSourceLanguage("en", setOf("en"), emptySet()),
        )
        assertEquals(
            MangaVisionSource.Ready("id"),
            mangaVisionSourceLanguage("id", setOf("en"), emptySet()),
        )
    }

    @Test
    fun visionModelsLabelStates() {
        assertEquals("Ready", mangaVisionModelsLabel(5, 5, false, true))
        assertEquals("Not downloaded", mangaVisionModelsLabel(0, 5, false, true))
        assertEquals("2 / 5 installed", mangaVisionModelsLabel(2, 5, false, true))
        assertEquals("Check", mangaVisionModelsLabel(0, 0, false, false))
        assertEquals("Checking\u2026", mangaVisionModelsLabel(0, 0, true, false))
    }

    @Test
    fun chapterWebUrlOnlyAcceptsHttp() {
        assertEquals(
            "https://example.com/ch/1",
            mangaChapterWebUrl(" https://example.com/ch/1 "),
        )
        assertNull(mangaChapterWebUrl("file:///data/chapter"))
        assertNull(mangaChapterWebUrl(""))
        assertNull(mangaChapterWebUrl("https://"))
    }

    @Test
    fun modelSizeLabelFormats() {
        assertEquals("512 B", mangaModelSizeLabel(512))
        assertEquals("1.5 MB", mangaModelSizeLabel(1536L * 1024L))
    }
}
