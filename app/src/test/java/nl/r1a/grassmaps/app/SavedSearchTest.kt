package nl.r1a.grassmaps.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.core.CommandDispatchers
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugins.favourites.ui.FavouritesUiContract
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Round 9: a filter typed on the Saved screen still hid places after the screen was closed and reopened. */
class SavedSearchTest {
    private val root: File = Files.createTempDirectory("grass-saved-search").toFile()

    @After
    fun removeRoot() {
        root.deleteRecursively()
    }

    @Test
    fun aClosedScreenLeavesNoFilterAndTheNextOneFiltersAgain() =
        runBlocking {
            val container = container()
            listOf("Probe F", "Svit Kavy", "Office").forEach { name -> container.add(name) }
            val lists = container.streamAccess.subscribe<FavouriteListsState>(FavouritesUiContract.listsStream)

            repeat(TYPING_ROUNDS) {
                "Probe".indices.forEach { end -> container.savedSearch.filter("Probe".take(end + 1)) }
            }
            assertEquals(
                listOf("Probe F"),
                lists
                    .await { it.browse.query == "Probe" }
                    .browse.rows
                    .map { it.name },
            )

            container.savedSearch.clear()
            assertEquals(
                3,
                lists
                    .await { it.browse.query.isEmpty() }
                    .browse.rows.size,
            )

            container.savedSearch.filter("off")
            assertEquals(
                listOf("Office"),
                lists
                    .await { it.browse.query == "off" }
                    .browse.rows
                    .map { it.name },
            )
        }

    /** A composable cannot render on the JVM, so the call is pinned from source. */
    @Test
    fun leavingTheSavedScreenClearsItsSearch() {
        val host =
            File("src/main/java/nl/r1a/grassmaps/app/MapScreen.kt")
                .readText()
                .substringAfter("private fun MapSavedListsHost(")
                .substringBefore("\n}\n")

        assertTrue(host.contains("if (!isChangingConfigurations(context))"))
        assertTrue(host.contains("container.savedSearch.clear()"))
        assertTrue(host.contains("onQueryChange = container.savedSearch::filter"))
    }

    private fun container(): AppContainer =
        AppContainer(
            strings = KeyOnlyStrings,
            dispatchers = CommandDispatchers(main = Dispatchers.Default, default = Dispatchers.Default, io = Dispatchers.IO),
            favouritesRootProvider = { root },
        )

    private suspend fun AppContainer.add(name: String) {
        commandBus.invoke(
            FavouriteCommandIds.ADD,
            buildJsonObject {
                put("lat", 49.8419)
                put("lon", 24.0316)
                put("name", name)
            },
        )
    }

    private suspend fun Flow<FavouriteListsState>.await(condition: (FavouriteListsState) -> Boolean): FavouriteListsState =
        withTimeout(TIMEOUT_MILLIS) { first { state -> condition(state) } }

    private object KeyOnlyStrings : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String = key

        override fun contains(key: String): Boolean = false
    }

    private companion object {
        /** Enough keystrokes for a reordered pair to show. */
        const val TYPING_ROUNDS = 100
        const val TIMEOUT_MILLIS = 5_000L
    }
}
