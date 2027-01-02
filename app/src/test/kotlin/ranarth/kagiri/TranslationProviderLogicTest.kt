package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.TranslationProviderIds
import ranarth.kagiri.core.TranslationProviderOptions
import ranarth.kagiri.core.bundledGoogleAdvancedKey
import ranarth.kagiri.core.deepLLanguageCode
import ranarth.kagiri.core.googleAdvancedKeys
import ranarth.kagiri.core.deepLTranslateUrl
import ranarth.kagiri.core.normalizeTranslationFallbackProvider
import ranarth.kagiri.core.normalizeTranslationProvider
import ranarth.kagiri.data.openAiChatCompletionsUrl
import ranarth.kagiri.data.splitYandexFreeText
import ranarth.kagiri.data.unescapeHtmlEntities
import ranarth.kagiri.data.translationModelChain

@RunWith(RobolectricTestRunner::class)
class TranslationProviderLogicTest {
    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()


    @Test
    fun endpointBaseUrlBecomesChatCompletions() {
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            openAiChatCompletionsUrl("https://api.openai.com/v1"),
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            openAiChatCompletionsUrl("https://api.openai.com/v1/"),
        )
        assertEquals(
            "https://api.openai.com/v1/chat/completions",
            openAiChatCompletionsUrl("https://api.openai.com"),
        )
        assertEquals(
            "http://192.168.1.10:11434/v1/chat/completions",
            openAiChatCompletionsUrl("http://192.168.1.10:11434/v1"),
        )
        assertEquals(
            "https://example.com/openai/v1/chat/completions",
            openAiChatCompletionsUrl("https://example.com/openai/v1"),
        )
        assertEquals(
            "https://example.com/v1/chat/completions",
            openAiChatCompletionsUrl("https://example.com/v1/chat/completions"),
        )
    }

    @Test
    fun modelChainKeepsOrderDedupesAndCapsAtFiveFallbacks() {
        assertEquals(
            listOf("primary", "a", "b"),
            translationModelChain("primary", "a\n\nb\na\nprimary"),
        )
        assertEquals(
            listOf("primary", "1", "2", "3", "4", "5"),
            translationModelChain("primary", "1\n2\n3\n4\n5\n6"),
        )
        assertEquals(listOf("primary"), translationModelChain("primary", ""))
    }

    @Test
    fun googleAdvancedWorksWithoutUserKeyAndTriesUserKeysFirst() {
        val bundled = bundledGoogleAdvancedKey()
        assertTrue(bundled.isNotBlank())
        assertEquals(listOf(bundled), googleAdvancedKeys(emptyList()))
        assertEquals(listOf(bundled), googleAdvancedKeys(listOf("  ", "")))
        assertEquals(
            listOf("user-key", bundled),
            googleAdvancedKeys(listOf(" user-key ", "user-key")),
        )
        assertFalse(
            TranslationProviderOptions
                .first { it.id == TranslationProviderIds.GOOGLE_ADVANCED }
                .requiresApiKey,
        )
    }

    @Test
    fun providerInventoryHasNineAndNoCloud() {
        assertEquals(9, TranslationProviderOptions.size)
        assertEquals(
            listOf(
                "Google Translate",
                "Google Translate Advanced",
                "Google Gemini API",
                "OpenAI",
                "OpenAI-compatible API",
                "Anthropic API",
                "DeepL API",
                "Yandex Cloud Translate",
                "Yandex Translate (unofficial)",
            ),
            TranslationProviderOptions.map { it.label },
        )
        assertFalse(TranslationProviderOptions.any { "cloud" in it.id && it.id != "yandex_cloud" })
    }

    @Test
    fun savedCloudAndAdvanceMigrateSafely() {
        assertEquals(
            TranslationProviderIds.GOOGLE,
            normalizeTranslationProvider("google_cloud"),
        )
        assertEquals(
            TranslationProviderIds.GOOGLE,
            normalizeTranslationFallbackProvider("cloud"),
        )
        assertEquals(
            TranslationProviderIds.GOOGLE_ADVANCED,
            normalizeTranslationProvider("google_advance"),
        )
        assertEquals(
            TranslationProviderIds.GOOGLE_ADVANCED,
            normalizeTranslationFallbackProvider("advance"),
        )
        assertEquals("off", normalizeTranslationFallbackProvider("off"))
    }

    @Test
    fun apiKeysAreStoredPerProviderWithLegacyFallback() {
        val store = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        store.translationApiKeys = "legacy-key"
        assertEquals("legacy-key", store.translationApiKeysFor("openai_compatible"))
        assertEquals("legacy-key", store.translationApiKeysFor("google_advanced"))
        assertEquals("", store.translationApiKeysFor("gemini"))
        assertEquals("", store.translationApiKeysFor("deepl"))

        store.setTranslationApiKeysFor("openai_compatible", "sk-one\nsk-two")
        assertEquals("sk-one\nsk-two", store.translationApiKeysFor("openai_compatible"))
        assertEquals("legacy-key", store.translationApiKeysFor("google_advanced"))

        store.setTranslationApiKeysFor("google_advance", "advanced-key")
        assertEquals("advanced-key", store.translationApiKeysFor("google_advanced"))
        assertEquals("sk-one\nsk-two", store.translationApiKeysFor("openai_compatible"))

        store.translationProvider = "google_cloud"
        assertEquals("google", store.translationProvider)
        store.translationFallbackProvider = "advance"
        assertEquals("google_advanced", store.translationFallbackProvider)
    }

    @Test
    fun deepLHostAndLanguageMapping() {
        assertEquals(
            "https://api-free.deepl.com/v2/translate",
            deepLTranslateUrl("key:fx"),
        )
        assertEquals(
            "https://api.deepl.com/v2/translate",
            deepLTranslateUrl("key"),
        )
        assertEquals("EN-US", deepLLanguageCode("en", target = true))
        assertEquals("EN", deepLLanguageCode("en", target = false))
        assertEquals("ZH-HANS", deepLLanguageCode("zh-CN", target = true))
        assertEquals("PT-BR", deepLLanguageCode("pt", target = true))
    }

    @Test
    fun yandexFreeChunksAndUnescapes() {
        val chunks = splitYandexFreeText("a".repeat(8000), maxChars = 3500)
        assertTrue(chunks.all { it.length <= 3500 })
        assertEquals(8000, chunks.sumOf { it.length })
        assertEquals(
            "<tag> & \"quote\"",
            unescapeHtmlEntities("&lt;tag&gt; &amp; &quot;quote&quot;"),
        )
    }
}
