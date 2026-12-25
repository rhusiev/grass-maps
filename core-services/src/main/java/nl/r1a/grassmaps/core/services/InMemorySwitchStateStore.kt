package nl.r1a.grassmaps.core.services

import nl.r1a.grassmaps.plugin.api.contract.SwitchId
import nl.r1a.grassmaps.plugin.api.error.Outcome
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * A [SwitchStateStore] that keeps state for the life of the process: the
 * fake the switch tests start from.
 */
class InMemorySwitchStateStore : SwitchStateStore {
    private val enabledSwitches = Collections.newSetFromMap(ConcurrentHashMap<SwitchId, Boolean>())
    private val requestCounts = ConcurrentHashMap<SwitchId, AtomicLong>()

    override fun isEnabled(switch: SwitchId): Boolean = switch in enabledSwitches

    override fun setEnabled(
        switch: SwitchId,
        enabled: Boolean,
    ): Outcome<Unit> {
        if (enabled) {
            enabledSwitches.add(switch)
        } else {
            enabledSwitches.remove(switch)
        }
        return Outcome.Success(Unit)
    }

    override fun requests(switch: SwitchId): Long = requestCounts[switch]?.get() ?: 0L

    override fun recordRequest(switch: SwitchId) {
        requestCounts.computeIfAbsent(switch) { AtomicLong() }.incrementAndGet()
    }
}
