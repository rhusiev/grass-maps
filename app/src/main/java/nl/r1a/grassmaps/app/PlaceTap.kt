package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.map.RenderedPlace
import nl.r1a.grassmaps.plugin.api.contract.CancellationHandle
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.provider.Place
import nl.r1a.grassmaps.plugin.api.provider.PlaceHit
import nl.r1a.grassmaps.plugin.api.provider.SearchContext
import kotlin.math.cos

/**
 * How far an index record may lie from the icon that draws the same place. The
 * tiles put a building's icon at a label point and the index at its centroid,
 * so a large mall or park can differ by a few hundred metres. A named match may
 * use that range because the name confirms it; an unnamed one may not.
 */
private const val NAMED_REACH_METERS = 300.0
private const val UNNAMED_REACH_METERS = 40.0
private const val CANDIDATES = 10
private const val METERS_PER_DEGREE = 111_320.0

/** The OSM keys a tile's bare category value can belong to. */
private val KIND_KEYS = listOf("amenity", "shop", "tourism", "leisure", "natural", "highway", "railway", "public_transport", "historic")

/** One index record a tapped icon stands for: the section that holds it, and its id there. */
internal data class TappedPlace(
    val section: String,
    val placeId: String,
)

/**
 * Finds the index record behind a tapped map icon.
 *
 * The tiles and the index are built from the same data but share no id, so a
 * named icon is matched by name near its position and an unnamed one, such as a
 * drinking tap, by its category at almost the same spot. Null means the packs
 * hold no record for the icon.
 */
internal class PlaceTapLookup(
    private val sections: suspend () -> List<String>,
    private val search: suspend (String, String, SearchContext, Int) -> Outcome<List<PlaceHit>>,
    private val pois: suspend (String, BoundingBox, Set<String>, Int) -> Outcome<List<Place>>,
) {
    suspend fun find(icon: RenderedPlace): TappedPlace? {
        val found =
            sections().flatMap { section ->
                if (icon.names.isEmpty()) unnamed(section, icon) else named(section, icon)
            }
        return found.minByOrNull { (_, position) -> squaredDistance(icon.position, position) }?.first
    }

    private suspend fun named(
        section: String,
        icon: RenderedPlace,
    ): List<Pair<TappedPlace, GeoPoint>> {
        val context = SearchContext(viewport = boxAround(icon.position, NAMED_REACH_METERS), position = icon.position)
        return icon.names.flatMap { name ->
            when (val hits = search(section, name, context, CANDIDATES)) {
                is Outcome.Failure -> {
                    emptyList()
                }

                is Outcome.Success -> {
                    hits.value
                        .filter { !it.isCoordinate && it.name in icon.names }
                        .map { TappedPlace(section, it.id) to it.position }
                }
            }
        }
    }

    private suspend fun unnamed(
        section: String,
        icon: RenderedPlace,
    ): List<Pair<TappedPlace, GeoPoint>> {
        val kind = icon.kind ?: return emptyList()
        val kinds = KIND_KEYS.map { key -> "$key=$kind" }.toSet()
        return when (val places = pois(section, boxAround(icon.position, UNNAMED_REACH_METERS), kinds, CANDIDATES)) {
            is Outcome.Failure -> emptyList()
            is Outcome.Success -> places.value.map { TappedPlace(section, it.id) to it.position }
        }
    }
}

/** The lookup over every mounted pack's search section. */
internal fun AppContainer.placeTapLookup(): PlaceTapLookup =
    PlaceTapLookup(
        sections = {
            startSearchIndexes()
            searchIndexes.state.value.indexes
                .map { it.name }
        },
        search = { section, query, context, limit -> places.search(section, query, context, limit, CancellationHandle.None) },
        pois = { section, box, kinds, limit -> places.pois(section, box, kinds, limit, CancellationHandle.None) },
    )

internal fun boxAround(
    point: GeoPoint,
    meters: Double,
): BoundingBox {
    val latitude = meters / METERS_PER_DEGREE
    val longitude = latitude / cos(Math.toRadians(point.latitude))
    return BoundingBox(
        southWest = GeoPoint(point.latitude - latitude, point.longitude - longitude),
        northEast = GeoPoint(point.latitude + latitude, point.longitude + longitude),
    )
}

private fun squaredDistance(
    from: GeoPoint,
    to: GeoPoint,
): Double {
    val north = to.latitude - from.latitude
    val east = (to.longitude - from.longitude) * cos(Math.toRadians(from.latitude))
    return north * north + east * east
}
