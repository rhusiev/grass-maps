package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.provider.Route
import kotlin.math.max
import kotlin.math.min

/**
 * Follows a line without instructions, such as a recorded track.
 *
 * Such a line often meets itself: a loop ends where it starts, and a way there
 * and back runs over one path twice. The nearest point of the whole line then
 * says nothing about progress. A loop would be finished on its first fix. So
 * [TrackProgress] remembers how far the user is and looks around that place
 * first.
 *
 * It reports no deviation verdict ([FollowerDeviation.Unknown]): the session
 * decides that with the distance to the whole line.
 */
class TrackRouteFollower(
    private val config: NavigationConfig = NavigationConfig(),
) : RouteFollowerEngine {
    override fun begin(route: Route): Outcome<RouteFollowerHandle> {
        val locator = PolylineLocator(route.geometry)
        val total = route.distanceMeters.takeIf { it.isFinite() && it > 0.0 } ?: locator.totalMeters()
        if (route.geometry.size < 2) {
            return Outcome.Failure(AppError.InvalidInput)
        }
        return Outcome.Success(
            Handle(
                locator,
                TrackProgress(locator, config, isLoop(route.geometry, locator.totalMeters())),
                total,
                config.arrivalDistanceMeters,
            ),
        )
    }

    private class Handle(
        private val locator: PolylineLocator,
        private val progress: TrackProgress,
        private val totalMeters: Double,
        private val arrivalDistanceMeters: Double,
    ) : RouteFollowerHandle {
        override fun initialFix(fix: LocationFix): Outcome<FollowerSnapshot> = update(fix)

        @Synchronized
        override fun update(fix: LocationFix): Outcome<FollowerSnapshot> {
            val nearest = locator.locate(fix.position) ?: return Outcome.Failure(AppError.InvalidInput)
            val along = progress.advance(fix.position, nearest)
            val start = locator.pointAt(0.0)?.takeIf { !progress.joined || progress.behindStart }
            val lineMeters = locator.totalMeters()
            val remaining = if (lineMeters > 0.0) totalMeters * (1.0 - along / lineMeters).coerceIn(0.0, 1.0) else 0.0
            return Outcome.Success(
                FollowerSnapshot(
                    snappedPosition = start ?: nearest.position,
                    deviation = FollowerDeviation.Unknown,
                    deviationMeters = start?.let { GeoMath.distanceMeters(fix.position, it) } ?: nearest.distanceMeters,
                    arrived = remaining <= arrivalDistanceMeters,
                    remainingDistanceMeters = remaining,
                    startAhead = start != null,
                    wrongWay = progress.behindStart,
                ),
            )
        }

        override fun close() {
            // Nothing native to release.
        }
    }
}

/**
 * How far along a line the user is, in the line's own metres, starting at 0.
 *
 * Progress moves with the fixes near the known place. A fix far from there but
 * on another part of the line is a shortcut only once the user has walked
 * [REJOIN_TRAVEL_METERS] along that part in the line's direction; crossing it
 * is not enough. All distances here are chosen, not measured.
 */
internal class TrackProgress(
    private val locator: PolylineLocator,
    private val config: NavigationConfig,
    private val loop: Boolean = false,
) {
    private var alongMeters = 0.0

    /** Whether the user has been on the line at the known place at least once. */
    var joined = false
        private set

    /** Whether the user walked back over the start of a loop and is on its last part. */
    var behindStart = false
        private set
    private var previous: GeoPoint? = null
    private var rejoin: Rejoin? = null

    /** The progress after a fix at [position], whose closest point on the whole line is [nearest]. */
    fun advance(
        position: GeoPoint,
        nearest: PolylineLocator.Projection,
    ): Double {
        val moved = previous?.let { GeoMath.distanceMeters(it, position) } ?: 0.0
        previous = position
        val ahead = max(LOOK_AHEAD_METERS, moved * LOOK_AHEAD_FACTOR)
        val around =
            locator.locateBetween(position, alongMeters - LOOK_BACK_METERS, alongMeters + ahead) { candidate ->
                val step = candidate.alongMeters - alongMeters
                if (step < 0.0) -step * BACKWARD_COST else max(0.0, step - moved) * FORWARD_COST
            }
        if (around != null && around.distanceMeters <= config.maxDeviationMeters) {
            joined = true
            behindStart = false
            rejoin = null
            alongMeters = around.alongMeters
        } else if (joined && isBehindStart(nearest)) {
            behindStart = true
            rejoin = null
        } else {
            behindStart = false
            tryRejoin(nearest, ahead)
        }
        return alongMeters
    }

    /**
     * The last part of a loop lies right behind its start. A user who has
     * hardly begun and is there set out the wrong way; on the way back they
     * walk it in the line's direction, and that must not finish the loop.
     */
    private fun isBehindStart(nearest: PolylineLocator.Projection): Boolean {
        val total = locator.totalMeters()
        return loop &&
            nearest.distanceMeters <= config.maxDeviationMeters &&
            alongMeters < min(BEGUN_METERS, total * BEGUN_SHARE) &&
            nearest.remainingMeters < min(FIRST_JOIN_REMAINING_METERS, total / 2)
    }

    private fun tryRejoin(
        nearest: PolylineLocator.Projection,
        ahead: Double,
    ) {
        if (nearest.distanceMeters > config.minimumHorizontalAccuracyMeters) {
            rejoin = null
            return
        }
        val along = nearest.alongMeters
        val started =
            rejoin
                ?.takeIf { along >= it.lastMeters - REJOIN_BACKWARD_METERS && along <= it.lastMeters + ahead }
                ?.startMeters ?: along
        rejoin = Rejoin(started, along)
        // The way from a car park to a loop's start often follows the loop's
        // last metres. Before the line was joined that is not its end.
        val plausible = joined || nearest.remainingMeters >= FIRST_JOIN_REMAINING_METERS
        if (plausible && along - started >= REJOIN_TRAVEL_METERS) {
            joined = true
            rejoin = null
            alongMeters = along
        }
    }

    private class Rejoin(
        val startMeters: Double,
        val lastMeters: Double,
    )

    private companion object {
        const val LOOK_BACK_METERS = 30.0
        const val LOOK_AHEAD_METERS = 100.0

        /** After a gap in the fixes the user can be further along than the straight line between them. */
        const val LOOK_AHEAD_FACTOR = 1.5

        /** Below 1, so a user who turns back is still followed back. */
        const val BACKWARD_COST = 0.5
        const val FORWARD_COST = 0.1
        const val REJOIN_TRAVEL_METERS = 20.0
        const val REJOIN_BACKWARD_METERS = 5.0
        const val FIRST_JOIN_REMAINING_METERS = 500.0

        /** Up to here a loop counts as hardly begun. */
        const val BEGUN_METERS = 200.0
        const val BEGUN_SHARE = 0.25
    }
}
