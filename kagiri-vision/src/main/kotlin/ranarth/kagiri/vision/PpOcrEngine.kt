package ranarth.kagiri.vision

import android.graphics.Bitmap
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PpOcrEngine(private val modelsDir: File) : OcrEngine {
    private val dictionaries = mutableMapOf<String, List<String>>()

    override suspend fun recognize(
        page: Bitmap,
        bubble: SpeechBubble,
        languageCode: String,
    ): OcrBubbleText = withContext(Dispatchers.Default) {
        val language = VisionModelLayout.normalizeLanguage(languageCode)
        val files = KagiriVision.resolveModels(modelsDir, language)
        val recognizerFile = files.recognizer ?: throw VisionUnavailableException(
            "Missing ${VisionModelLayout.recognizerFileName(language)} (OCR ${language.uppercase()})",
        )
        val dictionaryFile = files.dictionary ?: throw VisionUnavailableException(
            "Missing ${VisionModelLayout.DICTIONARY_FILE} (OCR ${language.uppercase()})",
        )
        val dictionary = synchronized(dictionaries) {
            dictionaries.getOrPut(dictionaryFile.absolutePath) {
                dictionaryFile.readLines(Charsets.UTF_8).map { it.trimEnd('\r') }
            }
        }
        val direction = if (language == "ja") {
            ReadingDirection.RIGHT_TO_LEFT
        } else {
            ReadingDirection.LEFT_TO_RIGHT
        }
        val ordered = BubbleAssignment.orderLines(bubble.regions, direction)
        val vertical = BubbleAssignment.isVertical(ordered)
        val crops = ordered.map { region ->
            val padding = max(3f, minOf(region.box.width, region.box.height) * 0.12f)
            var crop = BitmapTensors.crop(page, region.box, padding)
            if (vertical || crop.height > crop.width * 1.6f) {
                crop = BitmapTensors.rotatedCounterClockwise(crop)
            }
            resizeForRecognizer(crop)
        }
        if (crops.isEmpty()) {
            return@withContext OcrBubbleText(bubble, emptyList(), "", 0f)
        }
        val batchWidth = crops.maxOf { it.width }
        val batch = FloatArray(crops.size * 3 * REC_HEIGHT * batchWidth) { 1f }
        crops.forEachIndexed { index, crop ->
            val data = BitmapTensors.chwBgrSigned(crop)
            val plane = REC_HEIGHT * crop.width
            val batchPlane = REC_HEIGHT * batchWidth
            for (channel in 0 until 3) {
                for (y in 0 until REC_HEIGHT) {
                    System.arraycopy(
                        data,
                        channel * plane + y * crop.width,
                        batch,
                        index * 3 * batchPlane + channel * batchPlane + y * batchWidth,
                        crop.width,
                    )
                }
            }
        }
        val runner = OrtRunner(recognizerFile)
        val input = runner.floatTensor(
            batch,
            longArrayOf(crops.size.toLong(), 3, REC_HEIGHT.toLong(), batchWidth.toLong()),
        )
        val inputName = runner.inputNames.firstOrNull() ?: "x"
        val lines = runner.run(mapOf(inputName to input)).use { result ->
            val tensor = result[0] as? ai.onnxruntime.OnnxTensor
                ?: throw IllegalStateException("OCR recognizer returned no output")
            val shape = tensor.info.shape
            require(shape.size == 3) { "OCR recognizer output must be [N,T,C], got ${shape.toList()}" }
            val timeSteps = shape[1].toInt()
            val classCount = shape[2].toInt()
            val charset = CtcDecoder.charsetFor(dictionary, classCount)
            val logits = tensor.floatData()
            ordered.mapIndexed { index, region ->
                val slice = logits.copyOfRange(
                    index * timeSteps * classCount,
                    (index + 1) * timeSteps * classCount,
                )
                val decoded = CtcDecoder.decode(slice, timeSteps, classCount, charset)
                OcrLine(
                    text = decoded.text.trim(),
                    box = region.box,
                    confidence = decoded.confidence,
                )
            }
        }
        val kept = lines.filter { it.text.isNotBlank() }
        val separator = if (language == "ja" || language == "zh") "" else " "
        OcrBubbleText(
            bubble = bubble,
            lines = kept,
            text = kept.joinToString(separator) { it.text },
            confidence = if (kept.isEmpty()) 0f else kept.map { it.confidence }.average().toFloat(),
        )
    }

    private fun resizeForRecognizer(crop: Bitmap): Bitmap {
        val width = (crop.width.toFloat() * REC_HEIGHT / crop.height)
            .roundToInt()
            .coerceIn(16, MAX_REC_WIDTH)
        return BitmapTensors.scaled(crop, width, REC_HEIGHT)
    }

    private companion object {
        const val REC_HEIGHT = 48
        const val MAX_REC_WIDTH = 1280
    }
}
