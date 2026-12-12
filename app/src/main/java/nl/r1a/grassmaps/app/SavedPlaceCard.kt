package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardEntry
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import nl.r1a.grassmaps.plugins.share.ShareCard
import nl.r1a.grassmaps.ui.shell.SavedPlaceRow

private const val NOTE_LABEL_KEY = "place_card_note"

/**
 * The card for a saved place, or null when the place has no point to show.
 *
 * A saved place has no region record, so the card carries only what is stored:
 * its name, its Home or Work label or else its group as the kind, its own
 * description as a note, and its point. The function is pure: opening the card
 * reads no index, makes no request and starts no route.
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
