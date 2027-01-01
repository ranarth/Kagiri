package ranarth.kagiri.vision

import android.graphics.Bitmap
import java.io.File

interface TextDetector {
    suspend fun detect(page: Bitmap): List<DetectedTextRegion>

    suspend fun detectBubbles(page: Bitmap, direction: ReadingDirection): List<SpeechBubble> =
        BubbleGrouping.group(detect(page), direction)
}

interface OcrEngine {
    suspend fun recognize(page: Bitmap, bubble: SpeechBubble, languageCode: String): OcrBubbleText
}

interface PageTranslator {
    suspend fun translate(texts: List<String>, sourceLanguageCode: String, targetLanguageCode: String): List<String>
}

interface PageInpainter {
    suspend fun inpaint(page: Bitmap, bubbles: List<SpeechBubble>): Bitmap
}

interface BubbleTextRenderer {
    suspend fun render(page: Bitmap, bubbles: List<TranslatedBubble>): Bitmap
}

class KagiriVisionPipeline(
    private val modelsDir: File,
    private val detector: TextDetector? = null,
    private val ocrEngine: OcrEngine? = null,
    private val translator: PageTranslator? = null,
    private val inpainter: PageInpainter? = null,
    private val renderer: BubbleTextRenderer? = null,
    private val renderedCache: RenderedPageCache? = null,
) {
    fun missingStages(): List<String> = buildList {
        if (detector == null) add("text detection")
        if (ocrEngine == null) add("OCR")
        if (translator == null) add("translation")
        if (inpainter == null) add("inpainting")
        if (renderer == null) add("text rendering")
    }

    suspend fun process(page: Bitmap, options: VisionPageOptions, cacheKey: String? = null): Result<VisionPageResult> {
        val availability = KagiriVision.availability(modelsDir, options.sourceLanguageCode)
        if (!availability.isReady) {
            return Result.failure(
                VisionUnavailableException(
                    "Kagiri Vision models are not downloaded yet: missing ${availability.missing.joinToString()}.",
                ),
            )
        }
        val missing = missingStages()
        if (missing.isNotEmpty()) {
            return Result.failure(
                VisionUnavailableException(
                    "Kagiri Vision engine is not available in this build yet: missing ${missing.joinToString()}.",
                ),
            )
        }
        return runCatching {
            val bubbles = detector!!.detectBubbles(page, options.readingDirection)
            val recognized = bubbles.map { bubble ->
                ocrEngine!!.recognize(page, bubble, options.sourceLanguageCode)
            }.filter { it.text.isNotBlank() }
            val masker = GlossaryMasker(options.glossary, options.glossaryCaseSensitive)
            val masked = recognized.map { masker.mask(it.text) }
            val translated = translator!!.translate(
                masked.map { it.text },
                options.sourceLanguageCode,
                options.targetLanguageCode,
            )
            require(translated.size == recognized.size) {
                "Translator returned ${translated.size} results for ${recognized.size} bubbles."
            }
            val translatedBubbles = recognized.mapIndexed { index, source ->
                TranslatedBubble(
                    source = source,
                    translatedText = masker.unmask(translated[index], masked[index].replacements),
                )
            }
            val rendered = if (translatedBubbles.isEmpty()) {
                BitmapTensors.mutableCopy(page)
            } else {
                val cleaned = inpainter!!.inpaint(page, translatedBubbles.map { it.source.bubble })
                renderer!!.render(cleaned, translatedBubbles)
            }
            val cacheFileName = if (cacheKey != null && renderedCache != null) {
                renderedCache.put(cacheKey, rendered)?.name
            } else {
                null
            }
            VisionPageResult(
                bubbles = translatedBubbles,
                renderedCacheFileName = cacheFileName,
                renderedPage = rendered,
            )
        }
    }
}
