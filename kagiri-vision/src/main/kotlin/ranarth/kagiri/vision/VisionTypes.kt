package ranarth.kagiri.vision

import kotlin.math.max
import kotlin.math.min

data class VisionBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f

    fun union(other: VisionBox): VisionBox = VisionBox(
        left = min(left, other.left),
        top = min(top, other.top),
        right = max(right, other.right),
        bottom = max(bottom, other.bottom),
    )

    fun expanded(padding: Float): VisionBox = VisionBox(
        left = left - padding,
        top = top - padding,
        right = right + padding,
        bottom = bottom + padding,
    )

    fun overlaps(other: VisionBox): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top

    fun verticalOverlapRatio(other: VisionBox): Float {
        val overlap = min(bottom, other.bottom) - max(top, other.top)
        val smaller = min(height, other.height)
        return if (smaller <= 0f) 0f else (overlap / smaller).coerceIn(0f, 1f)
    }
}

data class DetectedTextRegion(
    val box: VisionBox,
    val confidence: Float,
    val angleDegrees: Float = 0f,
)

enum class BubbleKind { SPEECH, FREE_TEXT }

data class SpeechBubble(
    val box: VisionBox,
    val regions: List<DetectedTextRegion>,
    val bubbleBox: VisionBox? = null,
    val kind: BubbleKind = BubbleKind.SPEECH,
) {
    val effectiveBubbleBox: VisionBox get() = bubbleBox ?: box
}

data class OcrLine(
    val text: String,
    val box: VisionBox,
    val confidence: Float,
)

data class OcrBubbleText(
    val bubble: SpeechBubble,
    val lines: List<OcrLine>,
    val text: String,
    val confidence: Float,
)

data class TranslatedBubble(
    val source: OcrBubbleText,
    val translatedText: String,
)

enum class ReadingDirection {
    RIGHT_TO_LEFT,
    LEFT_TO_RIGHT,
}

data class VisionPageOptions(
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val readingDirection: ReadingDirection = ReadingDirection.RIGHT_TO_LEFT,
    val glossary: Map<String, String> = emptyMap(),
    val glossaryCaseSensitive: Boolean = false,
)

data class VisionPageResult(
    val bubbles: List<TranslatedBubble>,
    val renderedCacheFileName: String?,
    val renderedPage: android.graphics.Bitmap? = null,
)

object BubbleGrouping {
    fun group(
        regions: List<DetectedTextRegion>,
        direction: ReadingDirection,
        proximityFactor: Float = 0.6f,
    ): List<SpeechBubble> {
        if (regions.isEmpty()) return emptyList()
        val remaining = regions.sortedWith(readingOrder(direction)).toMutableList()
        val bubbles = mutableListOf<SpeechBubble>()
        while (remaining.isNotEmpty()) {
            val seed = remaining.removeAt(0)
            val members = mutableListOf(seed)
            var bounds = seed.box
            var grew = true
            while (grew) {
                grew = false
                val iterator = remaining.iterator()
                while (iterator.hasNext()) {
                    val candidate = iterator.next()
                    val reach = max(bounds.width, bounds.height) * proximityFactor
                    if (bounds.expanded(reach).overlaps(candidate.box)) {
                        members += candidate
                        bounds = bounds.union(candidate.box)
                        iterator.remove()
                        grew = true
                    }
                }
            }
            bubbles += SpeechBubble(
                box = bounds,
                regions = members.sortedWith(readingOrder(direction)),
            )
        }
        return bubbles.sortedWith { a, b -> compareBoxes(a.box, b.box, direction) }
    }

    fun readingOrder(direction: ReadingDirection): Comparator<DetectedTextRegion> =
        Comparator { a, b -> compareBoxes(a.box, b.box, direction) }

    fun compareBoxes(a: VisionBox, b: VisionBox, direction: ReadingDirection): Int {
        val rowTolerance = max(a.height, b.height) * 0.5f
        if (kotlin.math.abs(a.centerY - b.centerY) > rowTolerance) {
            return a.centerY.compareTo(b.centerY)
        }
        return when (direction) {
            ReadingDirection.RIGHT_TO_LEFT -> b.centerX.compareTo(a.centerX)
            ReadingDirection.LEFT_TO_RIGHT -> a.centerX.compareTo(b.centerX)
        }
    }
}

class GlossaryMasker(
    glossary: Map<String, String>,
    private val caseSensitive: Boolean = false,
) {
    private val entries = glossary.entries
        .filter { it.key.isNotBlank() }
        .sortedByDescending { it.key.length }

    data class Masked(val text: String, val replacements: Map<String, String>)

    fun mask(text: String): Masked {
        var masked = text
        val replacements = linkedMapOf<String, String>()
        entries.forEachIndexed { index, (term, replacement) ->
            val placeholder = "\uE000$index\uE001"
            val pattern = if (caseSensitive) {
                Regex(Regex.escape(term))
            } else {
                Regex(Regex.escape(term), RegexOption.IGNORE_CASE)
            }
            if (pattern.containsMatchIn(masked)) {
                masked = pattern.replace(masked, placeholder)
                replacements[placeholder] = replacement.ifBlank { term }
            }
        }
        return Masked(masked, replacements)
    }

    fun unmask(text: String, replacements: Map<String, String>): String {
        var restored = text
        replacements.forEach { (placeholder, replacement) ->
            restored = restored.replace(placeholder, replacement)
        }
        return restored
    }
}
