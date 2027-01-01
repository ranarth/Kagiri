package ranarth.kagiri

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ranarth.kagiri.data.applyTranslationTuning
import ranarth.kagiri.sources.PersistentSourceCookieJar
import ranarth.kagiri.sources.sourceCookieStoreFile
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
class CookieAndTuningTest {

    private fun cookie(
        name: String,
        value: String,
        domain: String,
        hostOnly: Boolean = true,
        expiresAt: Long? = null,
        secure: Boolean = false,
        path: String = "/",
    ): Cookie {
        val builder = Cookie.Builder().name(name).value(value).path(path)
        if (hostOnly) builder.hostOnlyDomain(domain) else builder.domain(domain)
        if (expiresAt != null) builder.expiresAt(expiresAt)
        if (secure) builder.secure()
        return builder.build()
    }

    @Test
    fun cookieJarPersistsPerSourceAndIsolatesHosts() {
        val dir = Files.createTempDirectory("kagiri-cookies").toFile()
        val script = File(dir, "example.lua")
        val storeFile = sourceCookieStoreFile(script, "example/source")
        assertEquals("example_source.json", storeFile.name)
        assertEquals("cookies", storeFile.parentFile?.name)

        val url = "https://example.com/catalog".toHttpUrl()
        val jar = PersistentSourceCookieJar(storeFile)
        jar.saveFromResponse(
            url,
            listOf(
                cookie("session", "abc", "example.com"),
                cookie("shared", "xyz", "example.com", hostOnly = false),
                cookie("secure_only", "s3cr3t", "example.com", secure = true),
            ),
        )

        val restored = PersistentSourceCookieJar(storeFile)
        assertEquals("abc", restored.value("session", url))
        assertEquals(
            listOf("secure_only", "session", "shared"),
            restored.loadForRequest(url).map { it.name }.sorted(),
        )
        assertNull(restored.value("session", "https://other.example.net/".toHttpUrl()))
        assertEquals(
            "xyz",
            restored.value("shared", "https://sub.example.com/".toHttpUrl()),
        )
        assertNull(
            restored.value("secure_only", "http://example.com/".toHttpUrl()),
        )

        restored.saveFromResponse(
            url,
            listOf(cookie("session", "", "example.com", expiresAt = 1L)),
        )
        assertNull(PersistentSourceCookieJar(storeFile).value("session", url))
        assertEquals(1, restored.clear("shared"))
        assertEquals(1, restored.clear("https://example.com/"))
        assertTrue(restored.snapshot(null).isEmpty())
    }

    @Test
    fun translationTuningMergesWithoutReplacingCorePayload() {
        val payload = JSONObject()
            .put("model", "chosen-model")
            .put("messages", org.json.JSONArray().put(JSONObject().put("role", "user")))
            .put("reasoning_effort", "high")
            .put("extra_body", JSONObject().put("keep", true).put("override", 1))

        applyTranslationTuning(
            payload,
            """{
                "temperature": 0.3,
                "top_p": 0.9,
                "model": "other-model",
                "messages": [],
                "stream": true,
                "reasoning_effort": null,
                "extra_body": {"override": 2, "added": "yes"}
            }""",
        )

        assertEquals(0.3, payload.getDouble("temperature"), 0.0001)
        assertEquals(0.9, payload.getDouble("top_p"), 0.0001)
        assertEquals("chosen-model", payload.getString("model"))
        assertEquals(1, payload.getJSONArray("messages").length())
        assertTrue(!payload.has("stream"))
        assertTrue(!payload.has("reasoning_effort"))
        assertTrue(payload.getJSONObject("extra_body").getBoolean("keep"))
        assertEquals(2, payload.getJSONObject("extra_body").getInt("override"))
        assertEquals("yes", payload.getJSONObject("extra_body").getString("added"))
    }

    @Test
    fun translationTuningRejectsInvalidJsonAndIgnoresBlank() {
        val payload = JSONObject().put("model", "chosen-model")
        applyTranslationTuning(payload, "  ")
        assertEquals("chosen-model", payload.getString("model"))
        assertThrows(IllegalStateException::class.java) {
            applyTranslationTuning(payload, """{"temperature":}""")
        }
        assertThrows(IllegalStateException::class.java) {
            applyTranslationTuning(payload, """[{"temperature":0.3}]""")
        }
    }
}
