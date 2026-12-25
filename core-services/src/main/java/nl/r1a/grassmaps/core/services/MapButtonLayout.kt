package nl.r1a.grassmaps.core.services

import kotlinx.serialization.json.JsonObject
import nl.r1a.grassmaps.plugin.api.contract.CommandId

/**
 * The command and parameters the quick-access button runs (T-0606). The
 * parameters are stored with the command so a future parameterized action can
 * keep its arguments across a restart.
 */
data class QuickAccessButton(
    val command: CommandId,
    val parameters: JsonObject = JsonObject(emptyMap()),
)

/**
 * The map control layout of one profile (T-0606).
 *
 * [slots] has exactly [SLOT_COUNT] entries in bar order; null is a free slot. A
 * command appears at most once. Placing or removing a command changes only its
 * own slot, so every other button keeps its index and its place on screen.
 *
 * The rail is a column at the bottom end, over the bar. [arc] fans the placed
 * commands along the one-thumb arc instead. It is an option, off by default,
 * because the arc puts buttons in the middle of the map. Both read [commands]
 * from top to bottom, so the last placed command sits nearest the bar.
 */
data class MapButtonLayout(
    val slots: List<CommandId?>,
    val quickAccess: QuickAccessButton? = null,
    val arc: Boolean = false,
) {
    /** The placed commands in bar order. */
    val commands: List<CommandId> get() = slots.filterNotNull()

    /**
     * Puts [command] into the first free slot. A command that is already placed
     * or a layout with no free slot changes nothing.
     */
    fun place(command: CommandId): MapButtonLayout {
        if (command in commands) {
            return this
        }
        val free = slots.indexOfFirst { it == null }
        if (free < 0) {
            return this
        }
        return copy(slots = slots.toMutableList().apply { set(free, command) })
    }

    /** Frees the slot of [command]. An unplaced command changes nothing. */
    fun remove(command: CommandId): MapButtonLayout =
        if (command !in commands) this else copy(slots = slots.map { placed -> placed.takeUnless { it == command } })

    companion object {
        /** The number of bar slots: the four default controls and two free slots. */
        const val SLOT_COUNT: Int = 6

        /** The layout a profile uses until it saves its own. The route planner is the quick-access button. */
        val DEFAULT: MapButtonLayout =
            MapButtonLayout(
                slots = MapControlCommands.DEFAULT_ORDER + List(SLOT_COUNT - MapControlCommands.DEFAULT_ORDER.size) { null },
                quickAccess = QuickAccessButton(MapControlCommands.ROUTE_PLANNER),
            )
    }
}
