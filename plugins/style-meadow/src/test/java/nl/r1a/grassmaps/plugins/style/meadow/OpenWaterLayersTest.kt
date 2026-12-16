package nl.r1a.grassmaps.plugins.style.meadow

import kotlinx.serialization.json.JsonElement
import nl.r1a.grassmaps.plugin.api.model.StyleId
import nl.r1a.grassmaps.plugin.api.testing.fixture.StyleFilters
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Poltva runs in a culvert under Svobody Avenue in Lviv. The pack keeps
 * the OSM `layer=-3` on the waterway but drops `tunnel=culvert`, so the style
 * is the last place that can keep it off the open-water layers.
 */
class OpenWaterLayersTest {
    private val provider = MeadowMapLayerProvider()
    private val style = StyleId("meadow")

    @Test
    fun aCulvertedWaterwayDoesNotReachTheOpenWaterLayers() {
        val river = filter("water_river__region")
        val stream = filter("water_stream__region")

        assertFalse(StyleFilters.matches(river, mapOf("kind" to "river", "layer" to -3)))
        assertFalse(StyleFilters.matches(stream, mapOf("kind" to "stream", "layer" to -1)))
        assertTrue(StyleFilters.matches(river, mapOf("kind" to "river")))
        assertTrue(StyleFilters.matches(river, mapOf("kind" to "river", "layer" to 0)))
    }

    @Test
    fun aWaterPolygonBelowTheSurfaceDoesNotReachTheWaterFill() {
        val fill = filter("water__region")

        assertFalse(StyleFilters.matches(fill, polygon("kind" to "water", "layer" to -1)))
        assertFalse(StyleFilters.matches(fill, polygon("kind" to "water", "tunnel" to "culvert")))
        assertTrue(StyleFilters.matches(fill, polygon("kind" to "water")))
        assertTrue(StyleFilters.matches(fill, polygon("kind" to "lake", "layer" to 0)))
    }

    @Test
    fun aRiverLineDoesNotReachTheWaterFill() {
        val fill = filter("water__region")

        assertFalse(StyleFilters.matches(fill, line("kind" to "river")))
        assertFalse(StyleFilters.matches(fill, line("kind" to "stream", "layer" to 0)))
        assertTrue(StyleFilters.matches(fill, polygon("kind" to "river")))
    }

    @Test
    fun aCanalLineReachesTheRiverLineLayer() {
        val river = filter("water_river__region")

        assertTrue(StyleFilters.matches(river, line("kind" to "canal")))
        assertFalse(StyleFilters.matches(river, line("kind" to "canal", "layer" to -1)))
        assertFalse(StyleFilters.matches(filter("water__region"), line("kind" to "canal")))
    }

    // The waterway label starts at zoom 13 and named streams carry line
    // geometry in the z13 tiles, so the stream and river lines must already
    // be visible there; a label must never promise a feature the style hides.
    @Test
    fun aWaterwayLineIsVisibleWhereverItsLabelShows() {
        for (variant in listOf(style, StyleId("meadow-dark"))) {
            val label = minZoom("water_waterway_label__region", variant)
            val stream = minZoom("water_stream__region", variant)
            val river = minZoom("water_river__region", variant)

            assertTrue("$variant stream line at $stream, label at $label", stream <= label)
            assertTrue("$variant river line at $river, label at $label", river <= label)
        }
    }

    private fun minZoom(
        id: String,
        variant: StyleId,
    ): Float =
        provider
            .layers(variant)
            .single { it.spec.id.value == id }
            .spec.minZoom

    private fun polygon(vararg tags: Pair<String, Any>) = mapOf("\$type" to "Polygon", *tags)

    private fun line(vararg tags: Pair<String, Any>) = mapOf("\$type" to "LineString", *tags)

    private fun filter(id: String): JsonElement? =
        provider
            .layers(style)
            .single { it.spec.id.value == id }
            .spec.filter
}
