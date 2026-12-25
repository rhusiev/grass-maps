package nl.r1a.grassmaps.app

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import nl.r1a.grassmaps.plugin.api.model.CameraUpdate
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.InstalledPack

/**
 * The map's sources kept in step with the packs the region store publishes.
 *
 * [installed] is the store's own list. It is republished after a catalogue
 * refresh and on every progress tick as well as after an install or a remove,
 * so only a pack that appeared, left or changed version is a change: a
 * publication that still names the packs [initial] serves resolves nothing.
 *
 * A resolve reads manifests and archive headers, so it stays off every path
 * that runs per fix, per frame or per recomposition. The store publishes on IO
 * after it has moved the pointer, so the pack a publication names is mounted.
 */
internal fun mapSourcesFollowing(
    initial: MapSources,
    installed: Flow<List<InstalledPack>>,
    resolve: suspend () -> MapSources,
): Flow<MapSources> =
    flow {
        var served = initial.packs
        installed.collect { packs ->
            if (servedPacks(packs) == served) {
                return@collect
            }
            val next = resolve()
            if (next.packs == served) {
                return@collect
            }
            served = next.packs
            emit(next)
        }
    }

/** Streets around the user are readable. Chosen, not derived. */
private const val NEW_MAP_ZOOM = 14.0

/**
 * Where the map moves when [next] brings an oblast that [previous] did not have,
 * or null to stay. A first download would otherwise end on a blank screen: the
 * map opens far from an oblast nobody has chosen yet. The user's own position
 * wins when the new oblast covers it. A map that already shows an installed
 * oblast stays where the user left it.
 */
internal fun moveToNewOblast(
    previous: MapSources,
    next: MapSources,
    center: GeoPoint?,
    position: GeoPoint?,
): CameraUpdate? {
    val added = next.oblasts.filterKeys { it !in previous.oblasts }.values
    val showsOblast = previous.oblasts.isNotEmpty() && center != null && next.oblasts.values.any { it.contains(center) }
    if (added.isEmpty() || showsOblast) {
        return null
    }
    if (position != null && added.any { it.contains(position) }) {
        return CameraUpdate(center = position, zoom = NEW_MAP_ZOOM)
    }
    val camera = MapSources.cameraOver(added)
    return CameraUpdate(center = camera.center, zoom = camera.zoom)
}
