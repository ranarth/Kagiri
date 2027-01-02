package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.ui.EnglishStrings
import ranarth.kagiri.ui.IndonesianStrings
import ranarth.kagiri.ui.KagiriI18nDictionary
import ranarth.kagiri.ui.KagiriLocale
import ranarth.kagiri.ui.tr

class I18nDictionaryTest {
    @Test
    fun dictionaryIsComprehensiveAndNatural() {
        assertTrue(KagiriI18nDictionary.size > 1000)
        assertTrue(KagiriI18nDictionary.values.none { it.isBlank() })
        assertTrue(KagiriI18nDictionary.values.none { it.contains("tidak dapat", ignoreCase = true) })
        assertTrue(KagiriI18nDictionary.values.none { it.contains("Anda") })
    }

    @Test
    fun deepThinkingAndTranslationTuningStayEnglish() {
        assertFalse(KagiriI18nDictionary.containsKey("Deep Thinking"))
        assertFalse(KagiriI18nDictionary.containsKey("Translation Tuning"))
        KagiriLocale.setLanguage("id")
        assertEquals("Deep Thinking", tr("Deep Thinking"))
        assertEquals("Translation Tuning", tr("Translation Tuning"))
        KagiriLocale.setLanguage("en")
    }

    @Test
    fun localeSwitchesHardcodedText() {
        KagiriLocale.setLanguage("id")
        assertEquals("Gagal memuat chapter", tr("Could not load chapter"))
        KagiriLocale.setLanguage("en")
        assertEquals("Could not load chapter", tr("Could not load chapter"))
    }

    @Test
    fun stringSetsAreComplete() {
        assertTrue(IndonesianStrings.isIndonesian)
        assertFalse(EnglishStrings.isIndonesian)
        assertEquals("Library", IndonesianStrings.library)
        assertEquals("Chapter", IndonesianStrings.chapters)
    }
}
