package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.addByLinkHostScore
import ranarth.kagiri.core.normalizeAddByLinkUrl
import ranarth.kagiri.core.parseAddByLinkInput
import ranarth.kagiri.core.pluginHostsFromScript
import ranarth.kagiri.core.resolveSourceBookWebUrl

class AddByLinkTest {
    @Test
    fun normalizesBareAndWwwAddresses() {
        val bare = normalizeAddByLinkUrl("komiku.org/manga/solo-leveling/")
        assertEquals("https://komiku.org/manga/solo-leveling/", bare?.url)
        assertEquals("komiku.org", bare?.host)
        assertEquals(
            "www.royalroad.com",
            normalizeAddByLinkUrl(" https://www.royalroad.com/fiction/1/x ")?.host,
        )
    }

    @Test
    fun rejectsInvalidAndRootAddresses() {
        assertNull(normalizeAddByLinkUrl(""))
        assertNull(normalizeAddByLinkUrl("bukan link"))
        assertNull(normalizeAddByLinkUrl("https://komiku.org"))
        assertNull(normalizeAddByLinkUrl("https://komiku.org/"))
        assertNull(normalizeAddByLinkUrl("ftp://komiku.org/manga/x"))
        assertNull(normalizeAddByLinkUrl("https://localhost/manga/x"))
    }

    @Test
    fun extractsBaseAndFallbackHostsOnly() {
        val script = """
            local info = { id = "voratoon", icon = "https://14.voratoon.com/apple-icon.png" }
            local BASE = "https://14.voratoon.com"
            local FALLBACK = "https://voratoon.co"
            local CDN = "https://cdn.example.net"
            local BASES = { "https://v1.westmanga.my", "https://v1.westmanga.top" }
        """.trimIndent()
        assertEquals(
            setOf("14.voratoon.com", "voratoon.co", "v1.westmanga.my", "v1.westmanga.top"),
            pluginHostsFromScript(script),
        )
    }

    @Test
    fun hostMatchingExactWwwAndMirrors() {
        assertEquals(2, addByLinkHostScore("komiku.org", "komiku.org"))
        assertEquals(2, addByLinkHostScore("www.scribblehub.com", "scribblehub.com"))
        assertEquals(1, addByLinkHostScore("13.voratoon.com", "14.voratoon.com"))
        assertEquals(1, addByLinkHostScore("www.wuxiaworld.com", "lite.wuxiaworld.com"))
        assertEquals(1, addByLinkHostScore("shinigami.mx", "s2.shinigami.mx"))
        assertEquals(0, addByLinkHostScore("komiku.org", "komiku.to"))
        assertEquals(0, addByLinkHostScore("example.com", "komiku.org"))
        assertTrue(addByLinkHostScore("v1.westmanga.top", "v1.westmanga.top") == 2)
    }

    @Test
    fun parsesBatchLinksAndCollapsesDuplicates() {
        assertEquals(
            listOf("https://a.example/book/1", "https://b.example/book/2"),
            parseAddByLinkInput(
                " https://a.example/book/1,\nhttps://b.example/book/2\nhttps://a.example/book/1 ",
            ),
        )
        assertEquals(emptyList<String>(), parseAddByLinkInput(" \n, "))
    }

    @Test
    fun resolvesSourceBookWebUrl() {
        val script = """local BASE = "https://14.voratoon.com""""
        assertEquals(
            "https://14.voratoon.com/series/x",
            resolveSourceBookWebUrl(" https://14.voratoon.com/series/x ", script),
        )
        assertEquals(
            "https://14.voratoon.com/series/x",
            resolveSourceBookWebUrl("/series/x", script),
        )
        assertEquals(
            "https://14.voratoon.com/series/x",
            resolveSourceBookWebUrl("series/x", script),
        )
        assertEquals(
            "https://voratoon.co/series/x",
            resolveSourceBookWebUrl("//voratoon.co/series/x"),
        )
        assertEquals(
            "https://voratoon.co/series/x",
            resolveSourceBookWebUrl("voratoon.co/series/x"),
        )
    }

    @Test
    fun rejectsNonWebBookUrls() {
        assertNull(resolveSourceBookWebUrl(""))
        assertNull(resolveSourceBookWebUrl("/series/x"))
        assertNull(resolveSourceBookWebUrl("file:///data/book.epub"))
        assertNull(resolveSourceBookWebUrl("content://media/book"))
        assertNull(resolveSourceBookWebUrl("javascript:alert(1)"))
        assertNull(resolveSourceBookWebUrl("https://localhost/series/x"))
        assertNull(resolveSourceBookWebUrl("bukan link"))
    }
}
