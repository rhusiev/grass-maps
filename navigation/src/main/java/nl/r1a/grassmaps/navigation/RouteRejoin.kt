package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.provider.Route
import kotlin.math.max

/**
 * Finds the later step of the route a user is on after a gap in the fixes or a
 * shortcut.
 *
 * The core waits at the step the user has left, even when the user walks on
 * the route further ahead. A step behind the next stop is offered only after a
 * gap in the fixes that the way through the stop explains. A user seen leaving
 * the route has not been at that stop, so the way to it still counts.
 */
internal class RouteRejoin(
    private val locator: PolylineLocator,
    stepMeters: List<Double>,
    private val stopMeters: List<Double>,
    private val config: NavigationConfig,
) {
    private val stepEnds = stepMeters.runningReduce(Double::plus)
    private var candidateFixes = 0
    private var lastOnStep: LocationFix? = null
    private var offSteps = 0

    /** The last fix on the current step, when the next one came from far ahead. */
    private var beforeGap: LocationFix? = null

    /** The step after [currentStep] that [fix] is on, once enough fixes in a row agree, else null. */
    fun stepFor(
        fix: LocationFix,
        currentStep: Int,
        offStep: Boolean,
    ): Int? {
        val currentEnd = stepEnds.getOrNull(currentStep)
        if (!offStep || currentEnd == null) {
            candidateFixes = 0
            offSteps = 0
            lastOnStep = fix
            return null
        }
        if (offSteps == 0) {
            beforeGap = lastOnStep?.takeIf { GeoMath.distanceMeters(it.position, fix.position) > GAP_METERS }
        }
        offSteps += 1
        val start = stepEnds.getOrElse(currentStep - 1) { 0.0 }
        val due = nextStop(stopMeters, start, locator.totalMeters())
        val nearest = near(fix, currentEnd, due) ?: beforeGap?.let { behindStop(fix, it, start, due) }
        if (nearest == null) {
            candidateFixes = 0
            // Seen elsewhere after the gap, so the gap no longer explains a stop left out.
            beforeGap = null
            return null
        }
        candidateFixes += 1
        if (candidateFixes < config.offRouteConfirmFixes) {
            return null
        }
        val step = stepEnds.indexOfFirst { nearest.alongMeters < it }.let { if (it < 0) stepEnds.lastIndex else it }
        return step.takeIf { it > currentStep }
    }

    /** The place of [fix] between two points of the line, or null when it is not on that part. */
    private fun near(
        fix: LocationFix,
        startMeters: Double,
        endMeters: Double,
    ): PolylineLocator.Projection? {
        val reach = max(config.minimumHorizontalAccuracyMeters.toDouble(), fix.accuracyMeters)
        return locator.locateBetween(fix.position, startMeters, endMeters) { 0.0 }?.takeIf { it.distanceMeters <= reach }
    }

    /**
     * The place of [fix] behind the stop at [dueMeters], if the way there from
     * [before] through the stop is about as long as the gap between the two.
     */
    private fun behindStop(
        fix: LocationFix,
        before: LocationFix,
        startMeters: Double,
        dueMeters: Double,
    ): PolylineLocator.Projection? {
        val behind = near(fix, dueMeters, nextStop(stopMeters, dueMeters, locator.totalMeters())) ?: return null
        val left = locator.locateBetween(before.position, startMeters, dueMeters) { 0.0 } ?: return null
        val gap = GeoMath.distanceMeters(before.position, fix.position)
        return behind.takeIf { it.alongMeters - left.alongMeters <= gap * MAX_WAY_PER_GAP }
    }

    companion object {
        private const val AT_STOP_METERS = 1.0

        /** Further than anyone on foot or a bike gets between two fixes. Chosen, not measured. */
        private const val GAP_METERS = 50.0

        /** A way with corners is up to 1.41 times the straight line. Chosen, not measured. */
        private const val MAX_WAY_PER_GAP = 1.5

        /** Where the stops on the way lie along the route's line. The destination is not one of them. */
        fun stopsOf(
            route: Route,
            locator: PolylineLocator,
        ): List<Double> =
            route.segments.dropLast(1).mapNotNull { leg ->
                (leg.endIndex - 1).takeIf { it in route.geometry.indices }?.let(locator::alongVertex)
            }

        /** The first stop after [passedMeters], where the current step begins, or the end of the line. */
        fun nextStop(
            stops: List<Double>,
            passedMeters: Double,
            totalMeters: Double,
        ): Double = stops.firstOrNull { it > passedMeters + AT_STOP_METERS } ?: totalMeters
    }
}
