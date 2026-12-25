package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The straight-line distance with its compass direction and the travel-time estimate on the place card
 * (T-0612). Both come from local arithmetic: opening a card never calls the
 * router. [timeText] is marked as an estimate, because the distance is
 * straight-line and the pace is fixed; it is null for a trip of over
 * [MAX_SECONDS], where such an estimate says nothing useful.
 */
data class PlaceCardEta(
    val distanceText: String,
    val timeText: String?,
) {
    companion object {
        /** IUGG mean Earth radius, metres - the same value `:map` uses. */
        const val EARTH_RADIUS_METERS: Double = 6_371_000.0

        /** The longest trip that gets a time: six hours, a chosen limit. */
        const val MAX_SECONDS: Double = 21_600.0
    }
}

/** A steady pace for the estimate only, metres per second: 4.5, 4 and 15 km/h, and 40 km/h by car. */
private fun RouteProfile.estimateMetersPerSecond(): Double =
    when (this) {
        RouteProfile.Walk -> 1.25
        RouteProfile.Hike -> 1.11
        RouteProfile.Bike -> 4.17
        RouteProfile.Car -> 11.1
    }

/**
 * The great-circle distance from [origin] to [destination], in metres.
 *
 * ui-shell cannot depend on `:map`, so the haversine formula lives here with
 * the same named radius; both readouts use the same Earth model.
 */
internal fun greatCircleMeters(
    origin: GeoPoint,
    destination: GeoPoint,
): Double {
    val fromLat = Math.toRadians(origin.latitude)
    val toLat = Math.toRadians(destination.latitude)
    val deltaLat = toLat - fromLat
    val deltaLon = Math.toRadians(destination.longitude - origin.longitude)
    val halfChord =
        sin(deltaLat / 2) * sin(deltaLat / 2) +
            cos(fromLat) * cos(toLat) * sin(deltaLon / 2) * sin(deltaLon / 2)
    return 2.0 * PlaceCardEta.EARTH_RADIUS_METERS * asin(sqrt(halfChord.coerceIn(0.0, 1.0)))
}

/** The one of eight compass directions that points from [origin] to [destination]. */
internal fun compassKey(
    origin: GeoPoint,
    destination: GeoPoint,
): String {
    val fromLat = Math.toRadians(origin.latitude)
    val toLat = Math.toRadians(destination.latitude)
    val deltaLon = Math.toRadians(destination.longitude - origin.longitude)
    val bearing = Math.toDegrees(atan2(sin(deltaLon) * cos(toLat), cos(fromLat) * sin(toLat) - sin(fromLat) * cos(toLat) * cos(deltaLon)))
    return COMPASS_KEYS[(bearing / DEGREES_PER_DIRECTION).roundToInt().mod(COMPASS_KEYS.size)]
}

private val COMPASS_KEYS = listOf("n", "ne", "e", "se", "s", "sw", "w", "nw").map { "compass_$it" }
private const val DEGREES_PER_DIRECTION = 45.0

/**
 * The estimate for one place, or null when either end of the trip is unknown.
 *
 * Distance and duration go through the app's one formatter each: [UnitText]
 * for the length and [durationText] for the minutes. A missing position yields
 * no fake ETA.
 */
internal fun placeCardEta(
    origin: GeoPoint?,
    destination: GeoPoint?,
    profile: RouteProfile,
    units: UnitSystem,
    strings: Strings,
    locale: Locale = Locale.getDefault(),
): PlaceCardEta? {
    if (origin == null || destination == null) {
        return null
    }
    val meters = greatCircleMeters(origin, destination)
    val seconds = meters / profile.estimateMetersPerSecond()
    return PlaceCardEta(
        distanceText = "${UnitText.distance(meters, units, strings, locale)} ${strings.resolve(compassKey(origin, destination))}",
        timeText =
            seconds
                .takeIf { it <= PlaceCardEta.MAX_SECONDS }
                ?.let { strings.resolve(PLACE_CARD_TIME_ESTIMATE, listOf(durationText(it, strings))) },
    )
}

internal const val PLACE_CARD_TIME_ESTIMATE = "place_card_time_estimate"
