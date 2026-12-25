package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The download panel plans from the box of the camera at the moment it reads it. */
class ViewportBoundsTest {
    @Test
    fun aBoxOfPointsGainsAMarginAndStaysOnTheGlobe() {
        val lviv = BoundingBox(GeoPoint(49.0, 24.0), GeoPoint(50.0, 26.0)).clearOfControls()
        assertEquals(BoundingBox(GeoPoint(48.75, 23.5), GeoPoint(50.25, 26.5)), lviv)

        val world = BoundingBox(GeoPoint(-85.0, -180.0), GeoPoint(85.0, 180.0))
        assertEquals(world, world.clearOfControls())
    }

    @Test
    fun theBoxFollowsTheCameraItIsGiven() {
        val before = viewportBounds(Camera(LVIV, zoom = ZOOM), WIDTH_DP, HEIGHT_DP)
        val moved = viewportBounds(Camera(KYIV, zoom = ZOOM), WIDTH_DP, HEIGHT_DP)

        assertTrue(moved.southWest.latitude > before.southWest.latitude)
        assertEquals(KYIV.latitude, (moved.southWest.latitude + moved.northEast.latitude) / 2, TOLERANCE)
        assertEquals(LVIV.longitude, (before.southWest.longitude + before.northEast.longitude) / 2, TOLERANCE)
    }

    @Test
    fun aHigherZoomGivesASmallerBox() {
        val wide = viewportBounds(Camera(LVIV, zoom = ZOOM), WIDTH_DP, HEIGHT_DP)
        val close = viewportBounds(Camera(LVIV, zoom = ZOOM + 2), WIDTH_DP, HEIGHT_DP)

        assertTrue(close.northEast.latitude - close.southWest.latitude < wide.northEast.latitude - wide.southWest.latitude)
    }

    @Test
    fun aSearchRanksFromTheUserOnlyWhileTheScreenShowsThem() {
        val camera = Camera(LVIV, zoom = ZOOM)
        val box = viewportBounds(camera, WIDTH_DP, HEIGHT_DP)
        val besideTheCenter = GeoPoint((LVIV.latitude + box.northEast.latitude) / 2, LVIV.longitude)

        assertEquals(besideTheCenter, searchOrigin(camera, besideTheCenter, WIDTH_DP, HEIGHT_DP))
        assertEquals(LVIV, searchOrigin(camera, KYIV, WIDTH_DP, HEIGHT_DP))
        assertEquals(LVIV, searchOrigin(camera, null, WIDTH_DP, HEIGHT_DP))
    }

    @Test
    fun aPlaceIsCentredAboveTheSheet() {
        val camera = Camera(KYIV, zoom = ZOOM)
        val center = centerAboveSheet(camera, LVIV, SHEET_DP)
        // The sheet leaves the top 300 of 800 dp, so the place belongs at 150 dp.
        val box = viewportBounds(Camera(center, zoom = ZOOM), WIDTH_DP, HEIGHT_DP)
        val fromTop =
            (box.northEast.latitude - LVIV.latitude) / (box.northEast.latitude - box.southWest.latitude) * HEIGHT_DP

        assertEquals(150.0, fromTop, 1.0)
        assertEquals(LVIV.longitude, center.longitude, TOLERANCE)
        // Widgets as tall as the sheet leave the middle of the screen.
        assertEquals(LVIV, centerAboveSheet(camera, LVIV, SHEET_DP, topDp = SHEET_DP))
    }

    @Test
    fun aRotatedMapMovesTheCentreAlongTheScreen() {
        // East is up, so down the screen is west.
        val center = centerAboveSheet(Camera(KYIV, zoom = ZOOM, bearing = 90.0), LVIV, SHEET_DP)

        assertTrue(center.longitude < LVIV.longitude)
        assertEquals(LVIV.latitude, center.latitude, TOLERANCE)
        assertEquals(LVIV, centerAboveSheet(Camera(KYIV, zoom = ZOOM), LVIV, sheetDp = 0f))
    }

    private companion object {
        const val ZOOM = 10.0
        const val WIDTH_DP = 400
        const val HEIGHT_DP = 800
        const val SHEET_DP = 500f
        const val TOLERANCE = 1e-9
        val LVIV = GeoPoint(49.84, 24.03)
        val KYIV = GeoPoint(50.45, 30.52)
    }
}
