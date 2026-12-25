package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RegionOutline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Two neighbours: `a` is the triangle below the diagonal of the unit square, `b` the one above it. */
class UncoveredPlaceTest {
    private val oblasts = mapOf("a" to BoundingBox(GeoPoint(0.0, 0.0), GeoPoint(1.0, 1.0)))
    private val outlines =
        listOf(
            RegionOutline("a", listOf(listOf(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0), GeoPoint(1.0, 1.0)))),
            RegionOutline("b", listOf(listOf(GeoPoint(0.0, 0.0), GeoPoint(1.0, 0.0), GeoPoint(1.0, 1.0)))),
        )
    private val inA = GeoPoint(0.2, 0.8)
    private val inB = GeoPoint(0.8, 0.2)

    private fun at(
        point: GeoPoint,
        zoom: Double = 12.0,
        known: List<RegionOutline> = outlines,
    ) = uncoveredPlace(Camera(point, zoom), oblasts, known)

    @Test
    fun anInstalledOblastCoversItsOwnPlacesOnly() {
        assertNull(at(inA))
        assertEquals(UncoveredPlace("b"), at(inB))
        assertEquals("outside every border there is no oblast to offer", UncoveredPlace(null), at(GeoPoint(5.0, 5.0)))
    }

    @Test
    fun theBoxDecidesWhileTheBorderIsUnknown() {
        assertNull(at(inB, known = emptyList()))
        assertEquals(UncoveredPlace(null), at(GeoPoint(5.0, 5.0), known = emptyList()))
    }

    @Test
    fun aZoomedOutMapHasNoSuchPlace() {
        assertNull(at(inB, zoom = 7.9))
    }
}
