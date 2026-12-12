package nl.r1a.grassmaps.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState

/**
 * The fix the place card's Route action last started a plan from.
 *
 * Process-scoped like the planner's state. The plan itself carries no "My
 * position" label: the route history and a saved route keep the plan's labels,
 * and there the name would point at wherever the user stood that day.
 */
internal object PlanFromPosition {
    private val current = MutableStateFlow<GeoPoint?>(null)

    val start: StateFlow<GeoPoint?> = current.asStateFlow()

    fun set(point: GeoPoint) {
        current.value = point
    }
}

/** The plan as the screen draws it: a start still on [position] reads [name]. */
internal fun RoutePlanState.namingMyPosition(
    position: GeoPoint?,
    name: String,
): RoutePlanState {
    val from = start?.takeIf { it.label.isEmpty() && it.position == position } ?: return this
    return copy(start = from.copy(label = name))
}
