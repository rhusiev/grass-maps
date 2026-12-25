package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The card of a point with no place record behind it. */
class PointCardTest {
    private val point = GeoPoint(49.821740, 24.023910)

    @Test
    fun aPointOffersItsCoordinatesAndEveryActionThatNeedsOnlyThePoint() {
        val card = pointCard(point)

        assertNull(card.name)
        assertEquals(point, card.position)
        assertEquals("49.821740, 24.023910", (card.coordinates.first().value as PlaceCardValue.Text).text)
        assertEquals(
            setOf(PlaceCardAction.COPY_COORDINATES, PlaceCardAction.SHARE, PlaceCardAction.OPEN_IN),
            card.shortcuts.map { it.link.action }.toSet(),
        )
    }

    @Test
    fun aLinkLabelNamesTheCardAndABlankOneDoesNot() {
        assertEquals("Camp", pointCard(point, " Camp ").name)
        assertNull(pointCard(point, " ").name)
    }
}
