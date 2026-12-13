package nl.r1a.grassmaps.app

import androidx.compose.ui.unit.dp
import nl.r1a.grassmaps.plugin.api.model.RoutePlanStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The over-map route card must stay clear of the map control bar and must not
 * hide the widget grid (T-0612, round 9 review).
 */
class RouteCardPlacementTest {
    // 1080 px wide at the Moto g32's 2.75 density, where the defect was found.
    private val screenWidth = 393.dp

    @Test
    fun theTopEndBarWidthIsReservedAtTheCardsEnd() {
        for (barWidth in listOf(44.dp, 52.dp, 96.dp)) {
            val insets = routeCardInsets(controlBarWidth = barWidth, arc = false)
            val cardRight = screenWidth - insets.end
            val barLeft = screenWidth - BAR_PADDING_DP.dp - barWidth

            assertTrue(
                "bar ${barWidth.value} dp: card ends at ${cardRight.value} dp, bar starts at ${barLeft.value} dp",
                cardRight + WIDGET_GRID_GAP_DP.dp <= barLeft,
            )
        }
    }

    @Test
    fun anArcBarIsBottomAnchoredSoTheCardKeepsSymmetricPadding() {
        val insets = routeCardInsets(controlBarWidth = 184.dp, arc = true)

        assertEquals(BAR_PADDING_DP.dp, insets.start)
        assertEquals(BAR_PADDING_DP.dp, insets.end)
    }

    @Test
    fun aWiderMeasuredBarNeverShrinksTheEndClearance() {
        val narrow = routeCardInsets(controlBarWidth = 52.dp, arc = false)
        val wide = routeCardInsets(controlBarWidth = 96.dp, arc = false)

        assertTrue("wide ${wide.end} must clear more than narrow ${narrow.end}", wide.end > narrow.end)
    }

    @Test
    fun withoutARouteCardTheWidgetsKeepTheirPlace() {
        assertEquals((BAR_PADDING_DP + WIDGET_GRID_GAP_DP + MAP_BOTTOM_BAR_HEIGHT_DP).dp, widgetGridTopInset(null))
    }

    @Test
    fun aShownRouteCardPushesTheWidgetsBelowItAtAnyFontScale() {
        // 68 dp is the ends-only card at font scale 1.0; 120 and 200 dp stand
        // for larger font scales, where the two lines wrap.
        for (cardHeight in listOf(68.dp, 120.dp, 200.dp)) {
            val cardBottom = ROUTE_CARD_TOP_DP.dp + cardHeight
            val widgetsTop = widgetGridTopInset(cardHeight)

            assertTrue(
                "card ${cardHeight.value} dp ends at ${cardBottom.value} dp, widgets start at ${widgetsTop.value} dp",
                cardBottom + WIDGET_GRID_GAP_DP.dp <= widgetsTop,
            )
            assertTrue("the widgets never move up", widgetsTop >= widgetGridTopInset(null))
        }
    }

    @Test
    fun theWidgetsYieldWhenTheCreditDoesNotFitAboveTheSheet() {
        // Round 6 H1, 360x800 dp, Ukrainian, font 2.0, one long end: the widgets
        // end at 282 dp, the credit is 27 dp tall and the sheet starts at 298 dp.
        assertTrue("the sheet covers the credit", widgetsYieldToCredit(282.dp, 27.dp, creditFloor = 298.dp))
        assertFalse("the credit fits below the widgets", widgetsYieldToCredit(282.dp, 27.dp, creditFloor = 321.dp))
        assertFalse("no credit is drawn", widgetsYieldToCredit(282.dp, 0.dp, creditFloor = 285.dp))
    }

    @Test
    fun aSheetLeavesRoomForTheCardAndTheCredit() {
        // 360x640 dp, Ukrainian, font 2.0, two long ends: the card ends at 187 dp
        // and the sheet rose to 213 dp, which is less than the credit needs.
        val reserve = sheetTopReserve(topEdge = 187.dp, creditHeight = 27.dp)

        assertEquals((187 + 27 + 2 * CREDIT_MIN_GAP_DP).dp, reserve)
    }

    @Test
    fun theOpenCreditCardKeepsItsClosingLineAboveThePlannerSheet() {
        // Round 7 J2: only the closed line was reserved, so the taller open card slid its line under the sheet.
        val screen = File("src/main/java/nl/r1a/grassmaps/app/MapScreen.kt").readText()
        val planner = screen.substringAfter("            RoutePlanPanel(").substringBefore("strings =")

        assertTrue("the planner sheet does not yield to the open card", planner.contains("topReserve = plannerReserve"))
        assertTrue("the reserve leaves out the open card", screen.contains("plannerReserve = sheetTopReserve(topEdge, creditMark)"))
        assertTrue("the widgets stay over the open card", widgetsYieldToCredit(150.dp, 120.dp, creditFloor = 270.dp))
    }

    @Test
    fun theMapControlsGiveWayToTheReadyPreviewOnly() {
        for (status in RoutePlanStatus.entries) {
            assertEquals(
                "status $status",
                status != RoutePlanStatus.Ready,
                mapControlsShown(navigationActive = false, status, sheetOpen = false, creditCardOpen = false),
            )
            assertFalse(
                "status $status during navigation",
                mapControlsShown(navigationActive = true, status, sheetOpen = false, creditCardOpen = false),
            )
        }
    }

    @Test
    fun theMapControlsGiveWayToAnyOpenSheet() {
        for (status in RoutePlanStatus.entries) {
            assertFalse(
                "status $status with a sheet open",
                mapControlsShown(navigationActive = false, status, sheetOpen = true, creditCardOpen = false),
            )
        }
    }

    @Test
    fun theMapControlsGiveWayToTheOpenCreditCard() {
        // At font 2.0 the route button covered the card's OpenStreetMap credit.
        assertFalse(mapControlsShown(navigationActive = false, RoutePlanStatus.Idle, sheetOpen = false, creditCardOpen = true))
    }

    @Test
    fun theWidgetsYieldToTheOpenCreditCardWithoutASheet() {
        // 360x640 dp, font 2.0, edit mode: the edited widgets pushed the card's closing line under the bottom bar.
        val screen = File("src/main/java/nl/r1a/grassmaps/app/MapScreen.kt").readText()

        assertTrue("only a sheet makes the widgets yield", screen.contains("(sheetReachPx > 0 || creditCardOpen) &&"))
        assertTrue("the edited widgets push the card down", widgetsYieldToCredit(398.dp, 192.dp, creditFloor = 446.dp))
    }

    @Test
    fun theOpenCreditCardLeavesThePlannerSheetHalfTheRoom() {
        // 360x640 dp, font 2.0, two long ends: the card ends at 176 dp of 592 dp.
        assertEquals(204.dp, creditMaxOpenHeight(topEdge = 176.dp, floor = 592.dp, shared = true))
        assertEquals("alone, it takes the room", 408.dp, creditMaxOpenHeight(topEdge = 176.dp, floor = 592.dp, shared = false))
        assertEquals(
            "a low screen keeps the closing line",
            CREDIT_MIN_OPEN_HEIGHT_DP.dp,
            creditMaxOpenHeight(topEdge = 176.dp, floor = 200.dp, shared = true),
        )
    }

    @Test
    fun everySheetKindCountsAsAnOpenSheet() {
        assertFalse(mapSheetOpen(widgetsSheetOpen = false, layersSheetShown = false, bottomSheetShown = false, sheetReachPx = 0))
        assertTrue("chevron sheet", mapSheetOpen(true, layersSheetShown = false, bottomSheetShown = false, sheetReachPx = 0))
        assertTrue("Layers", mapSheetOpen(false, layersSheetShown = true, bottomSheetShown = false, sheetReachPx = 0))
        assertTrue("planner or track sheet", mapSheetOpen(false, layersSheetShown = false, bottomSheetShown = true, sheetReachPx = 0))
        assertTrue("place card reach", mapSheetOpen(false, layersSheetShown = false, bottomSheetShown = false, sheetReachPx = 1))
    }
}
