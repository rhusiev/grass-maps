package nl.r1a.grassmaps.app

import kotlinx.coroutines.test.runTest
import nl.r1a.grassmaps.map.RenderedPlace
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.provider.Place
import nl.r1a.grassmaps.plugin.api.provider.PlaceHit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A tapped icon opens the record of the same place, never of a neighbour. */
class PlaceTapLookupTest {
    private val icon = GeoPoint(49.8400, 24.0300)

    @Test
    fun aNamedIconOpensTheNearestRecordWithThatName() =
        runTest {
            val lookup =
                lookup(
                    hits =
                        mapOf(
                            "ua-46" to
                                listOf(
                                    hit("other", "Аптека №1", 49.8400),
                                    hit("far", "Аптека", 49.8415),
                                    hit("near", "Аптека", 49.8401),
                                ),
                        ),
                )

            assertEquals(TappedPlace("ua-46", "near"), lookup.find(RenderedPlace(icon, "pharmacy", setOf("Аптека"))))
        }

    @Test
    fun aNamedIconWithNoRecordOpensNothing() =
        runTest {
            val lookup = lookup(hits = mapOf("ua-46" to listOf(hit("other", "Кава", 49.8400))))

            assertNull(lookup.find(RenderedPlace(icon, "pharmacy", setOf("Аптека"))))
        }

    @Test
    fun anUnnamedIconIsMatchedByItsCategory() =
        runTest {
            val asked = mutableListOf<Set<String>>()
            val lookup =
                PlaceTapLookup(
                    sections = { listOf("ua-46") },
                    search = { _, _, _, _ -> error("an unnamed icon has nothing to search for") },
                    pois = { _, _, kinds, _ ->
                        asked += kinds
                        Outcome.Success(listOf(place("tap", 49.8400)))
                    },
                )

            assertEquals(TappedPlace("ua-46", "tap"), lookup.find(RenderedPlace(icon, "drinking_water", emptySet())))
            assertEquals(true, asked.single().contains("amenity=drinking_water"))
        }

    @Test
    fun aFailedSectionDoesNotHideAnother() =
        runTest {
            val lookup =
                PlaceTapLookup(
                    sections = { listOf("broken", "ua-51") },
                    search = { section, _, _, _ ->
                        if (section == "broken") {
                            Outcome.Failure(AppError.CorruptData)
                        } else {
                            Outcome.Success(listOf(hit("id", "Аптека", 49.8400)))
                        }
                    },
                    pois = { _, _, _, _ -> Outcome.Success(emptyList()) },
                )

            assertEquals(TappedPlace("ua-51", "id"), lookup.find(RenderedPlace(icon, "pharmacy", setOf("Аптека"))))
        }

    private fun lookup(hits: Map<String, List<PlaceHit>>): PlaceTapLookup =
        PlaceTapLookup(
            sections = { hits.keys.toList() },
            search = { section, _, _, _ -> Outcome.Success(hits.getValue(section)) },
            pois = { _, _, _, _ -> Outcome.Success(emptyList()) },
        )

    private fun hit(
        id: String,
        name: String,
        latitude: Double,
    ): PlaceHit =
        PlaceHit(
            id = id,
            name = name,
            kind = "amenity=pharmacy",
            position = GeoPoint(latitude, 24.0300),
            address = null,
            regionBuild = "test",
            score = 1f,
        )

    private fun place(
        id: String,
        latitude: Double,
    ): Place =
        Place(
            id = id,
            name = "",
            kind = "amenity=drinking_water",
            position = GeoPoint(latitude, 24.0300),
            address = null,
            regionBuild = "test",
        )
}
