package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.WebMercator
import kotlin.math.cos
import kotlin.math.sin

/** The north-up box around [points], or null when there is nothing to fit. */
internal fun boundsOf(points: List<GeoPoint>?): BoundingBox? {
    if (points.isNullOrEmpty()) {
        return null
    }
    return BoundingBox(
        southWest = GeoPoint(points.minOf { it.latitude }, points.minOf { it.longitude }),
        northEast = GeoPoint(points.maxOf { it.latitude }, points.maxOf { it.longitude }),
    )
}

/** The share of its own span a box of points gains on each side: chosen so no point sits under the side controls. */
private const val CONTROLS_MARGIN = 0.25

/** This box, wider on every side, so the points on its edge stay clear of the map controls. */
internal fun BoundingBox.clearOfControls(): BoundingBox {
    val latitude = (northEast.latitude - southWest.latitude) * CONTROLS_MARGIN
    val longitude = (northEast.longitude - southWest.longitude) * CONTROLS_MARGIN
    return BoundingBox(
        southWest =
            GeoPoint(
                (southWest.latitude - latitude).coerceAtLeast(-MAX_LATITUDE),
                (southWest.longitude - longitude).coerceAtLeast(-MAX_LONGITUDE),
            ),
        northEast =
            GeoPoint(
                (northEast.latitude + latitude).coerceAtMost(MAX_LATITUDE),
                (northEast.longitude + longitude).coerceAtMost(MAX_LONGITUDE),
            ),
    )
}

private const val METERS_PER_DEGREE = 111_320.0
private const val MAX_LATITUDE = 85.0
private const val HALF = 2.0

/**
 * The north-up box a north-up screen of [widthDp] by [heightDp] shows around
 * [camera]. The map lays out in dp, so the ground scale is metres per dp.
 */
internal fun viewportBounds(
    camera: Camera,
    widthDp: Int,
    heightDp: Int,
): BoundingBox {
    val metersPerDp = WebMercator.metersPerPixel(camera.center.latitude, camera.zoom)
    val halfLat = metersPerDp * heightDp / HALF / METERS_PER_DEGREE
    val latScale = cos(Math.toRadians(camera.center.latitude)).coerceAtLeast(MIN_COS)
    val halfLon = metersPerDp * widthDp / HALF / (METERS_PER_DEGREE * latScale)
    val south = (camera.center.latitude - halfLat).coerceIn(-MAX_LATITUDE, MAX_LATITUDE)
    val north = (camera.center.latitude + halfLat).coerceIn(-MAX_LATITUDE, MAX_LATITUDE)
    val west = (camera.center.longitude - halfLon).coerceIn(-MAX_LONGITUDE, MAX_LONGITUDE)
    val east = (camera.center.longitude + halfLon).coerceIn(-MAX_LONGITUDE, MAX_LONGITUDE)
    return BoundingBox(GeoPoint(south, west), GeoPoint(north, east))
}

/**
 * Where a search ranks from: the user when the screen shows them, so the nearest
 * pharmacy comes first however the map is panned, else the place they look at.
 */
internal fun searchOrigin(
    camera: Camera,
    user: GeoPoint?,
    widthDp: Int,
    heightDp: Int,
): GeoPoint = user?.takeIf { viewportBounds(camera, widthDp, heightDp).contains(it) } ?: camera.center

/**
 * The centre that keeps the zoom and bearing of [camera] and draws [point] in
 * the middle of the map that a bottom sheet of [sheetDp] and the widgets in the
 * top [topDp] leave visible. The tilt is
 * ignored, so on a tilted map the point sits only near that middle.
 */
internal fun centerAboveSheet(
    camera: Camera,
    point: GeoPoint,
    sheetDp: Float,
    topDp: Float = 0f,
): GeoPoint {
    val meters = WebMercator.metersPerPixel(point.latitude, camera.zoom) * (sheetDp - topDp) / HALF
    val bearing = Math.toRadians(camera.bearing)
    val latScale = cos(Math.toRadians(point.latitude)).coerceAtLeast(MIN_COS)
    return GeoPoint(
        latitude = (point.latitude - meters * cos(bearing) / METERS_PER_DEGREE).coerceIn(-MAX_LATITUDE, MAX_LATITUDE),
        longitude =
            (point.longitude - meters * sin(bearing) / (METERS_PER_DEGREE * latScale))
                .coerceIn(-MAX_LONGITUDE, MAX_LONGITUDE),
    )
}

/**
 * The zoom that shows an opened place in its surroundings. A map that already
 * shows streets keeps its zoom; a wider one comes in, less for a whole
 * settlement than for a building.
 */
internal fun placeZoom(
    current: Double,
    kind: String?,
): Double {
    val settlement = kind?.startsWith("place=") == true
    return when {
        settlement -> current.coerceAtLeast(SETTLEMENT_ZOOM)
        current < STREETS_ZOOM -> PLACE_ZOOM
        else -> current
    }
}

private const val SETTLEMENT_ZOOM = 12.0
private const val STREETS_ZOOM = 14.0
private const val PLACE_ZOOM = 16.0
private const val MIN_COS = 0.01
private const val MAX_LONGITUDE = 180.0
