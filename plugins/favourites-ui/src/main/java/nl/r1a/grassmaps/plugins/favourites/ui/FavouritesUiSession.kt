package nl.r1a.grassmaps.plugins.favourites.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.FavouriteListChange
import nl.r1a.grassmaps.plugin.api.host.FavouritesListsAccess
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.model.FavouriteSort
import nl.r1a.grassmaps.plugin.api.model.FavouriteSpecial

/**
 * The lists state and its actions inside `plugins/favourites-ui` (T-0213).
 *
 * Each action returns a state plus a scoped undo receipt, which this session
 * keeps on a small stack. [undo] consumes the latest receipt; an action that no
 * longer applies is a typed no-op from the store, not an error. This is not
 * the global T-0304 undo history.
 *
 * Actions are serialised: one library mutation is in flight at a time, so the
 * published state always matches the persisted file.
 *
 * The screen controls of T-0214 live here too. [setQuery] and [setSort] do not
 * touch the library; they recompute the derived [FavouriteListsState.browse]
 * view from the last published points. That keeps the search and the sort in
 * the plugin, where their fixed rules are tested, instead of duplicating them
 * in the shell.
 */
class FavouritesUiSession(
    private val access: FavouritesListsAccess,
) {
    private val mutex = Mutex()
    private val receipts = ArrayDeque<Receipt>()
    private val current = MutableStateFlow(FavouriteListsState())
    private var query: String = ""
    private var lastQuerySequence: Long = 0
    private var sort: FavouriteSort = FavouriteSort.INSERTION

    val state: StateFlow<FavouriteListsState> = current.asStateFlow()

    /** Loads the persisted library; a missing library leaves the empty state. */
    suspend fun load(): Outcome<Unit> =
        mutex.withLock {
            when (val outcome = access.state()) {
                is Outcome.Failure -> {
                    outcome
                }

                is Outcome.Success -> {
                    publish(outcome.value)
                    Outcome.Success(Unit)
                }
            }
        }

    /**
     * Reloads the persisted library on every host revision, so a favourite
     * added, deleted or imported outside this session reaches the open screen.
     */
    fun refreshOnWrite(scope: CoroutineScope) {
        scope.launch {
            access.revision.collect { load() }
        }
    }

    suspend fun createList(
        name: String,
        color: String,
        icon: String?,
    ): Outcome<FavouriteListsState> = mutate { access.createList(name, color, icon) }

    suspend fun movePoint(
        pointId: String,
        list: String,
    ): Outcome<FavouriteListsState> = mutate { access.movePoint(pointId, list) }

    suspend fun recolourList(
        name: String,
        color: String,
    ): Outcome<FavouriteListsState> = mutate { access.recolourList(name, color) }

    suspend fun setSpecial(
        pointId: String,
        special: FavouriteSpecial,
    ): Outcome<FavouriteListsState> =
        mutate(
            undoInfo = {
                UndoInfo(
                    special = special,
                    specialName =
                        current.value.points
                            .firstOrNull { it.id == pointId }
                            ?.name,
                )
            },
        ) { access.setSpecial(pointId, special) }

    suspend fun deletePoint(pointId: String): Outcome<FavouriteListsState> =
        mutate(
            undoInfo = {
                UndoInfo(
                    deleted =
                        current.value.points
                            .firstOrNull { it.id == pointId }
                            ?.name,
                )
            },
        ) { access.deletePoint(pointId) }

    /**
     * Applies a search query to the derived browse view; the library is untouched.
     *
     * [sequence] orders keystrokes. A result whose sequence is not newer than
     * the last applied query is dropped, so a slow earlier keystroke cannot
     * overwrite a later one.
     */
    suspend fun setQuery(
        text: String,
        sequence: Long = 0,
    ): Outcome<FavouriteListsState> =
        mutex.withLock {
            if (sequence in 1..lastQuerySequence) {
                return@withLock Outcome.Success(current.value)
            }
            if (sequence > lastQuerySequence) {
                lastQuerySequence = sequence
            }
            query = text.trim()
            republishBrowse()
            Outcome.Success(current.value)
        }

    /** Applies one of the four fixed orders; the library is untouched. */
    suspend fun setSort(sort: FavouriteSort): Outcome<FavouriteListsState> =
        mutex.withLock {
            this.sort = sort
            republishBrowse()
            Outcome.Success(current.value)
        }

    /**
     * Undoes the latest action. With no receipt it returns the current state
     * unchanged, so the command is safe to call twice.
     */
    suspend fun undo(): Outcome<FavouriteListsState> =
        mutex.withLock {
            val receipt = receipts.removeLastOrNull() ?: return@withLock Outcome.Success(current.value)
            when (val outcome = access.undo(receipt.token)) {
                is Outcome.Failure -> {
                    receipts.addLast(receipt)
                    outcome
                }

                is Outcome.Success -> {
                    when (val loaded = access.state()) {
                        is Outcome.Failure -> {
                            // The undo applied, so the receipt stays consumed.
                            current.value = current.value.withUndo()
                            Outcome.Success(current.value)
                        }

                        is Outcome.Success -> {
                            publish(loaded.value)
                            Outcome.Success(current.value)
                        }
                    }
                }
            }
        }

    private suspend fun mutate(
        undoInfo: () -> UndoInfo = { UndoInfo() },
        action: suspend () -> Outcome<FavouriteListChange>,
    ): Outcome<FavouriteListsState> =
        mutex.withLock {
            val info = undoInfo()
            when (val outcome = action()) {
                is Outcome.Failure -> {
                    outcome
                }

                is Outcome.Success -> {
                    receipts.addLast(Receipt(outcome.value.receipt, info))
                    // Every publish path goes through here, so the derived browse
                    // view can never be left empty by a list action.
                    publish(outcome.value.state)
                    Outcome.Success(current.value)
                }
            }
        }

    private fun publish(state: FavouriteListsState) {
        current.value =
            state
                .withUndo()
                .copy(browse = FavouritesBrowser.browse(state.points, query, sort))
    }

    private fun FavouriteListsState.withUndo(): FavouriteListsState =
        copy(
            undoAvailable = receipts.isNotEmpty(),
            undoDeletes = receipts.lastOrNull()?.undo?.deleted,
            undoSpecial = receipts.lastOrNull()?.undo?.special,
            undoSpecialName = receipts.lastOrNull()?.undo?.specialName,
        )

    /** Recomputes the derived browse view without changing the library state. */
    private fun republishBrowse() {
        val state = current.value
        current.value = state.copy(browse = FavouritesBrowser.browse(state.points, query, sort))
    }

    /** What the next undo reverses, for the bar's message: a deleted favourite, or a Home or Work set. */
    private data class UndoInfo(
        val deleted: String? = null,
        val special: FavouriteSpecial? = null,
        val specialName: String? = null,
    )

    /** One undo the screen can still ask for. */
    private data class Receipt(
        val token: String,
        val undo: UndoInfo,
    )
}
