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
import nl.r1a.grassmaps.places.find
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.error.map
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard

internal const val PLACE_SAVE_FAILED_KEY = "place_save_failed"
internal const val PLACE_DELETE_FAILED_KEY = "place_delete_failed"
internal const val LISTS_UNDO_FAILED_KEY = "favourites_lists_undo_failed"

/** What the card's Save stores: the place's name, or its address when it has none. */
private data class PlaceSave(
    val name: String,
    val position: GeoPoint,
) {
    fun params(): JsonObject =
        buildJsonObject {
            put("lat", position.latitude)
            put("lon", position.longitude)
            put("name", name)
            put("skipExisting", true)
        }
}

private fun placeSave(card: PlaceCard): PlaceSave? {
    val name = listOf(card.name, card.address).firstOrNull { !it.isNullOrBlank() } ?: return null
    return card.position?.let { position -> PlaceSave(name, position) }
}

/** Saves the card's place once; a place the library already holds is a success and stores nothing. */
internal suspend fun savePlaceCard(
    commands: CommandBus,
    card: PlaceCard,
): Outcome<Unit> {
    val save = placeSave(card) ?: return Outcome.Failure(AppError.InvalidInput)
    return commands.invoke(FavouriteCommandIds.ADD, save.params()).map { }
}

/**
 * Whether the library holds the card's place, followed across every write. The
 * library decides, not the tap, so a reopened card shows the same state and a
 * place deleted meanwhile can be saved again. An unreadable library keeps what
 * the card itself says.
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
                    is Outcome.Success -> loaded.value.find(save.name, save.position.latitude, save.position.longitude) != null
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
