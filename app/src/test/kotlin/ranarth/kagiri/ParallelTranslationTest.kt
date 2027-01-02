package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.core.NovelTextKind
import ranarth.kagiri.core.migrateLegacyNovelTranslationMode
import ranarth.kagiri.core.normalizeParallelTranslationMode
import ranarth.kagiri.core.novelTranslationDisplayOrder

class ParallelTranslationTest {
    @Test
    fun legacyStoredModesNormalize() {
        assertEquals("off", normalizeParallelTranslationMode("off"))
        assertEquals("off", normalizeParallelTranslationMode("replace"))
        assertEquals("original_first", normalizeParallelTranslationMode("bilingual"))
        assertEquals(
            "translation_first",
            normalizeParallelTranslationMode("translation_first"),
        )
        assertEquals(
            "original_first",
            normalizeParallelTranslationMode("original_first"),
        )
        assertEquals("off", normalizeParallelTranslationMode(null))
        assertEquals("off", normalizeParallelTranslationMode("unknown"))
    }

    @Test
    fun legacyDisplayAndParallelCombinationsMigrate() {
        assertEquals(
            "translation_first",
            migrateLegacyNovelTranslationMode("bilingual", "translation_first"),
        )
        assertEquals(
            "original_first",
            migrateLegacyNovelTranslationMode("bilingual", "original_first"),
        )
        assertEquals(
            "original_first",
            migrateLegacyNovelTranslationMode("bilingual", "off"),
        )
        assertEquals(
            "original_first",
            migrateLegacyNovelTranslationMode("bilingual", null),
        )
        assertEquals(
            "off",
            migrateLegacyNovelTranslationMode("replace", "translation_first"),
        )
        assertEquals(
            "off",
            migrateLegacyNovelTranslationMode("off", null),
        )
        assertEquals(
            "off",
            migrateLegacyNovelTranslationMode("off", "off"),
        )
        assertEquals(
            "original_first",
            migrateLegacyNovelTranslationMode("off", "original_first"),
        )
    }

    @Test
    fun unifiedOrderCoversReplaceBilingualAndDisabled() {
        assertEquals(
            listOf(NovelTextKind.ORIGINAL),
            novelTranslationDisplayOrder(false, "original_first", true),
        )
        assertEquals(
            listOf(NovelTextKind.TRANSLATION),
            novelTranslationDisplayOrder(true, "off", true),
        )
        assertEquals(
            listOf(NovelTextKind.TRANSLATION),
            novelTranslationDisplayOrder(true, "replace", true),
        )
        assertEquals(
            listOf(NovelTextKind.TRANSLATION, NovelTextKind.ORIGINAL),
            novelTranslationDisplayOrder(true, "translation_first", true),
        )
        assertEquals(
            listOf(NovelTextKind.ORIGINAL, NovelTextKind.TRANSLATION),
            novelTranslationDisplayOrder(true, "original_first", true),
        )
        assertEquals(
            listOf(NovelTextKind.ORIGINAL, NovelTextKind.TRANSLATION),
            novelTranslationDisplayOrder(true, "bilingual", true),
        )
        assertEquals(
            listOf(NovelTextKind.ORIGINAL),
            novelTranslationDisplayOrder(true, "off", false),
        )
    }
}
