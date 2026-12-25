package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.RegionOutline

/** The map shows a place no installed map covers. [region] is the oblast there, when its border is known. */
internal data class UncoveredPlace(
    val region: String?,
)

/** An oblast pack holds tiles from this zoom on. Below it the world overview draws, or nothing does. */
private const val OBLAST_MIN_ZOOM = 8.0

/**
 * What the middle of the screen lacks, or null when an installed oblast covers
 * it or the map is zoomed out. Without this the user sees an empty surface and
 * no reason. An oblast's border decides when it is known, and else its box,
 * which also covers corners of the neighbours: a missing hint is better there
 * than one over a map that draws.
 */
internal fun uncoveredPlace(
    camera: Camera,
    oblasts: Map<String, BoundingBox>,
    outlines: List<RegionOutline>,
): UncoveredPlace? {
    if (camera.zoom < OBLAST_MIN_ZOOM) {
        return null
    }
    val covered =
        oblasts.any { (region, box) ->
            box.contains(camera.center) && outlines.firstOrNull { it.region == region }?.contains(camera.center) != false
        }
    return if (covered) null else UncoveredPlace(outlines.firstOrNull { it.contains(camera.center) }?.region)
}
