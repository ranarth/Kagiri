package ranarth.kagiri.vision

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LamaInpainter(private val modelsDir: File) : PageInpainter {
    override suspend fun inpaint(page: Bitmap, bubbles: List<SpeechBubble>): Bitmap =
        withContext(Dispatchers.Default) {
            if (bubbles.isEmpty()) return@withContext BitmapTensors.mutableCopy(page)
            val output = BitmapTensors.mutableCopy(page)
            val canvas = Canvas(output)
            val paint = Paint().apply { style = Paint.Style.FILL }
            val lamaBubbles = mutableListOf<SpeechBubble>()
            for (bubble in bubbles) {
                val (ringColor, ringShare) = BitmapTensors.dominantColor(
                    page,
                    bubble.effectiveBubbleBox,
                    ringOnly = true,
                )
                val plain = bubble.kind == BubbleKind.SPEECH && ringShare >= PLAIN_RING_SHARE
                if (plain) {
                    paint.color = ringColor
                    for (region in bubble.regions) {
                        canvas.drawRect(
                            RectF(
                                region.box.left - maskPadding(region.box),
                                region.box.top - maskPadding(region.box),
                                region.box.right + maskPadding(region.box),
                                region.box.bottom + maskPadding(region.box),
                            ),
                            paint,
                        )
                    }
                } else {
                    lamaBubbles += bubble
                }
            }
            if (lamaBubbles.isNotEmpty()) {
                val modelFile = KagiriVision.resolveModels(modelsDir, "ja").inpainter
                if (modelFile == null) {
                    for (bubble in lamaBubbles) {
                        val (color, _) = BitmapTensors.dominantColor(
                            page,
                            bubble.effectiveBubbleBox,
                            ringOnly = true,
                        )
                        paint.color = color
                        for (region in bubble.regions) {
                            canvas.drawRect(
                                RectF(
                                    region.box.left - maskPadding(region.box),
                                    region.box.top - maskPadding(region.box),
                                    region.box.right + maskPadding(region.box),
                                    region.box.bottom + maskPadding(region.box),
                                ),
                                paint,
                            )
                        }
                    }
                } else {
                    for (cluster in cluster(lamaBubbles)) {
                        inpaintCluster(page, output, cluster, modelFile)
                    }
                }
            }
            output
        }

    private fun cluster(bubbles: List<SpeechBubble>): List<List<SpeechBubble>> {
        val clusters = mutableListOf<MutableList<SpeechBubble>>()
        for (bubble in bubbles.sortedBy { it.box.top }) {
            val target = clusters.firstOrNull { existing ->
                val union = existing.map { it.box }.reduce { acc, box -> acc.union(box) }
                    .union(bubble.box)
                max(union.width, union.height) <= MAX_CLUSTER_SIDE &&
                    union.expanded(64f).overlaps(bubble.box)
            }
            if (target != null) target += bubble else clusters += mutableListOf(bubble)
        }
        return clusters
    }

    private fun inpaintCluster(
        page: Bitmap,
        output: Bitmap,
        cluster: List<SpeechBubble>,
        modelFile: File,
    ) {
        val maskBoxes = cluster.flatMap { bubble ->
            bubble.regions.map { region ->
                val pad = maskPadding(region.box)
                VisionBox(
                    region.box.left - pad,
                    region.box.top - pad,
                    region.box.right + pad,
                    region.box.bottom + pad,
                )
            }
        }
        if (maskBoxes.isEmpty()) return
        val maskUnion = maskBoxes.reduce { acc, box -> acc.union(box) }
        val context = max(maskUnion.width, maskUnion.height) * 0.45f + 24f
        val cropBox = squareCrop(maskUnion.expanded(context), page.width, page.height)
        val crop = BitmapTensors.crop(page, cropBox)
        val resized = BitmapTensors.scaled(crop, MODEL_SIZE, MODEL_SIZE)
        val scaleX = MODEL_SIZE.toFloat() / crop.width
        val scaleY = MODEL_SIZE.toFloat() / crop.height
        val mask = BooleanArray(MODEL_SIZE * MODEL_SIZE)
        for (box in maskBoxes) {
            val left = ((box.left - cropBox.left) * scaleX).roundToInt().coerceIn(0, MODEL_SIZE - 1)
            val top = ((box.top - cropBox.top) * scaleY).roundToInt().coerceIn(0, MODEL_SIZE - 1)
            val right = ((box.right - cropBox.left) * scaleX).roundToInt().coerceIn(left + 1, MODEL_SIZE)
            val bottom = ((box.bottom - cropBox.top) * scaleY).roundToInt().coerceIn(top + 1, MODEL_SIZE)
            for (y in top until bottom) {
                for (x in left until right) mask[y * MODEL_SIZE + x] = true
            }
        }
        val pixels = BitmapTensors.pixels(resized)
        val plane = MODEL_SIZE * MODEL_SIZE
        val input = FloatArray(plane * 4)
        for (i in pixels.indices) {
            if (mask[i]) {
                input[plane * 3 + i] = 1f
            } else {
                input[i] = Color.red(pixels[i]) / 255f
                input[plane + i] = Color.green(pixels[i]) / 255f
                input[plane * 2 + i] = Color.blue(pixels[i]) / 255f
            }
        }
        val runner = OrtRunner(modelFile)
        val tensor = runner.floatTensor(
            input,
            longArrayOf(1, 4, MODEL_SIZE.toLong(), MODEL_SIZE.toLong()),
        )
        val inputName = runner.inputNames.firstOrNull() ?: "input"
        val resultData = runner.run(mapOf(inputName to tensor)).use { result ->
            val outputTensor = result[0] as? ai.onnxruntime.OnnxTensor
                ?: throw IllegalStateException("Inpainter returned no output")
            outputTensor.floatData()
        }
        require(resultData.size >= plane * 3) { "Inpainter output is smaller than [1,3,512,512]" }
        val inpaintedPixels = IntArray(plane)
        for (i in 0 until plane) {
            inpaintedPixels[i] = Color.rgb(
                (resultData[i] * 255f).roundToInt().coerceIn(0, 255),
                (resultData[plane + i] * 255f).roundToInt().coerceIn(0, 255),
                (resultData[plane * 2 + i] * 255f).roundToInt().coerceIn(0, 255),
            )
        }
        val inpainted = Bitmap.createBitmap(inpaintedPixels, MODEL_SIZE, MODEL_SIZE, Bitmap.Config.ARGB_8888)
        val restored = BitmapTensors.scaled(inpainted, crop.width, crop.height)
        val maskBitmap = Bitmap.createBitmap(crop.width, crop.height, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(maskBitmap)
        val maskPaint = Paint().apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        for (box in maskBoxes) {
            maskCanvas.drawRect(
                RectF(
                    box.left - cropBox.left,
                    box.top - cropBox.top,
                    box.right - cropBox.left,
                    box.bottom - cropBox.top,
                ),
                maskPaint,
            )
        }
        val cropLeft = cropBox.left.roundToInt()
        val cropTop = cropBox.top.roundToInt()
        val maskPixels = BitmapTensors.pixels(maskBitmap)
        val restoredPixels = BitmapTensors.pixels(restored)
        val outputPixels = IntArray(crop.width * crop.height)
        output.getPixels(outputPixels, 0, crop.width, cropLeft, cropTop, crop.width, crop.height)
        for (i in outputPixels.indices) {
            if (Color.alpha(maskPixels[i]) > 0) {
                outputPixels[i] = restoredPixels[i]
            }
        }
        output.setPixels(outputPixels, 0, crop.width, cropLeft, cropTop, crop.width, crop.height)
    }

    private fun squareCrop(box: VisionBox, pageWidth: Int, pageHeight: Int): VisionBox {
        val side = max(box.width, box.height).coerceAtMost(max(pageWidth, pageHeight).toFloat())
        var left = box.centerX - side / 2f
        var top = box.centerY - side / 2f
        left = left.coerceIn(0f, max(0f, pageWidth - side))
        top = top.coerceIn(0f, max(0f, pageHeight - side))
        return VisionBox(
            left = left,
            top = top,
            right = (left + side).coerceAtMost(pageWidth.toFloat()),
            bottom = (top + side).coerceAtMost(pageHeight.toFloat()),
        )
    }

    private fun maskPadding(box: VisionBox): Float =
        max(3f, minOf(box.width, box.height) * 0.18f)

    private companion object {
        const val MODEL_SIZE = 512
        const val MAX_CLUSTER_SIDE = 900f
        const val PLAIN_RING_SHARE = 0.82f
    }
}
