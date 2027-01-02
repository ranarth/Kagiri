package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.sources.decodeHttpBody
import ranarth.kagiri.sources.formUrlDecode
import ranarth.kagiri.sources.formUrlEncode
import ranarth.kagiri.sources.resolveCharsetLabel
import ranarth.kagiri.sources.sniffDeclaredCharset

class SourceHttpCharsetTest {

    private fun hexBytes(hex: String): ByteArray =
        hex.split(" ").map { it.toInt(16).toByte() }.toByteArray()

    private fun page(head: String, body: ByteArray): ByteArray =
        head.toByteArray(Charsets.US_ASCII) + body

    // 飘天文学 in GBK
    private val gbkTitle = hexBytes("c6 ae cc ec ce c4 d1 a7")

    @Test
    fun metaCharsetSniffsGbkWithoutHeaderCharset() {
        val bytes = page(
            "<html><head><meta charset=\"gbk\"><title>",
            gbkTitle,
        ) + "</title></head></html>".toByteArray(Charsets.US_ASCII)
        val decoded = decodeHttpBody(bytes, "text/html")
        assertEquals("GBK", decoded.charsetName)
        assertTrue(decoded.text.contains("飘天文学"))
    }

    @Test
    fun httpEquivMetaAndGb2312LabelDecodeAsGbk() {
        val bytes = page(
            "<html><head><meta http-equiv=\"Content-Type\" " +
                "content=\"text/html; charset=gb2312\"></head><body>",
            gbkTitle,
        )
        val decoded = decodeHttpBody(bytes, "text/html;")
        assertEquals("GBK", decoded.charsetName)
        assertTrue(decoded.text.endsWith("飘天文学"))
    }

    @Test
    fun explicitHeaderCharsetWinsOverMeta() {
        val utf8 = "飘天文学".toByteArray(Charsets.UTF_8)
        val bytes = page("<html><head><meta charset=\"gbk\"></head><body>", utf8)
        val decoded = decodeHttpBody(bytes, "text/html; charset=UTF-8")
        assertEquals("UTF-8", decoded.charsetName)
        assertTrue(decoded.text.endsWith("飘天文学"))
    }

    @Test
    fun headerCharsetDecodesBig5ShiftJisEucJpEucKr() {
        // 繁體中文小說 in Big5
        val big5 = decodeHttpBody(
            hexBytes("c1 63 c5 e9 a4 a4 a4 e5 a4 70 bb a1"),
            "text/html; charset=big5",
        )
        assertEquals("繁體中文小說", big5.text)
        // 小説を読む in Shift_JIS
        val sjis = decodeHttpBody(
            hexBytes("8f ac 90 e0 82 f0 93 c7 82 de"),
            "text/html; charset=Shift_JIS",
        )
        assertEquals("小説を読む", sjis.text)
        // 小説を読む in EUC-JP
        val eucJp = decodeHttpBody(
            hexBytes("be ae c0 e2 a4 f2 c6 c9 a4 e0"),
            "text/html; charset=EUC-JP",
        )
        assertEquals("小説を読む", eucJp.text)
        // 소설 읽기 in EUC-KR
        val eucKr = decodeHttpBody(
            hexBytes("bc d2 bc b3 20 c0 d0 b1 e2"),
            "text/html; charset=EUC-KR",
        )
        assertEquals("소설 읽기", eucKr.text)
    }

    @Test
    fun fallbackCharsetUsedWhenNothingDeclared() {
        val decoded = decodeHttpBody(gbkTitle, "text/html", fallbackCharsetLabel = "GBK")
        assertEquals("飘天文学", decoded.text)
        // Meta declaration still beats the fallback.
        val withMeta = page("<meta charset=big5>", gbkTitle)
        assertEquals(
            "Big5",
            decodeHttpBody(withMeta, "text/html", fallbackCharsetLabel = "GBK").charsetName,
        )
    }

    @Test
    fun unknownLabelsAndInvalidSequencesAreSafe() {
        assertNull(resolveCharsetLabel("x-not-a-charset"))
        assertNull(resolveCharsetLabel(null))
        // Unknown header label falls through to meta sniffing.
        val bytes = page("<meta charset='gbk'>", gbkTitle)
        val decoded = decodeHttpBody(bytes, "text/html; charset=x-not-a-charset")
        assertTrue(decoded.text.endsWith("飘天文学"))
        // Truncated GBK sequence becomes U+FFFD, never throws.
        val truncated = decodeHttpBody(
            hexBytes("c6 ae cc"), "text/html; charset=gbk",
        )
        assertEquals("飘\uFFFD", truncated.text)
        // Invalid UTF-8 with no declaration at all.
        val invalid = decodeHttpBody(hexBytes("61 ff 62"), null)
        assertEquals("a\uFFFDb", invalid.text)
        assertEquals("UTF-8", invalid.charsetName)
    }

    @Test
    fun jsonBodiesAreNotMetaSniffed() {
        val json = "{\"title\":\"<meta charset=gbk>\"}"
        val decoded = decodeHttpBody(
            json.toByteArray(Charsets.UTF_8), "application/json",
        )
        assertEquals(json, decoded.text)
        assertEquals("UTF-8", decoded.charsetName)
    }

    @Test
    fun bomAndXmlPrologAreHonored() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            "飘天".toByteArray(Charsets.UTF_8)
        assertEquals("飘天", decodeHttpBody(bom, "text/html").text)
        val xml = page(
            "<?xml version=\"1.0\" encoding=\"GBK\"?><title>",
            gbkTitle,
        )
        assertTrue(decodeHttpBody(xml, "application/xml").text.endsWith("飘天文学"))
    }

    @Test
    fun sniffFindsOnlyEarlyMetaDeclarations() {
        assertEquals("gbk", sniffDeclaredCharset("<meta charset=gbk>".toByteArray()))
        assertEquals(
            "big5",
            sniffDeclaredCharset(
                "<META HTTP-EQUIV=\"Content-Type\" CONTENT=\"text/html; charset=big5\">"
                    .toByteArray(),
            ),
        )
        assertNull(sniffDeclaredCharset("<html><body>plain</body></html>".toByteArray()))
        val late = (" ".repeat(5000) + "<meta charset=gbk>").toByteArray()
        assertNull(sniffDeclaredCharset(late))
    }

    @Test
    fun urlEncodeUsesRequestedCharset() {
        // 飘天 as GBK bytes, percent-encoded for a GBK search form.
        assertEquals("%C6%AE%CC%EC", formUrlEncode("飘天", "GBK"))
        assertEquals("%C6%AE%CC%EC", formUrlEncode("飘天", "gb2312"))
        // Default stays UTF-8, and unknown labels fall back to UTF-8.
        assertEquals("%E9%A3%98%E5%A4%A9", formUrlEncode("飘天"))
        assertEquals("%E9%A3%98%E5%A4%A9", formUrlEncode("飘天", "x-not-a-charset"))
        assertEquals("a%20b", formUrlEncode("a b", "GBK"))
        assertEquals("飘天", formUrlDecode("%C6%AE%CC%EC", "GBK"))
        assertEquals("飘天", formUrlDecode("%E9%A3%98%E5%A4%A9"))
    }
}
