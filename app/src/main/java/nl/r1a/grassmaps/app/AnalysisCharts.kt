package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.ElevationAccess
import nl.r1a.grassmaps.plugin.api.model.RoutePlanOption
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartAxis
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartClimb
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartPoint
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartRange
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartRangeStats
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartState
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartStretch
import nl.r1a.grassmaps.tracks.ElevationProfile
import nl.r1a.grassmaps.tracks.ElevationProfiler
import nl.r1a.grassmaps.tracks.ElevationSegments
import nl.r1a.grassmaps.tracks.RouteStretches
import nl.r1a.grassmaps.tracks.SlopeTimeEstimator
import nl.r1a.grassmaps.tracks.StoredTrack
import nl.r1a.grassmaps.tracks.TimeEstimate
import nl.r1a.grassmaps.tracks.TimeModelKind
import nl.r1a.grassmaps.tracks.TravelMode
import nl.r1a.grassmaps.ui.shell.RoutePreviewTime
import nl.r1a.grassmaps.ui.shell.TrackAnalysisSummary
import kotlin.math.ceil

/**
 * The bridge between the analysis engine and the chart (T-0404, T-0405).
 *
 * The engine owns the profile, its ranges and its climbs; the chart only maps
 * them onto an axis. Every point below is copied from [ElevationProfile] as it
 * is, so the chart's values are the engine's values. A profile is never built
 * here and the terrain is never sampled twice.
 *
 * The range a drag selects and the climbs the engine finds are engine-owned for
 * the same reason: [ElevationSegments] reads the profile's own samples, and
 * `ui-shell` cannot import `tracks`. The shell reports the dragged distances
 * through a callback and the app answers with these values, so a second range
 * model never appears in the UI.
 */
internal fun elevationChartState(
    profile: ElevationProfile,
    axis: ElevationChartAxis = ElevationChartAxis.Distance,
    selection: ElevationChartRangeStats? = null,
    climbs: List<ElevationChartClimb> = emptyList(),
    stretches: List<ElevationChartStretch> = emptyList(),
): ElevationChartState =
    ElevationChartState(
        points =
            profile.samples.map { sample ->
                ElevationChartPoint(
                    distanceMeters = sample.distanceMeters,
                    elevationMeters = sample.elevationMeters,
                    elapsedMillis = sample.elapsedMillis,
                    timeOfDayMillis = sample.timeOfDayMillis,
                )
            },
        axis = axis,
        selection = selection,
        climbs = climbs,
        stretches = stretches,
    )

/**
 * The annotated stretches of a planned route, in the chart's vocabulary
 * (T-0406).
 *
 * The routing engine's annotate pass already cut the route into one run per
 * graph edge with its surface and highway values; [RouteStretches] only reads
 * those ends onto the profile's own axis. Nothing asks the engine again and
 * nothing samples the map, so the strips and the percentages beside them are the
 * engine's own runs.
 */
internal fun elevationChartStretches(
    profile: ElevationProfile,
    option: RoutePlanOption,
): List<ElevationChartStretch> =
    routeStretches.of(profile, option.geometry, option.runs).map { stretch ->
        ElevationChartStretch(
            startMeters = stretch.startMeters,
            endMeters = stretch.endMeters,
            surface = stretch.surface,
            wayType = stretch.wayType,
        )
    }

/** The climbs the engine finds in [profile], in the chart's vocabulary. */
internal fun elevationChartClimbs(profile: ElevationProfile): List<ElevationChartClimb> =
    elevationSegments.climbs(profile).map { climb ->
        ElevationChartClimb(
            startMeters = climb.startMeters,
            endMeters = climb.endMeters,
            ascentMeters = climb.ascentMeters,
            averageGradePercent = climb.averageGradePercent,
            durationMillis = climb.durationMillis,
        )
    }

/** The engine's statistics for [range], in the chart's vocabulary, or null when there is no range. */
internal fun elevationChartSelection(
    profile: ElevationProfile,
    range: ElevationChartRange?,
): ElevationChartRangeStats? {
    if (range == null) {
        return null
    }
    val engine = elevationSegments.range(profile, range.startMeters, range.endMeters) ?: return null
    return ElevationChartRangeStats(
        range = ElevationChartRange(engine.startMeters, engine.endMeters),
        distanceMeters = engine.distanceMeters,
        ascentMeters = engine.ascentMeters,
        descentMeters = engine.descentMeters,
        averageGradePercent = engine.averageGradePercent,
        durationMillis = engine.durationMillis,
    )
}

private val elevationSegments = ElevationSegments()

private val routeStretches = RouteStretches()

private val slopeTimeEstimator = SlopeTimeEstimator()

/**
 * The slope-aware time of a planned route (T-0407).
 *
 * The profile is the engine's own DEM profile and the model reads only its
 * samples, so no geometry is measured twice. [RoutePlanOption.durationSeconds]
 * is the existing flat estimate: a missing or flat profile keeps it unchanged,
 * while a real grade replaces it with the Tobler or bike-power time. A car
 * route has no model and keeps the engine's estimate.
 */
internal fun routeTimeEstimate(
    profile: ElevationProfile,
    option: RoutePlanOption,
    routeProfile: RouteProfile,
): TimeEstimate? {
    val mode = routeProfile.travelMode() ?: return null
    return slopeTimeEstimator.estimate(profile, mode, option.durationSeconds)
}

/** The time of each of the plan's routes, by option index. A route without a model for its mode has no entry. */
internal fun routePreviewTimes(
    profiles: List<ElevationProfile>,
    plan: RoutePlanState,
    strings: Strings,
): Map<Int, RoutePreviewTime> =
    plan.options
        .zip(profiles)
        .mapIndexedNotNull { index, (option, profile) ->
            routeTimeEstimate(profile, option, plan.profile)?.let { estimate ->
                index to RoutePreviewTime(estimate.seconds, timeModelLabel(estimate.model, strings))
            }
        }.toMap()

/** The climb of each route whose profile is known, by option index. */
internal fun routeAscentMeters(profiles: List<ElevationProfile>): Map<Int, Double> =
    profiles
        .mapIndexedNotNull { index, profile ->
            elevationSegments.range(profile, 0.0, profile.distanceMeters)?.let { stats -> index to stats.ascentMeters }
        }.toMap()

/** The display name of a time model, so the preview can say which one produced the time. */
internal fun timeModelLabel(
    kind: TimeModelKind,
    strings: Strings,
): String =
    strings.resolve(
        when (kind) {
            TimeModelKind.ToblerWalk -> TIME_MODEL_TOBLER_WALK
            TimeModelKind.ToblerHike -> TIME_MODEL_TOBLER_HIKE
            TimeModelKind.BikePower -> TIME_MODEL_BIKE_POWER
            TimeModelKind.Flat -> TIME_MODEL_FLAT
        },
    )

private fun RouteProfile.travelMode(): TravelMode? =
    when (this) {
        RouteProfile.Walk -> TravelMode.Walk
        RouteProfile.Hike -> TravelMode.Hike
        RouteProfile.Bike -> TravelMode.Bike
        RouteProfile.Car -> null
    }

private const val TIME_MODEL_TOBLER_WALK = "time_model_tobler_walk"
private const val TIME_MODEL_TOBLER_HIKE = "time_model_tobler_hike"
private const val TIME_MODEL_BIKE_POWER = "time_model_bike_power"
private const val TIME_MODEL_FLAT = "time_model_flat"

/** The panel's statistics, copied from the engine's analysis of the same track. */
internal fun trackAnalysisSummary(track: StoredTrack): TrackAnalysisSummary {
    val analysis = track.analysis
    return TrackAnalysisSummary(
        name = track.name,
        distanceMeters = analysis.distanceMeters,
        ascentMeters = analysis.ascentMeters,
        descentMeters = analysis.descentMeters,
        movingMillis = analysis.movingTimeMillis,
        durationMillis = analysis.durationMillis,
        averageSpeedMetersPerSecond = analysis.averageSpeedMetersPerSecond,
        maxSpeedMetersPerSecond = analysis.maxSpeedMetersPerSecond,
    )
}

/**
 * A planned route's elevation profile (T-0404).
 *
 * A route carries no heights of its own, so the engine reads the mounted
 * region's DEM at the route's own geometry points and spreads the route's
 * duration over the distance. The sample positions stay the route's; only the
 * count is capped, with an even stride, so a long route does not ask the DEM
 * for thousands of heights.
 *
 * The profile is built over the whole geometry with a null height where the
 * stride skipped a point. [ElevationProfiler.lineProfile] skips a null without
 * breaking the distance, so the chart's distance axis stays the route's own line
 * and an annotated segment's shape range lands on it unchanged (T-0406).
 *
 * A route with no measured heights, or with fewer than two, has no profile and
 * the chart is not drawn.
 */
internal class RouteElevation(
    private val elevation: ElevationAccess,
    private val log: (String) -> Unit = {},
) {
    suspend fun profile(option: RoutePlanOption): ElevationProfile? {
        val geometry = option.geometry
        if (geometry.size < MINIMUM_GEOMETRY_POINTS) {
            return null
        }
        val stride = ceil(geometry.size / MAXIMUM_SAMPLES.toDouble()).toInt().coerceAtLeast(1)
        val sampled = geometry.indices.filter { index -> index % stride == 0 || index == geometry.lastIndex }
        var reportedFailure = false
        val heights = mutableMapOf<Int, Double>()
        sampled.forEach { index ->
            when (val outcome = elevation.elevationMeters(geometry[index])) {
                is Outcome.Success -> {
                    outcome.value?.let { height -> heights[index] = height }
                }

                is Outcome.Failure -> {
                    if (!reportedFailure) {
                        reportedFailure = true
                        log("route elevation not read: ${outcome.error}")
                    }
                }
            }
        }
        if (heights.size < MINIMUM_GEOMETRY_POINTS) {
            return null
        }
        val durationMillis = (option.durationSeconds * MILLIS_PER_SECOND).toLong().coerceAtLeast(0L)
        val departureEpochMillis = option.arrivalEpochMillis - durationMillis
        return ElevationProfiler().lineProfile(
            positions = geometry,
            elevations = geometry.indices.map { index -> heights[index] },
            durationMillis = durationMillis,
            departureEpochMillis = departureEpochMillis,
        )
    }

    private companion object {
        const val MAXIMUM_SAMPLES = 240
        const val MINIMUM_GEOMETRY_POINTS = 2
        const val MILLIS_PER_SECOND = 1_000.0
    }
}
