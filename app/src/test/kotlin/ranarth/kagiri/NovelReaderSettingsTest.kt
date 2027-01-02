package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.NovelMoreSettings
import ranarth.kagiri.core.NovelStyleSettings
import ranarth.kagiri.core.NovelTranslationOverride
import ranarth.kagiri.core.NovelTtsSettings
import ranarth.kagiri.core.TtsVoicePreset
import ranarth.kagiri.core.decodeLanguagePairs
import ranarth.kagiri.core.decodeNovelMore
import ranarth.kagiri.core.decodeNovelStyle
import ranarth.kagiri.core.decodeNovelTranslationOverride
import ranarth.kagiri.core.decodeNovelTts
import ranarth.kagiri.core.encodeLanguagePairs
import ranarth.kagiri.core.encodeNovelMore
import ranarth.kagiri.core.encodeNovelStyle
import ranarth.kagiri.core.encodeNovelTranslationOverride
import ranarth.kagiri.core.encodeNovelTts
import ranarth.kagiri.core.updatedRecentLanguagePairs
import ranarth.kagiri.core.TranslationLanguages
import ranarth.kagiri.core.normalizeTranslationLanguageCode
import ranarth.kagiri.core.NovelBlock
import ranarth.kagiri.ui.screens.novelPages

class NovelReaderSettingsTest {
    @Test
    fun styleRoundTripsAndNormalizes() {
        val style = NovelStyleSettings(
            fontFamily = "custom",
            customFontPath = "/tmp/My Font.ttf",
            customFontName = "My Font.ttf",
            fontSizeSp = 99,
            lineHeightPercent = 155,
            paragraphSpacingDp = 16,
            letterSpacingEm100 = 4,
            bold = true,
            leftMarginDp = 20,
            rightMarginDp = 22,
            justify = true,
            hyphenation = true,
            textColor = "#FFFFFF",
            backgroundColor = "#111318",
        )
        val decoded = decodeNovelStyle(encodeNovelStyle(style), NovelStyleSettings())
        assertEquals(30, decoded.fontSizeSp)
        assertEquals("My Font.ttf", decoded.customFontName)
        assertTrue(decoded.bold)
        assertTrue(decoded.justify)
        assertEquals("#111318", decoded.backgroundColor)
    }

    @Test
    fun moreAndTranslationOverrideRoundTrip() {
        val more = NovelMoreSettings(
            readingMode = "pages",
            keepScreenOn = true,
            fullscreen = false,
            selectableText = false,
            menuTapCount = 2,
            manualHighlight = true,
        )
        assertEquals(more, decodeNovelMore(encodeNovelMore(more)))
        val override = NovelTranslationOverride("deepl", "ja", "id")
        assertEquals(
            override,
            decodeNovelTranslationOverride(encodeNovelTranslationOverride(override)),
        )
    }

    @Test
    fun ttsPresetsAndFavoritesRoundTrip() {
        val settings = NovelTtsSettings(
            speedPercent = 125,
            pitchPercent = 90,
            enginePackage = "engine.pkg",
            originalVoiceId = "voice|one",
            translationVoiceId = "voice-two",
            miniPlayer = true,
            floatingPlayer = true,
            autoNextChapter = false,
            sleepTimerMinutes = 15,
            favoriteVoiceIds = setOf("voice|one"),
            presets = listOf(
                TtsVoicePreset("Night | voice", "voice|one", "engine.pkg", 125, 90),
            ),
        )
        assertEquals(settings, decodeNovelTts(encodeNovelTts(settings), 100))
    }

    @Test
    fun recentPairsMoveToFrontAndDeduplicate() {
        val updated = updatedRecentLanguagePairs(
            listOf("en" to "id", "ja" to "id"),
            "ja" to "id",
        )
        assertEquals(listOf("ja" to "id", "en" to "id"), updated)
        assertEquals(updated, decodeLanguagePairs(encodeLanguagePairs(updated)))
    }

    @Test
    fun languageCatalogIsFullAndCodesNormalize() {
        assertEquals(32, TranslationLanguages.size)
        assertEquals("ja", normalizeTranslationLanguageCode("jp"))
        assertEquals("zh", normalizeTranslationLanguageCode("zh-CN"))
        assertEquals("id", normalizeTranslationLanguageCode("in"))
        assertEquals("auto", normalizeTranslationLanguageCode(""))
    }

    @Test
    fun pagesKeepImagesSeparateAndSplitLongText() {
        val blocks = listOf(
            0 to NovelBlock.Text("a".repeat(2000)),
            1 to NovelBlock.Text("b".repeat(2000)),
            -1 to NovelBlock.Image("cover.jpg", "Cover"),
            2 to NovelBlock.Text("end"),
        )
        val pages = novelPages(blocks, 17)
        assertEquals(4, pages.size)
        assertTrue(pages[2].single().second is NovelBlock.Image)
    }
}
