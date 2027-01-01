package ranarth.kagiri.vision

import ai.onnxruntime.OnnxTensor
import android.graphics.Bitmap
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class OgkaluDbNetDetector(private val modelsDir: File) : TextDetector {
    override suspend fun detect(page: Bitmap): List<DetectedTextRegion> =
        detectBubbles(page, ReadingDirection.RIGHT_TO_LEFT).flatMap { it.regions }

    override suspend fun detectBubbles(
        page: Bitmap,
        direction: ReadingDirection,
    ): List<SpeechBubble> = withContext(Dispatchers.Default) {
        val files = KagiriVision.resolveModels(modelsDir, "ja")
        val bubbleFile = files.bubbleDetector
            ?: throw VisionUnavailableException("Missing ${VisionModelLayout.BUBBLE_DETECTOR_FILE}")
        val textFile = files.textDetector
            ?: throw VisionUnavailableException("Missing ${VisionModelLayout.TEXT_DETECTOR_FILE}")
        val detections = runOgkalu(page, bubbleFile)
        val lines = runDbNet(page, textFile)
        BubbleAssignment.assign(detections, lines, direction)
    }

    private fun runOgkalu(page: Bitmap, modelFile: File): List<OgkaluDetection> {
        val runner = OrtRunner(modelFile)
        val resized = BitmapTensors.scaled(page, INPUT_SIZE, INPUT_SIZE)
        val imageTensor = runner.floatTensor(
            BitmapTensors.chwRgbUnit(resized),
            longArrayOf(1, 3, INPUT_SIZE.toLong(), INPUT_SIZE.toLong()),
        )
        val sizeTensor = runner.longTensor(
            longArrayOf(page.height.toLong(), page.width.toLong()),
            longArrayOf(1, 2),
        )
        val inputs = linkedMapOf<String, OnnxTensor>()
        for (name in runner.inputNames) {
            inputs[name] = if (name.contains("orig", ignoreCase = true) ||
                name.contains("size", ignoreCase = true)
            ) {
                sizeTensor
            } else {
                imageTensor
            }
        }
        if (inputs.isEmpty()) {
            inputs["images"] = imageTensor
            inputs["orig_target_sizes"] = sizeTensor
        }
        runner.run(inputs).use { result ->
            var labels: LongArray? = null
            var boxes: FloatArray? = null
            var scores: FloatArray? = null
            for (entry in result) {
                val tensor = entry.value as? OnnxTensor ?: continue
                val shape = tensor.info.shape
                val name = entry.key.lowercase()
                when {
                    name.contains("label") -> labels = tensor.longData()
                    name.contains("box") -> boxes = tensor.floatData()
                    name.contains("score") -> scores = tensor.floatData()
                    shape.size == 3 && shape.last() == 4L -> boxes = tensor.floatData()
                    shape.size == 2 && tensor.info.type.toString().contains("INT64") ->
                        labels = tensor.longData()
                    shape.size == 2 -> scores = tensor.floatData()
                }
            }
            val labelData = labels ?: throw IllegalStateException("Bubble detector returned no labels")
            val boxData = boxes ?: throw IllegalStateException("Bubble detector returned no boxes")
            val scoreData = scores ?: throw IllegalStateException("Bubble detector returned no scores")
            return OgkaluPostprocess.filter(labelData, boxData, scoreData, page.width, page.height)
        }
    }

    private fun runDbNet(page: Bitmap, modelFile: File): List<DetectedTextRegion> {
        val scale = minOf(1f, MAX_LONG_SIDE.toFloat() / max(page.width, page.height))
        val targetWidth = multipleOf32((page.width * scale).roundToInt())
        val targetHeight = multipleOf32((page.height * scale).roundToInt())
        val resized = BitmapTensors.scaled(page, targetWidth, targetHeight)
        val runner = OrtRunner(modelFile)
        val input = runner.floatTensor(
            BitmapTensors.chwBgrNormalized(resized, DET_MEAN, DET_STD),
            longArrayOf(1, 3, targetHeight.toLong(), targetWidth.toLong()),
        )
        val inputName = runner.inputNames.firstOrNull() ?: "x"
        runner.run(mapOf(inputName to input)).use { result ->
            val tensor = result[0] as? OnnxTensor
                ?: throw IllegalStateException("Text detector returned no probability map")
            val shape = tensor.info.shape
            val mapHeight = if (shape.size >= 2) shape[shape.size - 2].toInt() else targetHeight
            val mapWidth = if (shape.isNotEmpty()) shape[shape.size - 1].toInt() else targetWidth
            val probabilities = tensor.floatData()
            val scaleX = page.width.toFloat() / mapWidth
            val scaleY = page.height.toFloat() / mapHeight
            return DbPostprocess.extract(probabilities, mapWidth, mapHeight).map { line ->
                DetectedTextRegion(
                    box = BitmapTensors.clampBox(
                        VisionBox(
                            left = line.box.left * scaleX,
                            top = line.box.top * scaleY,
                            right = line.box.right * scaleX,
                            bottom = line.box.bottom * scaleY,
                        ),
                        page.width,
                        page.height,
                    ),
                    confidence = line.score,
                )
            }.filter { it.box.width >= 6f && it.box.height >= 6f }
        }
    }

    private fun multipleOf32(value: Int): Int =
        ((value + 31) / 32 * 32).coerceAtLeast(32)

    private companion object {
        const val INPUT_SIZE = 640
        const val MAX_LONG_SIDE = 1536
        val DET_MEAN = floatArrayOf(0.485f, 0.456f, 0.406f)
        val DET_STD = floatArrayOf(0.229f, 0.224f, 0.225f)
    }
}
