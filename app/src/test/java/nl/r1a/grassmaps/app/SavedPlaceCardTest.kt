package nl.r1a.grassmaps.app

import kotlinx.coroutines.test.runTest
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.BoundingBox
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.PlaceCardEntry
import nl.r1a.grassmaps.plugin.api.model.PlaceCardValue
import nl.r1a.grassmaps.plugin.api.provider.Place
import nl.r1a.grassmaps.ui.shell.SavedPlaceRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The card a saved place opens: what is stored, then what the downloaded map knows about the same point. */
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

    @Test
    fun theMapAddsItsFactsUnderTheStoredNameGroupAndNote() {
        val hours = "Mo-Su 11:00-22:00"
        val cuisine = PlaceCardEntry("osm_places.attribute_cuisine", PlaceCardValue.Text("coffee_shop"))
        val index = PlaceCard(name = "Dzyga", kind = "amenity=cafe", address = "Lviv", openingHours = hours, attributes = listOf(cuisine))

        val renamed = savedPlaceCard(place(detail = "Second floor", group = "Coffee"))!!.withIndexFacts(index, "Cafe")
        assertEquals("Flat", renamed.name)
        assertEquals("Coffee", renamed.kind)
        assertEquals("Lviv", renamed.address)
        assertEquals(hours, renamed.openingHours)
        assertEquals(POINT, renamed.position)
        assertEquals(listOf("Second floor", "coffee_shop"), renamed.attributes.map { (it.value as PlaceCardValue.Text).text })
        assertTrue("the card offers a second save", renamed.saved)

        val plain = savedPlaceCard(place(detail = "Lviv"))!!.withIndexFacts(index, "Cafe")
        assertEquals("Cafe", plain.kind)
        assertEquals("the note repeats the address", listOf(cuisine), plain.attributes)
    }

    @Test
    fun theRecordAtTheSavedPointIsFoundInAnyPackAndTheSavedNameWins() =
        runTest {
            val boxes = mutableListOf<BoundingBox>()
            val lookup =
                SavedPlaceLookup(
                    sections = { listOf("broken", "empty", "ua-46") },
                    pois = { section, box, _ ->
                        boxes += box
                        when (section) {
                            "broken" -> Outcome.Failure(AppError.CorruptData)
                            "empty" -> Outcome.Success(emptyList())
                            else -> Outcome.Success(listOf(record("1", "Shop"), record("2", "Cafe")))
                        }
                    },
                )

            assertEquals(TappedPlace("ua-46", "2"), lookup.find("Cafe", POINT))
            assertEquals(TappedPlace("ua-46", "1"), lookup.find("My own name", POINT))
            assertTrue("a neighbor's facts could be shown", boxes.all { it.northEast.latitude - it.southWest.latitude < 0.00003 })
        }

    @Test
    fun aPointNoPackKnowsHasNoRecord() =
        runTest {
            assertNull(SavedPlaceLookup({ listOf("ua-46") }, { _, _, _ -> Outcome.Success(emptyList()) }).find("Flat", POINT))
        }

    private fun record(
        id: String,
        name: String,
    ) = Place(id = id, name = name, kind = "amenity=cafe", position = POINT, address = null, regionBuild = "ua-46")

    private fun place(
        detail: String? = null,
        special: String? = null,
        group: String? = null,
    ) = SavedPlaceRow(id = "one", name = "Flat", detail = detail, special = special, position = POINT, group = group)

    private companion object {
        val POINT = GeoPoint(49.5, 25.5)
    }
}
