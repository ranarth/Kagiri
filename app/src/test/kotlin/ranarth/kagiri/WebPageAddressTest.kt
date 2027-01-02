package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ranarth.kagiri.ui.screens.normalizeWebAddress

class WebPageAddressTest {
    @Test
    fun bareHostGetsHttps() {
        assertEquals(
            "https://asurascans.com/comics/x",
            normalizeWebAddress("asurascans.com/comics/x"),
        )
    }

    @Test
    fun fullUrlKept() {
        assertEquals(
            "https://14.voratoon.com/series/x",
            normalizeWebAddress(" https://14.voratoon.com/series/x "),
        )
    }

    @Test
    fun invalidRejected() {
        assertNull(normalizeWebAddress(""))
        assertNull(normalizeWebAddress("not a url"))
        assertNull(normalizeWebAddress("ftp://example.com"))
        assertNull(normalizeWebAddress("localhost/page"))
    }
}
