package ranarth.kagiri.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisionPureLogicTest {
    @Test
    fun ctcGreedyDecodeCollapsesRepeatsAndBlanks() {
        val charset = listOf("", "a", "b", " ")
        val logits = floatArrayOf(
            0f, 5f, 0f, 0f,
            0f, 5f, 0f, 0f,
            5f, 0f, 0f, 0f,
            0f, 5f, 0f, 0f,
            0f, 0f, 0f, 5f,
            0f, 0f, 5f, 0f,
        )
        val decoded = CtcDecoder.decode(logits, timeSteps = 6, classCount = 4, charset = charset)
        assertEquals("aa b", decoded.text)
        assertTrue(decoded.confidence > 0.9f)
    }

    @Test
    fun ctcCharsetAddsBlankAndSpace() {
        assertEquals(listOf("", "x", "y", " "), CtcDecoder.charsetFor(listOf("x", "y"), 4))
        assertEquals(listOf("", "x", "y"), CtcDecoder.charsetFor(listOf("x", "y"), 3))
    }

    @Test
    fun dbPostprocessFindsSeparateComponentsAndExpands() {
        val width = 40
        val height = 30
        val map = FloatArray(width * height)
        for (y in 5..9) for (x in 4..19) map[y * width + x] = 0.9f
        for (y in 18..22) for (x in 10..29) map[y * width + x] = 0.8f
        map[0] = 0.99f
        val boxes = DbPostprocess.extract(map, width, height)
        assertEquals(2, boxes.size)
        assertTrue(boxes[0].box.left < 4f)
        assertTrue(boxes[0].box.right > 20f)
        assertEquals(0.9f, boxes[0].score, 0.001f)
        assertTrue(boxes[1].box.top > boxes[0].box.top)
    }

    @Test
    fun ogkaluFilterAppliesThresholdAndNms() {
        val labels = longArrayOf(0, 0, 2, 1)
        val boxes = floatArrayOf(
            10f, 10f, 110f, 90f,
            12f, 12f, 112f, 92f,
            200f, 200f, 280f, 240f,
            20f, 20f, 100f, 80f,
        )
        val scores = floatArrayOf(0.9f, 0.8f, 0.2f, 0.7f)
        val kept = OgkaluPostprocess.filter(labels, boxes, scores, 400, 400)
        assertEquals(2, kept.size)
        assertEquals(OgkaluClass.BUBBLE, kept[0].kind)
        assertEquals(OgkaluClass.TEXT_BUBBLE, kept[1].kind)
    }

    @Test
    fun bubbleAssignmentGroupsLinesAndKeepsFreeText() {
        val detections = listOf(
            OgkaluDetection(VisionBox(0f, 0f, 200f, 160f), 0.95f, OgkaluClass.BUBBLE),
            OgkaluDetection(VisionBox(300f, 300f, 420f, 360f), 0.9f, OgkaluClass.TEXT_FREE),
        )
        val lines = listOf(
            DetectedTextRegion(VisionBox(40f, 60f, 160f, 82f), 0.9f),
            DetectedTextRegion(VisionBox(50f, 25f, 150f, 47f), 0.9f),
            DetectedTextRegion(VisionBox(320f, 318f, 400f, 340f), 0.9f),
            DetectedTextRegion(VisionBox(500f, 500f, 580f, 522f), 0.9f),
        )
        val bubbles = BubbleAssignment.assign(detections, lines, ReadingDirection.RIGHT_TO_LEFT)
        assertEquals(3, bubbles.size)
        assertEquals(BubbleKind.SPEECH, bubbles[0].kind)
        assertEquals(2, bubbles[0].regions.size)
        assertEquals(25f, bubbles[0].regions[0].box.top, 0.001f)
        assertEquals(2, bubbles.count { it.kind == BubbleKind.FREE_TEXT })
    }

    @Test
    fun verticalLinesOrderRightToLeft() {
        val lines = listOf(
            DetectedTextRegion(VisionBox(20f, 10f, 50f, 160f), 0.9f),
            DetectedTextRegion(VisionBox(120f, 10f, 150f, 160f), 0.9f),
            DetectedTextRegion(VisionBox(70f, 10f, 100f, 160f), 0.9f),
        )
        val ordered = BubbleAssignment.orderLines(lines, ReadingDirection.RIGHT_TO_LEFT)
        assertEquals(listOf(120f, 70f, 20f), ordered.map { it.box.left })
        assertTrue(BubbleAssignment.isVertical(lines))
    }

    @Test
    fun textWrapSplitsLongWords() {
        val lines = TextWrap.wrap("hello wonderfulworld ok", maxWidth = 50f) { it.length * 10f }
        assertTrue(lines.all { it.length * 10f <= 50f })
        assertEquals("hello", lines.first())
    }
}
