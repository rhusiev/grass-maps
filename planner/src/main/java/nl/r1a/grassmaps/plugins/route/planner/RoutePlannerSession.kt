package nl.r1a.grassmaps.plugins.route.planner

import kotlinx.coroutines.CoroutineScope
import nl.r1a.grassmaps.plugin.api.contract.CancellationHandle
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.NoRegionDownloadsAccess
import nl.r1a.grassmaps.plugin.api.host.NoRoutingOptionsAccess
import nl.r1a.grassmaps.plugin.api.host.NoRoutingPacks
import nl.r1a.grassmaps.plugin.api.host.RegionDownloadsAccess
import nl.r1a.grassmaps.plugin.api.host.RouteHistoryAccess
import nl.r1a.grassmaps.plugin.api.host.RoutingEngineAccess
import nl.r1a.grassmaps.plugin.api.host.RoutingOptionsAccess
import nl.r1a.grassmaps.plugin.api.host.RoutingPackAccess
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanRole
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteOptions
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.provider.RouteRequest
import nl.r1a.grassmaps.plugin.api.service.Clock
import nl.r1a.grassmaps.routing.RoutePlanner

/**
 * The plugin's handle on the planner (T-0302). The state machine lives in
 * `routing`; this session resolves the engine through the host seam, clamps
 * the alternatives request to what the engine declares, and republishes every
 * answer as one stream. The reuse history arrives through the host seam too
 * (T-0304), so the plugin names no path and no clock.
 *
 * The annotate pass (T-0409) picks up the same resolved engine, so the route's
 * per-edge attributes come from the engine that planned the line. Its scope is
 * the plugin's, and a failed pass leaves the route as published.
 */
class RoutePlannerSession(
    private val engines: RoutingEngineAccess,
    clock: Clock,
    history: RouteHistoryAccess,
    options: RoutingOptionsAccess = NoRoutingOptionsAccess,
    downloads: RegionDownloadsAccess = NoRegionDownloadsAccess,
    packs: RoutingPackAccess = NoRoutingPacks,
    annotationScope: CoroutineScope? = null,
    log: (String) -> Unit = {},
) {
    private val planner =
        RoutePlanner(
            requestRoute = ::route,
            annotateRoute = ::annotate,
            annotationScope = annotationScope,
            log = log,
            clock = clock,
            optionsForProfile = { profile -> options.forProfile(profile) },
            alternatives = DEFAULT_ALTERNATIVES,
            history = history,
            downloads = downloads,
            packs = packs,
        )

    val state = planner.state

    /** The host's stored routes, newest first. */
    val recent = planner.recent

    suspend fun loadHistory() {
        planner.loadHistory()
    }

    suspend fun begin(): Outcome<RoutePlanState> = planner.begin()

    suspend fun setPoint(
        role: RoutePlanRole,
        position: GeoPoint,
        label: String?,
    ): Outcome<RoutePlanState> = planner.setPoint(role, RoutePlanPoint(position, label.orEmpty()))

    suspend fun addVia(
        position: GeoPoint,
        label: String?,
    ): Outcome<RoutePlanState> = planner.addVia(RoutePlanPoint(position, label.orEmpty()))

    suspend fun removeVia(index: Int): Outcome<RoutePlanState> = planner.removeVia(index)

    suspend fun moveVia(
        from: Int,
        to: Int,
    ): Outcome<RoutePlanState> = planner.moveVia(from, to)

    suspend fun plan(): Outcome<RoutePlanState> = planner.plan()

    /** Applies one-route preferences; the profile settings are not touched (T-0421). */
    suspend fun setPreferences(options: RouteOptions): Outcome<RoutePlanState> = planner.setPreferences(options)

    /** Routes as [profile] from now on, an open plan included. */
    suspend fun useProfile(profile: RouteProfile): Outcome<RoutePlanState> = planner.useProfile(profile)

    /** Returns the route to the profile defaults (T-0421). */
    suspend fun resetPreferences(): Outcome<RoutePlanState> = planner.resetPreferences()

    suspend fun swap(): Outcome<RoutePlanState> = planner.swap()

    suspend fun select(index: Int): Outcome<RoutePlanState> = planner.select(index)

    suspend fun undo(): Outcome<RoutePlanState> = planner.undo()

    suspend fun redo(): Outcome<RoutePlanState> = planner.redo()

    /** Reopens the stored route at [index] as one edit; a bad index is invalid input. */
    suspend fun reuse(index: Int): Outcome<RoutePlanState> {
        val entry = planner.recent.value.getOrNull(index) ?: return Outcome.Failure(AppError.InvalidInput)
        return planner.reuse(entry)
    }

    /** Downloads the regions the failed route needs, then routes again (T-0511). */
    suspend fun downloadMissing(): Outcome<RoutePlanState> = planner.downloadMissing()

    suspend fun clear(): Outcome<RoutePlanState> = planner.clear()

    private suspend fun route(
        request: RouteRequest,
        cancellation: CancellationHandle,
    ): Outcome<List<Route>> =
        when (val resolved = engines.engine()) {
            is Outcome.Failure -> {
                resolved
            }

            is Outcome.Success -> {
                val engine = resolved.value
                val alternatives = request.alternatives.coerceIn(0, engine.capabilities().maxAlternatives)
                engine.route(request.copy(alternatives = alternatives), cancellation)
            }
        }

    private suspend fun annotate(
        route: Route,
        profile: RouteProfile,
        cancellation: CancellationHandle,
    ): Outcome<Route> =
        when (val resolved = engines.engine()) {
            is Outcome.Failure -> {
                resolved
            }

            is Outcome.Success -> {
                resolved.value.annotate(route, profile, cancellation)
            }
        }

    private companion object {
        const val DEFAULT_ALTERNATIVES = 1
    }
}
