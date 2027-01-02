package ranarth.kagiri

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import ranarth.kagiri.auth.TrackerCallback
import ranarth.kagiri.auth.TrackerId
import ranarth.kagiri.auth.TrackerListStatus
import ranarth.kagiri.auth.TrackerOAuth
import ranarth.kagiri.auth.TrackerParsers
import ranarth.kagiri.auth.TrackerPayloads
import ranarth.kagiri.auth.TrackerProgressUpdate
import ranarth.kagiri.auth.TrackerStatusMaps
import ranarth.kagiri.auth.TrackerSyncModes
import ranarth.kagiri.auth.TrackerUrls
import ranarth.kagiri.auth.authMetadata
import ranarth.kagiri.auth.supportsLinking

@RunWith(RobolectricTestRunner::class)
class TrackerBackendTest {

    @get:Rule
    val ciFailureRule = CiFailureAnnotationRule()

    @Test
    fun allNineTrackersSupportLinkingWithMetadata() {
        assertEquals(9, TrackerId.entries.size)
        assertTrue(TrackerId.entries.all { it.supportsLinking })
        assertTrue(TrackerId.BANGUMI.authMetadata.needsClientSecret)
        assertTrue(TrackerId.BANGUMI.authMetadata.needsAccessToken)
        assertTrue(TrackerId.HIKKA.authMetadata.needsClientSecret)
        assertTrue(TrackerId.KITSU.authMetadata.needsUsernamePassword)
        assertTrue(TrackerId.COMICK.authMetadata.supportsRefresh)
        TrackerId.entries.forEach {
            assertEquals("kagiri://auth/${it.slug}", it.redirectUri)
        }
    }

    @Test
    fun statusMappingsCoverEveryStatus() {
        assertEquals("reading", TrackerStatusMaps.mangaBaka(TrackerListStatus.READING))
        assertEquals("plan_to_read", TrackerStatusMaps.mangaBaka(TrackerListStatus.PLAN_TO_READ))
        assertEquals("current", TrackerStatusMaps.kitsu(TrackerListStatus.READING))
        assertEquals("planned", TrackerStatusMaps.kitsu(TrackerListStatus.PLAN_TO_READ))
        assertEquals("watching", TrackerStatusMaps.shikimori(TrackerListStatus.READING))
        assertEquals("planned", TrackerStatusMaps.shikimori(TrackerListStatus.PLAN_TO_READ))
        assertEquals(1, TrackerStatusMaps.bangumi(TrackerListStatus.PLAN_TO_READ))
        assertEquals(2, TrackerStatusMaps.bangumi(TrackerListStatus.COMPLETED))
        assertEquals(3, TrackerStatusMaps.bangumi(TrackerListStatus.READING))
        assertEquals(4, TrackerStatusMaps.bangumi(TrackerListStatus.ON_HOLD))
        assertEquals(5, TrackerStatusMaps.bangumi(TrackerListStatus.DROPPED))
        assertEquals("planned", TrackerStatusMaps.hikka(TrackerListStatus.PLAN_TO_READ))
        assertEquals("on_hold", TrackerStatusMaps.hikka(TrackerListStatus.ON_HOLD))
        assertEquals(1, TrackerStatusMaps.comick(TrackerListStatus.READING))
        assertEquals(5, TrackerStatusMaps.comick(TrackerListStatus.PLAN_TO_READ))
    }

    @Test
    fun searchUrlsEncodeQuery() {
        assertTrue(TrackerUrls.mangaBakaSearch("a b").contains("q=a+b"))
        assertTrue(TrackerUrls.kitsuSearch("a&b").contains("filter[text]=a%26b"))
        assertTrue(TrackerUrls.shikimoriSearch("frieren").startsWith("https://shiki-mori.com/"))
        assertTrue(TrackerUrls.comickSearch("solo leveling").contains("media_type=manga"))
    }

    @Test
    fun parsesMangaBakaSearch() {
        val body = """
            {"status":200,"data":[{"id":1995,"type":"manga","status":"ongoing",
            "titles":[{"language":"ja","title":"Sousou","is_primary":true},
            {"language":"en","title":"Frieren","is_primary":true}],
            "cover":{"url":"https://example.com/c.jpg"},"rating":90}]}
        """.trimIndent()
        val results = TrackerParsers.parseMangaBakaSearch(body)
        assertEquals(1, results.size)
        assertEquals("Frieren", results[0].title)
        assertEquals("1995", results[0].effectiveRemoteIdText)
        assertEquals("https://example.com/c.jpg", results[0].coverUrl)
    }

    @Test
    fun parsesKitsuSearch() {
        val body = """
            {"data":[{"id":"42","type":"manga","attributes":{
            "canonicalTitle":"Berserk","subtype":"manga","status":"current",
            "chapterCount":370,"averageRating":"88.5",
            "posterImage":{"small":"https://example.com/k.jpg"}}}]}
        """.trimIndent()
        val results = TrackerParsers.parseKitsuSearch(body)
        assertEquals("42", results[0].effectiveRemoteIdText)
        assertEquals(42L, results[0].remoteId)
        assertTrue(results[0].subtitle.contains("370 chapters"))
    }

    @Test
    fun parsesShikimoriSearchWithRelativeCover() {
        val body = """
            [{"id":2,"name":"Berserk","russian":"Berserk RU","kind":"manga",
            "status":"ongoing","chapters":370,"score":"9.1",
            "image":{"preview":"/system/mangas/preview/2.jpg"}}]
        """.trimIndent()
        val results = TrackerParsers.parseShikimoriSearch(body)
        assertEquals("Berserk", results[0].title)
        assertEquals("https://shiki-mori.com/system/mangas/preview/2.jpg", results[0].coverUrl)
    }

    @Test
    fun parsesBangumiSearch() {
        val body = """
            {"data":[{"id":123,"name":"Original","name_cn":"Chinese Name","date":"2020-01-01",
            "volumes":10,"rating":{"score":8.4},
            "images":{"medium":"https://example.com/b.jpg"}}]}
        """.trimIndent()
        val results = TrackerParsers.parseBangumiSearch(body)
        assertEquals("Chinese Name", results[0].title)
        assertEquals("123", results[0].effectiveRemoteIdText)
    }

    @Test
    fun parsesHikkaSearchWithSlugId() {
        val body = """
            {"list":[{"slug":"sousou-no-frieren-97e05f","title_en":"Frieren",
            "title_ua":"Frieren UA","media_type":"manga","status":"ongoing",
            "chapters":120,"score":9.0,"image":"https://example.com/h.jpg"}]}
        """.trimIndent()
        val results = TrackerParsers.parseHikkaSearch(body)
        assertEquals(0L, results[0].remoteId)
        assertEquals("sousou-no-frieren-97e05f", results[0].effectiveRemoteIdText)
    }

    @Test
    fun parsesComickSearchWithHid() {
        val body = """
            {"data":[{"hid":"aB7kP2xQ","title":"Example","country":"jp","year":2024,
            "last_released_number":"51","bayesian_rating":8.25,
            "cover_url":"https://example.com/c.jpg",
            "titles":[{"title":"Example EN","lang":"en","is_default":true}]}]}
        """.trimIndent()
        val results = TrackerParsers.parseComickSearch(body)
        assertEquals("aB7kP2xQ", results[0].effectiveRemoteIdText)
        assertEquals("Example EN", results[0].title)
    }

    @Test
    fun payloadsCarryProgressStatusAndScore() {
        val update = TrackerProgressUpdate(
            tracker = TrackerId.COMICK,
            remoteId = 0L,
            remoteIdText = "aB7kP2xQ",
            chaptersRead = 51,
            status = TrackerListStatus.READING,
            score = 8.4,
        )
        val comick = JSONObject(TrackerPayloads.comickLibrary(update))
        assertEquals(1, comick.getInt("status"))
        assertEquals("51", comick.getJSONObject("progress").getString("number"))
        assertEquals(8, comick.getInt("rating"))

        val mangaBaka = JSONArray(
            TrackerPayloads.mangaBakaBatch(
                update.copy(tracker = TrackerId.MANGABAKA, remoteId = 1995L, remoteIdText = "1995"),
            ),
        ).getJSONObject(0)
        assertEquals(1995L, mangaBaka.getLong("series_id"))
        assertEquals("reading", mangaBaka.getString("state"))
        assertEquals(84, mangaBaka.getInt("rating"))

        val kitsu = JSONObject(
            TrackerPayloads.kitsuCreate(
                update.copy(tracker = TrackerId.KITSU, remoteId = 42L, remoteIdText = "42"),
                userId = "7",
            ),
        ).getJSONObject("data")
        assertEquals("current", kitsu.getJSONObject("attributes").getString("status"))
        assertEquals(17, kitsu.getJSONObject("attributes").getInt("ratingTwenty"))
        assertEquals(
            "42",
            kitsu.getJSONObject("relationships").getJSONObject("media")
                .getJSONObject("data").getString("id"),
        )

        val shikimori = JSONObject(
            TrackerPayloads.shikimoriUserRate(
                update.copy(tracker = TrackerId.SHIKIMORI, remoteId = 2L, remoteIdText = "2"),
                userId = "9",
            ),
        ).getJSONObject("user_rate")
        assertEquals("Manga", shikimori.getString("target_type"))
        assertEquals("watching", shikimori.getString("status"))

        val bangumi = JSONObject(
            TrackerPayloads.bangumiCollection(
                update.copy(tracker = TrackerId.BANGUMI, remoteId = 123L, remoteIdText = "123"),
                includeType = true,
            ),
        )
        assertEquals(3, bangumi.getInt("type"))
        assertEquals(51, bangumi.getInt("ep_status"))

        val hikka = JSONObject(
            TrackerPayloads.hikkaRead(
                update.copy(tracker = TrackerId.HIKKA, chaptersRead = null, score = null),
                existingChapters = 12,
                existingScore = 7,
            ),
        )
        assertEquals(12, hikka.getInt("chapters"))
        assertEquals(7, hikka.getInt("score"))
    }

    @Test
    fun callbackParsingHandlesCodeHikkaReferenceAndError() {
        val code = TrackerOAuth.parseCallback(
            Uri.parse("kagiri://auth/comick?code=abc&state=xyz"),
        )
        assertTrue(code is TrackerCallback.AuthorizationCode)
        assertEquals("abc", (code as TrackerCallback.AuthorizationCode).code)
        assertEquals(TrackerId.COMICK, code.tracker)

        val hikka = TrackerOAuth.parseCallback(
            Uri.parse("kagiri://auth/hikka?reference=11111111-2222-3333-4444-555555555555"),
        )
        assertTrue(hikka is TrackerCallback.AuthorizationCode)
        assertEquals(TrackerId.HIKKA, (hikka as TrackerCallback.AuthorizationCode).tracker)

        val error = TrackerOAuth.parseCallback(
            Uri.parse("kagiri://auth/mangabaka?error=access_denied&error_description=Nope"),
        )
        assertTrue(error is TrackerCallback.Failure)
        assertTrue((error as TrackerCallback.Failure).message.contains("Nope"))
    }

    @Test
    fun syncModeMappingPreservesExistingValues() {
        assertEquals(
            TrackerSyncModes.MarkedRead.NEVER,
            TrackerSyncModes.markedRead("after_reading"),
        )
        assertTrue(TrackerSyncModes.afterReadingEnabled("after_reading"))
        assertEquals(
            TrackerSyncModes.MarkedRead.ALWAYS,
            TrackerSyncModes.markedRead("marked_read"),
        )
        assertTrue(!TrackerSyncModes.afterReadingEnabled("marked_read"))
        assertEquals(TrackerSyncModes.MarkedRead.ALWAYS, TrackerSyncModes.markedRead("always"))
        assertTrue(TrackerSyncModes.afterReadingEnabled("always"))

        assertEquals("always", TrackerSyncModes.encode(true, TrackerSyncModes.MarkedRead.ALWAYS))
        assertEquals(
            "after_reading_ask_first",
            TrackerSyncModes.encode(true, TrackerSyncModes.MarkedRead.ASK_FIRST),
        )
        assertEquals("after_reading", TrackerSyncModes.encode(true, TrackerSyncModes.MarkedRead.NEVER))
        assertEquals("marked_read", TrackerSyncModes.encode(false, TrackerSyncModes.MarkedRead.ALWAYS))
        assertEquals("ask_first", TrackerSyncModes.encode(false, TrackerSyncModes.MarkedRead.ASK_FIRST))
        assertEquals("never", TrackerSyncModes.encode(false, TrackerSyncModes.MarkedRead.NEVER))

        assertTrue(TrackerSyncModes.allows("always", "after_reading"))
        assertTrue(TrackerSyncModes.allows("always", "marked_read"))
        assertTrue(TrackerSyncModes.allows("after_reading_ask_first", "after_reading"))
        assertTrue(!TrackerSyncModes.allows("after_reading_ask_first", "marked_read"))
        assertTrue(!TrackerSyncModes.allows("ask_first", "after_reading"))
        assertTrue(!TrackerSyncModes.allows("ask_first", "marked_read"))
        assertTrue(!TrackerSyncModes.allows("never", "after_reading"))
        assertTrue(!TrackerSyncModes.allows("never", "marked_read"))
    }
}
