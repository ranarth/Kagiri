package ranarth.kagiri.vision

import android.content.res.AssetManager
import java.io.File

object VisionModelLayout {
    const val BUBBLE_DETECTOR_FILE = "detector-v4-s_int8.onnx"
    const val TEXT_DETECTOR_FILE = "ch_PP-OCRv5_mobile_det.onnx"
    const val INPAINTER_FILE = "lama-manga_int8.onnx"
    const val REC_MEDIUM_FILE = "pp-ocrv6_medium_rec.onnx"
    const val REC_KOREAN_FILE = "korean_pp-ocrv5_mobile_rec.onnx"
    const val DICTIONARY_FILE = "dictionary.txt"
    const val FONT_FILE = "ComicNeue-Bold.ttf"

    val dictionaryNames = listOf(DICTIONARY_FILE, "dict.txt", "ppocr_keys.txt", "keys.txt")

    fun recognizerFileName(languageCode: String): String =
        if (normalizeLanguage(languageCode) == "ko") REC_KOREAN_FILE else REC_MEDIUM_FILE

    fun normalizeLanguage(languageCode: String): String {
        val base = languageCode.trim().lowercase().substringBefore('-').substringBefore('_')
        return when (base) {
            "jp" -> "ja"
            "kr" -> "ko"
            "cn", "tw", "hk" -> "zh"
            else -> base
        }
    }

    fun findFile(modelsDir: File, fileName: String, preferDirHint: String? = null): File? {
        if (!modelsDir.isDirectory) return null
        val direct = listOf(
            File(modelsDir, fileName),
            File(modelsDir, "core/$fileName"),
            File(modelsDir, "fonts/$fileName"),
        ).firstOrNull { it.isFile && it.length() > 0 }
        val matches = modelsDir.walkTopDown()
            .maxDepth(4)
            .filter { it.isFile && it.name.equals(fileName, ignoreCase = true) && it.length() > 0 }
            .toList()
        if (matches.isEmpty()) return direct
        if (preferDirHint != null) {
            matches.firstOrNull { file ->
                file.parentFile?.name?.lowercase()?.contains(preferDirHint) == true ||
                    file.path.lowercase().contains("/$preferDirHint")
            }?.let { return it }
        }
        return direct ?: matches.minByOrNull { it.path.length }
    }

    fun findDictionary(modelsDir: File, recognizer: File?): File? {
        val siblingDir = recognizer?.parentFile
        if (siblingDir != null) {
            for (name in dictionaryNames) {
                val candidate = File(siblingDir, name)
                if (candidate.isFile && candidate.length() > 0) return candidate
            }
            siblingDir.listFiles()?.firstOrNull {
                it.isFile && it.name.lowercase().endsWith(".txt") && it.length() > 0
            }?.let { return it }
        }
        for (name in dictionaryNames) {
            findFile(modelsDir, name)?.let { return it }
        }
        return null
    }

    fun findFont(modelsDir: File): File? {
        if (!modelsDir.isDirectory) return null
        return findFile(modelsDir, FONT_FILE)
            ?: findFile(modelsDir, "ComicNeue-Regular.ttf")
            ?: modelsDir.walkTopDown().maxDepth(4).firstOrNull {
                it.isFile && it.name.lowercase().startsWith("comicneue") &&
                    (it.name.lowercase().endsWith(".ttf") || it.name.lowercase().endsWith(".otf"))
            }
    }
}

data class VisionModelFiles(
    val bubbleDetector: File?,
    val textDetector: File?,
    val inpainter: File?,
    val recognizer: File?,
    val dictionary: File?,
    val font: File?,
)

fun KagiriVision.resolveModels(modelsDir: File, languageCode: String): VisionModelFiles {
    val language = VisionModelLayout.normalizeLanguage(languageCode)
    val recognizer = VisionModelLayout.findFile(
        modelsDir,
        VisionModelLayout.recognizerFileName(language),
        preferDirHint = language,
    )
    return VisionModelFiles(
        bubbleDetector = VisionModelLayout.findFile(modelsDir, VisionModelLayout.BUBBLE_DETECTOR_FILE),
        textDetector = VisionModelLayout.findFile(modelsDir, VisionModelLayout.TEXT_DETECTOR_FILE),
        inpainter = VisionModelLayout.findFile(modelsDir, VisionModelLayout.INPAINTER_FILE),
        recognizer = recognizer,
        dictionary = VisionModelLayout.findDictionary(modelsDir, recognizer),
        font = VisionModelLayout.findFont(modelsDir),
    )
}

fun KagiriVision.createPipeline(
    modelsDir: File,
    translator: PageTranslator,
    renderedCache: RenderedPageCache? = null,
    assetManager: AssetManager? = null,
): KagiriVisionPipeline = KagiriVisionPipeline(
    modelsDir = modelsDir,
    detector = OgkaluDbNetDetector(modelsDir),
    ocrEngine = PpOcrEngine(modelsDir),
    translator = translator,
    inpainter = LamaInpainter(modelsDir),
    renderer = ComicTextRenderer(modelsDir, assetManager),
    renderedCache = renderedCache,
)

fun KagiriVision.releaseSessions() {
    OrtSessions.closeAll()
}
