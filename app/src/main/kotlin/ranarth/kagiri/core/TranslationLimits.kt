package ranarth.kagiri.core

import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlin.math.floor

/**
 * Advanced translation limits, persisted through [KagiriSettingsStore]'s
 * existing translation-limit keys. [charsPerRequest] 0 means Auto: the
 * budget is derived from the provider or model (see
 * [effectiveCharsPerRequest]).
 */
data class TranslationLimits(
    val timeoutSeconds: Int = DEFAULT_TIMEOUT_SECONDS,
    val retryAttempts: Int = DEFAULT_RETRY_ATTEMPTS,
    val charsPerRequest: Int = 0,
    val parallelRequests: Int = DEFAULT_PARALLEL_REQUESTS,
    val maxOutputTokens: Int = DEFAULT_MAX_OUTPUT_TOKENS,
) {
    fun normalized(): TranslationLimits = copy(
        timeoutSeconds = snapTimeoutSeconds(timeoutSeconds),
        retryAttempts = retryAttempts.coerceIn(MIN_RETRY_ATTEMPTS, MAX_RETRY_ATTEMPTS),
        charsPerRequest = snapCharsPerRequest(charsPerRequest),
        parallelRequests = parallelRequests.coerceIn(
            MIN_PARALLEL_REQUESTS,
            MAX_PARALLEL_REQUESTS,
        ),
        maxOutputTokens = snapMaxOutputTokens(maxOutputTokens),
    )

    companion object {
        const val MIN_TIMEOUT_SECONDS = 30
        const val MAX_TIMEOUT_SECONDS = 600
        const val DEFAULT_TIMEOUT_SECONDS = 180
        const val MIN_RETRY_ATTEMPTS = 1
        const val MAX_RETRY_ATTEMPTS = 10
        const val DEFAULT_RETRY_ATTEMPTS = 6
        const val MAX_CHARS_PER_REQUEST = 50_000
        const val MIN_PARALLEL_REQUESTS = 1
        const val MAX_PARALLEL_REQUESTS = 32
        const val DEFAULT_PARALLEL_REQUESTS = 2
        const val MIN_MAX_OUTPUT_TOKENS = 256
        const val MAX_MAX_OUTPUT_TOKENS = 32_768
        const val DEFAULT_MAX_OUTPUT_TOKENS = 4_096

        fun snapTimeoutSeconds(value: Int): Int =
            ((value + 5) / 10 * 10).coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)

        fun snapCharsPerRequest(value: Int): Int =
            (value / 1_000 * 1_000).coerceIn(0, MAX_CHARS_PER_REQUEST)

        fun snapMaxOutputTokens(value: Int): Int =
            ((value + 128) / 256 * 256)
                .coerceIn(MIN_MAX_OUTPUT_TOKENS, MAX_MAX_OUTPUT_TOKENS)
    }
}

/** One-tap presets for the advanced limits. */
enum class TranslationLimitTemplate(
    val label: String,
    val limits: TranslationLimits,
) {
    Default("Default", TranslationLimits(180, 6, 0, 2)),
    OpenRouter("OpenRouter", TranslationLimits(500, 4, 1_000, 2)),
    Gemini("Gemini", TranslationLimits(180, 6, 3_000, 3)),
    PaidApi("Paid API", TranslationLimits(180, 6, 3_000, 4)),
    SlowerFreeApi("Slower FREE API", TranslationLimits(600, 4, 1_000, 1)),
    ;

    companion object {
        /** The preset the current limits exactly match, or null for Custom. */
        fun matching(limits: TranslationLimits): TranslationLimitTemplate? =
            entries.firstOrNull {
                it.limits == limits.normalized()
                    .copy(maxOutputTokens = it.limits.maxOutputTokens)
            }
    }
}

/**
 * Reads and writes the advanced limits through the settings store's existing
 * keys, keeping the stored template name in sync with the derived state
 * (a preset label, or "Custom" after a manual slider change).
 */
class TranslationLimitsStore(private val settingsStore: KagiriSettingsStore) {
    fun load(): TranslationLimits = TranslationLimits(
        timeoutSeconds = settingsStore.translationTimeoutSeconds,
        retryAttempts = settingsStore.translationRetryAttempts,
        charsPerRequest = settingsStore.translationCharsPerRequest,
        parallelRequests = settingsStore.translationParallelRequests,
        maxOutputTokens = settingsStore.translationMaxOutputTokens,
    ).normalized()

    fun save(limits: TranslationLimits): TranslationLimits {
        val normalized = limits.normalized()
        settingsStore.translationTimeoutSeconds = normalized.timeoutSeconds
        settingsStore.translationRetryAttempts = normalized.retryAttempts
        settingsStore.translationCharsPerRequest = normalized.charsPerRequest
        settingsStore.translationParallelRequests = normalized.parallelRequests
        settingsStore.translationMaxOutputTokens = normalized.maxOutputTokens
        settingsStore.limitTemplate =
            TranslationLimitTemplate.matching(normalized)?.label ?: "Custom"
        return normalized
    }
}

/**
 * Character budget for one provider request. An explicit positive
 * [configured] value wins, capped at the endpoint's hard limit for
 * non-LLM providers. Auto (0) derives the limit from the endpoint for
 * non-LLM providers, and from the model's output-token budget for LLM
 * providers (CJK output is denser per token, so it gets a smaller budget).
 */
fun effectiveCharsPerRequest(
    provider: String,
    configured: Int,
    targetLang: String,
    maxOutputTokens: Int = 0,
): Int {
    val hardLimit = when (normalizeTranslationProvider(provider)) {
        // Google Translate is called with the text in the URL query, so its
        // practical budget is lower than the POST-based Advanced endpoint.
        TranslationProviderIds.GOOGLE -> 4_000
        TranslationProviderIds.GOOGLE_ADVANCED -> 8_000
        TranslationProviderIds.DEEPL -> 8_000
        TranslationProviderIds.YANDEX_CLOUD -> 9_000
        // The unofficial widget endpoint is split at 3,500 chars per call.
        TranslationProviderIds.YANDEX_FREE -> 3_500
        else -> null
    }
    if (hardLimit != null) {
        return configured.takeIf { it > 0 }?.coerceAtMost(hardLimit) ?: hardLimit
    }
    configured.takeIf { it > 0 }?.let { return it }
    val defaultMaxOutput = when (normalizeTranslationProvider(provider)) {
        TranslationProviderIds.GEMINI -> 65_536
        TranslationProviderIds.OPENAI -> 16_384
        TranslationProviderIds.ANTHROPIC -> 4_096
        else -> 4_096
    }
    val effectiveMaxOutput = maxOutputTokens.takeIf { it > 0 } ?: defaultMaxOutput
    val charsPerToken = when (targetLang.substringBefore('-').lowercase()) {
        "zh", "ja", "ko" -> 0.5
        else -> 3.5
    }
    return floor(effectiveMaxOutput * charsPerToken / 1.3 * 0.8)
        .toInt()
        .coerceAtLeast(256)
}

/** A chunk of source text plus the separator that followed it originally. */
data class TranslationChunk(
    val text: String,
    val separatorAfter: String = "",
)

/**
 * Splits [text] into chunks of at most [maxChars] characters, preferring
 * paragraph, line, sentence and word boundaries. Joining chunk texts with
 * their [TranslationChunk.separatorAfter] reproduces the original text.
 * Glossary mask tokens (U+E000 index U+E001) are never split.
 */
fun splitTranslationText(text: String, maxChars: Int): List<TranslationChunk> {
    require(maxChars > 0) { "maxChars must be positive" }
    if (text.length <= maxChars) return listOf(TranslationChunk(text))
    val chunks = mutableListOf<TranslationChunk>()
    var start = 0
    while (start < text.length) {
        if (text.length - start <= maxChars) {
            chunks += TranslationChunk(text.substring(start))
            break
        }
        val limit = start + maxChars
        val boundary = findChunkBoundary(text, start, limit)
        chunks += TranslationChunk(
            text = text.substring(start, boundary.textEnd),
            separatorAfter = text.substring(boundary.textEnd, boundary.nextStart),
        )
        start = boundary.nextStart
    }
    return chunks
}

private class ChunkBoundary(val textEnd: Int, val nextStart: Int)

private fun findChunkBoundary(text: String, start: Int, limit: Int): ChunkBoundary {
    val window = text.substring(start, limit)
    // Paragraph break: keep the blank line as the separator.
    val paragraph = window.lastIndexOf("\n\n")
    if (paragraph > window.length / 2) {
        var next = start + paragraph + 2
        while (next < text.length && text[next] == '\n') next++
        return ChunkBoundary(start + paragraph, next)
    }
    val line = window.lastIndexOf('\n')
    if (line > window.length / 2) {
        return ChunkBoundary(start + line, start + line + 1)
    }
    // Sentence end followed by a space.
    var sentence = -1
    for (i in window.length - 2 downTo window.length / 2) {
        if (window[i] in ".!?…" && window[i + 1] == ' ') {
            sentence = i
            break
        }
    }
    if (sentence >= 0) {
        return ChunkBoundary(start + sentence + 1, start + sentence + 2)
    }
    val space = window.lastIndexOf(' ')
    if (space > 0) {
        return ChunkBoundary(start + space, start + space + 1)
    }
    // One very long word: hard cut, but never inside a glossary mask token.
    var cut = limit
    val tokenStart = text.lastIndexOf('\uE000', limit - 1)
    if (tokenStart >= start) {
        val tokenEnd = text.indexOf('\uE001', tokenStart)
        if (tokenEnd >= limit && tokenStart > start) cut = tokenStart
    }
    return ChunkBoundary(cut, cut)
}

/** HTTP failure from a translation provider, carrying its status code. */
class TranslationHttpException(
    val code: Int,
    message: String,
    val retryAfterMs: Long? = null,
) : IOException(message)

/**
 * Whether another attempt can plausibly succeed: rate limits, timeouts and
 * server errors retry; other client errors (bad key, bad request) and
 * configuration errors do not.
 */
fun isRetryableTranslationError(error: Throwable): Boolean = when (error) {
    is TranslationHttpException ->
        error.code == 408 || error.code == 409 || error.code == 425 ||
            error.code == 429 || error.code >= 500
    is IOException -> {
        val code = Regex("""HTTP (\d{3})""").find(error.message.orEmpty())
            ?.groupValues?.get(1)?.toIntOrNull()
        if (code != null) {
            code == 408 || code == 409 || code == 425 || code == 429 || code >= 500
        } else {
            true
        }
    }
    else -> false
}

/** Backoff before retry [attempt] (1-based): 250 ms doubling, capped at 2 s. */
fun translationRetryBackoffMs(attempt: Int): Long =
    250L * (1 shl (attempt.coerceIn(1, 4) - 1))

/**
 * Maps [items] with at most [limit] blocks in flight at once, preserving
 * order. This is the parallel-requests limit for chapter translation.
 */
suspend fun <T, R> mapWithParallelLimit(
    items: List<T>,
    limit: Int,
    block: suspend (T) -> R,
): List<R> {
    val semaphore = Semaphore(
        limit.coerceIn(
            TranslationLimits.MIN_PARALLEL_REQUESTS,
            TranslationLimits.MAX_PARALLEL_REQUESTS,
        ),
    )
    return coroutineScope {
        items.map { item ->
            async {
                semaphore.withPermit { block(item) }
            }
        }.map { it.await() }
    }
}
