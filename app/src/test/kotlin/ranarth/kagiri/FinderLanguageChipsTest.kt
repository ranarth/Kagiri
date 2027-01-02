package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.ui.screens.finderInstalledLanguageCodes

class FinderLanguageChipsTest {
    @Test
    fun onlyInstalledLanguagesAppear() {
        assertEquals(listOf("ID"), finderInstalledLanguageCodes(listOf("id", "id")))
        assertEquals(listOf("ID", "EN"), finderInstalledLanguageCodes(listOf("en", "id")))
        assertEquals(emptyList<String>(), finderInstalledLanguageCodes(listOf("", " ")))
    }

    @Test
    fun languagesUsePreferredOrderThenAlphabetical() {
        assertEquals(
            listOf("ID", "EN", "JP", "AR", "KO", "ES", "FR", "ZH", "RU", "DE", "PT"),
            finderInstalledLanguageCodes(
                listOf("pt", "ru", "zh-tw", "fr", "es", "kr", "ar", "ja", "en", "id", "de"),
            ),
        )
    }
}
