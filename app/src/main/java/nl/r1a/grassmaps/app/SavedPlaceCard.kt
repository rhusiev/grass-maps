package nl.r1a.grassmaps.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.r1a.grassmaps.plugin.api.contract.CancellationHandle
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardEntry
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import nl.r1a.grassmaps.plugin.api.provider.Place
import nl.r1a.grassmaps.plugins.share.ShareCard
import nl.r1a.grassmaps.ui.shell.SavedPlaceRow
import nl.r1a.grassmaps.ui.shell.placeTitle

private const val NOTE_LABEL_KEY = "place_card_note"

/**
 * How far an index record may lie from the saved point that was stored from it.
 * A save keeps the record's own point, so this only absorbs rounding: a wider
 * box would give a point the user picked by hand the hours of its neighbor.
 */
private const val SAME_POINT_METERS = 1.0
private const val SAME_POINT_CANDIDATES = 10

/**
 * The card for a saved place from its stored fields alone, or null when the
 * place has no point to show: its name, its Home or Work label or else its group
 * as the kind, its own description as a note, and its point.
 */
internal fun savedPlaceCard(place: SavedPlaceRow): PlaceCard? {
    val point = place.position ?: return null
    val note = place.detail?.let { PlaceCardEntry(labelKey = NOTE_LABEL_KEY, value = PlaceCardValue.Text(it)) }
    return ShareCard.decoratePoint(
        card =
            PlaceCard(
                name = place.name,
                kind = place.special ?: place.group,
                attributes = listOfNotNull(note),
                saved = true,
            ),
        name = place.name,
        point = point,
    )
}

/**
 * The stored card with what the downloaded map knows about the same place:
 * address, opening hours, contacts and attributes. The user's own name, group
 * and note win, and a note that only repeats the address is dropped. [indexKind]
 * is the readable category, for a place without a group.
 */
internal fun PlaceCard.withIndexFacts(
    index: PlaceCard,
    indexKind: String?,
): PlaceCard =
    index.copy(
        name = name,
        kind = kind ?: indexKind,
        attributes =
            attributes.filterNot { it.labelKey == NOTE_LABEL_KEY && it.value == index.address?.let(PlaceCardValue::Text) } +
                index.attributes,
        coordinates = coordinates,
        shortcuts = shortcuts,
        position = position,
        saved = true,
    )

/** Finds the index record a saved point was stored from, or null when no pack holds one. */
internal class SavedPlaceLookup(
    private val sections: suspend () -> List<String>,
    private val pois: suspend (String, BoundingBox, Int) -> Outcome<List<Place>>,
) {
    /** Two records can share a point, so the one that still has the saved name comes first. */
    suspend fun find(
        name: String,
        point: GeoPoint,
    ): TappedPlace? {
        val found =
            sections().flatMap { section ->
                when (val places = pois(section, boxAround(point, SAME_POINT_METERS), SAME_POINT_CANDIDATES)) {
                    is Outcome.Failure -> emptyList()
                    is Outcome.Success -> places.value.map { section to it }
                }
            }
        return (found.firstOrNull { (_, place) -> place.name == name } ?: found.firstOrNull())
            ?.let { (section, place) -> TappedPlace(section, place.id) }
    }
}

/**
 * Shows the stored card at once, then adds the facts of the downloaded map when
 * it holds the place. Nothing is added when the user closed the card or opened
 * another one meanwhile.
 */
internal suspend fun AppContainer.showSavedPlaceCard(place: SavedPlaceRow) {
    val stored = savedPlaceCard(place) ?: return
    val point = place.position ?: return
    PlaceCardSession.show(stored)
    val index =
        withContext(Dispatchers.IO) {
            savedPlaceLookup().find(place.name, point)?.let { placeCardAccess().card(it.section, it.placeId) }
        }
    if (index is Outcome.Success && PlaceCardSession.card.value === stored) {
        PlaceCardSession.show(stored.withIndexFacts(index.value, placeTitle(null, index.value.kind, strings)))
    }
}

private fun AppContainer.savedPlaceLookup(): SavedPlaceLookup =
    SavedPlaceLookup(
        sections = {
            startSearchIndexes()
            searchIndexes.state.value.indexes
                .map { it.name }
        },
        pois = { section, box, limit -> places.pois(section, box, emptySet(), limit, CancellationHandle.None) },
    )
