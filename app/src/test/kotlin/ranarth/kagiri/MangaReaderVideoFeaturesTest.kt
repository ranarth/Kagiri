package ranarth.kagiri

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import java.io.File
import java.nio.file.Files
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.MangaVisionSource
import ranarth.kagiri.core.mangaVisionSourceLanguage
import ranarth.kagiri.core.normalizeMangaOcrLanguages
import ranarth.kagiri.ui.screens.MangaReaderSettingsDraft
import ranarth.kagiri.ui.screens.MangaTranslationDraft
import ranarth.kagiri.ui.screens.mangaChapterWebUrl
import ranarth.kagiri.ui.screens.mangaModelSizeLabel
import ranarth.kagiri.ui.screens.MangaVisionEngineState
import ranarth.kagiri.ui.screens.MangaVisionModelFilesPresent
import ranarth.kagiri.ui.screens.mangaVisionEngineState
import ranarth.kagiri.ui.screens.mangaVisionModelFilesPresent
import ranarth.kagiri.ui.screens.mangaVisionModelsLabel

@RunWith(RobolectricTestRunner::class)
class MangaReaderVideoFeaturesTest {
    @Test
    fun settingsResetDraftDefaultsDoubleTapToNothing() {
        val draft = MangaReaderSettingsDraft()
        assertEquals("Webtoon", draft.readingMode)
        assertEquals("Nothing", draft.doubleTapAction)
        assertEquals("None", draft.margins)
        assertTrue(draft.pageCounterEnabled)
        assertTrue(draft.floatingNavEnabled)
        assertEquals(1f, draft.brightness)
        assertEquals("None", draft.colorFilter)
        assertEquals(false, draft.fullscreen)
    }

    @Test
    fun mangaDoubleTapDefaultsToNothingAndKeepsSavedZoom() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)
            .edit()
            .remove("manga_double_tap")
            .commit()
        assertEquals("nothing", KagiriSettingsStore(context).mangaDoubleTap)

        KagiriSettingsStore(context).mangaDoubleTap = "zoom"
        assertEquals("zoom", KagiriSettingsStore(context).mangaDoubleTap)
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

    @Test
    fun visionEngineMissingUntilCoreInpaintAndOcrReady() {
        val none = MangaVisionModelFilesPresent()
        assertEquals(
            MangaVisionEngineState.MISSING,
            mangaVisionEngineState("ja", setOf("ja"), none),
        )
        val medium = MangaVisionModelFilesPresent(
            bubbleDetector = true, textDetector = true, inpainter = true,
            mediumRecognizer = true, mediumDictionary = true,
        )
        assertEquals(
            MangaVisionEngineState.READY,
            mangaVisionEngineState("ja", setOf("ja"), medium),
        )
        // Korean needs its own recognizer, medium does not cover it.
        assertEquals(
            MangaVisionEngineState.MISSING,
            mangaVisionEngineState("ko", setOf("ko"), medium),
        )
        // Auto is usable when any enabled language is ready.
        assertEquals(
            MangaVisionEngineState.READY,
            mangaVisionEngineState("auto", setOf("ko", "en"), medium),
        )
        // No OCR enabled / explicit disabled source: normal sheet, not missing overlay.
        assertEquals(
            MangaVisionEngineState.NEEDS_OCR_SELECTION,
            mangaVisionEngineState("auto", emptySet(), none),
        )
        assertEquals(
            MangaVisionEngineState.NEEDS_OCR_SELECTION,
            mangaVisionEngineState("ja", setOf("en"), none),
        )
    }


    @Test
    fun visionModelFilesPresentFindsInstalledLayout() {
        val dir = Files.createTempDirectory("kagiri-models").toFile()
        try {
            fun write(path: String) {
                val file = File(dir, path)
                file.parentFile?.mkdirs()
                file.writeBytes(byteArrayOf(1))
            }
            write("kagiri-vision-core/detector-v4-s_int8.onnx")
            write("kagiri-vision-core/ch_PP-OCRv5_mobile_det.onnx")
            write("kagiri-vision-inpainting/lama-manga_int8.onnx")
            write("ocr-jp-zh-en-id/pp-ocrv6_medium_rec.onnx")
            write("ocr-jp-zh-en-id/dictionary.txt")
            val present = mangaVisionModelFilesPresent(dir)
            assertTrue(present.mediumReady)
            assertEquals(false, present.koreanReady)
        } finally {
            dir.deleteRecursively()
        }
    }
}
