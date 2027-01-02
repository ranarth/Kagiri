package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import android.content.Context
import ranarth.kagiri.core.DEFAULT_PROMPT_PRESET_PROMPT
import ranarth.kagiri.core.DEFAULT_TRANSLATION_PROMPT
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.TranslationPromptPreset
import ranarth.kagiri.core.createPromptPreset
import ranarth.kagiri.core.decodePromptPresets
import ranarth.kagiri.core.deletePromptPreset
import ranarth.kagiri.core.duplicatePromptPreset
import ranarth.kagiri.core.encodePromptPresets
import ranarth.kagiri.core.insertPromptPlaceholder
import ranarth.kagiri.core.renamePromptPreset
import ranarth.kagiri.core.resolveTranslationPrompt
import ranarth.kagiri.core.seedDefaultPromptPreset
import ranarth.kagiri.core.selectedPresetIdForDraft
import ranarth.kagiri.core.translationPromptRowLabel
import ranarth.kagiri.core.updatePromptPreset

@RunWith(RobolectricTestRunner::class)
class TranslationPromptTest {
    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()

    @Test
    fun defaultPromptUsesBothPlaceholdersAndResolvesEnglishNames() {
        assertTrue(DEFAULT_TRANSLATION_PROMPT.contains("{source_language}"))
        assertTrue(DEFAULT_TRANSLATION_PROMPT.contains("{target_language}"))
        assertEquals(
            "Translate the following text from Japanese to Indonesian. " +
                "Reply with the translation only, preserving placeholders, " +
                "line breaks, and formatting.",
            resolveTranslationPrompt("", "ja", "id", englishNames = true),
        )
    }

    @Test
    fun autoSourceAndLocalizedNamesResolve() {
        assertEquals(
            "From the detected source language to Bahasa Indonesia",
            resolveTranslationPrompt(
                "From {source_language} to {target_language}",
                "auto",
                "id",
                englishNames = false,
            ),
        )
        assertEquals(
            "日本語 -> 中文",
            resolveTranslationPrompt(
                "{source_language} -> {target_language}",
                "ja",
                "zh",
                englishNames = false,
            ),
        )
        assertEquals(
            "Japanese -> Chinese",
            resolveTranslationPrompt(
                "{source_language} -> {target_language}",
                "jp",
                "zh",
                englishNames = true,
            ),
        )
    }

    @Test
    fun unknownPlaceholdersStayAndSubstitutionIsNotRecursive() {
        assertEquals(
            "Keep {tone} and {source} for Indonesian",
            resolveTranslationPrompt(
                "Keep {tone} and {source} for {target_language}",
                "en",
                "id",
                englishNames = true,
            ),
        )
        assertEquals(
            "Target: {target_language}",
            resolveTranslationPrompt(
                "Target: {target_language}",
                "en",
                "{target_language}",
                englishNames = true,
            ),
        )
        assertEquals(
            "{target_language} stays literal in the language name position: " +
                "{source_language}",
            resolveTranslationPrompt(
                "{source_language} stays literal in the language name position: " +
                    "{target_language}",
                "{target_language}",
                "{source_language}",
                englishNames = true,
            ),
        )
    }

    @Test
    fun insertPlaceholderAtCursorAndReplacesSelection() {
        assertEquals(
            "From {source_language} please" to 22,
            insertPromptPlaceholder("From  please", 5, 5, "{source_language}"),
        )
        assertEquals(
            "To {target_language}!" to 20,
            insertPromptPlaceholder("To English!", 3, 10, "{target_language}"),
        )
        assertEquals(
            "{source_language}" to 17,
            insertPromptPlaceholder("abc", 99, -5, "{source_language}"),
        )
    }

    @Test
    fun presetCrudKeepsUniqueNamesAndOrder() {
        var presets = createPromptPreset(
            presets = emptyList(),
            id = "one",
            name = "Formal",
            prompt = "Be formal in {target_language}",
            englishNames = true,
        )
        presets = createPromptPreset(
            presets = presets,
            id = "two",
            name = "formal",
            prompt = "Second",
            englishNames = false,
        )
        assertEquals(listOf("Formal", "formal 2"), presets.map { it.name })

        presets = duplicatePromptPreset(presets, "one", "three")
        assertEquals(
            listOf("Formal", "Formal copy", "formal 2"),
            presets.map { it.name },
        )
        assertEquals("Be formal in {target_language}", presets[1].prompt)

        presets = renamePromptPreset(presets, "three", "Formal")
        assertEquals("Formal 3", presets[1].name)

        presets = updatePromptPreset(
            presets = presets,
            presetId = "three",
            name = "Casual",
            prompt = "Be casual",
            englishNames = false,
        )
        assertEquals(
            TranslationPromptPreset("three", "Casual", "Be casual", false),
            presets[1],
        )

        presets = deletePromptPreset(presets, "one")
        assertEquals(listOf("three", "two"), presets.map { it.id })
    }

    @Test
    fun presetJsonRoundTripsAndSkipsBrokenEntries() {
        val presets = listOf(
            TranslationPromptPreset(
                id = "a",
                name = "Quotes \"and\" newline",
                prompt = "Line one\nLine {target_language}",
                englishNames = false,
            ),
        )
        assertEquals(presets, decodePromptPresets(encodePromptPresets(presets)))
        assertEquals(emptyList<TranslationPromptPreset>(), decodePromptPresets("not json"))
        assertEquals(
            listOf(presets.first()),
            decodePromptPresets(
                """[{"id":"","name":"Broken"},{"id":"a","name":"Quotes \"and\" newline",""" +
                    """"prompt":"Line one\nLine {target_language}","englishNames":false},""" +
                    """{"id":"a","name":"Duplicate"}]""",
            ),
        )
    }

    @Test
    fun rowLabelAndSelectedTrackingRequireExactDraftMatch() {
        val preset = TranslationPromptPreset("p1", "Formal", "Prompt", true)
        assertEquals(
            "Default",
            translationPromptRowLabel("", true, "p1", listOf(preset)),
        )
        assertEquals(
            "Formal",
            translationPromptRowLabel("Prompt", true, "p1", listOf(preset)),
        )
        assertEquals(
            "Custom",
            translationPromptRowLabel("Prompt edited", true, "p1", listOf(preset)),
        )
        assertEquals(
            "p1",
            selectedPresetIdForDraft("Prompt", true, "p1", listOf(preset)),
        )
        assertEquals(
            "",
            selectedPresetIdForDraft("Prompt", false, "p1", listOf(preset)),
        )
        assertEquals(
            "",
            selectedPresetIdForDraft("Prompt", true, "missing", listOf(preset)),
        )
    }

    @Test
    fun defaultPresetSeededOnceAndResolvesBothTargetPlaceholders() {
        val seeded = seedDefaultPromptPreset(emptyList())
        assertEquals(1, seeded.size)
        assertEquals("Default", seeded.first().name)
        assertEquals(DEFAULT_PROMPT_PRESET_PROMPT, seeded.first().prompt)
        assertEquals(seeded, seedDefaultPromptPreset(seeded))

        val ownDefault = TranslationPromptPreset("mine", "default", "Mine", true)
        assertEquals(
            listOf(ownDefault),
            seedDefaultPromptPreset(listOf(ownDefault)),
        )

        assertEquals(
            "Translate the following Japanese story text into Indonesian. " +
                "Use natural, fluent Indonesian, not literal or stiff, and " +
                "match each character's way of speaking. Keep the author's " +
                "voice, honorifics, and all names of characters, places, " +
                "skills, items and story terms unchanged.",
            resolveTranslationPrompt(
                DEFAULT_PROMPT_PRESET_PROMPT,
                "ja",
                "id",
                englishNames = true,
            ),
        )
    }

    @Test
    fun settingsStoreSeedsDefaultPresetWithoutTouchingActivePrompt() {
        val prefs = RuntimeEnvironment.getApplication()
            .getSharedPreferences("kagiri_settings", Context.MODE_PRIVATE)
        prefs.edit()
            .remove("translation_prompt_presets")
            .remove("default_translation_prompt_preset_seeded")
            .putString("translation_prompt", "My active prompt")
            .commit()

        val store = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        assertEquals("My active prompt", store.translationPrompt)
        assertEquals(listOf("Default"), store.translationPromptPresets.map { it.name })

        store.translationPromptPresets = deletePromptPreset(
            store.translationPromptPresets,
            store.translationPromptPresets.first().id,
        )
        val reopened = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        assertEquals(
            emptyList<TranslationPromptPreset>(),
            reopened.translationPromptPresets,
        )
    }

    @Test
    fun settingsStorePersistsPresetsAndAppliedPrompt() {
        val store = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        val preset = TranslationPromptPreset("p1", "Formal", "Prompt", false)
        store.translationPromptPresets = listOf(preset)
        store.applyTranslationPrompt(
            prompt = "Prompt",
            englishNames = false,
            selectedPresetId = "p1",
        )

        val reopened = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        assertEquals(listOf(preset), reopened.translationPromptPresets)
        assertEquals("Prompt", reopened.translationPrompt)
        assertEquals(false, reopened.promptEnglishNames)
        assertEquals("p1", reopened.selectedTranslationPromptPresetId)
    }
}
