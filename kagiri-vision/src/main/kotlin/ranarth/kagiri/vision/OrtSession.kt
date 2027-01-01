package ranarth.kagiri.vision

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import java.io.File
import java.nio.FloatBuffer
import java.nio.LongBuffer
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

object OrtSessions {
    private val environment: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
    private val sessions = ConcurrentHashMap<String, OrtSession>()

    fun sessionFor(modelFile: File): OrtSession {
        val key = modelFile.absolutePath + ":" + modelFile.length() + ":" + modelFile.lastModified()
        return sessions.computeIfAbsent(key) { createSession(modelFile) }
    }

    private fun createSession(modelFile: File): OrtSession {
        require(modelFile.isFile && modelFile.length() > 0) {
            "Model file is missing: ${modelFile.name}"
        }
        val threads = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
        fun options(withXnnpack: Boolean): OrtSession.SessionOptions =
            OrtSession.SessionOptions().apply {
                setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                setIntraOpNumThreads(threads)
                setInterOpNumThreads(1)
                if (withXnnpack) {
                    addXnnpack(
                        mapOf(
                            "intra_op_num_threads" to threads.toString(),
                        ),
                    )
                }
            }
        return try {
            environment.createSession(modelFile.absolutePath, options(withXnnpack = true))
        } catch (error: Exception) {
            environment.createSession(modelFile.absolutePath, options(withXnnpack = false))
        }
    }

    fun closeAll() {
        sessions.values.forEach { session -> runCatching { session.close() } }
        sessions.clear()
    }
}

class OrtRunner(modelFile: File) {
    private val session: OrtSession = OrtSessions.sessionFor(modelFile)
    private val environment: OrtEnvironment = OrtEnvironment.getEnvironment()

    val inputNames: List<String> get() = session.inputNames.toList()

    fun run(inputs: Map<String, OnnxTensor>): OrtSession.Result = session.run(inputs)

    fun floatTensor(data: FloatArray, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(environment, FloatBuffer.wrap(data), shape)

    fun longTensor(data: LongArray, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(environment, LongBuffer.wrap(data), shape)
}

fun OnnxTensor.floatData(): FloatArray {
    val buffer = floatBuffer
    val data = FloatArray(buffer.remaining())
    buffer.get(data)
    return data
}

fun OnnxTensor.longData(): LongArray {
    val buffer = longBuffer
    val data = LongArray(buffer.remaining())
    buffer.get(data)
    return data
}

object BitmapTensors {
    fun scaled(bitmap: Bitmap, width: Int, height: Int): Bitmap {
        if (bitmap.width == width && bitmap.height == height) return bitmap
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    fun crop(bitmap: Bitmap, box: VisionBox, padding: Float = 0f): Bitmap {
        val left = (box.left - padding).roundToInt().coerceIn(0, bitmap.width - 1)
        val top = (box.top - padding).roundToInt().coerceIn(0, bitmap.height - 1)
        val right = (box.right + padding).roundToInt().coerceIn(left + 1, bitmap.width)
        val bottom = (box.bottom + padding).roundToInt().coerceIn(top + 1, bitmap.height)
        return Bitmap.createBitmap(bitmap, left, top, right - left, bottom - top)
    }

    fun rotatedCounterClockwise(bitmap: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(-90f) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun pixels(bitmap: Bitmap): IntArray {
        val argb = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        }
        val pixels = IntArray(argb.width * argb.height)
        argb.getPixels(pixels, 0, argb.width, 0, 0, argb.width, argb.height)
        if (argb !== bitmap) argb.recycle()
        return pixels
    }

    fun chwRgbUnit(bitmap: Bitmap): FloatArray {
        val pixels = pixels(bitmap)
        val plane = bitmap.width * bitmap.height
        val data = FloatArray(plane * 3)
        for (i in pixels.indices) {
            val pixel = pixels[i]
            data[i] = Color.red(pixel) / 255f
            data[plane + i] = Color.green(pixel) / 255f
            data[plane * 2 + i] = Color.blue(pixel) / 255f
        }
        return data
    }

    fun chwBgrNormalized(bitmap: Bitmap, mean: FloatArray, std: FloatArray): FloatArray {
        val pixels = pixels(bitmap)
        val plane = bitmap.width * bitmap.height
        val data = FloatArray(plane * 3)
        for (i in pixels.indices) {
            val pixel = pixels[i]
            data[i] = (Color.blue(pixel) / 255f - mean[0]) / std[0]
            data[plane + i] = (Color.green(pixel) / 255f - mean[1]) / std[1]
            data[plane * 2 + i] = (Color.red(pixel) / 255f - mean[2]) / std[2]
        }
        return data
    }

    fun chwBgrSigned(bitmap: Bitmap): FloatArray {
        val pixels = pixels(bitmap)
        val plane = bitmap.width * bitmap.height
        val data = FloatArray(plane * 3)
        for (i in pixels.indices) {
            val pixel = pixels[i]
            data[i] = Color.blue(pixel) / 127.5f - 1f
            data[plane + i] = Color.green(pixel) / 127.5f - 1f
            data[plane * 2 + i] = Color.red(pixel) / 127.5f - 1f
        }
        return data
    }

    fun mutableCopy(bitmap: Bitmap): Bitmap =
        bitmap.copy(Bitmap.Config.ARGB_8888, true)
            ?: Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).also {
                Canvas(it).drawBitmap(bitmap, 0f, 0f, null)
            }

    fun dominantColor(bitmap: Bitmap, box: VisionBox, ringOnly: Boolean): Pair<Int, Float> {
        val left = box.left.roundToInt().coerceIn(0, bitmap.width - 1)
        val top = box.top.roundToInt().coerceIn(0, bitmap.height - 1)
        val right = box.right.roundToInt().coerceIn(left + 1, bitmap.width)
        val bottom = box.bottom.roundToInt().coerceIn(top + 1, bitmap.height)
        val ring = maxOf(2, ((right - left) * 0.06f).roundToInt())
        val stepX = maxOf(1, (right - left) / 64)
        val stepY = maxOf(1, (bottom - top) / 64)
        val buckets = HashMap<Int, Int>()
        var total = 0
        var y = top
        while (y < bottom) {
            var x = left
            while (x < right) {
                val onRing = x < left + ring || x >= right - ring || y < top + ring || y >= bottom - ring
                if (!ringOnly || onRing) {
                    val pixel = bitmap.getPixel(x, y)
                    val key = Color.rgb(
                        Color.red(pixel) / 16 * 16 + 8,
                        Color.green(pixel) / 16 * 16 + 8,
                        Color.blue(pixel) / 16 * 16 + 8,
                    )
                    buckets[key] = (buckets[key] ?: 0) + 1
                    total++
                }
                x += stepX
            }
            y += stepY
        }
        val best = buckets.maxByOrNull { it.value } ?: return Color.WHITE to 0f
        return best.key to if (total == 0) 0f else best.value.toFloat() / total
    }

    fun fillBox(canvas: Canvas, box: VisionBox, color: Int, paint: Paint = Paint()) {
        paint.color = color
        paint.style = Paint.Style.FILL
        canvas.drawRect(RectF(box.left, box.top, box.right, box.bottom), paint)
    }

    fun clampBox(box: VisionBox, width: Int, height: Int): VisionBox = VisionBox(
        left = box.left.coerceIn(0f, width.toFloat()),
        top = box.top.coerceIn(0f, height.toFloat()),
        right = box.right.coerceIn(0f, width.toFloat()),
        bottom = box.bottom.coerceIn(0f, height.toFloat()),
    )

    fun rectOf(box: VisionBox): Rect = Rect(
        box.left.roundToInt(),
        box.top.roundToInt(),
        box.right.roundToInt(),
        box.bottom.roundToInt(),
    )
}
