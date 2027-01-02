package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.EpubParser
import ranarth.kagiri.core.Fb2Parser
import ranarth.kagiri.core.NovelBlock
import ranarth.kagiri.core.htmlToNovelBlocks
import java.io.File
import java.nio.file.Files
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EpubImageTest {
    @Test
    fun imageOnlyCoverAndInlineImagesKeepOrder() {
        val dir = Files.createTempDirectory("kagiri-epub-test").toFile()
        val epub = File(dir, "book.epub")
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ip1sAAAAASUVORK5CYII=",
        )
        ZipOutputStream(epub.outputStream()).use { zip ->
            fun entry(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            entry(
                "META-INF/container.xml",
                """<container><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/content.opf",
                """
                <package><metadata><dc:title xmlns:dc="http://purl.org/dc/elements/1.1/">Fixture</dc:title></metadata>
                <manifest>
                  <item id="cover" href="Text/cover.xhtml" media-type="application/xhtml+xml"/>
                  <item id="chapter" href="Text/chapter.xhtml" media-type="application/xhtml+xml"/>
                  <item id="cover-image" href="Images/cover%20image.png" media-type="image/png" properties="cover-image"/>
                </manifest>
                <spine><itemref idref="cover"/><itemref idref="chapter"/></spine></package>
                """.trimIndent().toByteArray(),
            )
            entry(
                "OEBPS/Text/cover.xhtml",
                """<html><body><div><img src="../Images/cover%20image.png" alt="Cover"/></div></body></html>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/Text/chapter.xhtml",
                """
                <html><body>
                  <p>Before</p>
                  <picture><source srcset="../Images/small.png 400w, ../Images/large.png 1200w"/><img alt="Illustration"/></picture>
                  <p>Middle</p>
                  <svg><image xlink:href="../Images/vector.svg"/></svg>
                  <object data="../Images/object.png" type="image/png"></object>
                  <p>After</p>
                </body></html>
                """.trimIndent().toByteArray(),
            )
            entry("OEBPS/Images/cover image.png", png)
            entry("OEBPS/Images/small.png", png)
            entry("OEBPS/Images/large.png", png)
            entry("OEBPS/Images/vector.svg", "<svg xmlns='http://www.w3.org/2000/svg'/>".toByteArray())
            entry("OEBPS/Images/object.png", png)
        }

        val imageDir = File(dir, "images")
        val coverHtml = EpubParser.chapterHtml(
            epub,
            "OEBPS/Text/cover.xhtml",
            null,
            imageDir,
        )
        val coverBlocks = htmlToNovelBlocks(coverHtml.orEmpty())
        assertEquals(1, coverBlocks.size)
        assertTrue(coverBlocks.single() is NovelBlock.Image)
        assertTrue(File((coverBlocks.single() as NovelBlock.Image).url.removePrefix("file:")).isFile)

        val chapterHtml = EpubParser.chapterHtml(
            epub,
            "OEBPS/Text/chapter.xhtml",
            null,
            imageDir,
        )
        val blocks = htmlToNovelBlocks(chapterHtml.orEmpty())
        assertEquals(
            listOf("Before", "image", "Middle", "image", "image", "After"),
            blocks.map {
                when (it) {
                    is NovelBlock.Text -> it.text
                    is NovelBlock.Image -> "image"
                }
            },
        )
        assertTrue(
            blocks.filterIsInstance<NovelBlock.Image>()
                .all { it.url.startsWith("file:") },
        )
    }

    @Test
    fun fb2InlineImageBecomesBlock() {
        val png = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ip1sAAAAASUVORK5CYII="
        val fb2 = """
            <FictionBook xmlns:l="http://www.w3.org/1999/xlink">
              <description><title-info><book-title>Fixture</book-title></title-info></description>
              <body><section><title><p>Chapter 1</p></title>
                <p>Before</p><image l:href="#illustration"/><p>After</p>
              </section></body>
              <binary id="illustration" content-type="image/png">$png</binary>
            </FictionBook>
        """.trimIndent()
        val book = Fb2Parser.parse(fb2.toByteArray())
        val blocks = htmlToNovelBlocks(book?.chapters?.single()?.html.orEmpty())
        assertEquals(
            listOf("Before", "image", "After"),
            blocks.map {
                when (it) {
                    is NovelBlock.Text -> it.text
                    is NovelBlock.Image -> "image"
                }
            },
        )
        assertTrue(
            (blocks[1] as NovelBlock.Image).url.startsWith("data:image/png;base64,"),
        )
    }

    @Test
    fun coverChapterKeepsContentsListAndSpineDocuments() {
        val dir = Files.createTempDirectory("kagiri-epub-toc-test").toFile()
        val epub = File(dir, "book.epub")
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+ip1sAAAAASUVORK5CYII=",
        )
        ZipOutputStream(epub.outputStream()).use { zip ->
            fun entry(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            entry(
                "META-INF/container.xml",
                """<container><rootfiles><rootfile full-path="OEBPS/content.opf"/></rootfiles></container>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/content.opf",
                """
                <package><metadata><dc:title xmlns:dc="http://purl.org/dc/elements/1.1/">Fixture</dc:title></metadata>
                <manifest>
                  <item id="cover" href="Text/cover.xhtml" media-type="application/xhtml+xml"/>
                  <item id="nav" href="Text/nav.xhtml" media-type="application/xhtml+xml" properties="nav"/>
                  <item id="illus" href="Text/illus.xhtml" media-type="application/xhtml+xml"/>
                  <item id="ch1" href="Text/ch1.xhtml" media-type="application/xhtml+xml"/>
                  <item id="scene" href="Text/scene.xhtml" media-type="application/xhtml+xml"/>
                  <item id="ch2" href="Text/ch2.xhtml" media-type="application/xhtml+xml"/>
                  <item id="css" href="Styles/book.css" media-type="text/css"/>
                  <item id="img1" href="Images/one.png" media-type="image/png"/>
                  <item id="img2" href="Images/two.png" media-type="image/png"/>
                  <item id="img3" href="Images/three.png" media-type="image/png"/>
                </manifest>
                <spine>
                  <itemref idref="cover"/>
                  <itemref idref="nav" linear="no"/>
                  <itemref idref="illus"/>
                  <itemref idref="ch1"/><itemref idref="scene"/>
                  <itemref idref="ch2"/>
                </spine></package>
                """.trimIndent().toByteArray(),
            )
            entry(
                "OEBPS/Text/nav.xhtml",
                """
                <html><body><nav epub:type="toc"><ol>
                  <li><a href="cover.xhtml">Cover</a></li>
                  <li><a href="ch1.xhtml">Chapter 1: Maomao</a></li>
                  <li><a href="ch2.xhtml">Chapter 2: Next</a></li>
                </ol></nav></body></html>
                """.trimIndent().toByteArray(),
            )
            entry(
                "OEBPS/Text/cover.xhtml",
                """<html><body><div><img src="../Images/one.png" alt="Cover"/></div></body></html>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/Text/illus.xhtml",
                """<html><body><img src="../Images/two.png"/><img src="../Images/three.png"/></body></html>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/Text/ch1.xhtml",
                """<html><head><link rel="stylesheet" href="../Styles/book.css"/></head>
                   <body><h1>Chapter 1: Maomao</h1><p>Opening text.</p>
                   <div class="plate"></div><p>After plate.</p></body></html>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/Styles/book.css",
                """.plate { background-image: url("../Images/two.png"); }"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/Text/scene.xhtml",
                """<html><body><img src="../Images/one.png"/><p>Scene text.</p>
                   <img src="../Images/three.png"/></body></html>"""
                    .toByteArray(),
            )
            entry(
                "OEBPS/Text/ch2.xhtml",
                """<html><body><h1>Chapter 2: Next</h1><p>Second.</p></body></html>"""
                    .toByteArray(),
            )
            entry("OEBPS/Images/one.png", png)
            entry("OEBPS/Images/two.png", png)
            entry("OEBPS/Images/three.png", png)
        }

        val book = EpubParser.parse(epub)
        assertEquals(
            listOf("Cover", "Chapter 1: Maomao", "Chapter 2: Next"),
            book?.chapters?.map { it.title },
        )
        assertEquals(
            listOf(null, 1.0, 2.0),
            book?.chapters?.map { it.number },
        )
        assertEquals(
            listOf(
                "OEBPS/Text/cover.xhtml",
                "OEBPS/Text/nav.xhtml",
                "OEBPS/Text/illus.xhtml",
            ),
            book?.chapters?.first()?.entryPaths,
        )
        assertEquals(
            listOf("OEBPS/Text/ch1.xhtml", "OEBPS/Text/scene.xhtml"),
            book?.chapters?.get(1)?.entryPaths,
        )

        val imageDir = File(dir, "images")
        fun labels(html: String?) = htmlToNovelBlocks(html.orEmpty()).map {
            when (it) {
                is NovelBlock.Text -> it.text
                is NovelBlock.Image -> "image"
            }
        }
        assertEquals(
            listOf(
                "image", "Cover", "Chapter 1: Maomao", "Chapter 2: Next",
                "image", "image",
            ),
            labels(
                EpubParser.chapterHtml(
                    epub,
                    "OEBPS/Text/cover.xhtml",
                    null,
                    imageDir,
                ),
            ),
        )
        assertEquals(
            listOf(
                "Chapter 1: Maomao", "Opening text.", "image",
                "After plate.", "image", "Scene text.", "image",
            ),
            labels(
                EpubParser.chapterHtml(
                    epub,
                    "OEBPS/Text/ch1.xhtml",
                    null,
                    imageDir,
                ),
            ),
        )
    }
}
