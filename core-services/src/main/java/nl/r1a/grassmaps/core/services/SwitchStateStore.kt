package nl.r1a.grassmaps.core.services

import nl.r1a.grassmaps.plugin.api.contract.SwitchId
import nl.r1a.grassmaps.plugin.api.error.Outcome

/**
 * Backing storage for privacy switch state and its request counters. The app
 * uses [FileSwitchStateStore]; tests start from [InMemorySwitchStateStore].
 */
interface SwitchStateStore {
    /** Reads the stored choices, once. It runs off Main; every switch reads off before it. */
    fun load() = Unit

    fun isEnabled(switch: SwitchId): Boolean

    /** Applies the choice at once. A failure means that it holds only until the process ends. */
    fun setEnabled(
        switch: SwitchId,
        enabled: Boolean,
    ): Outcome<Unit>

    fun requests(switch: SwitchId): Long

    fun recordRequest(switch: SwitchId)
}
