package ranarth.kagiri.vision

import java.io.File

object KagiriVision {
    const val RENDERED_CACHE_DIR_NAME = "rendered-pages"
    const val RENDERED_CACHE_MAX_BYTES: Long = 300L * 1024L * 1024L
    const val RENDERED_CACHE_MAX_AGE_MS: Long = 15L * 24L * 60L * 60L * 1000L

    fun availability(modelsDir: File, languageCode: String): VisionAvailability {
        val files = modelsDir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") }.orEmpty()
        val core = files.firstOrNull { file ->
            val name = file.name.lowercase()
            "core" in name || "detector" in name || "engine" in name
        }
        val ocr = files.firstOrNull { file ->
            val name = file.name.lowercase()
            "ocr" in name && languageCode.lowercase() in name
        }
        val missing = buildList {
            if (core == null) add("core engine")
            if (ocr == null) add("OCR package for ${languageCode.uppercase()}")
        }
        return VisionAvailability(
            coreModelFile = core,
            ocrModelFile = ocr,
            missing = missing,
        )
    }
}

data class VisionAvailability(
    val coreModelFile: File?,
    val ocrModelFile: File?,
    val missing: List<String>,
) {
    val isReady: Boolean get() = missing.isEmpty()
}

class VisionUnavailableException(message: String) : IllegalStateException(message)
