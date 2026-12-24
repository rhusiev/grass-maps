package nl.r1a.grassmaps.map

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LayerSpec
import org.maplibre.compose.map.MapState
import org.maplibre.spatialk.geojson.Point
import org.maplibre.spatialk.geojson.Position

/** The source layer both map styles draw place icons from. */
private const val PLACES_SOURCE_LAYER = "pois"
private const val KIND_PROPERTY = "kind"
private const val NAME_PROPERTY = "name"
private const val TRANSLATED_NAME_PREFIX = "name:"

/** One place icon on the screen. [kind] is the tile's category value, such as "cafe", without an OSM key. */
data class RenderedPlace(
    val position: GeoPoint,
    val kind: String?,
    val names: Set<String>,
)

/**
 * The place icons drawn within [reach] of [point], nearest first. The engine
 * answers from what it draws, so an icon hidden by a collision, the zoom or a
 * filter is never an answer.
 */
internal suspend fun MapState.renderedPlaces(
    layers: List<LayerSpec>,
    point: GeoPoint,
    reach: Dp,
): List<RenderedPlace> {
    val ids = layers.filter { it.sourceLayer == PLACES_SOURCE_LAYER }.map { it.id.value }.toSet()
    val centre = screenLocationFromPosition(Position(longitude = point.longitude, latitude = point.latitude))
    if (ids.isEmpty() || centre == null) {
        return emptyList()
    }
    val area = DpRect(centre.x - reach, centre.y - reach, centre.x + reach, centre.y + reach)
    return queryRenderedFeatures(area, ids)
        .mapNotNull { feature ->
            val position = (feature.geometry as? Point)?.coordinates ?: return@mapNotNull null
            val properties = feature.properties ?: return@mapNotNull null
            RenderedPlace(
                position = GeoPoint(latitude = position.latitude, longitude = position.longitude),
                kind = properties.text(KIND_PROPERTY),
                names =
                    properties.keys
                        .filter { it == NAME_PROPERTY || it.startsWith(TRANSLATED_NAME_PREFIX) }
                        .mapNotNull { properties.text(it) }
                        .toSet(),
            )
        }.distinct()
        .sortedBy { place ->
            val at =
                screenLocationFromPosition(
                    Position(longitude = place.position.longitude, latitude = place.position.latitude),
                )
            if (at == null) {
                Float.MAX_VALUE
            } else {
                val dx = (at.x - centre.x).value
                val dy = (at.y - centre.y).value
                dx * dx + dy * dy
            }
        }
}

private fun JsonObject.text(key: String): String? =
    (this[key] as? JsonPrimitive)
        ?.takeIf {
            it.isString
        }?.content
        ?.takeIf { it.isNotBlank() }
