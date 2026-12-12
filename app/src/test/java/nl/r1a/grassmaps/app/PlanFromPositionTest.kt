package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** A place card's route starts at the user's position and names both ends (round 9 `k-route`). */
class PlanFromPositionTest {
    @Test
    fun aStartOnTheTakenFixReadsMyPosition() {
        val plan = RoutePlanState(start = RoutePlanPoint(FIX), destination = PLACE)

        val shown = plan.namingMyPosition(FIX, MY_POSITION)

        assertEquals(RoutePlanPoint(FIX, MY_POSITION), shown.start)
        assertEquals(PLACE, shown.destination)
    }

    @Test
    fun anyOtherStartKeepsItsOwnLabel() {
        val picked = RoutePlanState(start = RoutePlanPoint(ELSEWHERE), destination = PLACE)
        val named = RoutePlanState(start = RoutePlanPoint(FIX, "Home"), destination = PLACE)
        val unset = RoutePlanState(destination = PLACE)

        assertEquals(picked, picked.namingMyPosition(FIX, MY_POSITION))
        assertEquals(named, named.namingMyPosition(FIX, MY_POSITION))
        assertEquals(unset, unset.namingMyPosition(FIX, MY_POSITION))
        assertEquals(picked, picked.namingMyPosition(null, MY_POSITION))
    }

    @Test
    fun theCardsRouteActionSetsTheNamedPlaceThenTheFix() {
        val action = File(MAP_SCREEN).readText().substringAfter("// The card timed the walk from this fix")
        val launch = action.substringBefore("\n                },")
        val destination = launch.indexOf("setPlanPoint(container, RoutePlanRole.Destination, position, label = place.name)")
        val guard = launch.indexOf("if (from != null) {")
        val start = launch.indexOf("setPlanPoint(container, RoutePlanRole.Start, from, label = null)")

        assertTrue("the start is not the latest fix", launch.contains("val from = lastFix?.position"))
        assertTrue("the destination loses the place's name", destination >= 0)
        assertTrue("a missing fix would set a start", guard > destination && start > guard)
    }

    private companion object {
        const val MAP_SCREEN = "src/main/java/nl/r1a/grassmaps/app/MapScreen.kt"
        const val MY_POSITION = "My position"
        val FIX = GeoPoint(49.95, 23.95)
        val ELSEWHERE = GeoPoint(49.96, 23.96)
        val PLACE = RoutePlanPoint(GeoPoint(49.951, 23.951), "Svit Kavy")
    }
}
