package ranarth.kagiri

import org.junit.Assert.assertEquals
import org.junit.Test
import ranarth.kagiri.core.SourceFilterPreset
import ranarth.kagiri.core.activeFilterCount
import ranarth.kagiri.core.decodeFilterPresets
import ranarth.kagiri.core.decodeFilterSelection
import ranarth.kagiri.core.encodeFilterPresets
import ranarth.kagiri.core.encodeFilterSelection
import ranarth.kagiri.core.normalizeFilterSelection
import ranarth.kagiri.sourceapi.SourceFilterGroup
import ranarth.kagiri.sourceapi.SourceFilterKind
import ranarth.kagiri.sourceapi.SourceFilterOption

class SourceFiltersTest {
    private val groups = listOf(
        SourceFilterGroup(
            id = "sort",
            title = "Sort",
            kind = SourceFilterKind.SINGLE,
            options = listOf(
                SourceFilterOption("latest", "Latest Update"),
                SourceFilterOption("popular", "Popular"),
            ),
            defaultValue = "latest",
        ),
        SourceFilterGroup(
            id = "genre",
            title = "Genre",
            kind = SourceFilterKind.MULTI,
            searchable = true,
            options = listOf(
                SourceFilterOption("action", "Action"),
                SourceFilterOption("ecchi", "Ecchi"),
            ),
        ),
    )

    @Test
    fun selectionRoundTrips() {
        val selection = mapOf(
            "sort" to listOf("popular"),
            "genre" to listOf("action", "ecchi"),
        )
        assertEquals(selection, decodeFilterSelection(encodeFilterSelection(selection)))
    }

    @Test
    fun normalizeDropsUnknownAndAppliesDefault() {
        val normalized = normalizeFilterSelection(
            groups,
            mapOf("sort" to listOf("bogus"), "genre" to listOf("action", "adult")),
        )
        assertEquals(listOf("latest"), normalized["sort"])
        assertEquals(listOf("action"), normalized["genre"])
        assertEquals(1, activeFilterCount(groups, normalized))
    }

    @Test
    fun presetsRoundTrip() {
        val presets = listOf(
            SourceFilterPreset("Favorit", "solo", mapOf("genre" to listOf("action"))),
        )
        assertEquals(presets, decodeFilterPresets(encodeFilterPresets(presets)))
    }
}
