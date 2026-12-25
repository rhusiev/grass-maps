package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugins.share.ShareCard

/**
 * The card for a bare point: one the user held a finger on, typed as a
 * coordinate or received in a `geo:` link. There is no record behind it, so it
 * carries the coordinates and the actions that need only the point: route,
 * save, copy, share and open in another app. [name] is the label a link gave;
 * without one the screen titles the card itself, in the app language.
 */
internal fun pointCard(
    point: GeoPoint,
    name: String? = null,
): PlaceCard {
    val label = name?.trim()?.takeIf { it.isNotEmpty() }
    return ShareCard.decoratePoint(card = PlaceCard(name = label), name = label, point = point)
}
