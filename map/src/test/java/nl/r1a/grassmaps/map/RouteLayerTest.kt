package nl.r1a.grassmaps.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import nl.r1a.grassmaps.map.style.stopPoints
import nl.r1a.grassmaps.map.style.toFeatureCollection
import nl.r1a.grassmaps.map.style.toPointFeatureCollection
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RouteLineRun
import nl.r1a.grassmaps.plugin.api.model.RouteLineStyle
import nl.r1a.grassmaps.plugin.api.model.StyleId
import nl.r1a.grassmaps.plugin.api.model.StyleSpec
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteLayerTest {
    @Test
    fun theRouteBecomesOneLineStringWithLongitudeFirst() {
        val route = route()

        val root = Json.parseToJsonElement(route.toFeatureCollection()).jsonObject

        assertEquals("FeatureCollection", root.getValue("type").toStringValue())
        val feature = (root.getValue("features") as JsonArray).single().jsonObject
        val geometry = feature.getValue("geometry") as JsonObject
        assertEquals("LineString", geometry.getValue("type").toStringValue())
        val coordinates = geometry["coordinates"] as JsonArray
        assertEquals(2, coordinates.size)
        val first = coordinates[0] as JsonArray
        assertEquals(24.0316, (first[0] as JsonPrimitive).double, 0.0)
        assertEquals(49.8419, (first[1] as JsonPrimitive).double, 0.0)
    }

    @Test
    fun eachRouteEndBecomesOneLongitudeFirstPoint() {
        val point = GeoPoint(49.8419, 24.0316)

        val root = Json.parseToJsonElement(listOf(point).toPointFeatureCollection()).jsonObject

        val feature = (root.getValue("features") as JsonArray).single().jsonObject
        val geometry = feature.getValue("geometry") as JsonObject
        assertEquals("Point", geometry.getValue("type").toStringValue())
        val coordinates = geometry["coordinates"] as JsonArray
        assertEquals(24.0316, (coordinates[0] as JsonPrimitive).double, 0.0)
        assertEquals(49.8419, (coordinates[1] as JsonPrimitive).double, 0.0)
    }

    @Test
    fun aStopIsMarkedWhereItsLegEnds() {
        val start = GeoPoint(49.84, 24.03)
        val stop = GeoPoint(49.85, 24.03)
        val end = GeoPoint(49.86, 24.03)
        val legs = listOf(RouteSegment(0, 2, 1_000.0, 700.0), RouteSegment(1, 3, 1_000.0, 700.0))

        val route = Route(listOf(start, stop, end), distanceMeters = 2_000.0, durationSeconds = 1_400.0, segments = legs)

        assertEquals(listOf(stop), route.stopPoints())
        assertEquals(emptyList<GeoPoint>(), route.copy(segments = legs.take(1)).stopPoints())
    }

    @Test
    fun theHostStateKeepsAndClearsTheRoute() {
        val state =
            MapHostState(
                StyleSpec(StyleId("meadow"), """{"version":8}"""),
                Camera(center = GeoPoint(49.84, 24.03), zoom = 12.0),
            ) { null }
        val route = route()

        state.updateRoute(route)
        assertEquals(route, state.route.value)

        state.updateRoute(null)
        assertNull(state.route.value)
    }

    @Test
    fun theHostStateKeepsTheColourStyleWithItsRoute() {
        val state =
            MapHostState(
                StyleSpec(StyleId("meadow"), """{"version":8}"""),
                Camera(center = GeoPoint(49.84, 24.03), zoom = 12.0),
            ) { null }
        val route = route()
        val style =
            RouteLineStyle(
                runs = listOf(RouteLineRun(0, 1, "#4A3AA7")),
                stripeColour = "#202124",
            )

        state.updateRoute(route, style)

        assertEquals(style, state.routeStyle.value)

        state.updateRoute(route)

        assertEquals(RouteLineStyle(), state.routeStyle.value)
    }

    private fun route(): Route =
        Route(
            geometry =
                listOf(
                    GeoPoint(49.8419, 24.0316),
                    GeoPoint(49.8365, 24.0250),
                ),
            distanceMeters = 1_009.0,
            durationSeconds = 716.27,
        )

    private fun kotlinx.serialization.json.JsonElement.toStringValue(): String = (this as JsonPrimitive).content
}
