package ranarth.kagiri.vision

import java.io.File

object KagiriVision {
    const val RENDERED_CACHE_DIR_NAME = "rendered-pages"
    const val RENDERED_CACHE_MAX_BYTES: Long = 300L * 1024L * 1024L
    const val RENDERED_CACHE_MAX_AGE_MS: Long = 15L * 24L * 60L * 60L * 1000L

    fun availability(modelsDir: File, languageCode: String): VisionAvailability {
        val files = resolveModels(modelsDir, languageCode)
        val language = VisionModelLayout.normalizeLanguage(languageCode).uppercase()
        val missing = buildList {
            if (files.bubbleDetector == null) add(VisionModelLayout.BUBBLE_DETECTOR_FILE)
            if (files.textDetector == null) add(VisionModelLayout.TEXT_DETECTOR_FILE)
            if (files.inpainter == null) add(VisionModelLayout.INPAINTER_FILE)
            if (files.recognizer == null) {
                add("${VisionModelLayout.recognizerFileName(languageCode)} (OCR $language)")
            }
            if (files.dictionary == null) {
                add("${VisionModelLayout.DICTIONARY_FILE} (OCR $language)")
            }
        }
        return VisionAvailability(
            coreModelFile = files.bubbleDetector,
            ocrModelFile = files.recognizer,
            missing = missing,
            files = files,
        )
    }
}

data class VisionAvailability(
    val coreModelFile: File?,
    val ocrModelFile: File?,
    val missing: List<String>,
    val files: VisionModelFiles? = null,
) {
    val isReady: Boolean get() = missing.isEmpty()
}

class VisionUnavailableException(message: String) : IllegalStateException(message)
