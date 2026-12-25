package nl.r1a.grassmaps.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.core.CommandBus
import nl.r1a.grassmaps.places.findAt
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.error.map
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import java.util.Locale

internal const val PLACE_SAVE_FAILED_KEY = "place_save_failed"
internal const val PLACE_RENAME_FAILED_KEY = "place_rename_failed"
internal const val PLACE_DELETE_FAILED_KEY = "place_delete_failed"
internal const val LISTS_UNDO_FAILED_KEY = "favourites_lists_undo_failed"

/**
 * What the card's Save stores: the place's name with its address as the note,
 * or the address as the name when it has none. A bare point is stored under
 * its coordinates, which tell two saved points apart in the list.
 */
private data class PlaceSave(
    val name: String,
    val position: GeoPoint,
    val note: String?,
) {
    fun params(): JsonObject =
        buildJsonObject {
            put("lat", position.latitude)
            put("lon", position.longitude)
            put("name", name)
            note?.let { put("description", it) }
            put("skipExisting", true)
        }
}

private fun placeSave(card: PlaceCard): PlaceSave? {
    val position = card.position ?: return null
    val name =
        listOf(card.name, card.address).firstOrNull { !it.isNullOrBlank() }
            ?: String.format(Locale.US, "%.5f, %.5f", position.latitude, position.longitude)
    return PlaceSave(name, position, card.address?.takeIf { it.isNotBlank() && it != name })
}

/**
 * Saves the card's place once; a place the library already holds is a success
 * and stores nothing. Holding is by point: a saved copy renamed since it was
 * stored still counts, so its card offers no second save under the old name.
 * Two taps racing past that check still store one record, because the add
 * command's own skip-existing check runs under the store's mutex.
 */
internal suspend fun savePlaceCard(
    commands: CommandBus,
    card: PlaceCard,
    favourites: () -> FavouritesAccess,
): Outcome<Unit> {
    val save = placeSave(card) ?: return Outcome.Failure(AppError.InvalidInput)
    val loaded = favourites().load()
    if (loaded is Outcome.Success && loaded.value.findAt(save.position.latitude, save.position.longitude) != null) {
        return Outcome.Success(Unit)
    }
    return commands.invoke(FavouriteCommandIds.ADD, save.params()).map { }
}

/**
 * Whether the library holds the card's place, followed across every write. The
 * library decides, not the tap, so a reopened card shows the same state and a
 * place deleted meanwhile can be saved again. Holding is by point, so a copy
 * saved under another name (a rename) still shows saved rather than offering
 * a second save at the same point. An unreadable library keeps what the card
 * itself says.
 */
internal fun placeCardSaved(
    card: PlaceCard,
    favourites: () -> FavouritesAccess,
): Flow<Boolean> =
    flow {
        val save = placeSave(card)
        if (save == null) {
            emit(card.saved)
            return@flow
        }
        val library = favourites()
        emitAll(
            library.revision.map {
                when (val loaded = library.load()) {
                    is Outcome.Success -> loaded.value.findAt(save.position.latitude, save.position.longitude) != null
                    is Outcome.Failure -> card.saved
                }
            },
        )
    }.flowOn(Dispatchers.IO)

@Composable
internal fun rememberPlaceCardSaved(
    container: AppContainer,
    card: PlaceCard?,
): Boolean {
    if (card == null) return false
    val saved by remember(container, card) { placeCardSaved(card) { container.favourites } }.collectAsState(initial = card.saved)
    return saved
}
