package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.navigation.RouteRelation
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import org.junit.Assert.assertEquals
import org.junit.Test

/** The dotted way back to a followed track, drawn only while no new route will come. */
class ApproachLineTest {
    private val user = GeoPoint(49.8425, 24.0360)
    private val nearest = GeoPoint(49.8421, 24.0321)
    private val offTrack =
        NavigationState(
            phase = NavigationPhase.Following,
            fix = LocationFix(position = user, accuracyMeters = 5.0, timeMillis = 0L),
            relation = RouteRelation.OffRoute,
            nearestRoutePoint = nearest,
            reroutes = false,
        )

    @Test
    fun offAFollowedTrackTheLineRunsFromTheUserToItsNearestPoint() {
        assertEquals(listOf(user, nearest), approachLine(offTrack))
        assertEquals("a route is still there until a new one comes", listOf(user, nearest), approachLine(offTrack.copy(reroutes = true)))
    }

    @Test
    fun onTheLineThereIsNoLine() {
        assertEquals(emptyList<GeoPoint>(), approachLine(offTrack.copy(relation = RouteRelation.OnRoute)))
        assertEquals(emptyList<GeoPoint>(), approachLine(offTrack.copy(phase = NavigationPhase.Arrived)))
        assertEquals(emptyList<GeoPoint>(), approachLine(offTrack.copy(nearestRoutePoint = null)))
    }
}
