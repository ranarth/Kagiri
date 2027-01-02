package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ranarth.kagiri.core.addByLinkHostScore
import ranarth.kagiri.core.normalizeAddByLinkUrl
import ranarth.kagiri.core.pluginHostsFromScript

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
}
