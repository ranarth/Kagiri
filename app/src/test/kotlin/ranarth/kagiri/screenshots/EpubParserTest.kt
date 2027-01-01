package ranarth.kagiri.screenshots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ranarth.kagiri.core.EpubParser
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class EpubParserTest {

    private fun syntheticEpub(): File {
        val file = File.createTempFile("fixture", ".epub")
        ZipOutputStream(file.outputStream()).use { zip ->
            fun entry(name: String, content: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry(
                "META-INF/container.xml",
                """<?xml version="1.0"?>
                <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container">
                  <rootfiles>
                    <rootfile full-path="OEBPS/content.opf"
                      media-type="application/oebps-package+xml"/>
                  </rootfiles>
                </container>""",
            )
            entry(
                "OEBPS/content.opf",
                """<?xml version="1.0"?>
                <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
                  <metadata xmlns:dc="http://purl.org/dc/elements/1.1/">
                    <dc:title>Fixture Diaries: Volume 1</dc:title>
                    <dc:creator opf:role="aut"
                      xmlns:opf="http://www.idpf.org/2007/opf">Fixture Author</dc:creator>
                    <dc:creator>Fixture Illustrator</dc:creator>
                    <dc:language>en</dc:language>
                    <dc:subject>Fantasy</dc:subject>
                    <meta name="cover" content="cover-img"/>
                  </metadata>
                  <manifest>
                    <item id="cover-img" href="images/cover.jpg" media-type="image/jpeg"/>
                    <item id="nav" href="nav.xhtml" media-type="application/xhtml+xml"
                      properties="nav"/>
                    <item id="c1" href="text/chapter1.xhtml"
                      media-type="application/xhtml+xml"/>
                    <item id="c2" href="text/chapter2.xhtml"
                      media-type="application/xhtml+xml"/>
                  </manifest>
                  <spine>
                    <itemref idref="c1"/>
                    <itemref idref="c2"/>
                  </spine>
                </package>""",
            )
            entry(
                "OEBPS/nav.xhtml",
                """<html xmlns="http://www.w3.org/1999/xhtml"
                  xmlns:epub="http://www.idpf.org/2007/ops"><body>
                  <nav epub:type="toc"><ol>
                    <li><a href="text/chapter1.xhtml">Chapter 1: Arrival</a></li>
                    <li><a href="text/chapter2.xhtml">Chapter 2: Departure</a></li>
                  </ol></nav></body></html>""",
            )
            entry(
                "OEBPS/text/chapter1.xhtml",
                "<html><body><h1>Chapter 1: Arrival</h1>" +
                    "<p>First fixture paragraph.</p><p>Second fixture paragraph.</p>" +
                    "</body></html>",
            )
            entry(
                "OEBPS/text/chapter2.xhtml",
                "<html><body><h1>Chapter 2: Departure</h1>" +
                    "<p>Closing fixture paragraph.</p></body></html>",
            )
            zip.putNextEntry(ZipEntry("OEBPS/images/cover.jpg"))
            zip.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte()))
            zip.closeEntry()
        }
        return file
    }

    @Test
    fun parsesMetadataCoverAndChapters() {
        val file = syntheticEpub()
        val book = EpubParser.parse(file)
        assertEquals("Fixture Diaries: Volume 1", book?.title)
        assertEquals("Fixture Author, Fixture Illustrator", book?.author)
        assertEquals("OEBPS/images/cover.jpg", book?.coverEntryPath)
        assertEquals(2, book?.chapters?.size)
        assertEquals("Chapter 1: Arrival", book?.chapters?.first()?.title)
        assertEquals("OEBPS/text/chapter1.xhtml", book?.chapters?.first()?.entryPath)
        val chapter1Bytes = (
            "<html><body><h1>Chapter 1: Arrival</h1>" +
                "<p>First fixture paragraph.</p><p>Second fixture paragraph.</p>" +
                "</body></html>"
            ).toByteArray(Charsets.UTF_8).size.toLong()
        assertEquals(chapter1Bytes, book?.chapters?.first()?.sizeBytes)
        assertTrue((book?.chapters?.last()?.sizeBytes ?: 0L) > 0L)

        val html = EpubParser.chapterHtml(file, "OEBPS/text/chapter1.xhtml", null)
        assertTrue(html.orEmpty().contains("First fixture paragraph."))
        assertTrue(html.orEmpty().contains("Second fixture paragraph."))
    }
}
