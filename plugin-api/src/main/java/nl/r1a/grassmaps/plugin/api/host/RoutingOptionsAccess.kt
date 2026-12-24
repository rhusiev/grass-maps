package nl.r1a.grassmaps.plugin.api.host

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import nl.r1a.grassmaps.plugin.api.provider.RouteOptions
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile

/**
 * The routing options the host holds for each profile (T-0308).
 *
 * The planner asks this seam for the profile it is about to request, so the
 * settings model stays in the app and no plugin names a settings file. An
 * unwired host answers with the defaults.
 */
fun interface RoutingOptionsAccess {
    fun forProfile(profile: RouteProfile): RouteOptions

    /**
     * The route profile of the active app profile: the current one on collection,
     * then one value per switch. Two app profiles can share a route profile and
     * hold different options, so a switch between them repeats the value.
     */
    val activeProfile: Flow<RouteProfile> get() = emptyFlow()
}

/** The source a host uses before the settings model is wired. */
object NoRoutingOptionsAccess : RoutingOptionsAccess {
    override fun forProfile(profile: RouteProfile): RouteOptions = RouteOptions()
}
