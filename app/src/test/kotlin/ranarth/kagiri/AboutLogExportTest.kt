package ranarth.kagiri

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ranarth.kagiri.data.db.TranslationLogEntity
import ranarth.kagiri.data.formatTranslationLogExport
import ranarth.kagiri.ui.EnglishStrings
import ranarth.kagiri.ui.IndonesianStrings

class AboutLogExportTest {
    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()


    @Test
    fun logExportIncludesDiagnosticsWithoutBookText() {
        val text = formatTranslationLogExport(
            appVersion = "0.1.0-lite (1)",
            entries = listOf(
                TranslationLogEntity(
                    provider = "google_translate",
                    sourceLang = "ja",
                    targetLang = "id",
                    bookId = 7,
                    chapterId = 9,
                    sourcePreview = "private source",
                    translatedPreview = "private translation",
                    sourceChars = 100,
                    translatedChars = 120,
                    durationMs = 250,
                    success = false,
                    errorMessage = "network failed",
                    createdAt = 1_767_225_600_000,
                ),
            ),
        )

        assertTrue(text.contains("Version: 0.1.0-lite (1)"))
        assertTrue(text.contains("provider=google_translate ja->id"))
        assertTrue(text.contains("error=network failed"))
        assertFalse(text.contains("private source"))
        assertFalse(text.contains("private translation"))
    }

    @Test
    fun aboutStringsExistInBothLocales() {
        assertTrue(EnglishStrings.aboutSubtitle.isNotBlank())
        assertTrue(IndonesianStrings.aboutSubtitle.isNotBlank())
        assertTrue(EnglishStrings.exportLogs.isNotBlank())
        assertTrue(IndonesianStrings.exportLogs.isNotBlank())
    }
}
