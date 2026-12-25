package nl.r1a.grassmaps.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.core.CommandDispatchers
import nl.r1a.grassmaps.places.Favourite
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.service.Strings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Save on the place card: one record whatever the taps, a state the library decides, and a typed failure. */
class PlaceCardSaveTest {
    private val root: File = Files.createTempDirectory("grass-place-save").toFile()

    @After
    fun removeRoot() {
        root.deleteRecursively()
    }

    @Test
    fun savesInARowStoreOnePlace() =
        runBlocking {
            val container = container()

            val taps = List(TAPS) { async(Dispatchers.Default) { savePlaceCard(container.commandBus, CARD) { container.favourites } } }

            assertTrue(taps.awaitAll().all { it is Outcome.Success })
            assertEquals(listOf("Svit Kavy"), container.saved().map { it.name })
        }

    @Test
    fun theCardFollowsTheLibraryAndAReopenedCardStaysSaved() =
        runBlocking {
            val container = container()
            container.awaitSaved(CARD, false)

            savePlaceCard(container.commandBus, CARD) { container.favourites }
            container.awaitSaved(CARD, true)
            container().awaitSaved(CARD, true)

            val id =
                container
                    .saved()
                    .single()
                    .id.value
            container.commandBus.invoke(FavouriteCommandIds.DELETE, buildJsonObject { put("id", id) })
            container.awaitSaved(CARD.copy(saved = true), false)
        }

    /** A renamed copy is the same place: its card stays saved and a tap stores no second record. */
    @Test
    fun aRenamedPlaceStaysSavedAndASaveTapStoresNothing() =
        runBlocking {
            val container = container()
            savePlaceCard(container.commandBus, CARD) { container.favourites }
            val id =
                container
                    .saved()
                    .single()
                    .id.value
            container.commandBus.invoke(
                FavouriteCommandIds.RENAME,
                buildJsonObject {
                    put("id", id)
                    put("name", "My cafe")
                },
            )

            container.awaitSaved(CARD, true)
            container.awaitSaved(CARD.copy(name = "My cafe"), true)
            assertTrue(savePlaceCard(container.commandBus, CARD) { container.favourites } is Outcome.Success)
            assertEquals(listOf("My cafe"), container.saved().map { it.name })
        }

    @Test
    fun aPlaceWithoutANameIsSavedUnderItsAddress() =
        runBlocking {
            val container = container()
            val card = CARD.copy(name = null, address = "Staroievreiska Street 10")

            savePlaceCard(container.commandBus, card) { container.favourites }

            assertEquals(listOf("Staroievreiska Street 10"), container.saved().map { it.name })
            container.awaitSaved(card, true)
        }

    @Test
    fun aBarePointIsSavedUnderItsCoordinates() =
        runBlocking {
            val container = container()
            val card = PlaceCard(name = " ", position = CARD.position)

            savePlaceCard(container.commandBus, card) { container.favourites }

            assertEquals(listOf("49.84190, 24.03160"), container.saved().map { it.name })
            container.awaitSaved(card, true)
        }

    @Test
    fun theAddressIsKeptAsTheNoteOfANamedPlace() =
        runBlocking {
            val container = container()

            savePlaceCard(container.commandBus, CARD.copy(address = "Rynok Square 14")) { container.favourites }

            assertEquals(listOf("Rynok Square 14"), container.saved().map { it.description })
        }

    @Test
    fun aSaveThatCannotStoreIsAFailureTheScreenReports() =
        runBlocking {
            val container = container()
            assertEquals(
                Outcome.Failure(AppError.InvalidInput),
                savePlaceCard(container.commandBus, CARD.copy(position = null)) { container.favourites },
            )

            // A file where the library's directory belongs makes the write fail.
            File(root, "favourites").writeText("")
            assertTrue(savePlaceCard(container.commandBus, CARD) { container.favourites } is Outcome.Failure)
            container.awaitSaved(CARD, false)

            val save =
                File(
                    "src/main/java/nl/r1a/grassmaps/app/MapScreen.kt",
                ).readText().substringAfter("onSave = {").substringBefore("\n                },")
            assertTrue("a failed save says nothing", save.contains("onFailure") && save.contains("PLACE_SAVE_FAILED_KEY"))
        }

    private fun container(): AppContainer =
        AppContainer(
            strings = KeyOnlyStrings,
            dispatchers = CommandDispatchers(main = Dispatchers.Default, default = Dispatchers.Default, io = Dispatchers.IO),
            favouritesRootProvider = { root },
        )

    private suspend fun AppContainer.saved(): List<Favourite> = (favourites.load() as Outcome.Success).value.favourites

    private suspend fun AppContainer.awaitSaved(
        card: PlaceCard,
        expected: Boolean,
    ) {
        withTimeout(TIMEOUT_MILLIS) { placeCardSaved(card) { favourites }.first { it == expected } }
    }

    private object KeyOnlyStrings : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String = key

        override fun contains(key: String): Boolean = false
    }

    private companion object {
        const val TAPS = 8
        const val TIMEOUT_MILLIS = 5_000L
        val CARD = PlaceCard(name = "Svit Kavy", position = GeoPoint(49.8419, 24.0316))
    }
}
