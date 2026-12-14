package nl.r1a.grassmaps.plugins.favourites.ui

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import nl.r1a.grassmaps.plugin.api.contract.Plugin
import nl.r1a.grassmaps.plugin.api.contract.PluginContext
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.host.StreamDescriptor
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState

/**
 * The first-party favourites lists plugin (T-0213).
 *
 * It owns the lists state and the action commands, the two browsing controls of
 * T-0214, and it publishes the state as one stream so the shell and the control
 * channel bind the same id. Every mutation goes through the host's [nl.r1a.grassmaps.plugin.api.host.FavouritesListsAccess],
 * which writes the merged favourites library; the plugin never parses GPX and
 * keeps no second store.
 *
 * The state also follows the host's revision, so a favourites command, an import
 * or a restore that writes the library reaches the open screen.
 *
 * Undo is scoped per action, like the favourites delete receipt, and is not the
 * global T-0304 history. The plugin depends only on `:plugin-api`; `ui-shell`
 * draws the sheet.
 */
class FavouritesUiPlugin(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : Plugin {
    private var scope: CoroutineScope? = null

    override suspend fun activate(context: PluginContext): Outcome<Unit> {
        val pluginScope = CoroutineScope(SupervisorJob() + dispatcher)
        scope?.cancel()
        scope = pluginScope

        val session = FavouritesUiSession(context.services.favouritesLists)

        // A missing library is a typed failure on every action, not a reason to
        // fail activation: the map screen keeps the stream subscribed either way.
        session.load()
        session.refreshOnWrite(pluginScope)

        context.addCommand(CreateFavouriteListCommand(session))
        context.addCommand(MoveFavouritePointCommand(session))
        context.addCommand(RecolourFavouriteListCommand(session))
        context.addCommand(SetHomeFavouriteCommand(session))
        context.addCommand(SetWorkFavouriteCommand(session))
        context.addCommand(DeleteFavouritePointCommand(session))
        context.addCommand(UndoFavouriteListCommand(session))
        context.addCommand(SearchFavouritesCommand(session))
        context.addCommand(SortFavouritesCommand(session))
        context.addStream(
            StreamDescriptor(
                id = FavouritesUiContract.listsStream,
                serializer = FavouriteListsState.serializer(),
                flow = session.state,
            ),
        )
        return Outcome.Success(Unit)
    }

    override fun deactivate() {
        scope?.cancel()
        scope = null
    }
}
