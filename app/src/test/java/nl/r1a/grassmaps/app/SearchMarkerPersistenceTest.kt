package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.provider.PlaceHit
import nl.r1a.grassmaps.plugin.api.provider.PlaceSource
import nl.r1a.grassmaps.ui.shell.searchResultView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Train 101 follow-up: collapsing the expanded search card took the result pins
 * off the map. The pins must stay after the card closes, until the results are
 * cleared or replaced, and they must stand under the map buttons: a pin once
 * covered the zoom pill. Source-checked, because `MapScreen` cannot run in a JVM test.
 */
class SearchMarkerPersistenceTest {
    private val source = File(MAP_SCREEN_FILE).readText()

    @Test
    fun markersSurviveCollapseAndClearRemovesThem() {
        val hits = listOf(hit("lviv", "Площа Ринок", 49.8413, 24.0312))
        assertEquals(listOf("lviv"), searchResultView(hits).markers.map { it.id })
        assertTrue(
            "a cleared result set must leave no markers",
            searchResultView(emptyList()).markers.isEmpty(),
        )
    }

    @Test
    fun thePinsStandUnderTheMapButtonsAndDoNotDependOnTheCard() {
        val pins = source.indexOf("                    SearchPins(")
        assertTrue("the pins are missing", pins > 0)
        assertTrue("a pin covers a map button", pins < source.indexOf("            MapControlBar("))
        val gate =
            source
                .substring(0, pins)
                .trimEnd()
                .lines()
                .last()
                .trim()
        assertEquals(
            "a trip or a planned route no longer hides the pins",
            "if (!navigationActive && (!plannerSheetShown || plan.pickingRole != null || pickingStop)) {",
            gate,
        )
    }

    @Test
    fun theCollapsedOverlayDrawsOnlyMarkersAndNoSecondSearchPill() {
        assertTrue(
            "the host still draws the old collapsed search pill",
            source.contains("showCollapsedField = false"),
        )
        assertTrue(
            "the single bottom bar must keep its own Search action",
            source.contains("onOpenSearch = { searchExpanded = true }"),
        )
        assertTrue(
            "the widgets and Saved sheet must stay in the single bar",
            source.contains("WidgetsSavedSheetHost("),
        )
    }

    private fun hit(
        id: String,
        name: String,
        latitude: Double,
        longitude: Double,
        source: PlaceSource = PlaceSource.OFFLINE,
    ): PlaceHit =
        PlaceHit(
            id = id,
            name = name,
            kind = "place=square",
            position = GeoPoint(latitude, longitude),
            address = "Львів",
            regionBuild = "test",
            score = 1f,
            brand = null,
            source = source,
        )

    private companion object {
        const val MAP_SCREEN_FILE = "src/main/java/nl/r1a/grassmaps/app/MapScreen.kt"
    }
}
