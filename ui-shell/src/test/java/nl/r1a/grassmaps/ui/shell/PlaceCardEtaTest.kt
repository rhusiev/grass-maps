package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/**
 * Pins the cheap straight-line distance and walking-time estimate used in the
 * place card subtitle (T-0612). It stays a JVM test: the derivation and the
 * wording are resolved outside the private composable.
 */
class PlaceCardEtaTest {
    private val strings =
        MapStrings(
            mapOf(
                UnitStrings.DISTANCE_KILOMETRES to "%1\$s km",
                "route_preview_minutes" to "%1\$s min",
                "route_preview_hours_minutes" to "%1\$s h %2\$s min",
                "compass_n" to "N",
                "compass_s" to "S",
                PLACE_CARD_TIME_ESTIMATE to "≈ %1\$s",
            ),
        )

    @Test
    fun distanceAndTimeFollowTheStraightLineAndTheProfilesPace() {
        val origin = GeoPoint(0.0, 0.0)
        val destination = GeoPoint(0.01, 0.0)

        // 0.01 degrees of latitude at the equator on the IUGG mean radius.
        assertEquals(1_111.949, greatCircleMeters(origin, destination), 0.01)

        val eta = { profile: RouteProfile -> placeCardEta(origin, destination, profile, UnitSystem.Metric, strings, Locale.US) }
        assertEquals(PlaceCardEta("1.1 km N", "≈ 15 min"), eta(RouteProfile.Walk))
        assertEquals(PlaceCardEta("1.1 km N", "≈ 17 min"), eta(RouteProfile.Hike))
        assertEquals(PlaceCardEta("1.1 km N", "≈ 5 min"), eta(RouteProfile.Bike))
    }

    @Test
    fun aFarPlaceKeepsItsDistanceButGetsNoTime() {
        val eta = placeCardEta(GeoPoint(49.84, 24.03), GeoPoint(48.62, 24.55), RouteProfile.Walk, UnitSystem.Metric, strings, Locale.US)

        assertEquals("140 km S", eta?.distanceText?.replace(Regex("\\.\\d+"), ""))
        assertNull(eta?.timeText)
    }

    @Test
    fun theDirectionPointsFromTheUserToThePlace() {
        val lviv = GeoPoint(49.84, 24.03)

        assertEquals("compass_n", compassKey(lviv, GeoPoint(49.85, 24.03)))
        assertEquals("compass_ne", compassKey(lviv, GeoPoint(49.85, 24.0455)))
        assertEquals("compass_w", compassKey(lviv, GeoPoint(49.84, 24.02)))
        assertEquals("compass_nw", compassKey(lviv, GeoPoint(49.85, 24.0145)))
    }

    @Test
    fun withoutAPositionThereIsNoEstimate() {
        val destination = GeoPoint(49.82, 24.02)

        assertNull(placeCardEta(null, destination, RouteProfile.Walk, UnitSystem.Metric, strings, Locale.US))
        assertNull(placeCardEta(GeoPoint(49.8, 24.0), null, RouteProfile.Walk, UnitSystem.Metric, strings, Locale.US))
    }

    private class MapStrings(
        private val values: Map<String, String>,
    ) : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String {
            val template = values[key] ?: return key
            return if (arguments.isEmpty()) {
                template
            } else {
                String.format(Locale.US, template, *arguments.toTypedArray())
            }
        }

        override fun contains(key: String): Boolean = key in values
    }
}
