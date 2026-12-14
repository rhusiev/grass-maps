package nl.r1a.grassmaps.plugins.favourites.ui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.plugin.api.command.CancellationKey
import nl.r1a.grassmaps.plugin.api.command.Command
import nl.r1a.grassmaps.plugin.api.contract.CommandId
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.model.FavouriteListSummary
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.model.FavouritePointSummary
import nl.r1a.grassmaps.plugin.api.model.FavouriteSort
import nl.r1a.grassmaps.plugin.api.model.FavouriteSpecial
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The lists plugin (T-0213): registration, actions, state and scoped undo. */
class FavouritesUiPluginTest {
    @Test
    fun activationDeclaresNineCommandsAndOneListsStream() =
        runTest {
            val context = context()
            val plugin = FavouritesUiPlugin()

            assertEquals(Outcome.Success(Unit), plugin.activate(context))

            assertEquals(FavouritesUiContract.commands.toSet(), context.commands.map { it.id }.toSet())
            val stream = context.streams.single()
            assertEquals(FavouritesUiContract.listsStream, stream.id)
            assertEquals(FavouritesUiContract.LISTS_VALUE_TYPE, stream.valueType)
            assertEquals(FavouritesUiContract.LISTS_VALUE_TYPE, FavouriteListsState.serializer().descriptor.serialName)
            assertTrue(context.providers.isEmpty())
            assertTrue(context.widgets.isEmpty())
            assertTrue(context.commands.none { it.policy.undoable })
            assertEquals(
                CancellationKey("favourites.ui.query"),
                context.command(FavouritesUiContract.setQuery).policy.cancellableBy,
            )
        }

    @Test
    fun creatingAListPublishesThePersistedState() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            val outcome = context.command(FavouritesUiContract.createList).invokeRaw(listParams("name" to "Cafes", "color" to "#00FF00"))

            assertTrue(outcome is Outcome.Success)
            assertEquals(listOf("create:Cafes:#00FF00:null"), access.calls)
            assertEquals(
                listOf("Lviv", "Cafes"),
                context
                    .lists()
                    .first()
                    .lists
                    .map { it.name },
            )
        }

    @Test
    fun movingARecolouringAndSettingHomeAndWorkReachTheAccess() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            context.command(FavouritesUiContract.movePoint).invokeRaw(listParams("pointId" to "p1", "list" to "Lviv"))
            context.command(FavouritesUiContract.recolourList).invokeRaw(listParams("list" to "Lviv", "color" to "#0000FF"))
            context.command(FavouritesUiContract.setHome).invokeRaw(listParams("pointId" to "p1"))
            context.command(FavouritesUiContract.setWork).invokeRaw(listParams("pointId" to "p1"))

            assertEquals(
                listOf("move:p1:Lviv", "recolour:Lviv:#0000FF", "special:p1:HOME", "special:p1:WORK"),
                access.calls,
            )
            val state = context.lists().first()
            assertEquals("#0000FF", state.lists.single().color)
            assertEquals(FavouriteSpecial.WORK, state.points.single().special)
            assertTrue(state.undoAvailable)
            assertEquals(FavouriteSpecial.WORK, state.undoSpecial)
            assertEquals("Rynok Square", state.undoSpecialName)
        }

    @Test
    fun undoConsumesTheLatestReceiptOnce() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            FavouritesUiPlugin().activate(context)
            context.command(FavouritesUiContract.createList).invokeRaw(listParams("name" to "Cafes", "color" to "#00FF00"))
            context.command(FavouritesUiContract.movePoint).invokeRaw(listParams("pointId" to "p1", "list" to "Cafes"))

            context.undo()

            assertEquals(listOf("create:Cafes:#00FF00:null", "move:p1:Cafes", "undo:r-move"), access.calls)
            assertEquals("r-move", access.lastUndoReceipt)
            context.undo()
            assertEquals("r-create", access.lastUndoReceipt)
        }

    @Test
    fun aDeletionNamesThePlaceItsUndoRestoresUntilAnotherActionFollows() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            context.command(FavouritesUiContract.deletePoint).invokeRaw(listParams("pointId" to "p1"))
            val deleted = context.lists().first()
            assertTrue(deleted.points.isEmpty())
            assertTrue(deleted.undoAvailable)
            assertEquals("Rynok Square", deleted.undoDeletes)

            context.command(FavouritesUiContract.createList).invokeRaw(listParams("name" to "Cafes", "color" to "#00FF00"))
            assertNull(context.lists().first().undoDeletes)

            context.undo()
            assertEquals("Rynok Square", context.lists().first().undoDeletes)
            context.undo()
            assertEquals("r-delete", access.lastUndoReceipt)
            assertNull(context.lists().first().undoDeletes)
        }

    @Test
    fun undoWithNoReceiptIsATypedNoOpThatDoesNotCallTheHost() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            val outcome = context.command(FavouritesUiContract.undo).invokeRaw(JsonObject(emptyMap()))

            assertTrue(outcome is Outcome.Success)
            assertTrue(access.calls.isEmpty())
            assertNull(access.lastUndoReceipt)
        }

    @Test
    fun invalidParametersAreInvalidInputAndTouchNothing() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            assertEquals(
                Outcome.Failure(AppError.InvalidInput),
                context.command(FavouritesUiContract.createList).invokeRaw(listParams("name" to "Cafes")),
            )
            assertEquals(
                Outcome.Failure(AppError.InvalidInput),
                context.command(FavouritesUiContract.movePoint).invokeRaw(listParams("pointId" to "p1")),
            )
            assertEquals(
                Outcome.Failure(AppError.InvalidInput),
                context.command(FavouritesUiContract.recolourList).invokeRaw(listParams("list" to "Lviv")),
            )
            assertEquals(
                Outcome.Failure(AppError.InvalidInput),
                context.command(FavouritesUiContract.setHome).invokeRaw(JsonObject(emptyMap())),
            )
            assertTrue(access.calls.isEmpty())
        }

    @Test
    fun searchingAndSortingRepublishTheDerivedBrowseView() =
        runTest {
            val access = FakeListsAccess()
            access.current =
                FavouriteListsState(
                    points =
                        listOf(
                            FavouritePointSummary("one", "Rynok Square", description = "Market"),
                            FavouritePointSummary("two", "Office", description = "The office"),
                            FavouritePointSummary("three", "Cafe", description = "Coffee"),
                        ),
                )
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            assertEquals(
                listOf("one", "two", "three"),
                context
                    .lists()
                    .first()
                    .browse.rows
                    .map { it.id },
            )

            context.command(FavouritesUiContract.setQuery).invokeRaw(listParams("query" to "OFFICE"))
            val filtered = context.lists().first().browse
            assertEquals("OFFICE", filtered.query)
            assertEquals(listOf("two"), filtered.rows.map { it.id })

            context.command(FavouritesUiContract.setSort).invokeRaw(listParams("sort" to "name_descending"))
            val sorted = context.lists().first().browse
            assertEquals(FavouriteSort.NAME_DESCENDING, sorted.sort)
            assertEquals(listOf("two"), sorted.rows.map { it.id })

            context.command(FavouritesUiContract.setQuery).invokeRaw(listParams("query" to ""))
            assertEquals(
                listOf("one", "two", "three"),
                context
                    .lists()
                    .first()
                    .browse.rows
                    .map { it.id },
            )
        }

    @Test
    fun aListActionKeepsTheBrowseRowsQueryAndSort() =
        runTest {
            val access = FakeListsAccess()
            access.current =
                FavouriteListsState(
                    lists = listOf(FavouriteListSummary("Food", "#FF0000")),
                    points =
                        listOf(
                            FavouritePointSummary("one", "Rynok Square", description = "Market"),
                            FavouritePointSummary("two", "Office", description = "The office"),
                            FavouritePointSummary("three", "Cafe", description = "Coffee"),
                        ),
                )
            val context = context(access)
            FavouritesUiPlugin().activate(context)

            context.command(FavouritesUiContract.setQuery).invokeRaw(listParams("query" to "OFFICE", "sequence" to "1"))
            context.command(FavouritesUiContract.setSort).invokeRaw(listParams("sort" to "name_descending"))
            context.command(FavouritesUiContract.movePoint).invokeRaw(listParams("pointId" to "one", "list" to "Food"))

            val state = context.lists().first()
            assertEquals("OFFICE", state.browse.query)
            assertEquals(FavouriteSort.NAME_DESCENDING, state.browse.sort)
            assertEquals(listOf("two"), state.browse.rows.map { it.id })
            assertEquals(3, state.points.size)
        }

    @Test
    fun aStaleQuerySequenceCannotOverwriteANewerOne() =
        runTest {
            val context = context()
            FavouritesUiPlugin().activate(context)

            context.command(FavouritesUiContract.setQuery).invokeRaw(listParams("query" to "abc", "sequence" to "2"))
            context.command(FavouritesUiContract.setQuery).invokeRaw(listParams("query" to "ab", "sequence" to "1"))

            assertEquals(
                "abc",
                context
                    .lists()
                    .first()
                    .browse.query,
            )
        }

    @Test
    fun anUnknownSortIsInvalidInput() =
        runTest {
            val context = context()
            FavouritesUiPlugin().activate(context)

            assertEquals(
                Outcome.Failure(AppError.InvalidInput),
                context.command(FavouritesUiContract.setSort).invokeRaw(listParams("sort" to "colour")),
            )
        }

    @Test
    fun aWriteOutsideTheSessionReloadsTheListsAndKeepsTheSearchUntilDeactivation() =
        runTest {
            val access = FakeListsAccess()
            val context = context(access)
            val plugin = FavouritesUiPlugin(Dispatchers.Unconfined)
            plugin.activate(context)
            context.command(FavouritesUiContract.setQuery).invokeRaw(listParams("query" to "office"))

            access.writeOutside(access.current.points + FavouritePointSummary("p2", "Office", "Lviv"))

            val added = context.lists().first()
            assertEquals(listOf("p1", "p2"), added.points.map { it.id })
            assertEquals(listOf("p2"), added.browse.rows.map { it.id })

            plugin.deactivate()
            access.writeOutside(emptyList())
            assertEquals(added, context.lists().first())
        }

    private fun context(access: FakeListsAccess = FakeListsAccess()): RecordingContext = RecordingContext(FakeServices(access))

    @Suppress("UNCHECKED_CAST")
    private fun RecordingContext.lists(): Flow<FavouriteListsState> =
        streams.single { it.id == FavouritesUiContract.listsStream }.flow as Flow<FavouriteListsState>

    private fun RecordingContext.command(id: CommandId): Command<*, *> = commands.single { it.id == id }

    private suspend fun RecordingContext.undo() {
        command(FavouritesUiContract.undo).invokeRaw(JsonObject(emptyMap()))
    }

    private fun listParams(vararg pairs: Pair<String, String>): JsonObject =
        buildJsonObject {
            pairs.forEach { (key, value) -> put(key, JsonPrimitive(value)) }
        }
}
