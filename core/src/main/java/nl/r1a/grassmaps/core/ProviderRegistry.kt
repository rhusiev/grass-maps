package nl.r1a.grassmaps.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import nl.r1a.grassmaps.plugin.api.contract.PluginId
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.ProviderState
import nl.r1a.grassmaps.plugin.api.model.ProviderStatus
import nl.r1a.grassmaps.plugin.api.provider.Provider
import nl.r1a.grassmaps.plugin.api.provider.ProviderContract
import nl.r1a.grassmaps.plugin.api.service.Logger
import nl.r1a.grassmaps.plugin.api.service.NoLogger
import java.util.concurrent.ConcurrentHashMap

/**
 * Calls providers behind a boundary that turns an unexpected exception into a
 * [AppError.PluginFailed] value. After [failureLimit] failures in one session the
 * provider is disabled without stopping the app or the host. Switching the
 * plugin back on clears the count and the stop, so the user's own recovery
 * action also recovers the providers.
 */
class ProviderRegistry(
    private val host: PluginHost,
    private val failureLimit: Int = DEFAULT_FAILURE_LIMIT,
    private val logger: Logger = NoLogger,
) {
    private val failures = ConcurrentHashMap<ProviderKey, Int>()
    private val disabled = ConcurrentHashMap.newKeySet<ProviderKey>()
    private val _statuses = MutableStateFlow<List<ProviderStatus>>(emptyList())

    init {
        host.onPluginEnabled(::reset)
    }

    val statuses: StateFlow<List<ProviderStatus>> = _statuses.asStateFlow()

    /** Forgets the count and the stop of every provider [pluginId] owns. */
    private fun reset(pluginId: PluginId) {
        failures.keys.removeIf { it.pluginId == pluginId }
        disabled.removeIf { it.pluginId == pluginId }
        _statuses.update { statuses -> statuses.filterNot { it.pluginId == pluginId } }
    }

    fun statusOf(
        pluginId: PluginId,
        contract: ProviderContract,
    ): ProviderStatus? =
        statuses.value.firstOrNull {
            it.pluginId == pluginId && it.contract == contract
        }

    suspend fun <T> invoke(
        pluginId: PluginId,
        contract: ProviderContract,
        block: suspend (Provider) -> T,
    ): Outcome<T> {
        val key = ProviderKey(pluginId, contract)
        if (key in disabled) {
            return Outcome.Failure(AppError.NotReady)
        }

        val provider =
            when (val providerOutcome = host.provider(pluginId, contract)) {
                is Outcome.Success -> providerOutcome.value
                is Outcome.Failure -> return providerOutcome
            }

        return try {
            val value = block(provider)
            if (failures.putIfAbsent(key, 0) == null) {
                publish(key, ProviderState.ACTIVE, 0)
            }
            Outcome.Success(value)
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logFailure(key, exception)
            recordFailure(key, pluginId)
            Outcome.Failure(AppError.PluginFailed(pluginId))
        } catch (error: LinkageError) {
            // Native linkage failures take the same disable path as exceptions.
            logFailure(key, error)
            recordFailure(key, pluginId)
            Outcome.Failure(AppError.PluginFailed(pluginId))
        }
    }

    /** A log sink that throws must never break the call it reports, so the record is best effort. */
    private fun logFailure(
        key: ProviderKey,
        error: Throwable,
    ) {
        runCatching {
            logger.warn(TAG, "provider ${key.pluginId.value}/${key.contract.name} failed: ${describe(error)}")
        }
    }

    /** The failure's class and message: enough to name the cause in a log, no payload. */
    private fun describe(error: Throwable): String = "${error.javaClass.simpleName}: ${error.message.orEmpty()}"

    private fun recordFailure(
        key: ProviderKey,
        pluginId: PluginId,
    ) {
        val count = failures.merge(key, 1, Int::plus) ?: 1
        if (count >= failureLimit) {
            disabled += key
            publish(key, ProviderState.DISABLED, failureLimit)
        } else {
            publish(key, ProviderState.ACTIVE, count)
        }
    }

    private fun publish(
        key: ProviderKey,
        state: ProviderState,
        failures: Int,
    ) {
        val status =
            ProviderStatus(
                pluginId = key.pluginId,
                contract = key.contract,
                state = state,
                failures = failures,
            )
        _statuses.update { statuses ->
            statuses.filterNot {
                it.pluginId == key.pluginId && it.contract == key.contract
            } + status
        }
    }

    private data class ProviderKey(
        val pluginId: PluginId,
        val contract: ProviderContract,
    )

    companion object {
        const val DEFAULT_FAILURE_LIMIT = 3
        private const val TAG = "ProviderRegistry"
    }
}
