package ranarth.kagiri.vision

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ComicTextRenderer(
    private val modelsDir: File,
    private val assetManager: AssetManager? = null,
) : BubbleTextRenderer {
    private val typeface: Typeface by lazy { loadTypeface() }

    private fun loadTypeface(): Typeface {
        VisionModelLayout.findFont(modelsDir)?.let { fontFile ->
            runCatching { Typeface.createFromFile(fontFile) }.getOrNull()?.let { return it }
        }
        if (assetManager != null) {
            for (assetPath in listOf(
                "fonts/${VisionModelLayout.FONT_FILE}",
                "fonts/ComicNeue-Regular.ttf",
                VisionModelLayout.FONT_FILE,
            )) {
                runCatching { Typeface.createFromAsset(assetManager, assetPath) }
                    .getOrNull()?.let { return it }
            }
        }
        return Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    override suspend fun render(page: Bitmap, bubbles: List<TranslatedBubble>): Bitmap =
        withContext(Dispatchers.Default) {
            val output = BitmapTensors.mutableCopy(page)
            val canvas = Canvas(output)
            for (translated in bubbles) {
                val text = translated.translatedText.trim()
                if (text.isEmpty()) continue
                val bubble = translated.source.bubble
                val target = targetBox(bubble, page.width, page.height)
                if (target.width < 12f || target.height < 12f) continue
                val (background, _) = BitmapTensors.dominantColor(page, target, ringOnly = false)
                val luminance = (0.299f * Color.red(background) +
                    0.587f * Color.green(background) +
                    0.114f * Color.blue(background)) / 255f
                val textColor = if (luminance > 0.55f) Color.BLACK else Color.WHITE
                val strokeColor = if (textColor == Color.BLACK) Color.WHITE else Color.BLACK
                drawFittedText(canvas, text, target, textColor, strokeColor, bubble.kind)
            }
            output
        }

    private fun targetBox(bubble: SpeechBubble, pageWidth: Int, pageHeight: Int): VisionBox {
        val base = if (bubble.kind == BubbleKind.SPEECH) {
            val box = bubble.effectiveBubbleBox
            val insetX = box.width * 0.10f
            val insetY = box.height * 0.10f
            VisionBox(box.left + insetX, box.top + insetY, box.right - insetX, box.bottom - insetY)
        } else {
            bubble.box.expanded(max(4f, bubble.box.height * 0.08f))
        }
        return BitmapTensors.clampBox(base, pageWidth, pageHeight)
    }

    private fun drawFittedText(
        canvas: Canvas,
        text: String,
        target: VisionBox,
        textColor: Int,
        strokeColor: Int,
        kind: BubbleKind,
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = this@ComicTextRenderer.typeface
            textAlign = Paint.Align.CENTER
        }
        var low = 8f
        var high = max(9f, target.height * 0.9f)
        var bestSize = low
        var bestLines = TextWrap.wrap(text, target.width) { paint.measureText(it) }
        repeat(18) {
            val size = (low + high) / 2f
            paint.textSize = size
            val lines = TextWrap.wrap(text, target.width) { paint.measureText(it) }
            val fitsWidth = lines.all { paint.measureText(it) <= target.width }
            val fitsHeight = lines.size * size * LINE_HEIGHT <= target.height
            if (fitsWidth && fitsHeight) {
                bestSize = size
                bestLines = lines
                low = size
            } else {
                high = size
            }
        }
        paint.textSize = bestSize
        val lineHeight = bestSize * LINE_HEIGHT
        val totalHeight = bestLines.size * lineHeight
        var baseline = target.top + (target.height - totalHeight) / 2f - paint.fontMetrics.ascent
        for (line in bestLines) {
            if (kind == BubbleKind.FREE_TEXT) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = max(1.5f, bestSize * 0.12f)
                paint.color = strokeColor
                canvas.drawText(line, target.centerX, baseline, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = textColor
            canvas.drawText(line, target.centerX, baseline, paint)
            baseline += lineHeight
        }
    }

    private companion object {
        const val LINE_HEIGHT = 1.15f
    }
}
