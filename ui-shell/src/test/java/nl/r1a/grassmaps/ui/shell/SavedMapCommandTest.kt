package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.FavouriteBrowseState
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.model.FavouritePointRow
import nl.r1a.grassmaps.plugin.api.model.FavouritePointSummary
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round-4 P1 4 follow-up: the Saved Map action was enabled but its callback
 * defaulted to a no-op and the app never supplied a camera action. The callback
 * must carry the selected point's coordinates and the host must resolve them
 * from the favourites state before the bar can enable the button.
 */
class SavedMapCommandTest {
    private val host = File(HOST_FILE).readText()

    @Test
    fun theMapCallbackCarriesTheSelectedPointInsteadOfANoOpDefault() {
        assertFalse(
            "the Saved map callback is still a no-op default",
            host.contains("onShowOnMap: () -> Unit = {}"),
        )
        assertTrue(
            "the map callback does not carry the saved place",
            host.contains("onShowOnMap: (SavedPlaceRow) -> Unit"),
        )
        assertTrue(
            "the host does not resolve the selected point",
            host.contains("savedPlaceRow(state, it, strings) }?.takeIf { it.position != null }"),
        )
        assertTrue(
            "the button can be enabled with no coordinate to show",
            host.contains("canShowOnMap = selectedPlace != null || shownPoints.isNotEmpty()"),
        )
        assertTrue("the persisted visibility read was lost", host.contains("hiddenGroups = hiddenGroups"))
    }

    @Test
    fun theSelectedPlaceSuppliesCoordinatesToTheMapCallback() {
        val point = GeoPoint(49.555791, 25.592375)
        val state =
            FavouriteListsState(
                points = listOf(FavouritePointSummary("one", "Flat", position = point)),
                browse =
                    FavouriteBrowseState(
                        rows = listOf(FavouritePointRow(id = "one", name = "Flat", position = point)),
                    ),
            )

        assertEquals(point, savedPlaceRow(state, "one", STRINGS)?.position)
        assertNull(savedPlaceRow(state, "missing", STRINGS))
        assertNull(savedPlaceRow(FavouriteListsState(), "one", STRINGS))
    }

    @Test
    fun aFilteredOutPointStillResolvesFromTheFullLibrary() {
        val point = GeoPoint(49.84, 24.02)
        val state =
            FavouriteListsState(
                points = listOf(FavouritePointSummary("two", "Square", position = point)),
                browse = FavouriteBrowseState(rows = emptyList()),
            )

        assertEquals(point, savedPlaceRow(state, "two", STRINGS)?.position)
    }

    @Test
    fun theMapButtonFramesEveryListedPlaceTheMapDraws() {
        val points = List(4) { GeoPoint(49.0 + it, 24.0) }
        val rows =
            points.mapIndexed { index, point ->
                FavouritePointRow(id = "p$index", name = "P$index", list = if (index == 0) "Hidden" else null, position = point)
            }
        val state = FavouriteListsState(browse = FavouriteBrowseState(rows = rows))

        val content = savedScreenContent(state, STRINGS, SAVED_COMMANDS, hiddenGroups = setOf("Hidden"))

        assertEquals(points.drop(1), content.pointsOnMap())
        assertEquals(emptyList<GeoPoint>(), savedScreenContent(FavouriteListsState(), STRINGS, SAVED_COMMANDS).pointsOnMap())
    }

    @Test
    fun theRowCarriesWhatThePlaceCardShows() {
        val row =
            FavouritePointRow(id = "one", name = "Flat", list = "Coffee", description = "Second floor", position = GeoPoint(49.5, 25.5))
        val state = FavouriteListsState(browse = FavouriteBrowseState(rows = listOf(row)))

        val place = savedPlaceRow(state, "one", STRINGS)

        assertEquals("Coffee", place?.group)
        assertEquals("Second floor", place?.detail)
        assertNull(place?.special)
    }

    @Test
    fun aRowTapOpensThePlaceAndTheTrailingControlOpensItsActions() {
        val section = File(SECTION_FILE).readText()
        val row = section.substringAfter("private fun SavedPlace(").substringBefore("internal fun PlaceActions(")
        assertTrue("a row tap does not open the place", row.contains("clickable(role = Role.Button) { actions.onOpenPlace(place) }"))
        assertTrue("the actions have no control of their own", row.contains("onClick = { actions.onToggleActions(place) }"))
        assertTrue("the control does not name the place", row.contains("label = actions.actionsLabel(place)"))
        assertTrue(
            "a row tap does not use the Show on map path",
            host.contains("onOpenPlace = { place -> if (place.position != null) showOnMap(place) else toggleActions(place) }"),
        )
    }

    private companion object {
        const val SECTION_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/SavedScreenHost.kt"
        val STRINGS = TestStringCatalog.read("src/main/res/values/strings.xml").resolver()
        const val HOST_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/FavouritesListsHost.kt"
    }
}
