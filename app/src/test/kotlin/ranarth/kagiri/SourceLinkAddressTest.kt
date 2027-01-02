package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ranarth.kagiri.core.normalizeSourceLinkAddress
import ranarth.kagiri.core.pluginDefaultLinkAddress
import ranarth.kagiri.core.rewriteHtmlToLinkAddress
import ranarth.kagiri.core.rewriteUrlToLinkAddress

class SourceLinkAddressTest {
    @Test
    fun normalizesBareHostAndDropsQuery() {
        assertEquals(
            "https://15.voratoon.com",
            normalizeSourceLinkAddress(" 15.voratoon.com/ "),
        )
        assertEquals(
            "https://example.com/manga",
            normalizeSourceLinkAddress("https://example.com/manga/?x=1#top"),
        )
    }

    @Test
    fun rejectsInvalidAddresses() {
        assertNull(normalizeSourceLinkAddress(""))
        assertNull(normalizeSourceLinkAddress("bukan link"))
        assertNull(normalizeSourceLinkAddress("ftp://example.com"))
        assertNull(normalizeSourceLinkAddress("https://nodot"))
        assertNull(normalizeSourceLinkAddress("https://user@example.com"))
    }

    @Test
    fun readsPluginDefaultPreferringSiteOverApi() {
        val script = """
            local API = "https://api.example.com"
            local BASE = "https://14.example.com"
            local FALLBACK = "https://example.co"
        """.trimIndent()
        assertEquals("https://14.example.com", pluginDefaultLinkAddress(script))
        assertEquals("", pluginDefaultLinkAddress("local x = 1"))
    }

    @Test
    fun rewritesPluginAndMirrorHostsOnly() {
        val hosts = setOf("14.voratoon.com", "voratoon.co")
        val override = "https://15.voratoon.com"
        assertEquals(
            "https://15.voratoon.com/series/x?y=1",
            rewriteUrlToLinkAddress("https://14.voratoon.com/series/x?y=1", hosts, override),
        )
        assertEquals(
            "https://15.voratoon.com/series/x",
            rewriteUrlToLinkAddress("https://13.voratoon.com/series/x", hosts, override),
        )
        assertEquals(
            "https://cdn.voratoon.com/cover.jpg",
            rewriteUrlToLinkAddress("https://cdn.voratoon.com/cover.jpg", hosts, override),
        )
        assertEquals(
            "https://other.example/series/x",
            rewriteUrlToLinkAddress("https://other.example/series/x", hosts, override),
        )
        assertEquals(
            "https://14.voratoon.com/series/x",
            rewriteUrlToLinkAddress("https://14.voratoon.com/series/x", hosts, null),
        )
    }

    @Test
    fun rewritesHtmlAddresses() {
        val html = """<img src="https://14.voratoon.com/a.jpg"><a href="https://cdn.example/b">x</a>"""
        assertEquals(
            """<img src="https://15.voratoon.com/a.jpg"><a href="https://cdn.example/b">x</a>""",
            rewriteHtmlToLinkAddress(
                html,
                setOf("14.voratoon.com"),
                "https://15.voratoon.com",
            ),
        )
    }
}
