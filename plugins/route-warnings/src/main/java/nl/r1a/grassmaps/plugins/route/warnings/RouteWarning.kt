package nl.r1a.grassmaps.plugins.route.warnings

import nl.r1a.grassmaps.plugin.api.model.WayAlertElementType
import nl.r1a.grassmaps.plugin.api.model.WayAlertFeatureKind
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile

/**
 * The six things a route warning names (T-0409, Q50).
 *
 * A ford, a barrier and the two crossing kinds are region features, the same
 * ones the way alerts read. Steps are a route attribute, because the region
 * feature component does not carry it: the route engine's annotated runs do. A private
 * way would be one too, but no v1 engine supplies the OSM access tag it needs;
 * the kind stays for an engine that does.
 */
enum class RouteWarningKind {
    Ford,
    Steps,
    Barrier,
    RailwayCrossing,
    TramLevelCrossing,
    PrivateWay,
}

/**
 * One warning for a planned route, at the distance where the rider meets it.
 *
 * [osmElementType] and [osmId] are the OSM identity when the warning comes
 * from a region feature. Steps and a private way come from a route segment,
 * which carries no way id, so both are null there.
 *
 * [profiles] is the set of profiles the kind applies to. It is the policy's
 * answer, not the profile the list was requested for; a caller can show why a
 * warning is absent for another profile.
 */
data class RouteWarning(
    val kind: RouteWarningKind,
    val distanceAlongRouteMeters: Double,
    val osmElementType: WayAlertElementType? = null,
    val osmId: Long? = null,
    val profiles: Set<RouteProfile> = RouteWarningPolicy.profilesFor(kind),
) {
    init {
        require(distanceAlongRouteMeters.isFinite() && distanceAlongRouteMeters >= 0.0) {
            "the distance along the route must be finite and not negative"
        }
        require((osmElementType == null) == (osmId == null)) {
            "an OSM identity needs both the element type and the id, or neither"
        }
        require(osmId == null || osmId > 0L) {
            "the OSM id must be positive when present"
        }
        require(profiles.isNotEmpty() && profiles.all { it in RouteWarningPolicy.supportedProfiles }) {
            "a warning applies to at least one supported profile"
        }
    }
}

/**
 * Which warning kinds apply to which profile, and how wide the route corridor
 * is (T-0409).
 *
 * The query corridor is 30 m, the same one the way alerts use, and a railway
 * crossing or a ford counts anywhere in it: a footway beside the road crosses
 * the same rails without a node of its own. A barrier or a tram crossing counts
 * only on the line itself ([ON_ROUTE_METERS]). A city street has a gate to every
 * yard, and none of those stands in the way.
 *
 * The profile table is a product choice, not a measurement:
 *
 * | Kind | Walk | Hike | Bike |
 * |---|---|---|---|
 * | Ford | yes | yes | yes |
 * | Steps | yes | yes | yes |
 * | Barrier | yes | yes | no |
 * | Railway crossing | yes | yes | yes |
 * | Tram crossing | no | no | yes |
 * | Private way | yes | yes | yes |
 *
 * A barrier is dropped for a bike because the region component keeps gates,
 * stiles and similar passable barriers but drops bollards and kerbs, and it
 * does not carry the barrier's own value. A bike can open a gate or lift the
 * bike over a stile, so the bike list does not warn on the whole kind rather
 * than warn on every openable gate. A railway crossing applies to walk as well:
 * the round-5 navigation design gives walking crossing warnings, and a crossing
 * is a hazard at any speed. Tram rails in a street trap a wheel but not a foot:
 * a walk of 1.7 km through Lviv crosses them so often that the list hid every
 * other warning. This list has no alert distance of its own; the
 * along-route distance is the only distance a warning carries.
 */
object RouteWarningPolicy {
    /** The corridor every region feature must lie in to be a route warning. */
    const val CORRIDOR_METERS: Double = 30.0

    /** How far a barrier or a tram crossing may lie from the line and still be on it. */
    private const val ON_ROUTE_METERS: Double = 5.0

    /**
     * Two features of one kind this close along the route are one warning: a
     * double tram track has one crossing node per track.
     */
    const val SAME_PLACE_METERS: Double = 25.0

    /** The distance from the line within which a feature of [kind] is a warning. */
    internal fun corridorOf(kind: RouteWarningKind): Double =
        when (kind) {
            RouteWarningKind.Barrier, RouteWarningKind.TramLevelCrossing -> ON_ROUTE_METERS

            RouteWarningKind.Ford,
            RouteWarningKind.RailwayCrossing,
            RouteWarningKind.Steps,
            RouteWarningKind.PrivateWay,
            -> CORRIDOR_METERS
        }

    /** The profiles route warnings are computed for. Car is outside v1. */
    val supportedProfiles: Set<RouteProfile> = setOf(RouteProfile.Walk, RouteProfile.Hike, RouteProfile.Bike)

    private val FOOT_AND_BIKE = supportedProfiles
    private val FOOT = setOf(RouteProfile.Walk, RouteProfile.Hike)
    private val BIKE = setOf(RouteProfile.Bike)

    fun profilesFor(kind: RouteWarningKind): Set<RouteProfile> =
        when (kind) {
            RouteWarningKind.Ford,
            RouteWarningKind.Steps,
            RouteWarningKind.PrivateWay,
            -> FOOT_AND_BIKE

            RouteWarningKind.Barrier -> FOOT

            RouteWarningKind.RailwayCrossing -> FOOT_AND_BIKE

            RouteWarningKind.TramLevelCrossing -> BIKE
        }

    fun appliesTo(
        kind: RouteWarningKind,
        profile: RouteProfile,
    ): Boolean = profile in profilesFor(kind)

    /** The warning kind a region feature names, or null when it is not one of the six. */
    internal fun kindOf(kind: WayAlertFeatureKind): RouteWarningKind? =
        when (kind) {
            WayAlertFeatureKind.Ford -> RouteWarningKind.Ford
            WayAlertFeatureKind.Barrier -> RouteWarningKind.Barrier
            WayAlertFeatureKind.RailwayCrossing -> RouteWarningKind.RailwayCrossing
            WayAlertFeatureKind.TramLevelCrossing -> RouteWarningKind.TramLevelCrossing
            WayAlertFeatureKind.Hazard, WayAlertFeatureKind.Tunnel -> null
        }
}
