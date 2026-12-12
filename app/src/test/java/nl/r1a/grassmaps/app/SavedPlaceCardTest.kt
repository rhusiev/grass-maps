package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import nl.r1a.grassmaps.ui.shell.SavedPlaceRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The card a saved place opens shows what is stored, and nothing else. */
class SavedPlaceCardTest {
    @Test
    fun theCardCarriesTheStoredNameGroupNoteAndPoint() {
        val card = savedPlaceCard(place(detail = "Second floor", group = "Coffee"))

        assertEquals("Flat", card?.name)
        assertEquals("Coffee", card?.kind)
        assertEquals(POINT, card?.position)
        assertEquals(listOf(PlaceCardValue.Text("Second floor")), card?.attributes?.map { it.value })
        assertEquals(
            listOf(PlaceCardAction.COPY_COORDINATES, PlaceCardAction.SHARE, PlaceCardAction.OPEN_IN),
            card?.shortcuts?.map { it.link.action },
        )
        assertTrue("the card offers a second save", card?.saved == true)
    }

    @Test
    fun theHomeLabelNamesThePlaceBeforeItsGroup() {
        assertEquals("Home", savedPlaceCard(place(special = "Home", group = "Coffee"))?.kind)
    }

    @Test
    fun absentFieldsStayAbsent() {
        val card = savedPlaceCard(place())

        assertNull(card?.kind)
        assertNull(card?.address)
        assertEquals(emptyList<Any>(), card?.attributes)
    }

    @Test
    fun aPlaceWithoutAPointHasNoCard() {
        assertNull(savedPlaceCard(place().copy(position = null)))
    }

    private fun place(
        detail: String? = null,
        special: String? = null,
        group: String? = null,
    ) = SavedPlaceRow(id = "one", name = "Flat", detail = detail, special = special, position = POINT, group = group)

    private companion object {
        val POINT = GeoPoint(49.5, 25.5)
    }
}
