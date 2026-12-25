package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.alerts.AlertBanner
import nl.r1a.grassmaps.alerts.AlertKind
import nl.r1a.grassmaps.alerts.AlertSettings
import nl.r1a.grassmaps.alerts.AlertSeverity
import nl.r1a.grassmaps.navigation.NavigationCameraSettings
import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.navigation.RouteRelation
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.model.WayAlertFeatureKind
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteInstruction
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.provider.RouteSegment
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertGlyph
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertTone
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenStatus
import nl.r1a.grassmaps.plugin.ui.api.NavigationTurnArrow
import nl.r1a.grassmaps.plugins.guidance.ui.GuidanceInput
import nl.r1a.grassmaps.plugins.guidance.ui.GuidanceStatus
import nl.r1a.grassmaps.plugins.guidance.ui.guidancePanel
import nl.r1a.grassmaps.routing.RouteJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

/**
 * The screen state mapping (T-0320).
 *
 * Each test starts from one published navigation state and the guidance panel
 * the app derives from it, then asserts the exact copy and numbers the round 5
 * screen draws. The mapping is pure, so a failure names the state that produced
 * it.
 */
class NavigationScreenMappingTest {
    @Test
    fun followingMapsTheTurnStopSpeedTripAndArrival() {
        val state = state()
        val screen = screen(state = state, panel = panel(state, along = 200.0))

        assertEquals(NavigationScreenStatus.Following, screen.status)
        assertEquals("180 m", screen.turn.distance)
        assertEquals("Pidvalna St", screen.turn.street)
        assertEquals(NavigationTurnArrow.Left, screen.turn.arrow)
        assertEquals("Ruska St", screen.turn.thenStreet)
        assertEquals(NavigationTurnArrow.Right, screen.turn.thenArrow)
        assertFalse(screen.turn.dimmed)
        assertEquals("200 m", screen.readout.stopDistance)
        assertEquals("Svit Kavy", screen.readout.stopName)
        assertEquals("4.8", screen.readout.speed)
        assertEquals("800 m", screen.trip.remainingDistance)
        assertEquals("14:21", screen.trip.arrivalTime)
        assertEquals("bike", screen.trip.profile)
        assertEquals("4.6", screen.trip.speedAverage)
        assertEquals("6.1", screen.trip.speedMax)
        assertEquals("km/h", screen.speedUnit)
    }

    @Test
    fun imperialShowsFeetMilesAndMilesPerHour() {
        val state = state(remainingDistance = 2_000.0)
        val screen =
            screen(
                state = state,
                panel = panel(state, along = 200.0, units = UnitSystem.Imperial),
                units = UnitSystem.Imperial,
            )

        assertEquals("591 ft", screen.turn.distance)
        assertEquals("656 ft", screen.readout.stopDistance)
        assertEquals("1.2 mi", screen.trip.remainingDistance)
        assertEquals("3.0", screen.readout.speed)
        assertEquals("2.9", screen.trip.speedAverage)
        assertEquals("3.8", screen.trip.speedMax)
        assertEquals("mph", screen.speedUnit)
    }

    @Test
    fun theScreenRouteFixtureShowsSixMinutesToTheStopThroughTheMapping() {
        val route = decodeFixture("screen-route.json")
        val panel = requireNotNull(guidancePanel(GuidanceInput(route, 0.0), TestStrings, Locale.US))
        val state =
            NavigationState(
                phase = NavigationPhase.Following,
                remainingDistanceMeters = route.distanceMeters,
                remainingDurationSeconds = route.durationSeconds,
                activeRoute = route,
                profile = RouteProfile.Walk,
            )

        val screen =
            navigationScreenState(
                NavigationScreenInput(
                    state = state,
                    panel = panel,
                    destination = "Lviv Opera",
                    nextStopName = "Svit Kavy",
                ),
                TestStrings,
                Locale.US,
                ZoneId.of("UTC"),
            )

        assertEquals("180 m", screen.turn.distance)
        assertEquals("450 m", screen.readout.stopDistance)
        assertEquals("6 min", screen.readout.stopTime)
        assertEquals("16 min", screen.trip.remainingTime)
    }

    @Test
    fun theNextStopNameShowsTheViaAndNothingBehindIt() {
        val route = routeWithVias(VIAS_ONE)

        assertStopName(
            route,
            along = 200.0,
            labels = listOf("Svit Kavy"),
            expectedName = "Svit Kavy",
            expectedDistance = "200 m",
        )
        assertStopName(
            route,
            along = 500.0,
            labels = listOf("Svit Kavy"),
            expectedName = null,
            expectedDistance = null,
        )
    }

    @Test
    fun theNextStopNameFollowsTwoViasAsTheFirstIsPassed() {
        val route = routeWithVias(VIAS_TWO)
        val labels = listOf("Svit Kavy", "Rynok Square")

        assertStopName(
            route,
            along = 200.0,
            labels = labels,
            expectedName = "Svit Kavy",
            expectedDistance = "200 m",
        )
        assertStopName(
            route,
            along = 500.0,
            labels = labels,
            expectedName = "Rynok Square",
            expectedDistance = "200 m",
        )
        assertStopName(
            route,
            along = 800.0,
            labels = labels,
            expectedName = null,
            expectedDistance = null,
        )
    }

    @Test
    fun aRerouteNamesTheFirstRemainingVia() {
        // The replacement starts where the driver is, so its two legs are the
        // remaining suffix of the plan's three targets.
        assertStopName(
            routeWithVias(VIAS_ONE),
            along = 0.0,
            labels = listOf("Svit Kavy", "Rynok Square"),
            expectedName = "Rynok Square",
            expectedDistance = "400 m",
        )
    }

    @Test
    fun anUnlabeledViaKeepsTheGenericName() {
        assertStopName(
            routeWithVias(VIAS_ONE),
            along = 0.0,
            labels = emptyList(),
            expectedName = "Next stop",
            expectedDistance = "400 m",
        )
    }

    @Test
    fun theNextStopNameIsAbsentWithoutViasAndAfterArrival() {
        val route = routeWithVias(VIAS_TWO)
        val labels = listOf("Svit Kavy", "Rynok Square")

        assertStopName(
            routeWithVias(VIAS_NONE),
            along = 500.0,
            labels = emptyList(),
            expectedName = null,
            expectedDistance = null,
        )
        assertStopName(
            route,
            along = route.distanceMeters,
            labels = labels,
            expectedName = null,
            expectedDistance = null,
            phase = NavigationPhase.Arrived,
        )
    }

    @Test
    fun pausedUsesThePausedCardAndDashesTheCurrentSpeed() {
        val state = state(phase = NavigationPhase.Paused)
        val screen = screen(state = state, panel = panel(state, along = 200.0))

        assertEquals(NavigationScreenStatus.Paused, screen.status)
        assertEquals("Paused", screen.turn.title)
        assertNull("a paused trip has no arrival time", screen.trip.arrivalTime)
        assertNull("the title says it once", screen.turn.detail)
        assertEquals("No guidance, alerts or rerouting until you resume", screen.turn.strip)
        assertEquals(NavigationTurnArrow.Pause, screen.turn.arrow)
        assertNull(screen.readout.speed)
        assertEquals("4.6", screen.trip.speedAverage)
    }

    @Test
    fun aTripPausedBehindAMissedStopStillGivesTheWayBackToIt() {
        val state = state(phase = NavigationPhase.Paused).copy(distanceFromRouteMeters = 105.0, stopMissed = true)
        val screen = screen(state = state, panel = panel(state, along = 200.0))

        assertEquals("Paused", screen.turn.title)
        assertEquals("105 m to your stop", screen.turn.detail)
        assertNull("the way back is on the card", screen.readout.stopDistance)
        assertNull(screen.readout.stopTime)
        assertNull(screen.readout.stopName)
    }

    @Test
    fun offRouteUsesTheAmberCardAndHidesTheStop() {
        val state = state(relation = RouteRelation.OffRoute).copy(distanceFromRouteMeters = 60.0)
        val screen = screen(state = state, panel = panel(state, along = 200.0))

        assertEquals(NavigationScreenStatus.OffRoute, screen.status)
        assertEquals("Off route", screen.turn.title)
        assertEquals("60 m to the route", screen.turn.detail)
        assertEquals("Go back, or keep going for a new route from here", screen.turn.strip)
        assertEquals(NavigationTurnArrow.Reroute, screen.turn.arrow)
        assertNull(screen.readout.stopDistance)
        assertNull(screen.readout.stopName)
        assertEquals("4.8", screen.readout.speed)
    }

    @Test
    fun behindAMissedStopTheCardGivesTheWayBackToIt() {
        val state = state(relation = RouteRelation.OffRoute).copy(distanceFromRouteMeters = 119.0, stopMissed = true)
        val screen = screen(state = state, panel = panel(state, along = 200.0))

        assertEquals("Stop missed", screen.turn.title)
        assertEquals("119 m to your stop", screen.turn.detail)
    }

    @Test
    fun offAFollowedTrackTheCardGivesTheWayBackAndPromisesNoNewRoute() {
        val state = state(relation = RouteRelation.OffRoute).copy(reroutes = false, distanceFromRouteMeters = 2_841.7)
        val screen = screen(state = state, panel = null)

        assertEquals(NavigationScreenStatus.OffRoute, screen.status)
        assertEquals("Off the track", screen.turn.title)
        assertEquals("2.8 km to the track", screen.turn.detail)
        assertEquals("Go to the line on the map to continue", screen.turn.strip)
    }

    @Test
    fun beforeAFollowedTrackTheCardLeadsToItsStart() {
        val state =
            state(relation = RouteRelation.OffRoute).copy(reroutes = false, distanceFromRouteMeters = 113.0, startAhead = true)
        val screen = screen(state = state, panel = null)

        assertEquals("Go to the start", screen.turn.title)
        assertEquals("113 m to the start of the track", screen.turn.detail)

        val wrongWay = screen(state = state.copy(wrongWay = true), panel = null)
        assertEquals("Wrong way round", wrongWay.turn.title)
        assertEquals("113 m back to the start", wrongWay.turn.detail)
    }

    @Test
    fun onAFollowedTrackTheCardCountsDownToTheEndOfTheLine() {
        val screen = screen(state = state(remainingDistance = 800.0).copy(reroutes = false), panel = null)

        assertEquals("800 m", screen.turn.distance)
        assertEquals("Lviv Opera", screen.turn.street)
        assertEquals(NavigationTurnArrow.Straight, screen.turn.arrow)
    }

    @Test
    fun arrivalShowsTheArrivalCardAndDestination() {
        val state = state(phase = NavigationPhase.Arrived, remainingDistance = 0.0, remainingDuration = 0.0)
        val screen = screen(state = state, panel = panel(state, along = 1000.0))

        assertEquals(NavigationScreenStatus.Arrived, screen.status)
        assertEquals("Arrived", screen.turn.title)
        assertEquals("Lviv Opera", screen.turn.detail)
        assertEquals(NavigationTurnArrow.Arrive, screen.turn.arrow)
    }

    @Test
    fun withThePhonesLocationOffTheCardSaysSoInsteadOfWaitingForGps() {
        val state = state()
        val screen = screen(state = state, panel = panel(state, along = 200.0), signalLost = true, locationOff = true)

        assertTrue(screen.turn.dimmed)
        assertEquals("Location is off. Turn it on in Android settings", screen.turn.strip)
        assertNull(screen.readout.speed)
    }

    @Test
    fun aLostGpsFixDimsTheLastTurnAndDashesTheSpeed() {
        val state = state()
        val screen = screen(state = state, panel = panel(state, along = 200.0), signalLost = true)

        assertTrue(screen.turn.dimmed)
        assertEquals("Last known turn - waiting for GPS", screen.turn.strip)
        assertNull(screen.readout.speed)
        assertTrue(screen.signalLost)
    }

    @Test
    fun wayAlertsNameTheFeatureAndItsDistance() {
        val crossing =
            screenAlert(
                AlertBanner(
                    AlertKind.RailwayCrossing,
                    AlertSeverity.Warning,
                    featureDistanceMeters = 150.0,
                    featureKind = WayAlertFeatureKind.RailwayCrossing,
                ),
            )
        assertEquals("Railway crossing", crossing.title)
        assertEquals("in 150 m", crossing.detail)
        assertEquals(NavigationAlertTone.Warning, crossing.tone)
        assertEquals(NavigationAlertGlyph.Crossing, crossing.glyph)

        val ford =
            screenAlert(
                AlertBanner(AlertKind.Hazard, AlertSeverity.Warning, featureDistanceMeters = 100.0, featureKind = WayAlertFeatureKind.Ford),
            )
        assertEquals("Ford ahead", ford.title)
        assertEquals("in 100 m", ford.detail)
        assertEquals(NavigationAlertGlyph.Ford, ford.glyph)

        val barrier = screenAlert(AlertBanner(AlertKind.Hazard, AlertSeverity.Warning, featureKind = WayAlertFeatureKind.Barrier))
        assertEquals("Barrier ahead", barrier.title)

        val hazard = screenAlert(AlertBanner(AlertKind.Hazard, AlertSeverity.Warning, featureKind = WayAlertFeatureKind.Hazard))
        assertEquals("Hazard ahead", hazard.title)

        val tunnel =
            screenAlert(
                AlertBanner(AlertKind.Tunnel, AlertSeverity.Info, featureDistanceMeters = 320.0, featureKind = WayAlertFeatureKind.Tunnel),
            )
        assertEquals("Tunnel", tunnel.title)
        assertEquals(NavigationAlertTone.Info, tunnel.tone)
        assertEquals("in 320 m", tunnel.detail)
    }

    @Test
    fun proximityAlertsNameTheCategoryAndThePlace() {
        val favourite =
            screenAlert(
                AlertBanner(
                    AlertKind.Favourite,
                    AlertSeverity.Info,
                    placeDistanceMeters = 180.0,
                    placeName = "Home",
                ),
            )
        assertEquals("Saved place nearby", favourite.title)
        assertEquals("Home · in 180 m", favourite.detail)
        assertEquals(NavigationAlertTone.Info, favourite.tone)
        assertEquals(NavigationAlertGlyph.Place, favourite.glyph)

        val waypoint =
            screenAlert(
                AlertBanner(
                    AlertKind.TrackWaypoint,
                    AlertSeverity.Info,
                    placeDistanceMeters = 90.0,
                    placeName = "Spring",
                ),
            )
        assertEquals("Waypoint nearby", waypoint.title)
        assertEquals("Spring · in 90 m", waypoint.detail)

        val unnamed = screenAlert(AlertBanner(AlertKind.Poi, AlertSeverity.Info, placeDistanceMeters = 240.0))
        assertEquals("Place nearby", unnamed.title)
        assertEquals("in 240 m", unnamed.detail)
    }

    @Test
    fun infoAlertsAndTheSignalGapKeepTheirOwnCopy() {
        val recalculated = screenAlert(AlertBanner(AlertKind.Rerouted, AlertSeverity.Info, routeDistanceMeters = 321.5))
        assertEquals("Route recalculated", recalculated.title)
        assertEquals("From where you are", recalculated.detail)
        assertEquals(NavigationAlertGlyph.Reroute, recalculated.glyph)

        val lost = screenAlert(AlertBanner(AlertKind.SignalLost, AlertSeverity.Warning, gapMillis = 12_000L))
        assertEquals("GPS signal lost", lost.title)
        assertEquals("no fix for 12 s", lost.detail)

        val back = screenAlert(AlertBanner(AlertKind.SignalRegained, AlertSeverity.Info))
        assertEquals("GPS signal back", back.title)
        assertNull(back.detail)
    }

    @Test
    fun offRouteAndArrivalDoNotBecomeBanners() {
        val screen =
            screen(
                state = state(),
                panel = panel(state(), along = 200.0),
                alerts =
                    listOf(
                        AlertBanner(AlertKind.OffRoute, AlertSeverity.Warning),
                        AlertBanner(AlertKind.Arrived, AlertSeverity.Info),
                    ),
            )

        assertTrue(screen.alerts.isEmpty())
    }

    @Test
    fun speedIsWholeFromTenAndOneDecimalBelow() {
        assertEquals("4.8", speedValue(1.3333))
        assertEquals("17", speedValue(4.7222))
        assertEquals("9.9", speedValue(2.75))
        assertEquals("10", speedValue(2.7778))
        assertNull(speedValue(null))
    }

    @Test
    fun cameraAndAlertSwitchesComeFromTheLiveSettings() {
        val screen =
            screen(
                state = state(),
                panel = panel(state(), along = 200.0),
                camera = NavigationCameraSettings(autoZoom = false, autoCentre = true, tilt = true),
                alertSettings =
                    AlertSettings(
                        signal = true,
                        reroute = false,
                        offRoute = true,
                        arrival = false,
                        tunnel = true,
                        railwayCrossing = true,
                        hazard = false,
                    ),
            )

        assertFalse(screen.camera.autoZoom)
        assertTrue(screen.camera.autoCentre)
        assertTrue(screen.camera.tilt)
        assertTrue(screen.alertSwitches.signal)
        assertTrue(screen.alertSwitches.offRoute)
        assertTrue(screen.alertSwitches.tunnel)
        assertTrue(screen.alertSwitches.crossing)
        assertFalse(screen.alertSwitches.reroute)
        assertFalse(screen.alertSwitches.hazard)
        assertEquals(4, screen.alertSwitches.enabledCount)
    }

    private fun screen(
        state: NavigationState,
        panel: nl.r1a.grassmaps.plugins.guidance.ui.GuidancePanel?,
        signalLost: Boolean = false,
        locationOff: Boolean = false,
        alerts: List<AlertBanner> = emptyList(),
        camera: NavigationCameraSettings = NavigationCameraSettings(),
        alertSettings: AlertSettings = AlertSettings.ALL_OFF,
        units: UnitSystem = UnitSystem.Metric,
    ) = navigationScreenState(
        NavigationScreenInput(
            state = state,
            panel = panel,
            speedCurrentMetersPerSecond = CURRENT_MPS,
            speedAverageMetersPerSecond = AVERAGE_MPS,
            speedMaxMetersPerSecond = MAX_MPS,
            alerts = alerts,
            destination = "Lviv Opera",
            viaLabels = listOf("Svit Kavy"),
            signalLost = signalLost,
            locationOff = locationOff,
            camera = camera,
            alertSettings = alertSettings,
            units = units,
        ),
        TestStrings,
        Locale.US,
        ZoneId.of("UTC"),
    )

    private fun decodeFixture(name: String): Route {
        val json =
            requireNotNull(javaClass.getResourceAsStream("/navigation/$name")) {
                "$name is missing from the test resources"
            }.bufferedReader().use { it.readText() }
        return when (val outcome = RouteJson.decode(json)) {
            is Outcome.Success -> outcome.value
            is Outcome.Failure -> throw AssertionError("$name did not decode: ${outcome.error}")
        }
    }

    private fun screenAlert(banner: AlertBanner) =
        screen(state = state(), panel = panel(state(), along = 200.0), alerts = listOf(banner)).alerts.single()

    private fun panel(
        state: NavigationState,
        along: Double,
        units: UnitSystem = UnitSystem.Metric,
    ) = requireNotNull(guidancePanel(GuidanceInput(ROUTE, along, units = units), TestStrings, Locale.US))

    private fun assertStopName(
        route: Route,
        along: Double,
        labels: List<String>,
        expectedName: String?,
        expectedDistance: String?,
        phase: NavigationPhase = NavigationPhase.Following,
    ) {
        val state =
            NavigationState(
                phase = phase,
                remainingDistanceMeters = (route.distanceMeters - along).coerceAtLeast(0.0),
                remainingDurationSeconds = (route.durationSeconds - along).coerceAtLeast(0.0),
                activeRoute = route,
                profile = RouteProfile.Walk,
            )
        val status = if (phase == NavigationPhase.Arrived) GuidanceStatus.Arrived else GuidanceStatus.Following
        val panel = requireNotNull(guidancePanel(GuidanceInput(route, along, status), TestStrings, Locale.US))

        val screen =
            navigationScreenState(
                NavigationScreenInput(
                    state = state,
                    panel = panel,
                    destination = "Lviv Opera",
                    viaLabels = labels,
                ),
                TestStrings,
                Locale.US,
                ZoneId.of("UTC"),
            )

        assertEquals(expectedName, screen.readout.stopName)
        assertEquals(expectedDistance, screen.readout.stopDistance)
    }

    /** A route with [count] intermediate stops and one leg per hop, in metres. */
    private fun routeWithVias(count: Int): Route {
        val legs =
            when (count) {
                VIAS_NONE -> listOf(1000.0)
                VIAS_ONE -> listOf(400.0, 600.0)
                else -> listOf(400.0, 300.0, 300.0)
            }
        val total = legs.sum()
        return Route(
            geometry = (0..count + 1).map { index -> GeoPoint(49.8400 + index * 0.0010, 24.0300) },
            distanceMeters = total,
            durationSeconds = total,
            segments =
                legs.mapIndexed { index, meters ->
                    RouteSegment(
                        startIndex = index,
                        endIndex = index + 2,
                        distanceMeters = meters,
                        durationSeconds = meters,
                    )
                },
        )
    }

    private fun speedValue(metersPerSecond: Double?): String? =
        UnitText.speed(metersPerSecond, UnitSystem.Metric, TestStrings, Locale.US)?.value

    private fun state(
        phase: NavigationPhase = NavigationPhase.Following,
        relation: RouteRelation = RouteRelation.OnRoute,
        remainingDistance: Double = 800.0,
        remainingDuration: Double = 600.0,
    ) = NavigationState(
        phase = phase,
        relation = relation,
        remainingDistanceMeters = remainingDistance,
        remainingDurationSeconds = remainingDuration,
        etaEpochMillis = ETA_EPOCH_MILLIS,
        activeRoute = ROUTE,
        profile = RouteProfile.Bike,
    )

    private object TestStrings : Strings {
        private val values =
            mapOf(
                "guidance_panel_next_stop" to "Next stop",
                "guidance_panel_arrive" to "Arrive at the destination",
                "guidance_panel_arrived" to "Arrived",
                "guidance_panel_off_route" to "Off route",
                "guidance_panel_in" to "in %1\$s, %2\$s",
                "guidance_panel_then_in" to "then in %1\$s, %2\$s",
                "unit_distance_metres" to "%1\$s m",
                "unit_distance_kilometres" to "%1\$s km",
                "unit_distance_feet" to "%1\$s ft",
                "unit_distance_miles" to "%1\$s mi",
                "unit_speed_kilometres_per_hour" to "km/h",
                "unit_speed_miles_per_hour" to "mph",
                "guidance_panel_minutes" to "%1\$s min",
                "guidance_panel_hours" to "%1\$s h",
                "guidance_panel_hours_minutes" to "%1\$s h %2\$s min",
                "nav_screen_destination" to "Destination",
                "nav_screen_next_stop_name" to "Next stop",
                "nav_screen_off_route" to "Off route",
                "nav_screen_off_route_distance" to "%1\$s to the route",
                "nav_screen_stop_missed" to "Stop missed",
                "nav_screen_stop_missed_distance" to "%1\$s to your stop",
                "nav_screen_keep_going" to "Go back, or keep going for a new route from here",
                "nav_screen_wrong_way" to "Wrong way round",
                "nav_screen_wrong_way_distance" to "%1\$s back to the start",
                "nav_screen_wrong_way_strip" to "The arrows on the line show the direction",
                "nav_screen_to_start" to "Go to the start",
                "nav_screen_to_start_distance" to "%1\$s to the start of the track",
                "nav_screen_to_start_strip" to "You can also join the line on the way",
                "nav_screen_off_track" to "Off the track",
                "nav_screen_off_track_distance" to "%1\$s to the track",
                "nav_screen_off_track_strip" to "Go to the line on the map to continue",
                "nav_screen_paused" to "Paused",
                "nav_screen_paused_strip" to "No guidance, alerts or rerouting until you resume",
                "nav_screen_arrived" to "Arrived",
                "nav_screen_location_off" to "Location is off. Turn it on in Android settings",
                "nav_screen_last_turn" to "Last known turn - waiting for GPS",
                "nav_screen_alert_in" to "in %1\$s",
                "nav_screen_alert_no_fix" to "no fix for %1\$s",
                "nav_screen_alert_from_here" to "From where you are",
                "nav_screen_alert_crossing" to "Railway crossing",
                "nav_screen_alert_tunnel" to "Tunnel",
                "nav_screen_alert_ford" to "Ford ahead",
                "nav_screen_alert_barrier" to "Barrier ahead",
                "nav_screen_alert_hazard" to "Hazard ahead",
                "nav_screen_alert_gps_lost" to "GPS signal lost",
                "nav_screen_alert_gps_back" to "GPS signal back",
                "nav_screen_alert_recalculated" to "Route recalculated",
                "nav_screen_alert_arrived" to "You have arrived",
                "nav_screen_alert_favourite" to "Saved place nearby",
                "nav_screen_alert_waypoint" to "Waypoint nearby",
                "nav_screen_alert_place" to "Place nearby",
                "nav_screen_alert_place_detail" to "%1\$s · %2\$s",
                "nav_screen_seconds" to "%1\$s s",
            )

        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String {
            val template = values[key] ?: return key
            return if (arguments.isEmpty()) {
                template
            } else {
                String.format(Locale.US, template, *arguments.toTypedArray())
            }
        }

        override fun contains(key: String): Boolean = key in values
    }

    private companion object {
        const val CURRENT_MPS = 1.3333
        const val AVERAGE_MPS = 1.2778
        const val MAX_MPS = 1.6944
        const val VIAS_NONE = 0
        const val VIAS_ONE = 1
        const val VIAS_TWO = 2
        val ETA_EPOCH_MILLIS: Long =
            java.time.Instant
                .parse("2026-11-12T14:21:00Z")
                .toEpochMilli()

        val ROUTE =
            Route(
                geometry =
                    listOf(
                        GeoPoint(49.8419, 24.0316),
                        GeoPoint(49.8400, 24.0300),
                        GeoPoint(49.8380, 24.0280),
                    ),
                distanceMeters = 1_000.0,
                durationSeconds = 600.0,
                segments =
                    listOf(
                        RouteSegment(startIndex = 0, endIndex = 1, distanceMeters = 400.0, durationSeconds = 240.0),
                        RouteSegment(startIndex = 1, endIndex = 2, distanceMeters = 600.0, durationSeconds = 360.0),
                    ),
                instructions =
                    listOf(
                        RouteInstruction(
                            text = "Depart",
                            distanceAlongRouteMeters = 0.0,
                            durationSeconds = 60.0,
                        ),
                        RouteInstruction(
                            text = "Turn left onto Pidvalna St",
                            streetName = "Pidvalna St",
                            distanceAlongRouteMeters = 380.0,
                            durationSeconds = 120.0,
                            maneuver = "15",
                        ),
                        RouteInstruction(
                            text = "Turn right onto Ruska St",
                            streetName = "Ruska St",
                            distanceAlongRouteMeters = 700.0,
                            durationSeconds = 180.0,
                            maneuver = "10",
                        ),
                        RouteInstruction(
                            text = "Arrive at the destination",
                            distanceAlongRouteMeters = 1_000.0,
                            durationSeconds = 240.0,
                        ),
                    ),
            )
    }
}
