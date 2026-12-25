package nl.r1a.grassmaps.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.provider.PlaceHit
import nl.r1a.grassmaps.plugin.api.provider.PlaceSource
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.ui.shell.SearchOpenState
import nl.r1a.grassmaps.ui.shell.searchOpenState
import java.util.Locale

/**
 * Which of the offline [hits] are open now, by hit id. A place whose record has
 * no hours, or hours that cannot be read, is left out.
 */
internal suspend fun AppContainer.searchOpenStates(
    hits: List<PlaceHit>,
    strings: Strings,
): Map<String, SearchOpenState> =
    withContext(Dispatchers.IO) {
        val cards = placeCardAccess()
        hits
            .filter { it.source == PlaceSource.OFFLINE && !it.isCoordinate }
            .mapNotNull { hit ->
                (cards.card(hit.regionBuild, hit.id) as? Outcome.Success)
                    ?.let { searchOpenState(it.value, strings, Locale.getDefault()) }
                    ?.let { hit.id to it }
            }.toMap()
    }
