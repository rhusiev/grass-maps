package nl.r1a.grassmaps.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Round-4 P1 4 follow-up: MapScreen must give the Saved sheet a real camera
 * action, not the shell's old no-op default. A composable cannot render on the
 * JVM, so the call chain is pinned from source; the shape matches the proven
 * search-hit camera action in the same file.
 */
class SavedMapWiringTest {
    private val mapScreen = File(MAP_SCREEN).readText()

    @Test
    fun theSavedScreenPresentsThePlaceOverTheMap() {
        val call =
            mapScreen
                .substringAfter("FavouritesListsHost(")
                .substringBefore("modifier = modifier,")
        assertTrue("the Saved sheet has no map callback", call.contains("onShowOnMap = { place ->"))
        val action = call.substringAfter("onShowOnMap = { place ->").substringBefore("\n        },")
        assertTrue("the place card is not shown", action.contains("savedPlaceCard(place)?.let(PlaceCardSession::show)"))
        val present = mapScreen.substringAfter("LaunchedEffect(placeCard?.position, surface.host) {").substringBefore("\n    }\n")
        assertTrue("a place without a point would move the camera", present.contains("card.position ?: return@LaunchedEffect"))
        assertTrue("a followed fix would pull the map back", present.contains("container.cameraModes.free()"))
        assertTrue("the last followed position would cancel the move", present.contains("movement = mapPans"))
        assertTrue("a pan is not counted", mapScreen.substringAfter("onManualPan = {").startsWith("\n                mapPans.value += 1"))
        assertTrue("the sheet would cover the place", present.contains("centerAboveSheet("))
        assertTrue("opening a place plans or starts a route", !Regex("(?i)plan|navig").containsMatchIn(present))
        assertTrue("Show on map plans or starts a route", !Regex("(?i)plan|nav").containsMatchIn(action))
        val center = mapScreen.substringAfter("private suspend fun centerOnSaved(").substringBefore("\n}\n")
        assertTrue("the camera does not move", center.contains("CameraUpdate(center = point, zoom = zoom)"))
        assertTrue("the camera failure is not logged", center.contains("onFailure"))

        val helper =
            mapScreen
                .substringAfter("private fun MapSavedListsHost(")
                .substringBefore(") {")
        assertTrue("the shared helper cannot reach the map surface", helper.contains("surface: MapSurface"))
    }

    @Test
    fun theSavedScreenCallSitePassesTheMapSurface() {
        val callSites =
            Regex("MapSavedListsHost\\(")
                .findAll(mapScreen)
                .map { match -> mapScreen.substring(match.range.first, match.range.first + CALL_WINDOW) }
                .filter { window -> window.contains("container = container") }
                .toList()
        assertEquals("the Saved screen call site must pass the surface", 1, callSites.size)
        callSites.forEach { call ->
            assertTrue("a Saved sheet call site does not pass the surface", call.contains("surface = surface"))
        }
    }

    @Test
    fun theChevronSheetTilesMoveTheCamera() {
        val tile = mapScreen.substringAfter("val openSavedTile:").substringBefore("\n    }\n")
        assertTrue("a track tile does not open the track card", tile.contains("openTrack(target.id)"))
        assertTrue("a place tile does not open the card", tile.contains("savedPlaceCard(target.place)?.let(PlaceCardSession::show)"))
        assertTrue("a track tile does not move the camera", tile.contains("centerOnSaved(surface, point)"))
        val sheet = mapScreen.substringAfter("if (widgetsSavedSheetOpen && !navigationActive) {")
        assertTrue("the sheet does not route tile taps", sheet.contains("openSavedTile(tile.target)"))
    }

    @Test
    fun backClosesThePlaceCardInsteadOfTheApp() {
        assertTrue(mapScreen.contains("BackHandler(enabled = placeCard != null) { PlaceCardSession.hide() }"))
    }

    private companion object {
        const val MAP_SCREEN = "src/main/java/nl/r1a/grassmaps/app/MapScreen.kt"
        const val CALL_WINDOW = 240
    }
}
