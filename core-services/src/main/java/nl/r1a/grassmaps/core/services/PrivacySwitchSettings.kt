package nl.r1a.grassmaps.core.services

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import nl.r1a.grassmaps.plugin.api.contract.SwitchId
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.service.NetworkSwitches
import nl.r1a.grassmaps.plugin.api.service.PrivacySwitches
import nl.r1a.grassmaps.plugin.api.service.SwitchState

/**
 * The v1 [PrivacySwitches]: a fixed registry of switches over a
 * [SwitchStateStore]. A switch that is not in the registry reads as off and
 * cannot be turned on, so a new kind of network contact needs a code change
 * and a user decision.
 *
 * Every switch reads off until [load] has read the store, so nothing reaches
 * the network on a guess.
 */
class PrivacySwitchSettings(
    registry: List<SwitchId> = NetworkSwitches.all,
    private val store: SwitchStateStore = InMemorySwitchStateStore(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PrivacySwitches {
    private val registered: Set<SwitchId> = registry.toSet()

    private val changeState = MutableStateFlow(states())

    override val changes: StateFlow<List<SwitchState>> = changeState.asStateFlow()

    override fun state(switch: SwitchId): SwitchState =
        SwitchState(
            switch = switch,
            enabled = switch in registered && store.isEnabled(switch),
            requests = store.requests(switch),
        )

    override fun states(): List<SwitchState> = registered.map(::state)

    override suspend fun load() {
        withContext(ioDispatcher) { store.load() }
        changeState.value = states()
    }

    override suspend fun setEnabled(
        switch: SwitchId,
        enabled: Boolean,
    ): Outcome<Unit> {
        if (switch !in registered) {
            return Outcome.Failure(AppError.NotFound)
        }
        val stored = withContext(ioDispatcher) { store.setEnabled(switch, enabled) }
        changeState.value = states()
        return stored
    }

    override fun recordRequest(switch: SwitchId) {
        store.recordRequest(switch)
    }
}
