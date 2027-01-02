package ranarth.kagiri

import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ranarth.kagiri.core.KagiriSettingsStore
import ranarth.kagiri.core.TranslationHttpException
import ranarth.kagiri.core.TranslationLimitTemplate
import ranarth.kagiri.core.TranslationLimits
import ranarth.kagiri.core.TranslationLimitsStore
import ranarth.kagiri.core.TranslationProviderIds
import ranarth.kagiri.core.effectiveCharsPerRequest
import ranarth.kagiri.core.isRetryableTranslationError
import ranarth.kagiri.core.mapWithParallelLimit
import ranarth.kagiri.core.splitTranslationText
import ranarth.kagiri.core.translationRetryBackoffMs
import ranarth.kagiri.data.openAiMaxTokensField

@RunWith(RobolectricTestRunner::class)
class TranslationLimitsTest {
    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()

    @Test
    fun presetValuesAreExact() {
        assertEquals(
            TranslationLimits(180, 6, 0, 2),
            TranslationLimitTemplate.Default.limits,
        )
        assertEquals(
            TranslationLimits(500, 4, 1_000, 2),
            TranslationLimitTemplate.OpenRouter.limits,
        )
        assertEquals(
            TranslationLimits(180, 6, 3_000, 3),
            TranslationLimitTemplate.Gemini.limits,
        )
        assertEquals(
            TranslationLimits(180, 6, 3_000, 4),
            TranslationLimitTemplate.PaidApi.limits,
        )
        assertEquals(
            TranslationLimits(600, 4, 1_000, 1),
            TranslationLimitTemplate.SlowerFreeApi.limits,
        )
        assertEquals(
            listOf("Default", "OpenRouter", "Gemini", "Paid API", "Slower FREE API"),
            TranslationLimitTemplate.entries.map { it.label },
        )
    }

    @Test
    fun matchingPresetOrCustom() {
        assertEquals(
            TranslationLimitTemplate.Default,
            TranslationLimitTemplate.matching(TranslationLimits()),
        )
        assertEquals(
            TranslationLimitTemplate.Gemini,
            TranslationLimitTemplate.matching(TranslationLimits(180, 6, 3_000, 3)),
        )
        // One manual slider change away from Default is Custom.
        assertNull(
            TranslationLimitTemplate.matching(TranslationLimits(190, 6, 0, 2)),
        )
        assertNull(
            TranslationLimitTemplate.matching(TranslationLimits(180, 6, 0, 3)),
        )
    }

    @Test
    fun normalizedSnapsAndClampsToSliderRanges() {
        assertEquals(
            TranslationLimits(30, 1, 0, 1),
            TranslationLimits(12, 0, 400, 0).normalized(),
        )
        assertEquals(
            TranslationLimits(600, 10, 50_000, 32),
            TranslationLimits(9_999, 99, 99_999, 99).normalized(),
        )
        assertEquals(180, TranslationLimits.snapTimeoutSeconds(184))
        assertEquals(190, TranslationLimits.snapTimeoutSeconds(185))
        assertEquals(3_000, TranslationLimits.snapCharsPerRequest(3_999))
    }

    @Test
    fun limitsPersistAndTemplateNameTracksCustom() {
        val store = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        val limitsStore = TranslationLimitsStore(store)
        limitsStore.save(TranslationLimitTemplate.OpenRouter.limits)
        assertEquals(
            TranslationLimitTemplate.OpenRouter.limits,
            TranslationLimitsStore(
                KagiriSettingsStore(RuntimeEnvironment.getApplication()),
            ).load(),
        )
        assertEquals("OpenRouter", store.limitTemplate)
        limitsStore.save(TranslationLimits(500, 4, 1_000, 3))
        assertEquals("Custom", store.limitTemplate)
        limitsStore.save(TranslationLimitTemplate.Default.limits)
        assertEquals("Default", store.limitTemplate)
    }

    @Test
    fun maxOutputTokensSnapPersistAndIgnoreTemplate() {
        assertEquals(4_096, TranslationLimits().maxOutputTokens)
        assertEquals(256, TranslationLimits.snapMaxOutputTokens(0))
        assertEquals(4_096, TranslationLimits.snapMaxOutputTokens(4_000))
        assertEquals(32_768, TranslationLimits.snapMaxOutputTokens(99_999))
        val store = KagiriSettingsStore(RuntimeEnvironment.getApplication())
        val limitsStore = TranslationLimitsStore(store)
        limitsStore.save(TranslationLimits(maxOutputTokens = 8_192))
        assertEquals(8_192, limitsStore.load().maxOutputTokens)
        // Presets do not cover max output tokens, so they still match.
        assertEquals(
            TranslationLimitTemplate.Default,
            TranslationLimitTemplate.matching(
                TranslationLimits(maxOutputTokens = 8_192),
            ),
        )
        assertEquals("Default", store.limitTemplate)
    }

    @Test
    fun openAiMaxTokensFieldByModel() {
        assertEquals(
            "max_completion_tokens",
            openAiMaxTokensField(TranslationProviderIds.OPENAI, "gpt-5-mini"),
        )
        assertEquals(
            "max_completion_tokens",
            openAiMaxTokensField(TranslationProviderIds.OPENAI, "o3-mini"),
        )
        assertEquals(
            "max_tokens",
            openAiMaxTokensField(TranslationProviderIds.OPENAI, "gpt-4o-mini"),
        )
        assertEquals(
            "max_tokens",
            openAiMaxTokensField(
                TranslationProviderIds.OPENAI_COMPATIBLE,
                "gpt-5-mini",
            ),
        )
    }

    @Test
    fun autoCharsDeriveFromEndpointOrModel() {
        assertEquals(
            4_000,
            effectiveCharsPerRequest(TranslationProviderIds.GOOGLE, 0, "id"),
        )
        assertEquals(
            8_000,
            effectiveCharsPerRequest(TranslationProviderIds.GOOGLE_ADVANCED, 0, "id"),
        )
        assertEquals(
            8_000,
            effectiveCharsPerRequest(TranslationProviderIds.DEEPL, 0, "id"),
        )
        assertEquals(
            9_000,
            effectiveCharsPerRequest(TranslationProviderIds.YANDEX_CLOUD, 0, "id"),
        )
        assertEquals(
            3_500,
            effectiveCharsPerRequest(TranslationProviderIds.YANDEX_FREE, 0, "id"),
        )
        // Explicit values win but stay under the endpoint hard limit.
        assertEquals(
            1_000,
            effectiveCharsPerRequest(TranslationProviderIds.DEEPL, 1_000, "id"),
        )
        assertEquals(
            8_000,
            effectiveCharsPerRequest(TranslationProviderIds.DEEPL, 50_000, "id"),
        )
        // LLM Auto derives from the output-token budget; CJK is denser.
        val latin = effectiveCharsPerRequest(
            TranslationProviderIds.OPENAI_COMPATIBLE,
            0,
            "id",
        )
        val cjk = effectiveCharsPerRequest(
            TranslationProviderIds.OPENAI_COMPATIBLE,
            0,
            "ja",
        )
        assertEquals(8_822, latin)
        assertEquals(1_260, cjk)
        assertEquals(
            3_000,
            effectiveCharsPerRequest(TranslationProviderIds.GEMINI, 3_000, "id"),
        )
    }

    @Test
    fun chunkingRespectsBudgetAndReconstructsText() {
        val paragraph = (1..40).joinToString(" ") { "Sentence number $it ends here." }
        val text = "$paragraph\n\n$paragraph\n$paragraph"
        val chunks = splitTranslationText(text, 300)
        assertTrue(chunks.size > 3)
        assertTrue(chunks.all { it.text.length <= 300 })
        assertEquals(
            text,
            chunks.joinToString("") { it.text + it.separatorAfter },
        )
        assertEquals(
            listOf(text),
            splitTranslationText(text, text.length).map { it.text },
        )
    }

    @Test
    fun chunkingNeverSplitsGlossaryMaskToken() {
        val token = "\uE00012\uE001"
        val text = "a".repeat(95) + token + "b".repeat(95)
        val chunks = splitTranslationText(text, 100)
        assertTrue(chunks.any { it.text.contains(token) })
        assertEquals(
            text,
            chunks.joinToString("") { it.text + it.separatorAfter },
        )
    }

    @Test
    fun retryableErrorsAndBackoff() {
        assertTrue(isRetryableTranslationError(TranslationHttpException(429, "HTTP 429")))
        assertTrue(isRetryableTranslationError(TranslationHttpException(503, "HTTP 503")))
        assertTrue(isRetryableTranslationError(TranslationHttpException(408, "HTTP 408")))
        assertFalse(isRetryableTranslationError(TranslationHttpException(400, "HTTP 400")))
        assertFalse(isRetryableTranslationError(TranslationHttpException(401, "HTTP 401")))
        assertFalse(isRetryableTranslationError(TranslationHttpException(403, "HTTP 403")))
        assertTrue(isRetryableTranslationError(IOException("timeout")))
        assertTrue(isRetryableTranslationError(IOException("HTTP 500 from provider")))
        assertFalse(isRetryableTranslationError(IOException("HTTP 404 from provider")))
        assertFalse(isRetryableTranslationError(IllegalStateException("needs API key")))
        assertEquals(250L, translationRetryBackoffMs(1))
        assertEquals(500L, translationRetryBackoffMs(2))
        assertEquals(1_000L, translationRetryBackoffMs(3))
        assertEquals(2_000L, translationRetryBackoffMs(4))
        assertEquals(2_000L, translationRetryBackoffMs(9))
    }

    @Test
    fun parallelLimitBoundsInFlightWorkAndKeepsOrder() = runBlocking {
        val inFlight = AtomicInteger(0)
        val maxInFlight = AtomicInteger(0)
        val results = mapWithParallelLimit((1..12).toList(), limit = 3) { value ->
            val now = inFlight.incrementAndGet()
            maxInFlight.updateAndGet { maxOf(it, now) }
            delay(20)
            inFlight.decrementAndGet()
            value * 2
        }
        assertEquals((1..12).map { it * 2 }, results)
        assertTrue("max in flight was ${maxInFlight.get()}", maxInFlight.get() <= 3)
        assertTrue("work did not run in parallel", maxInFlight.get() > 1)
    }
}
