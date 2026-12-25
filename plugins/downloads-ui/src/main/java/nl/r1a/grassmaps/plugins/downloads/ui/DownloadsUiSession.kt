package nl.r1a.grassmaps.plugins.downloads.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.RegionDownloadsAccess
import nl.r1a.grassmaps.plugin.api.model.DownloadsState
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.LocationFix
import nl.r1a.grassmaps.plugin.api.model.MobileDataPolicy

/**
 * The downloads screen's state and actions inside `plugins/downloads-ui`
 * (T-0504).
 *
 * The store publishes [RegionDownloadsAccess.data]; this session turns it into
 * the screen's rows with [DownloadsScreen], so the screen and the stream always
 * show the same derivation. Every action returns the published state once the
 * store has applied it, which is what the control channel and the Compose
 * content read.
 *
 * Each visit reads two fixes and no more: the detected oblast does not follow
 * the user while the screen is open, so the screen does not keep the provider
 * running.
 */
class DownloadsUiSession(
    private val access: RegionDownloadsAccess,
    private val fixes: Flow<LocationFix?> = emptyFlow(),
) {
    private val current = MutableStateFlow(DownloadsScreen.state(access.data.value))
    val state: StateFlow<DownloadsState> = current.asStateFlow()

    private var selectedRegion: String? = null
    private var query: String = ""
    private var lastFix: GeoPoint? = null
    private var followScope: CoroutineScope? = null
    private var locating: Job? = null
    private val publishLock = Any()

    /** Starts following the store and reads the first position. */
    fun follow(scope: CoroutineScope) {
        synchronized(publishLock) {
            if (followScope != null) {
                return
            }
            followScope = scope
            scope.launch { access.data.collect { publish() } }
            locateLocked(scope)
        }
    }

    /**
     * Starts a visit to the screen. The session outlives the screen, so the
     * search of the last visit goes and the position is read again.
     */
    fun open(): Outcome<DownloadsState> =
        synchronized(publishLock) {
            query = ""
            followScope?.let { locateLocked(it) }
            publishLocked()
            Outcome.Success(current.value)
        }

    /**
     * Reads the position twice. The first fix may be the phone's last known
     * place, a region the user has left since; the second one is live.
     */
    private fun locateLocked(scope: CoroutineScope) {
        locating?.cancel()
        locating =
            scope.launch {
                withTimeoutOrNull(LOCATE_LIMIT_MS) {
                    fixes.filterNotNull().take(FIXES_PER_VISIT).collect { fix ->
                        synchronized(publishLock) {
                            lastFix = fix.position
                            publishLocked()
                        }
                    }
                }
            }
    }

    /** Fetches the catalogue on the first screen open; a failure stays in the state. */
    suspend fun load(): Outcome<Unit> = access.refresh()

    suspend fun refresh(): Outcome<DownloadsState> = result(access.refresh())

    /** Checks the catalogue first, so "update all" acts on the newest versions. */
    suspend fun updateAll(): Outcome<DownloadsState> =
        when (val refreshed = access.refresh()) {
            is Outcome.Failure -> refreshed
            is Outcome.Success -> result(access.updateAll())
        }

    suspend fun download(region: String): Outcome<DownloadsState> = result(access.startDownload(region))

    suspend fun cancel(region: String): Outcome<DownloadsState> = result(access.cancel(region))

    suspend fun remove(region: String): Outcome<DownloadsState> = result(access.remove(region))

    suspend fun setMobileData(policy: MobileDataPolicy): Outcome<DownloadsState> = result(access.setMobileDataPolicy(policy))

    /**
     * Writes the privacy switch through the host; the gate reads the same
     * switch. Turning it on retries the gated catalogue read, so the screen
     * heals in place instead of staying empty until the next open. A failure
     * to fetch is a typed problem in the state, never a failed switch write.
     */
    suspend fun setDownloadsEnabled(enabled: Boolean): Outcome<DownloadsState> {
        val written = result(access.setDownloadsEnabled(enabled))
        if (written is Outcome.Success && enabled) {
            access.refresh()
            return result(Outcome.Success(Unit))
        }
        return written
    }

    suspend fun setAutoUpdate(enabled: Boolean): Outcome<DownloadsState> = result(access.setAutoUpdate(enabled))

    suspend fun useMobileDataNow(): Outcome<DownloadsState> = result(access.useMobileDataNow())

    suspend fun setServer(
        url: String,
        token: String?,
    ): Outcome<DownloadsState> = result(access.setServer(url, token))

    /** Opens [region]'s sheet, or closes it when [region] is null or blank. */
    suspend fun select(region: String?): Outcome<DownloadsState> {
        synchronized(publishLock) {
            selectedRegion = region?.trim()?.takeIf { it.isNotEmpty() }
            publishLocked()
            return Outcome.Success(current.value)
        }
    }

    /** Sets the search text; a blank text clears the search. */
    suspend fun search(text: String): Outcome<DownloadsState> {
        synchronized(publishLock) {
            query = text
            publishLocked()
            return Outcome.Success(current.value)
        }
    }

    private fun result(outcome: Outcome<Unit>): Outcome<DownloadsState> =
        when (outcome) {
            is Outcome.Success -> {
                publish()
                Outcome.Success(current.value)
            }

            is Outcome.Failure -> {
                outcome
            }
        }

    /**
     * Derives the state from the store's newest data. The collector, the fix
     * reader and the commands call this from different threads, so the read of
     * the inputs and the write of the state happen under one lock. Using the
     * emitted value instead of the newest one would let a late collector write
     * back a state older than the one a command already returned.
     */
    private fun publish() = synchronized(publishLock) { publishLocked() }

    private fun publishLocked() {
        val data = access.data.value
        val detected = DownloadsScreen.detectRegion(data.catalog, lastFix)
        val state = DownloadsScreen.state(data, selectedRegion, detected, query, access.downloadsEnabled)
        // Before the catalogue loads a region has no row yet: its sheet opens
        // when the row arrives, for example after downloads are switched on.
        if (state.selectedRegion == null && data.catalog != null) {
            selectedRegion = null
        }
        current.value = state
    }

    private companion object {
        const val FIXES_PER_VISIT = 2

        /** Indoors a live fix may never come, and the provider must not wait for it. */
        const val LOCATE_LIMIT_MS = 60_000L
    }
}
