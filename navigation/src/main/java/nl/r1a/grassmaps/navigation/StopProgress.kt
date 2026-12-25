package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.provider.Route
import kotlin.math.max

/**
 * Which stops of one route the user has visited, and the way back when off it.
 *
 * The follower's position does not tell: it waits at the end of a step, which is
 * a stop's own place, also for a user who went around that stop. So a stop counts
 * once the follower is on a step behind it, or once a fix was at it.
 */
internal class StopProgress(
    route: Route,
    private val locator: PolylineLocator,
    routeMeters: Double,
    private val config: NavigationConfig,
) {
    private val stops = RouteRejoin.stopsOf(route, locator)
    private val total = locator.totalMeters()

    /** The line's own metres for one metre of the route's model. */
    private val scale = if (routeMeters > 0.0) total / routeMeters else 1.0
    private var reached = 0.0
    private var passed = 0.0

    /** How far along the route, in its own metres, every stop was visited. */
    val passedMeters: Double get() = passed / scale

    fun observe(
        fix: LocationFix,
        snapshot: FollowerSnapshot?,
        alongMeters: Double,
    ) {
        passed = max((snapshot?.stepStartMeters ?: alongMeters) * scale, reached)
        val due = RouteRejoin.nextStop(stops, passed, total)
        val stop = locator.pointAt(due)
        if (due < total && stop != null && GeoMath.distanceMeters(fix.position, stop) <= config.maxDeviationMeters) {
            reached = due
            passed = due
        }
    }

    /**
     * The nearest point of the way the user still has to go up to the next stop.
     * The whole line can run right under the user behind a stop they skipped,
     * and "0 m to the route" would then send them nowhere. There the stop
     * itself is what they have to go back to.
     */
    fun wayBack(
        fix: LocationFix,
        alongMeters: Double,
    ): WayBack {
        val due = RouteRejoin.nextStop(stops, passed, total)
        val behind = if (due < total) locator.locateBetween(fix.position, due, total) { 0.0 } else null
        val missed = behind != null && behind.distanceMeters <= config.maxDeviationMeters
        val from = if (missed) due else (alongMeters * scale).coerceIn(0.0, due)
        return WayBack(locator.locateBetween(fix.position, from, due) { 0.0 }, missed)
    }

    class WayBack(
        val nearest: PolylineLocator.Projection?,
        val stopMissed: Boolean,
    )
}
