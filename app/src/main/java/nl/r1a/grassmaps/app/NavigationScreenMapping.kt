package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.alerts.AlertBanner
import nl.r1a.grassmaps.alerts.AlertKind
import nl.r1a.grassmaps.alerts.AlertSettings
import nl.r1a.grassmaps.alerts.AlertSeverity
import nl.r1a.grassmaps.navigation.NavigationCameraSettings
import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.navigation.RouteRelation
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.model.WayAlertFeatureKind
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertGlyph
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertSwitches
import nl.r1a.grassmaps.plugin.ui.api.NavigationAlertTone
import nl.r1a.grassmaps.plugin.ui.api.NavigationCameraSwitches
import nl.r1a.grassmaps.plugin.ui.api.NavigationReadout
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenAlert
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenState
import nl.r1a.grassmaps.plugin.ui.api.NavigationScreenStatus
import nl.r1a.grassmaps.plugin.ui.api.NavigationTripSummary
import nl.r1a.grassmaps.plugin.ui.api.NavigationTurnArrow
import nl.r1a.grassmaps.plugin.ui.api.NavigationTurnCard
import nl.r1a.grassmaps.plugins.guidance.ui.GuidancePanel
import nl.r1a.grassmaps.plugins.guidance.ui.GuidancePanelEntry
import nl.r1a.grassmaps.plugins.guidance.ui.GuidancePanelField
import nl.r1a.grassmaps.plugins.guidance.ui.PASSED_METERS
import nl.r1a.grassmaps.plugins.guidance.ui.guidanceDurationText
import nl.r1a.grassmaps.plugins.guidance.ui.routeLegEnds
import nl.r1a.grassmaps.plugins.guidance.ui.turnArrow
import nl.r1a.grassmaps.ui.shell.NavigationScreenStrings
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Everything one navigation screen derivation reads, in plain values. */
internal data class NavigationScreenInput(
    val state: NavigationState,
    val panel: GuidancePanel?,
    val speedCurrentMetersPerSecond: Double? = null,
    val speedAverageMetersPerSecond: Double? = null,
    val speedMaxMetersPerSecond: Double? = null,
    val alerts: List<AlertBanner> = emptyList(),
    val destination: String? = null,
    /** The plan's intermediate stop labels in visit order, used to name the next stop. */
    val viaLabels: List<String> = emptyList(),
    /** A fixed name for the debug fixture; the live path derives it from [viaLabels]. */
    val nextStopName: String? = null,
    val signalLost: Boolean = false,
    /** The phone's own location switch: with it off no fix can come. */
    val locationOff: Boolean = false,
    val camera: NavigationCameraSettings = NavigationCameraSettings(),
    val alertSettings: AlertSettings = AlertSettings.ALL_OFF,
    val units: UnitSystem = UnitSystem.Metric,
)

/** The card state one navigation state maps onto, without the rest of the screen. */
internal fun navigationStatus(state: NavigationState): NavigationScreenStatus =
    when {
        state.phase == NavigationPhase.Arrived -> {
            NavigationScreenStatus.Arrived
        }

        state.phase == NavigationPhase.Paused -> {
            NavigationScreenStatus.Paused
        }

        state.relation == RouteRelation.OffRoute || state.phase == NavigationPhase.Rerouting -> {
            NavigationScreenStatus.OffRoute
        }

        else -> {
            NavigationScreenStatus.Following
        }
    }

/**
 * Maps one published navigation state and the values the screen already holds
 * onto the round 5 navigation screen.
 *
 * The function is pure: no camera, no location stream and no clock. The caller
 * derives it once per published state, so a camera or gesture frame cannot
 * recompute guidance. A missing route still yields a screen only when a state
 * is arriving or paused; an idle or stopped session is the caller's reason to
 * remove the screen.
 */
internal fun navigationScreenState(
    input: NavigationScreenInput,
    strings: Strings,
    locale: Locale = Locale.getDefault(),
    zone: ZoneId = ZoneId.systemDefault(),
): NavigationScreenState {
    val state = input.state
    val status = navigationStatus(state)
    val destination = input.destination ?: strings.resolve(NavigationScreenStrings.DESTINATION)
    val next = input.panel?.entries?.firstOrNull { it.field == GuidancePanelField.NextTurn }
    val second = input.panel?.entries?.firstOrNull { it.field == GuidancePanelField.SecondTurn }
    val speed =
        if (status == NavigationScreenStatus.Paused || input.signalLost ||
            input.locationOff
        ) {
            null
        } else {
            input.speedCurrentMetersPerSecond
        }
    return NavigationScreenState(
        status = status,
        turn = turnCard(input, status, next, second, destination, strings, locale),
        readout = readout(input, status, speed, strings, locale),
        trip = trip(input, status, destination, strings, locale, zone),
        alerts = input.alerts.mapNotNull { banner -> screenAlert(banner, strings, locale, input.units) },
        speedUnit = UnitText.speedUnit(input.units, strings),
        camera =
            NavigationCameraSwitches(
                autoZoom = input.camera.autoZoom,
                autoCentre = input.camera.autoCentre,
                tilt = input.camera.tilt,
            ),
        alertSwitches =
            NavigationAlertSwitches(
                signal = input.alertSettings.signal,
                reroute = input.alertSettings.reroute,
                offRoute = input.alertSettings.offRoute,
                arrival = input.alertSettings.arrival,
                tunnel = input.alertSettings.tunnel,
                crossing = input.alertSettings.railwayCrossing,
                hazard = input.alertSettings.hazard,
            ),
        signalLost = input.signalLost,
    )
}

private fun turnCard(
    input: NavigationScreenInput,
    status: NavigationScreenStatus,
    next: GuidancePanelEntry?,
    second: GuidancePanelEntry?,
    destination: String,
    strings: Strings,
    locale: Locale,
): NavigationTurnCard {
    val fallback = input.state.nextInstruction
    val distance =
        next?.distanceMeters?.let { UnitText.distance(it, input.units, strings, locale) }
            ?: fallback?.distanceToInstructionMeters?.let { UnitText.distance(it, input.units, strings, locale) }
            ?: UnitText.distance(input.state.remainingDistanceMeters, input.units, strings, locale)
    // A followed track has no turns, so its card counts down to the end of the line.
    val street = next?.let { it.streetName ?: it.title } ?: fallback?.text ?: destination
    val arrow = next?.let { turnArrow(it.maneuver, it.title) } ?: NavigationTurnArrow.Straight
    val away = UnitText.distance(input.state.distanceFromRouteMeters, input.units, strings, locale)
    return when (status) {
        NavigationScreenStatus.OffRoute if input.state.wrongWay -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = NavigationTurnArrow.Uturn,
                title = strings.resolve(NavigationScreenStrings.WRONG_WAY),
                detail = strings.resolve(NavigationScreenStrings.WRONG_WAY_DISTANCE, listOf(away)),
                strip = strings.resolve(NavigationScreenStrings.WRONG_WAY_STRIP),
            )
        }

        NavigationScreenStatus.OffRoute if input.state.startAhead -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = NavigationTurnArrow.Arrive,
                title = strings.resolve(NavigationScreenStrings.TO_START),
                detail = strings.resolve(NavigationScreenStrings.TO_START_DISTANCE, listOf(away)),
                strip = strings.resolve(NavigationScreenStrings.TO_START_STRIP),
            )
        }

        NavigationScreenStatus.OffRoute if !input.state.reroutes -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = NavigationTurnArrow.Reroute,
                title = strings.resolve(NavigationScreenStrings.OFF_TRACK),
                detail = strings.resolve(NavigationScreenStrings.OFF_TRACK_DISTANCE, listOf(away)),
                strip = strings.resolve(NavigationScreenStrings.OFF_TRACK_STRIP),
            )
        }

        NavigationScreenStatus.OffRoute if input.state.stopMissed -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = NavigationTurnArrow.Reroute,
                title = strings.resolve(NavigationScreenStrings.STOP_MISSED),
                detail = strings.resolve(NavigationScreenStrings.STOP_MISSED_DISTANCE, listOf(away)),
                strip = strings.resolve(NavigationScreenStrings.KEEP_GOING),
            )
        }

        NavigationScreenStatus.OffRoute -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = NavigationTurnArrow.Reroute,
                title = strings.resolve(NavigationScreenStrings.OFF_ROUTE),
                // A new route waits until the user has moved on, so the card
                // gives the way back and claims no search.
                detail = strings.resolve(NavigationScreenStrings.OFF_ROUTE_DISTANCE, listOf(away)),
                strip = strings.resolve(NavigationScreenStrings.KEEP_GOING),
            )
        }

        NavigationScreenStatus.Paused -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = NavigationTurnArrow.Pause,
                title = strings.resolve(NavigationScreenStrings.PAUSED),
                // The step's own text looks ahead, but a missed stop is behind.
                detail =
                    if (input.state.stopMissed) {
                        strings.resolve(NavigationScreenStrings.STOP_MISSED_DISTANCE, listOf(away))
                    } else {
                        null
                    },
                strip = strings.resolve(NavigationScreenStrings.PAUSED_STRIP),
            )
        }

        NavigationScreenStatus.Arrived -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = destination,
                arrow = NavigationTurnArrow.Arrive,
                title = strings.resolve(NavigationScreenStrings.ARRIVED),
                detail = destination,
            )
        }

        NavigationScreenStatus.Following -> {
            NavigationTurnCard(
                status = status,
                distance = distance,
                street = street,
                arrow = arrow,
                thenStreet = second?.let { it.streetName ?: it.title },
                thenArrow = second?.let { turnArrow(it.maneuver, it.title) },
                strip =
                    when {
                        input.locationOff -> strings.resolve(NavigationScreenStrings.LOCATION_OFF)
                        input.signalLost -> strings.resolve(NavigationScreenStrings.LAST_TURN)
                        else -> null
                    },
                dimmed = input.signalLost || input.locationOff,
                spokenInstruction = next?.title ?: fallback?.text,
            )
        }
    }
}

private fun readout(
    input: NavigationScreenInput,
    status: NavigationScreenStatus,
    speed: Double?,
    strings: Strings,
    locale: Locale,
): NavigationReadout {
    // The engine measures ahead along the route, so a missed stop has only the turn card's distance back.
    val showStop =
        !input.state.stopMissed &&
            (status == NavigationScreenStatus.Following || status == NavigationScreenStatus.Paused)
    val stopDistance =
        input.panel?.entries?.firstOrNull { it.field == GuidancePanelField.NextStopDistance }
    val stopTime =
        input.panel?.entries?.firstOrNull { it.field == GuidancePanelField.NextStopTime }
    return NavigationReadout(
        stopDistance =
            if (showStop) {
                stopDistance?.distanceMeters?.let { UnitText.distance(it, input.units, strings, locale) }
            } else {
                null
            },
        stopTime = if (showStop) stopTime?.durationSeconds?.let { guidanceDurationText(it, strings) } else null,
        stopName =
            if (showStop) {
                input.nextStopName
                    ?: nextTargetName(
                        state = input.state,
                        viaLabels = input.viaLabels,
                        hasStopRow = stopDistance != null || stopTime != null,
                        strings = strings,
                    )
            } else {
                null
            },
        speed = UnitText.speed(speed, input.units, strings, locale)?.value,
    )
}

/**
 * The name the stop chip shows: the next unpassed via. Behind the last one there
 * is no chip, because the trip row already names the destination.
 *
 * The plan's labels and the route's legs are both in visit order. A rerouted
 * route starts where the driver is, so its legs are the remaining suffix of the
 * plan's targets; the suffix offset keeps the labels aligned after a reroute.
 * A trip without vias has no next stop, and a route whose segments are not a
 * leg model has no name rather than a guessed one.
 */
private fun nextTargetName(
    state: NavigationState,
    viaLabels: List<String>,
    hasStopRow: Boolean,
    strings: Strings,
): String? {
    if (viaLabels.isEmpty()) {
        return if (hasStopRow) strings.resolve(NavigationScreenStrings.NEXT_STOP_NAME) else null
    }
    val route = state.activeRoute ?: return null
    val total = route.distanceMeters
    if (!total.isFinite() || total <= 0.0) {
        return null
    }
    val ends = routeLegEnds(route, total) ?: return null
    val targetCount = viaLabels.size + 1
    val firstRemaining = targetCount - (ends.size + 1)
    if (firstRemaining < 0) {
        return null
    }
    val along = (total - state.remainingDistanceMeters).coerceIn(0.0, total)
    val nextStop = ends.indexOfFirst { it > along + PASSED_METERS }
    if (nextStop < 0) {
        return null
    }
    val label = viaLabels.getOrNull(firstRemaining + nextStop) ?: return null
    return label.takeIf { it.isNotBlank() } ?: strings.resolve(NavigationScreenStrings.NEXT_STOP_NAME)
}

private fun trip(
    input: NavigationScreenInput,
    status: NavigationScreenStatus,
    destination: String,
    strings: Strings,
    locale: Locale,
    zone: ZoneId,
): NavigationTripSummary =
    NavigationTripSummary(
        destination = destination,
        remainingDistance = UnitText.distance(input.state.remainingDistanceMeters, input.units, strings, locale),
        // A paused trip has no arrival time: the old one would pass by on the clock.
        arrivalTime =
            input.state.etaEpochMillis
                ?.takeIf { status != NavigationScreenStatus.Paused }
                ?.let { formatArrival(it, zone) },
        remainingTime = guidanceDurationText(input.state.remainingDurationSeconds, strings),
        profile =
            input.state.profile
                ?.name
                ?.lowercase(Locale.ROOT) ?: DEFAULT_PROFILE,
        speedAverage = UnitText.speed(input.speedAverageMetersPerSecond, input.units, strings, locale)?.value,
        speedMax = UnitText.speed(input.speedMaxMetersPerSecond, input.units, strings, locale)?.value,
    )

private fun screenAlert(
    banner: AlertBanner,
    strings: Strings,
    locale: Locale,
    units: UnitSystem,
): NavigationScreenAlert? {
    // Off route and arrival are turn-card states; a banner would say the same
    // thing twice.
    if (banner.kind == AlertKind.OffRoute || banner.kind == AlertKind.Arrived) {
        return null
    }
    val warning = banner.severity != AlertSeverity.Info
    val featureDistance = banner.featureDistanceMeters
    val detail =
        when {
            banner.kind == AlertKind.SignalLost -> {
                val seconds = ((banner.gapMillis ?: 0L) / MILLIS_PER_SECOND).coerceAtLeast(0L)
                strings.resolve(
                    NavigationScreenStrings.ALERT_NO_FIX,
                    listOf(strings.resolve(NavigationScreenStrings.SECONDS, listOf(seconds.toString()))),
                )
            }

            banner.kind == AlertKind.Rerouted -> {
                strings.resolve(NavigationScreenStrings.ALERT_FROM_HERE)
            }

            featureDistance != null && banner.kind in WAY_ALERT_KINDS -> {
                strings.resolve(
                    NavigationScreenStrings.ALERT_IN,
                    listOf(UnitText.distance(featureDistance, units, strings, locale)),
                )
            }

            banner.kind in PROXIMITY_ALERT_KINDS -> {
                placeDetail(banner, strings, locale, units)
            }

            else -> {
                null
            }
        }
    return NavigationScreenAlert(
        tone = if (warning) NavigationAlertTone.Warning else NavigationAlertTone.Info,
        glyph = alertGlyph(banner),
        title = alertTitle(banner, strings),
        detail = detail,
    )
}

private fun alertGlyph(banner: AlertBanner): NavigationAlertGlyph =
    when (banner.kind) {
        AlertKind.SignalLost, AlertKind.SignalRegained -> {
            NavigationAlertGlyph.Signal
        }

        AlertKind.Rerouted -> {
            NavigationAlertGlyph.Reroute
        }

        AlertKind.Tunnel -> {
            NavigationAlertGlyph.Tunnel
        }

        AlertKind.RailwayCrossing -> {
            NavigationAlertGlyph.Crossing
        }

        AlertKind.Hazard -> {
            when (banner.featureKind) {
                WayAlertFeatureKind.Ford -> NavigationAlertGlyph.Ford
                else -> NavigationAlertGlyph.Hazard
            }
        }

        AlertKind.Favourite, AlertKind.TrackWaypoint, AlertKind.Poi -> {
            NavigationAlertGlyph.Place
        }

        AlertKind.OffRoute, AlertKind.Arrived -> {
            NavigationAlertGlyph.Arrival
        }
    }

private fun alertTitle(
    banner: AlertBanner,
    strings: Strings,
): String =
    when (banner.kind) {
        AlertKind.SignalLost -> {
            strings.resolve(NavigationScreenStrings.ALERT_GPS_LOST)
        }

        AlertKind.SignalRegained -> {
            strings.resolve(NavigationScreenStrings.ALERT_GPS_BACK)
        }

        AlertKind.Rerouted -> {
            strings.resolve(NavigationScreenStrings.ALERT_RECALCULATED)
        }

        AlertKind.Tunnel -> {
            strings.resolve(NavigationScreenStrings.ALERT_TUNNEL)
        }

        AlertKind.RailwayCrossing -> {
            strings.resolve(NavigationScreenStrings.ALERT_CROSSING)
        }

        AlertKind.Hazard -> {
            when (banner.featureKind) {
                WayAlertFeatureKind.Ford -> strings.resolve(NavigationScreenStrings.ALERT_FORD)
                WayAlertFeatureKind.Barrier -> strings.resolve(NavigationScreenStrings.ALERT_BARRIER)
                else -> strings.resolve(NavigationScreenStrings.ALERT_HAZARD)
            }
        }

        AlertKind.OffRoute -> {
            strings.resolve(NavigationScreenStrings.OFF_ROUTE)
        }

        AlertKind.Arrived -> {
            strings.resolve(NavigationScreenStrings.ALERT_ARRIVED)
        }

        AlertKind.Favourite -> {
            strings.resolve(NavigationScreenStrings.ALERT_FAVOURITE)
        }

        AlertKind.TrackWaypoint -> {
            strings.resolve(NavigationScreenStrings.ALERT_WAYPOINT)
        }

        AlertKind.Poi -> {
            strings.resolve(NavigationScreenStrings.ALERT_PLACE)
        }
    }

/**
 * The second line of a proximity banner: the place's own name and how far it
 * was when the alert fired (T-0413). The name is data, so it is drawn as it is.
 * A place without a name shows the distance alone.
 */
private fun placeDetail(
    banner: AlertBanner,
    strings: Strings,
    locale: Locale,
    units: UnitSystem,
): String? {
    val distance =
        banner.placeDistanceMeters?.let { meters ->
            strings.resolve(
                NavigationScreenStrings.ALERT_IN,
                listOf(UnitText.distance(meters, units, strings, locale)),
            )
        }
    val name = banner.placeName
    return when {
        name != null && distance != null -> {
            strings.resolve(NavigationScreenStrings.ALERT_PLACE_DETAIL, listOf(name, distance))
        }

        name != null -> {
            name
        }

        else -> {
            distance
        }
    }
}

private fun formatArrival(
    epochMillis: Long,
    zone: ZoneId,
): String = Instant.ofEpochMilli(epochMillis).atZone(zone).format(ARRIVAL_FORMAT)

private val WAY_ALERT_KINDS =
    setOf(AlertKind.Tunnel, AlertKind.RailwayCrossing, AlertKind.Hazard)
private val PROXIMITY_ALERT_KINDS =
    setOf(AlertKind.Favourite, AlertKind.TrackWaypoint, AlertKind.Poi)
private val ARRIVAL_FORMAT = DateTimeFormatter.ofPattern("HH:mm")
private const val DEFAULT_PROFILE = "walk"
private const val MILLIS_PER_SECOND = 1_000L
