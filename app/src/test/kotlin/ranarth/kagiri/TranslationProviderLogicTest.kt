package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.data.openAiChatCompletionsUrl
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
    fun apiKeysAreStoredPerProviderWithLegacyFallback() {
        val store = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        store.translationApiKeys = "legacy-key"
        assertEquals("legacy-key", store.translationApiKeysFor("openai_compatible"))
        assertEquals("legacy-key", store.translationApiKeysFor("google_cloud"))

        store.setTranslationApiKeysFor("openai_compatible", "sk-one\nsk-two")
        assertEquals("sk-one\nsk-two", store.translationApiKeysFor("openai_compatible"))
        assertEquals("legacy-key", store.translationApiKeysFor("google_cloud"))

        store.setTranslationApiKeysFor("google_cloud", "cloud-key")
        assertEquals("cloud-key", store.translationApiKeysFor("google_cloud"))
        assertEquals("sk-one\nsk-two", store.translationApiKeysFor("openai_compatible"))
    }
}
