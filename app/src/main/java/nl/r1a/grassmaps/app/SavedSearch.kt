package nl.r1a.grassmaps.app

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.core.CommandBus
import nl.r1a.grassmaps.plugin.api.error.onFailure
import nl.r1a.grassmaps.plugins.favourites.ui.FavouritesUiContract

/**
 * The Saved screen's search. The lists plugin filters and outlives the screen,
 * so the screen clears the filter as it closes; otherwise the next open shows
 * an empty search field over a filtered list. A configuration recreation is
 * not a close: the host skips the clear there, so the typed filter survives
 * a relaunch with the screen still open.
 *
 * It lives as long as the process, because [clear] must still run after the
 * screen's own scope has ended. One query runs at a time and only the newest
 * waits, so an older keystroke can neither follow nor cancel a newer one.
 */
internal class SavedSearch(
    scope: CoroutineScope,
    private val commands: () -> CommandBus,
) {
    private val queries = Channel<String>(Channel.CONFLATED)

    init {
        scope.launch {
            for (query in queries) run(query)
        }
    }

    fun filter(query: String) {
        queries.trySend(query)
    }

    fun clear() {
        filter("")
    }

    private suspend fun run(query: String) {
        commands().invoke(FavouritesUiContract.setQuery, buildJsonObject { put("query", query) }).onFailure { error ->
            Log.w(TAG, "saved search failed: $error")
        }
    }

    private companion object {
        const val TAG = "GrassMapsSavedSearch"
    }
}
