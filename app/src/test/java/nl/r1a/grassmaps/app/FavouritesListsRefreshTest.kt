package nl.r1a.grassmaps.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.core.CommandDispatchers
import nl.r1a.grassmaps.places.FavouritesSnapshot
import nl.r1a.grassmaps.plugin.api.contract.CommandId
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugins.favourites.ui.FavouritesUiContract
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * The Saved sheet follows every write to the favourites library. The sheet's
 * stream is read before each write, so the plugin already holds a state, and
 * the write goes through the command bus the control channel and the place card
 * share, or straight to the store as a bundle import does.
 */
class FavouritesListsRefreshTest {
    private val root: File = Files.createTempDirectory("grass-favourites-refresh").toFile()

    @After
    fun removeRoot() {
        root.deleteRecursively()
    }

    @Test
    fun anAddAndADeleteReachTheOpenSheet() =
        runBlocking {
            val container = container()
            val lists = container.lists()
            assertTrue("the sheet starts empty", lists.first().points.isEmpty())

            val id = container.add()
            assertEquals(listOf(NAME), lists.await { it.points.isNotEmpty() }.points.map { it.name })

            container.invoke(FavouriteCommandIds.DELETE, buildJsonObject { put("id", id) })
            assertTrue(
                lists
                    .await { it.points.isEmpty() }
                    .browse.rows
                    .isEmpty(),
            )
        }

    @Test
    fun aLibraryReplacedWithoutACommandReachesTheOpenSheet() =
        runBlocking {
            val container = container()
            container.add()
            val lists = container.lists()
            lists.await { it.points.isNotEmpty() }

            assertEquals(Outcome.Success(Unit), container.favourites.save(FavouritesSnapshot()))

            assertTrue(
                lists
                    .await { it.points.isEmpty() }
                    .browse.rows
                    .isEmpty(),
            )
        }

    @Test
    fun aRestoreReachesTheOpenSheet() =
        runBlocking {
            val container = container()
            container.add()
            val lists = container.lists()
            lists.await { it.points.isNotEmpty() }
            val document =
                when (val exported = container.favourites.export()) {
                    is Outcome.Success -> exported.value
                    is Outcome.Failure -> throw AssertionError("export failed: ${exported.error}")
                }
            assertEquals(Outcome.Success(Unit), container.favourites.save(FavouritesSnapshot()))
            lists.await { it.points.isEmpty() }

            assertEquals(Outcome.Success(Unit), container.favourites.restore(document))

            assertEquals(
                listOf(NAME),
                lists.await { it.points.isNotEmpty() }.points.map { it.name },
            )
        }

    private fun container(): AppContainer =
        AppContainer(
            strings = KeyOnlyStrings,
            dispatchers = CommandDispatchers(main = Dispatchers.Default, default = Dispatchers.Default, io = Dispatchers.IO),
            favouritesRootProvider = { root },
        )

    private fun AppContainer.lists(): Flow<FavouriteListsState> = streamAccess.subscribe(FavouritesUiContract.listsStream)

    private suspend fun Flow<FavouriteListsState>.await(condition: (FavouriteListsState) -> Boolean): FavouriteListsState =
        withTimeout(REFRESH_TIMEOUT_MILLIS) { first { state -> condition(state) } }

    private suspend fun AppContainer.add(): String =
        invoke(
            FavouriteCommandIds.ADD,
            buildJsonObject {
                put("lat", 49.8419)
                put("lon", 24.0316)
                put("name", NAME)
            },
        )

    private suspend fun AppContainer.invoke(
        id: CommandId,
        params: JsonObject,
    ): String =
        when (val outcome = commandBus.invoke(id, params)) {
            is Outcome.Success -> (outcome.value as JsonPrimitive).content
            is Outcome.Failure -> throw AssertionError("$id failed: ${outcome.error}")
        }

    private object KeyOnlyStrings : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String = key

        override fun contains(key: String): Boolean = false
    }

    private companion object {
        const val NAME = "Rynok Square"
        const val REFRESH_TIMEOUT_MILLIS = 5_000L
    }
}
