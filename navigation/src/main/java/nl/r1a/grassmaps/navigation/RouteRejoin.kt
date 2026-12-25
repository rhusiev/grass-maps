package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.provider.Route
import kotlin.math.max

/**
 * Finds the later step of the route a user is on after a gap in the fixes or a
 * shortcut.
 *
 * The core waits at the step the user has left, even when the user walks on
 * the route further ahead. A step behind the next stop is never offered: the
 * user has not been at that stop, so the way to it still counts.
 */
internal class RouteRejoin(
    private val locator: PolylineLocator,
    stepMeters: List<Double>,
    private val stopMeters: List<Double>,
    private val config: NavigationConfig,
) {
    private val stepEnds = stepMeters.runningReduce(Double::plus)
    private var candidateFixes = 0

    /** The step after [currentStep] that [fix] is on, once enough fixes in a row agree, else null. */
    fun stepFor(
        fix: LocationFix,
        currentStep: Int,
        offStep: Boolean,
    ): Int? {
        val currentEnd = stepEnds.getOrNull(currentStep)
        if (!offStep || currentEnd == null) {
            candidateFixes = 0
            return null
        }
        val nearest = locator.locateBetween(fix.position, currentEnd, nextStop(stopMeters, currentEnd, locator.totalMeters())) { 0.0 }
        val reach = max(config.minimumHorizontalAccuracyMeters.toDouble(), fix.accuracyMeters)
        if (nearest == null || nearest.distanceMeters > reach) {
            candidateFixes = 0
            return null
        }
        candidateFixes += 1
        if (candidateFixes < config.offRouteConfirmFixes) {
            return null
        }
        val step = stepEnds.indexOfFirst { nearest.alongMeters < it }.let { if (it < 0) stepEnds.lastIndex else it }
        return step.takeIf { it > currentStep }
    }

    companion object {
        private const val AT_STOP_METERS = 1.0

        /** Where the stops on the way lie along the route's line. The destination is not one of them. */
        fun stopsOf(
            route: Route,
            locator: PolylineLocator,
        ): List<Double> =
            route.segments.dropLast(1).mapNotNull { leg ->
                (leg.endIndex - 1).takeIf { it in route.geometry.indices }?.let(locator::alongVertex)
            }

        /** The first stop not yet passed at [alongMeters], or the end of the line. */
        fun nextStop(
            stops: List<Double>,
            alongMeters: Double,
            totalMeters: Double,
        ): Double = stops.firstOrNull { it >= alongMeters - AT_STOP_METERS } ?: totalMeters
    }
}
