package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile

/**
 * Where the session is in its own lifecycle. Off-route is a relation, not a
 * phase.
 *
 * [Paused] is guidance not accepting fixes: the session still holds the last
 * published state, and the next fix after a resume is the new position. A
 * paused session that is stopped ends in [Stopped], never in [Arrived], because
 * no arrival can be detected while fixes are not consumed.
 */
enum class NavigationPhase {
    Idle,
    Following,
    Rerouting,
    Paused,
    Arrived,
    Stopped,
}

/** How the current fix relates to the active route line. */
enum class RouteRelation {
    Unknown,
    OnRoute,

    /** Off the current step line but still on the route. */
    OffStepOnRoute,

    /** Beyond the configured deviation threshold. */
    OffRoute,
}

/** One guidance instruction ahead of the driver, in engine-neutral terms. */
data class NavigationInstruction(
    val text: String,
    val streetName: String? = null,
    val distanceToInstructionMeters: Double? = null,
)

/**
 * One emitted navigation state. It carries the active route so a consumer can
 * draw a rerouted line without a second channel; [routeRevision] changes only
 * when the route is replaced.
 *
 * [remainingDistanceMeters], [remainingDurationSeconds] and [etaEpochMillis]
 * are counted from the route's own model, not from the follower's second
 * arithmetic. [etaEpochMillis] is the wall-clock time at publication plus the
 * remaining duration, so a stale or simulated [LocationFix.timeMillis] cannot
 * make the arrival appear in the past.
 */
data class NavigationState(
    val phase: NavigationPhase = NavigationPhase.Idle,
    val fix: LocationFix? = null,
    val snappedPosition: GeoPoint? = null,
    val relation: RouteRelation = RouteRelation.Unknown,
    val distanceFromRouteMeters: Double = 0.0,
    /** The point of the route line [distanceFromRouteMeters] is measured to. */
    val nearestRoutePoint: GeoPoint? = null,
    val remainingDistanceMeters: Double = 0.0,
    val remainingDurationSeconds: Double = 0.0,
    val etaEpochMillis: Long? = null,
    val nextInstruction: NavigationInstruction? = null,
    val activeRoute: Route? = null,
    val routeRevision: Long = 0,
    val rerouteCount: Int = 0,
    val lastRerouteMillis: Long? = null,
    val profile: RouteProfile? = null,
    /** False when the session keeps to its line and never replaces it, as for a followed track. */
    val reroutes: Boolean = true,
    /** Off the route because the user is behind a stop they have not visited; the distance is the one back to it. */
    val stopMissed: Boolean = false,
    /** Not yet on a followed track that starts elsewhere; the distance is the one to its start. */
    val startAhead: Boolean = false,
    /** With [startAhead]: the user set out on a loop in the other direction. */
    val wrongWay: Boolean = false,
)

/** Evidence from one completed replay or live session. */
data class NavigationRun(
    val fixCount: Int,
    val inaccurateFixCount: Int,
    val offRouteFixCount: Int,
    val rerouteCount: Int,
    val arrived: Boolean,
    val detectionMillis: Long?,
    val lastRerouteMillis: Long?,
    val finalRoute: Route?,
)
