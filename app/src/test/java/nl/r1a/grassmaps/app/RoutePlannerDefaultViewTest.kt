package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import nl.r1a.grassmaps.plugin.api.model.RoutePlanStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 9 reviews (T-0612): a ready route is round 8 `x-route-preview`. The
 * read-only From/To card sits at the top, and the planner sheet at the bottom
 * holds the preview and every press. The picking, planning and failed states
 * keep the sheet, because it carries their hints and recovery actions, and the
 * card as soon as the plan has a destination to name.
 */
class RoutePlannerDefaultViewTest {
    @Test
    fun aReadyRouteShowsThePreviewSheet() {
        assertTrue(
            "a ready route keeps its presses in the bottom sheet",
            routePlanSheetShown(RoutePlanStatus.Ready),
        )
    }

    @Test
    fun thePlanNamesItsDestinationInEveryOpenState() {
        for (status in RoutePlanStatus.entries - RoutePlanStatus.Idle) {
            assertTrue("$status hides the destination", routeSummaryCardShown(RoutePlanState(status = status, destination = PLACE)))
            assertFalse("$status has no destination to name", routeSummaryCardShown(RoutePlanState(status = status)))
        }
        assertFalse(routeSummaryCardShown(RoutePlanState(status = RoutePlanStatus.Idle, destination = PLACE)))
    }

    @Test
    fun thePlanningStatesKeepTheSheet() {
        val planning =
            listOf(
                RoutePlanStatus.PickingStart,
                RoutePlanStatus.PickingDestination,
                RoutePlanStatus.Planning,
                RoutePlanStatus.Failed,
            )
        for (status in planning) {
            assertTrue("$status needs the sheet's hints and actions", routePlanSheetShown(status))
        }
    }

    @Test
    fun anIdlePlanComposesNoSheet() {
        assertFalse(routePlanSheetShown(RoutePlanStatus.Idle))
    }

    private companion object {
        val PLACE = RoutePlanPoint(GeoPoint(49.951, 23.951), "Svit Kavy")
    }
}
