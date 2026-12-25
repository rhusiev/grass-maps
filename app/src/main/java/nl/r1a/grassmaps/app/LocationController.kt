package nl.r1a.grassmaps.app

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import nl.r1a.grassmaps.core.services.LocationSource
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugins.map.controls.CameraMode
import nl.r1a.grassmaps.plugins.map.controls.CameraModeController

/**
 * The activity-scoped collector for the active [LocationSource].
 *
 * Its subscription is the map's need for location: the activity starts it at
 * `STARTED` and stops it at `STOPPED`, so leaving the app with no navigation
 * cancels the cold source and releases the platform providers. While guidance
 * runs, the navigation foreground service holds its own subscription, so the
 * same stop does not release location under an active session.
 *
 * Every fix, including a null one, goes to the bound map host through
 * [CameraModeController] so the puck stays current and the camera follows or
 * points along the direction of travel according to the current camera mode.
 *
 * The controller holds the map session, not a surface, so it survives Activity
 * recreation and rebinds with [syncToHost].
 *
 * Collection starts without a permission prompt. The source reports null while
 * it has no permission; after the user grants it, [onPermissionGranted]
 * restarts the collector so the cold flow registers provider updates.
 */
class LocationController(
    private val source: LocationSource,
    private val scope: CoroutineScope,
    private val modes: CameraModeController,
) {
    /** The free, follow or heading camera mode. */
    val mode: StateFlow<CameraMode> = modes.mode

    private var job: Job? = null

    /**
     * The activities that need location now. A reopened app briefly has two: Android
     * may stop the old one after the new one has started, and that late [stop] must
     * not leave the new map with a marker that never moves.
     */
    private var holders = 0

    /** Takes location for one more activity and collects if nothing does yet. */
    @Synchronized
    fun start() {
        holders += 1
        collect()
    }

    private fun collect() {
        if (job?.isActive == true) {
            return
        }
        job =
            scope.launch {
                source.fixes
                    .catch { error ->
                        Log.w(TAG, "location source stopped: ${error.message}")
                    }.collect { fix ->
                        modes.onFix(fix)
                    }
            }
    }

    /**
     * Gives up one activity's need, once per [start]. The last one stops the
     * collection and releases the source's provider registrations; a later
     * [start] collects the cold flow again.
     */
    @Synchronized
    fun stop() {
        holders = (holders - 1).coerceAtLeast(0)
        if (holders > 0) {
            return
        }
        job?.cancel()
        job = null
    }

    /**
     * Re-collects the source after the user granted the permission, so the
     * cold flow can register provider updates. A source that needs no
     * permission, such as the replay, keeps running, and an already active
     * collection is left alone: every follow tap must not re-emit the last fix.
     */
    @Synchronized
    fun onPermissionGranted() {
        if (!source.requiresPermission()) {
            return
        }
        if (job?.isActive == true) {
            return
        }
        job = null
        collect()
    }

    /**
     * Toggles between following and free and returns whether the camera now
     * follows. The my-position button uses the full free, follow and heading
     * cycle through [CameraModeController]; this keeps the plain two-state
     * toggle for callers that only need following.
     */
    suspend fun toggleFollowing(): Outcome<Boolean> =
        when (val outcome = modes.toggle()) {
            is Outcome.Success -> Outcome.Success(outcome.value != CameraMode.Free)
            is Outcome.Failure -> outcome
        }

    /** Pushes the latest fix and camera mode to a newly bound host. */
    suspend fun syncToHost() {
        modes.syncToHost()
    }

    private companion object {
        const val TAG = "GrassMapsLocation"
    }
}
