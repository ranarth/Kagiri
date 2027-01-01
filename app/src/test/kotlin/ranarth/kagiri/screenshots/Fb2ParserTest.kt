package ranarth.kagiri.screenshots

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.Fb2Parser
import ranarth.kagiri.core.ImportKind
import ranarth.kagiri.core.ImportMetadataParser
import java.util.Base64

class Fb2ParserTest {

    @Test
    fun parsesMetadataChaptersAndCover() {
        val cover = Base64.getEncoder().encodeToString(byteArrayOf(1, 2, 3))
        val fb2 = """
            <?xml version="1.0" encoding="utf-8"?>
            <FictionBook xmlns="http://www.gribuser.ru/xml/fictionbook/2.0"
              xmlns:l="http://www.w3.org/1999/xlink">
              <description>
                <title-info>
                  <genre>fantasy</genre>
                  <author><first-name>Fixture</first-name><last-name>Author</last-name></author>
                  <book-title>Fixture FB2</book-title>
                  <annotation><p>A fixture book.</p></annotation>
                  <lang>en</lang>
                  <coverpage><image l:href="#cover.jpg"/></coverpage>
                </title-info>
              </description>
              <body>
                <section>
                  <title><p>Chapter One</p></title>
                  <p>Hello &amp; welcome.</p>
                </section>
                <section>
                  <title><p>Chapter Two</p></title>
                  <p>Second chapter text.</p>
                </section>
              </body>
              <binary id="cover.jpg" content-type="image/jpeg">$cover</binary>
            </FictionBook>
        """.trimIndent()
        val book = Fb2Parser.parse(fb2.toByteArray(Charsets.UTF_8))!!
        assertEquals("Fixture FB2", book.title)
        assertEquals("Fixture Author", book.author)
        assertEquals(listOf("fantasy"), book.genres)
        assertEquals(2, book.chapters.size)
        assertEquals("Chapter One", book.chapters[0].title)
        assertTrue(book.chapters[0].html.contains("Hello &amp; welcome."))
        assertEquals(3, book.coverBytes!!.size)
        assertEquals(ImportKind.FB2, ImportMetadataParser.kindFor("book.fb2"))
        assertTrue(ImportMetadataParser.isSupported("book.fb2"))
        assertTrue(ImportMetadataParser.isNovelKind(ImportKind.FB2))
    }
}
