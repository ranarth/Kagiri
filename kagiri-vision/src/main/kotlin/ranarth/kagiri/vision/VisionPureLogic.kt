package ranarth.kagiri.vision

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

object CtcDecoder {
    data class Decoded(val text: String, val confidence: Float)

    fun charsetFor(dictionary: List<String>, classCount: Int): List<String> = when {
        classCount == dictionary.size + 2 -> listOf("") + dictionary + listOf(" ")
        classCount == dictionary.size + 1 -> listOf("") + dictionary
        classCount == dictionary.size && dictionary.isNotEmpty() ->
            listOf("") + dictionary.drop(1)
        classCount > dictionary.size + 2 ->
            listOf("") + dictionary + listOf(" ") + List(classCount - dictionary.size - 2) { "" }
        else -> listOf("") + dictionary.take((classCount - 1).coerceAtLeast(0))
    }

    fun decode(logits: FloatArray, timeSteps: Int, classCount: Int, charset: List<String>): Decoded {
        require(timeSteps >= 0 && classCount > 0)
        require(logits.size >= timeSteps * classCount) { "CTC tensor smaller than [T,C] shape" }
        val text = StringBuilder()
        var previous = -1
        var confidenceSum = 0f
        var confidenceCount = 0
        for (t in 0 until timeSteps) {
            val offset = t * classCount
            var best = 0
            var bestValue = logits[offset]
            var rowSum = 0f
            var allProbabilities = true
            for (c in 0 until classCount) {
                val value = logits[offset + c]
                if (value > bestValue) {
                    bestValue = value
                    best = c
                }
                rowSum += value
                if (value < 0f || value > 1f) allProbabilities = false
            }
            if (best != 0 && best != previous) {
                text.append(charset.getOrElse(best) { "" })
                val probability = if (allProbabilities && rowSum in 0.9f..1.1f) {
                    bestValue
                } else {
                    var denominator = 0.0
                    for (c in 0 until classCount) denominator += exp((logits[offset + c] - bestValue).toDouble())
                    (1.0 / denominator).toFloat()
                }
                confidenceSum += probability
                confidenceCount++
            }
            previous = best
        }
        return Decoded(
            text = text.toString(),
            confidence = if (confidenceCount == 0) 0f else confidenceSum / confidenceCount,
        )
    }
}

object DbPostprocess {
    data class LineBox(val box: VisionBox, val score: Float)

    fun extract(
        probabilityMap: FloatArray,
        width: Int,
        height: Int,
        threshold: Float = 0.3f,
        minAreaPixels: Int = 12,
        unclipRatio: Float = 1.5f,
    ): List<LineBox> {
        require(width > 0 && height > 0 && probabilityMap.size >= width * height)
        val visited = BooleanArray(width * height)
        val stack = IntArray(width * height)
        val results = mutableListOf<LineBox>()
        for (start in 0 until width * height) {
            if (visited[start] || probabilityMap[start] < threshold) continue
            var top = 0
            stack[top++] = start
            visited[start] = true
            var count = 0
            var scoreSum = 0f
            var minX = width
            var minY = height
            var maxX = -1
            var maxY = -1
            while (top > 0) {
                val index = stack[--top]
                val x = index % width
                val y = index / width
                count++
                scoreSum += probabilityMap[index]
                if (x < minX) minX = x
                if (y < minY) minY = y
                if (x > maxX) maxX = x
                if (y > maxY) maxY = y
                if (x > 0) top = push(probabilityMap, visited, stack, top, index - 1, threshold)
                if (x < width - 1) top = push(probabilityMap, visited, stack, top, index + 1, threshold)
                if (y > 0) top = push(probabilityMap, visited, stack, top, index - width, threshold)
                if (y < height - 1) top = push(probabilityMap, visited, stack, top, index + width, threshold)
            }
            if (count < minAreaPixels || maxX < 0) continue
            val boxWidth = (maxX - minX + 1).toFloat()
            val boxHeight = (maxY - minY + 1).toFloat()
            if (min(boxWidth, boxHeight) < 3f) continue
            val expand = (count * unclipRatio) / (2f * (boxWidth + boxHeight))
            results += LineBox(
                box = VisionBox(
                    left = (minX - expand).coerceAtLeast(0f),
                    top = (minY - expand).coerceAtLeast(0f),
                    right = (maxX + 1 + expand).coerceAtMost(width.toFloat()),
                    bottom = (maxY + 1 + expand).coerceAtMost(height.toFloat()),
                ),
                score = scoreSum / count,
            )
        }
        return results.sortedWith(compareBy<LineBox> { it.box.top }.thenBy { it.box.left })
    }

    private fun push(
        map: FloatArray,
        visited: BooleanArray,
        stack: IntArray,
        top: Int,
        index: Int,
        threshold: Float,
    ): Int {
        if (visited[index] || map[index] < threshold) return top
        visited[index] = true
        stack[top] = index
        return top + 1
    }
}

enum class OgkaluClass { BUBBLE, TEXT_BUBBLE, TEXT_FREE }

data class OgkaluDetection(val box: VisionBox, val score: Float, val kind: OgkaluClass)

object OgkaluPostprocess {
    fun filter(
        labels: LongArray,
        boxes: FloatArray,
        scores: FloatArray,
        pageWidth: Int,
        pageHeight: Int,
        scoreThreshold: Float = 0.3f,
        iouThreshold: Float = 0.5f,
    ): List<OgkaluDetection> {
        val count = min(labels.size, min(scores.size, boxes.size / 4))
        val normalized = (0 until count).any { i ->
            scores[i] >= scoreThreshold &&
                maxOf(boxes[i * 4], boxes[i * 4 + 1], boxes[i * 4 + 2], boxes[i * 4 + 3]) <= 1.5f
        } && pageWidth > 2
        val candidates = (0 until count).mapNotNull { i ->
            if (scores[i] < scoreThreshold) return@mapNotNull null
            val kind = when (labels[i].toInt()) {
                0 -> OgkaluClass.BUBBLE
                1 -> OgkaluClass.TEXT_BUBBLE
                2 -> OgkaluClass.TEXT_FREE
                else -> return@mapNotNull null
            }
            val sx = if (normalized) pageWidth.toFloat() else 1f
            val sy = if (normalized) pageHeight.toFloat() else 1f
            val box = VisionBox(
                left = (min(boxes[i * 4], boxes[i * 4 + 2]) * sx).coerceIn(0f, pageWidth.toFloat()),
                top = (min(boxes[i * 4 + 1], boxes[i * 4 + 3]) * sy).coerceIn(0f, pageHeight.toFloat()),
                right = (max(boxes[i * 4], boxes[i * 4 + 2]) * sx).coerceIn(0f, pageWidth.toFloat()),
                bottom = (max(boxes[i * 4 + 1], boxes[i * 4 + 3]) * sy).coerceIn(0f, pageHeight.toFloat()),
            )
            if (box.width < 4f || box.height < 4f) null
            else OgkaluDetection(box, scores[i], kind)
        }.sortedByDescending { it.score }
        val kept = mutableListOf<OgkaluDetection>()
        for (candidate in candidates) {
            val suppressed = kept.any {
                it.kind == candidate.kind && iou(it.box, candidate.box) > iouThreshold
            }
            if (!suppressed) kept += candidate
        }
        return kept
    }

    fun iou(a: VisionBox, b: VisionBox): Float {
        val intersectionWidth = (min(a.right, b.right) - max(a.left, b.left)).coerceAtLeast(0f)
        val intersectionHeight = (min(a.bottom, b.bottom) - max(a.top, b.top)).coerceAtLeast(0f)
        val intersection = intersectionWidth * intersectionHeight
        val union = a.width * a.height + b.width * b.height - intersection
        return if (union <= 0f) 0f else intersection / union
    }
}

object BubbleAssignment {
    fun assign(
        detections: List<OgkaluDetection>,
        lines: List<DetectedTextRegion>,
        direction: ReadingDirection,
    ): List<SpeechBubble> {
        val speechBoxes = detections
            .filter { it.kind != OgkaluClass.TEXT_FREE }
            .sortedBy { it.box.width * it.box.height }
        val freeBoxes = detections.filter { it.kind == OgkaluClass.TEXT_FREE }
        val assigned = mutableMapOf<Int, MutableList<DetectedTextRegion>>()
        val freeAssigned = mutableMapOf<Int, MutableList<DetectedTextRegion>>()
        val leftover = mutableListOf<DetectedTextRegion>()
        for (line in lines) {
            val speechIndex = speechBoxes.indexOfFirst { contains(it.box, line.box) }
            if (speechIndex >= 0) {
                assigned.getOrPut(speechIndex) { mutableListOf() } += line
                continue
            }
            val freeIndex = freeBoxes.indexOfFirst { contains(it.box, line.box) }
            if (freeIndex >= 0) {
                freeAssigned.getOrPut(freeIndex) { mutableListOf() } += line
            } else {
                leftover += line
            }
        }
        val bubbles = mutableListOf<SpeechBubble>()
        speechBoxes.forEachIndexed { index, detection ->
            val members = assigned[index].orEmpty()
            if (members.isEmpty()) {
                if (detection.kind == OgkaluClass.TEXT_BUBBLE) {
                    val insetX = detection.box.width * 0.06f
                    val insetY = detection.box.height * 0.06f
                    val region = DetectedTextRegion(
                        box = VisionBox(
                            detection.box.left + insetX,
                            detection.box.top + insetY,
                            detection.box.right - insetX,
                            detection.box.bottom - insetY,
                        ),
                        confidence = detection.score,
                    )
                    bubbles += SpeechBubble(
                        box = region.box,
                        regions = listOf(region),
                        bubbleBox = detection.box,
                        kind = BubbleKind.SPEECH,
                    )
                }
            } else {
                bubbles += SpeechBubble(
                    box = members.map { it.box }.reduce { acc, box -> acc.union(box) },
                    regions = orderLines(members, direction),
                    bubbleBox = detection.box,
                    kind = BubbleKind.SPEECH,
                )
            }
        }
        freeBoxes.forEachIndexed { index, detection ->
            val members = freeAssigned[index].orEmpty()
            if (members.isNotEmpty()) {
                bubbles += SpeechBubble(
                    box = members.map { it.box }.reduce { acc, box -> acc.union(box) },
                    regions = orderLines(members, direction),
                    bubbleBox = detection.box,
                    kind = BubbleKind.FREE_TEXT,
                )
            }
        }
        if (leftover.isNotEmpty()) {
            BubbleGrouping.group(leftover, direction).forEach { group ->
                bubbles += group.copy(kind = BubbleKind.FREE_TEXT)
            }
        }
        return bubbles.sortedWith { a, b ->
            BubbleGrouping.compareBoxes(a.effectiveBubbleBox, b.effectiveBubbleBox, direction)
        }
    }

    fun orderLines(
        regions: List<DetectedTextRegion>,
        direction: ReadingDirection,
    ): List<DetectedTextRegion> {
        if (regions.isEmpty()) return regions
        val vertical = regions.count { it.box.height > it.box.width * 1.4f } * 2 > regions.size
        return if (vertical) {
            regions.sortedWith(
                compareByDescending<DetectedTextRegion> { it.box.centerX }
                    .thenBy { it.box.top },
            )
        } else {
            regions.sortedWith { a, b -> BubbleGrouping.compareBoxes(a.box, b.box, direction) }
        }
    }

    fun isVertical(regions: List<DetectedTextRegion>): Boolean =
        regions.isNotEmpty() &&
            regions.count { it.box.height > it.box.width * 1.4f } * 2 > regions.size

    private fun contains(container: VisionBox, line: VisionBox): Boolean {
        val padX = container.width * 0.04f + 2f
        val padY = container.height * 0.04f + 2f
        return line.centerX >= container.left - padX && line.centerX <= container.right + padX &&
            line.centerY >= container.top - padY && line.centerY <= container.bottom + padY
    }
}

object TextWrap {
    fun wrap(text: String, maxWidth: Float, measure: (String) -> Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = ""
        fun addLongWord(word: String) {
            var rest = word
            while (measure(rest) > maxWidth && rest.length > 1) {
                var cut = rest.length - 1
                while (cut > 1 && measure(rest.substring(0, cut)) > maxWidth) cut--
                lines += rest.substring(0, cut)
                rest = rest.substring(cut)
            }
            current = rest
        }
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            when {
                measure(candidate) <= maxWidth -> current = candidate
                measure(word) > maxWidth -> {
                    if (current.isNotEmpty()) lines += current
                    current = ""
                    addLongWord(word)
                }
                else -> {
                    lines += current
                    current = word
                }
            }
        }
        if (current.isNotEmpty()) lines += current
        return lines
    }
}
