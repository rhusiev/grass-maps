package nl.r1a.grassmaps.app

import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.provider.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two decisions the map content makes without reading the per-fix
 * navigation state: whether the navigation screen owns the map, and which
 * route the map draws. Both are read in composition, so the map screen sees
 * only their result and a fix does not recompose it.
 *
 * The recomposition count itself needs a device or an emulator and is owned by
 * the frame bench; this holds the values that count would guard.
 */
class MapContentStateTest {
    @Test
    fun anIdleSessionWithoutAFixtureLeavesTheMapToTheMapScreen() {
        assertFalse(isNavigationActive(fixture = null, state = NavigationState()))
    }

    @Test
    fun everyLivePhaseOfATripKeepsTheScreenUp() {
        for (phase in ACTIVE_PHASES) {
            val state = NavigationState(phase = phase)
            assertTrue(phase.name, isNavigationActive(fixture = null, state = state))
        }
    }

    @Test
    fun aShownFixtureOwnsTheMapWhateverTheLivePhase() {
        val fixture = NavigationScreenFixture(state = NavigationState())

        assertTrue(isNavigationActive(fixture, NavigationState()))
    }

    @Test
    fun aTripDrawsItsOwnRouteEvenWhenAPlanExists() {
        val route =
            mapRouteToDraw(
                navigationActive = true,
                activeRoute = TRIP_ROUTE,
                plannedRoute = PLAN_ROUTE,
            )

        assertEquals(TRIP_ROUTE, route)
    }

    @Test
    fun aTripWithNoRouteYetDrawsNoPlanEither() {
        assertNull(
            mapRouteToDraw(
                navigationActive = true,
                activeRoute = null,
                plannedRoute = PLAN_ROUTE,
            ),
        )
    }

    @Test
    fun afterTheTripTheMapDrawsThePlanAgain() {
        val route =
            mapRouteToDraw(
                navigationActive = false,
                activeRoute = TRIP_ROUTE,
                plannedRoute = PLAN_ROUTE,
            )

        assertEquals(PLAN_ROUTE, route)
    }

    @Test
    fun noTripAndNoPlanDrawsNothing() {
        assertNull(mapRouteToDraw(navigationActive = false, activeRoute = null, plannedRoute = null))
    }

    @Test
    fun aShownFixtureDrawsItsOwnRouteWhileTheLiveStateHasNone() =
        runTest {
            val fixture = NavigationScreenFixture(state = NavigationState(activeRoute = TRIP_ROUTE))

            val routes = navigationRoutes(flowOf(fixture), flowOf(NavigationState())).toList()

            assertEquals(listOf<Route?>(TRIP_ROUTE), routes)
        }

    @Test
    fun withoutAFixtureTheLiveRouteIsDrawn() =
        runTest {
            val live = NavigationState(activeRoute = PLAN_ROUTE)

            val routes = navigationRoutes(flowOf(null), flowOf(live)).toList()

            assertEquals(listOf<Route?>(PLAN_ROUTE), routes)
        }

    @Test
    fun clearingTheFixtureFallsBackToTheLiveRoute() =
        runTest {
            val fixture = NavigationScreenFixture(state = NavigationState(activeRoute = TRIP_ROUTE))
            val live = NavigationState(activeRoute = PLAN_ROUTE)

            val routes = navigationRoutes(flowOf(fixture, null), flowOf(live)).toList()

            assertEquals(PLAN_ROUTE, routes.last())
        }

    @Test
    fun theFitWaitsUntilTheSheetHasHeldItsHeight() =
        runTest {
            val growing =
                flow {
                    emit(0)
                    delay(40)
                    emit(300)
                    delay(40)
                    emit(520)
                    awaitCancellation()
                }

            val settled = settledBottomInsetPx(growing)

            assertEquals(520, settled)
            assertEquals(40L + 40L + 150L, testScheduler.currentTime)
        }

    @Test
    fun aCameraMovedDuringTheWaitIsNotFittedOver() =
        runTest {
            val camera = MutableStateFlow(CAMERA)
            val fits = mutableListOf<Int>()
            val sheet =
                flow {
                    emit(520)
                    awaitCancellation()
                }

            fitAfterSheetSettles(sheet, camera) { sheetPx -> fits += sheetPx }
            assertEquals(listOf(520), fits)

            fits.clear()
            val panning =
                flow {
                    emit(520)
                    camera.value = CAMERA.copy(zoom = CAMERA.zoom + 1.0)
                    awaitCancellation()
                }
            fitAfterSheetSettles(panning, camera) { sheetPx -> fits += sheetPx }

            assertEquals(emptyList<Int>(), fits)
        }

    @Test
    fun aCameraStillSettlingFromFollowingDoesNotCancelTheFit() =
        runTest {
            val camera = MutableStateFlow(CAMERA)
            val fits = mutableListOf<Int>()
            val followed =
                flow {
                    emit(520)
                    camera.value = CAMERA.copy(center = GeoPoint(49.85, 24.04))
                    awaitCancellation()
                }

            fitAfterSheetSettles(followed, camera, movement = MutableStateFlow(0)) { sheetPx -> fits += sheetPx }

            assertEquals(listOf(520), fits)
        }

    @Test
    fun aUserPanDuringTheWaitCancelsTheFitAfterFollowing() =
        runTest {
            val pans = MutableStateFlow(0)
            val fits = mutableListOf<Int>()
            val panned =
                flow {
                    emit(520)
                    pans.value += 1
                    awaitCancellation()
                }

            fitAfterSheetSettles(panned, MutableStateFlow(CAMERA), movement = pans) { sheetPx -> fits += sheetPx }

            assertEquals(emptyList<Int>(), fits)
        }

    @Test
    fun aSheetThatGrowsAfterTheFirstFitIsFittedAgain() =
        runTest {
            val fits = mutableListOf<Int>()
            val growing =
                flow {
                    emit(520)
                    delay(400)
                    emit(700)
                    awaitCancellation()
                }

            fitAfterSheetSettles(growing, MutableStateFlow(CAMERA)) { sheetPx -> fits += sheetPx }

            assertEquals(listOf(520, 700), fits)
        }

    @Test
    fun aSheetThatGrowsAfterTheFitAnimatesIsFittedAgain() =
        runTest {
            val camera = MutableStateFlow(CAMERA)
            val fits = mutableListOf<Int>()
            val growing =
                flow {
                    emit(520)
                    delay(400)
                    emit(700)
                    awaitCancellation()
                }

            backgroundScope.launch {
                delay(200)
                camera.value = CAMERA.copy(zoom = CAMERA.zoom - 0.5)
            }
            fitAfterSheetSettles(growing, camera) { sheetPx -> fits += sheetPx }

            assertEquals(listOf(520, 700), fits)
        }

    @Test
    fun aCameraMovedAfterTheFirstFitIsNotFittedOver() =
        runTest {
            val camera = MutableStateFlow(CAMERA)
            val fits = mutableListOf<Int>()
            val growing =
                flow {
                    emit(520)
                    delay(400)
                    camera.value = CAMERA.copy(zoom = CAMERA.zoom + 1.0)
                    emit(700)
                    awaitCancellation()
                }

            fitAfterSheetSettles(growing, camera) { sheetPx -> fits += sheetPx }

            assertEquals(listOf(520), fits)
        }

    @Test
    fun aMapWithNoSheetFitsTheWholeViewportAfterTheTimeout() =
        runTest {
            val never =
                flow {
                    emit(0)
                    awaitCancellation()
                }

            assertEquals(0, settledBottomInsetPx(never))
        }

    private companion object {
        val CAMERA = Camera(center = GeoPoint(49.84, 24.03), zoom = 14.0)
        val TRIP_ROUTE = route(60.0)
        val PLAN_ROUTE = route(120.0)
        val ACTIVE_PHASES =
            listOf(
                NavigationPhase.Following,
                NavigationPhase.Rerouting,
                NavigationPhase.Paused,
                NavigationPhase.Arrived,
            )

        /** Two routes that differ, so a wrong pick is visible in the assertion. */
        fun route(distanceMeters: Double): Route =
            Route(
                geometry = listOf(GeoPoint(49.8400, 24.0300), GeoPoint(49.8401, 24.0301)),
                distanceMeters = distanceMeters,
                durationSeconds = 43.0,
            )
    }
}
