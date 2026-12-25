package nl.r1a.grassmaps.navigation

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RouteRejoinTest {
    @Test
    fun theSecondFixOnALaterStepMovesGuidanceThere() {
        val rejoin = rejoin(stops = emptyList())

        assertNull(rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true))
        assertEquals(2, rejoin.stepFor(fixAt(252.0), currentStep = 0, offStep = true))
    }

    @Test
    fun aStopThatWasNotVisitedIsNotSkipped() {
        val rejoin = rejoin(stops = listOf(200.0))

        assertNull((1..5).firstNotNullOfOrNull { rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true) })
    }

    @Test
    fun aGapInTheFixesThatTheWayThroughAStopExplainsPassesIt() {
        val rejoin = rejoin(stops = listOf(200.0))
        rejoin.stepFor(fixAt(90.0), currentStep = 0, offStep = false)

        assertNull(rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true))
        assertEquals(2, rejoin.stepFor(fixAt(252.0), currentStep = 0, offStep = true))
    }

    @Test
    fun aUserSeenLeavingTheRouteStillOwesTheStop() {
        val rejoin = rejoin(stops = listOf(200.0))
        rejoin.stepFor(fixAt(90.0), currentStep = 0, offStep = false)
        rejoin.stepFor(fix(GeoMath.offset(pointAt(110.0), 0.0, 40.0)), currentStep = 0, offStep = true)

        assertNull((1..5).firstNotNullOfOrNull { rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true) })
    }

    @Test
    fun aUserSeenAsideRightAfterAGapStillOwesTheStop() {
        val rejoin = rejoin(stops = listOf(200.0))
        rejoin.stepFor(fixAt(90.0), currentStep = 0, offStep = false)
        rejoin.stepFor(fix(GeoMath.offset(pointAt(95.0), 0.0, 60.0)), currentStep = 0, offStep = true)

        assertNull((1..5).firstNotNullOfOrNull { rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true) })
    }

    @Test
    fun aUserAwayFromEveryLaterStepStaysOffTheRoute() {
        val rejoin = rejoin(stops = emptyList())
        val away = fix(GeoMath.offset(pointAt(250.0), 0.0, 40.0))

        assertNull((1..5).firstNotNullOfOrNull { rejoin.stepFor(away, currentStep = 0, offStep = true) })
    }

    @Test
    fun oneFixOnTheCurrentStepStartsTheCountAgain() {
        val rejoin = rejoin(stops = emptyList())
        rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true)
        rejoin.stepFor(fixAt(50.0), currentStep = 0, offStep = false)

        assertNull(rejoin.stepFor(fixAt(250.0), currentStep = 0, offStep = true))
    }

    private fun rejoin(stops: List<Double>) =
        RouteRejoin(
            PolylineLocator((0..3).map { pointAt(it * STEP_METERS) }),
            List(3) { STEP_METERS },
            stops,
            NavigationConfig(),
        )

    private fun pointAt(meters: Double): GeoPoint = GeoMath.offset(GeoPoint(49.84, 24.03), 90.0, meters)

    private fun fixAt(meters: Double) = fix(pointAt(meters))

    private fun fix(position: GeoPoint) = LocationFix(position = position, accuracyMeters = 5.0, timeMillis = 0L)

    private companion object {
        const val STEP_METERS = 100.0
    }
}
