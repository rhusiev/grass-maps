package nl.r1a.grassmaps.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import nl.r1a.grassmaps.plugin.api.error.AppError
import nl.r1a.grassmaps.plugin.api.model.FavouriteListsState
import nl.r1a.grassmaps.plugin.api.model.FavouriteSort
import nl.r1a.grassmaps.plugin.api.model.FavouriteSpecial
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import nl.r1a.grassmaps.plugin.ui.api.ListScreenHeader
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.listScreenBackground
import java.util.Locale

/**
 * The Saved screen (T-0213, round 8 `x-saved`, round 9 `k-saved`). The plugin
 * owns the state and the actions; this shell draws rows and sends taps back. It
 * never reads a file or a GPX.
 *
 * Read at the top, press at the bottom: the header, the sort line and the
 * groups are read; search, Show on map, sort and + sit in the bottom bar. The
 * controls attached to one row stay on it: the eye hides a group, the colour
 * disc recolours a list, and a tapped place shows its own actions - Show on
 * map, Rename, Home, Work, a move to each other list and Delete. Creating a list is the + panel
 * (round 8 `x-saved-add`).
 *
 * T-0214's search and four-way sort ask the plugin for a new derived view; this
 * shell draws the rows it is given, so matching and ordering stay in one place.
 *
 * [hiddenGroups] is read from the persisted layer settings on every open, and
 * [onToggleGroupShown] writes an eye tap back through the same store. Neither
 * this host nor the Saved section keeps a second visibility state.
 *
 * The screen fills the window with a back chevron and opens the panels over
 * a scrim.
 *
 * [onShowOnMap] receives the saved place to present over the map, from a tap on
 * its row and from Show on map, and [onToggleGroupShown] writes an eye tap to the persisted store. Neither has a
 * default: the app supplies both actions, so an unwired screen cannot compile.
 * [onShowAllOnMap] receives the points of every listed place that the map draws, when the bar's
 * Map button is pressed with no place selected. The rows show their distance from [origin],
 * and none without a fix.
 * [onOpenTracks] opens the track library from the Tracks segment; without it
 * the segment shows where saved tracks are.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun FavouritesListsHost(
    state: FavouriteListsState,
    strings: Strings,
    hiddenGroups: Set<String>,
    onCreateList: (name: String, color: String) -> Unit,
    onMovePoint: (pointId: String, list: String) -> Unit,
    onRecolourList: (list: String, color: String) -> Unit,
    onSetSpecial: (pointId: String, special: FavouriteSpecial) -> Unit,
    onRenamePoint: (pointId: String, name: String, onResult: (AppError?) -> Unit) -> Unit,
    onDeletePoint: (pointId: String) -> Unit,
    onUndo: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSortChange: (FavouriteSort) -> Unit,
    onClose: () -> Unit,
    onToggleGroupShown: (String, Boolean) -> Unit,
    onShowOnMap: (SavedPlaceRow) -> Unit,
    onShowAllOnMap: (List<GeoPoint>) -> Unit,
    origin: GeoPoint?,
    units: UnitSystem,
    onOpenTracks: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val actions =
        SavedHostActions(
            onCreateList = onCreateList,
            onMovePoint = onMovePoint,
            onRecolourList = onRecolourList,
            onSetSpecial = onSetSpecial,
            onRenamePoint = onRenamePoint,
            onDeletePoint = onDeletePoint,
            onUndo = onUndo,
            onQueryChange = onQueryChange,
            onSortChange = onSortChange,
            onClose = onClose,
            onToggleGroupShown = onToggleGroupShown,
            onShowOnMap = onShowOnMap,
            onShowAllOnMap = onShowAllOnMap,
            distanceText = { point ->
                origin?.let { from -> UnitText.distance(greatCircleMeters(from, point), units, strings, Locale.getDefault()) }
            },
            onOpenTracks = onOpenTracks,
        )
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(listScreenBackground(LocalShellColors.current))
                .pointerInput(Unit) { detectTapGestures(onTap = {}) },
        contentAlignment = Alignment.TopCenter,
    ) {
        FavouritesListsBody(
            state = state,
            strings = strings,
            hiddenGroups = hiddenGroups,
            actions = actions,
            modifier = Modifier.widthIn(max = SCREEN_MAX_WIDTH_DP.dp).fillMaxSize(),
        )
    }
}

/** The commands the Saved screen sends back to the host. */
internal class SavedHostActions(
    val onCreateList: (name: String, color: String) -> Unit,
    val onMovePoint: (pointId: String, list: String) -> Unit,
    val onRecolourList: (list: String, color: String) -> Unit,
    val onSetSpecial: (pointId: String, special: FavouriteSpecial) -> Unit,
    val onRenamePoint: (pointId: String, name: String, onResult: (AppError?) -> Unit) -> Unit,
    val onDeletePoint: (pointId: String) -> Unit,
    val onUndo: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onSortChange: (FavouriteSort) -> Unit,
    val onClose: () -> Unit,
    val onToggleGroupShown: (String, Boolean) -> Unit,
    val onShowOnMap: (SavedPlaceRow) -> Unit,
    val onShowAllOnMap: (List<GeoPoint>) -> Unit,
    val distanceText: (GeoPoint) -> String?,
    val onOpenTracks: (() -> Unit)?,
)

/** Why the rename panel stays open with a message. */
private enum class RenameProblem {
    BLANK,
    DUPLICATE,
}

/** The panel the bottom bar opened, if any. */
private enum class SavedPanel {
    NONE,
    NEW_GROUP,
    RENAME,
    SORT,
}

/**
 * The Saved screen without its window chrome. The reading area scrolls between
 * the header and the fixed bottom controls.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun FavouritesListsBody(
    state: FavouriteListsState,
    strings: Strings,
    hiddenGroups: Set<String>,
    actions: SavedHostActions,
    modifier: Modifier = Modifier,
) {
    val lists = favouritesListsContent(state, strings)
    val browse = favouritesBrowseContent(state, strings)
    val text = savedSheetText(strings)
    var selectedPoint by remember { mutableStateOf<String?>(null) }
    var renamePointId by remember { mutableStateOf<String?>(null) }
    var renameName by remember { mutableStateOf("") }
    var renameError by remember { mutableStateOf<RenameProblem?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    var newName by remember { mutableStateOf("") }
    var newColor by remember { mutableStateOf(PRESET_COLOURS.first()) }
    // Saveable so a recreation (a system font size change) restores the typed
    // filter; the host keeps the plugin's query across it to match.
    var query by rememberSaveable { mutableStateOf(state.browse.query) }
    var segment by remember { mutableStateOf(SavedSegment.PLACES) }
    var panel by remember { mutableStateOf(SavedPanel.NONE) }
    val commands = SAVED_COMMANDS
    val savedContent = savedScreenContent(state, strings, commands, hiddenGroups, segment)
    val selectedPlace = selectedPoint?.let { savedPlaceRow(state, it, strings) }?.takeIf { it.position != null }
    val shownPoints = savedContent.pointsOnMap()
    val toggleActions = { place: SavedPlaceRow -> selectedPoint = if (selectedPoint == place.id) null else place.id }
    val showOnMap = { place: SavedPlaceRow ->
        actions.onShowOnMap(place)
        // The screen hides the map, so the place is only seen once it closes.
        actions.onClose()
    }
    val rowActions =
        SavedRowActions(
            selectedPlace = selectedPoint,
            // A place without a point has nothing to show on the map.
            onOpenPlace = { place -> if (place.position != null) showOnMap(place) else toggleActions(place) },
            onToggleActions = toggleActions,
            distance = { place -> place.position?.let(actions.distanceText) },
            actionsLabel = { place -> savedPlaceActionsLabel(place.name, strings) },
            onRecolour = actions.onRecolourList,
            placeActions = { place ->
                PlaceActions(
                    text = text,
                    place = place,
                    moveTargets = savedMoveTargets(state, place.id, strings),
                    onShowOnMap = { showOnMap(place) },
                    onRename = {
                        renamePointId = place.id
                        renameName = place.name
                        renameError = null
                        panel = SavedPanel.RENAME
                    },
                    onSetHome = { actions.onSetSpecial(place.id, FavouriteSpecial.HOME) },
                    onSetWork = { actions.onSetSpecial(place.id, FavouriteSpecial.WORK) },
                    onMove = { list ->
                        selectedPoint = null
                        actions.onMovePoint(place.id, list)
                    },
                    onDelete = {
                        selectedPoint = null
                        actions.onDeletePoint(place.id)
                    },
                )
            },
        )
    val section: @Composable (Modifier) -> Unit = { sectionModifier ->
        SavedScreenSection(
            content = savedContent,
            strings = strings,
            segment = segment,
            onToggleGroupShown = actions.onToggleGroupShown,
            rowActions = rowActions,
            modifier = sectionModifier,
        )
    }
    val panelContent: @Composable (Modifier) -> Unit = { panelModifier ->
        when (panel) {
            SavedPanel.NEW_GROUP -> {
                NewGroupPanel(
                    text = text,
                    name = newName,
                    colour = newColor,
                    onNameChange = { newName = it },
                    onColourChange = { newColor = it },
                    onCreate = {
                        val name = newName.trim()
                        if (name.isNotEmpty()) {
                            actions.onCreateList(name, newColor)
                            newName = ""
                            panel = SavedPanel.NONE
                        }
                    },
                    onCancel = { panel = SavedPanel.NONE },
                    modifier = panelModifier,
                )
            }

            SavedPanel.RENAME -> {
                val closeRename = {
                    panel = SavedPanel.NONE
                    renameError = null
                }
                RenamePlacePanel(
                    text = text,
                    name = renameName,
                    errorText =
                        when (renameError) {
                            RenameProblem.BLANK -> text.nameEmpty
                            RenameProblem.DUPLICATE -> text.nameDuplicate
                            null -> null
                        },
                    onNameChange = { changed ->
                        renameName = changed
                        // A blank field disables Save; name why in the same breath
                        // so the disabled state is never silent.
                        renameError = if (changed.isBlank()) RenameProblem.BLANK else null
                    },
                    onConfirm = {
                        val cleanName = renameName.trim()
                        val pointId = renamePointId
                        if (cleanName.isEmpty() || pointId == null) {
                            renameError = RenameProblem.BLANK
                        } else {
                            actions.onRenamePoint(pointId, cleanName) { error ->
                                when (error) {
                                    null -> {
                                        closeRename()
                                        // The rename derives a new id for the point, so the
                                        // old selection cannot follow it to the renamed row.
                                        selectedPoint = null
                                    }

                                    AppError.Duplicate -> {
                                        renameError = RenameProblem.DUPLICATE
                                        // The message sits under the keyboard; hide it so the
                                        // refusal is visible where the panel stays open.
                                        keyboard?.hide()
                                    }

                                    else -> {
                                        closeRename()
                                    }
                                }
                            }
                        }
                    },
                    modifier = panelModifier,
                )
            }

            SavedPanel.SORT -> {
                SortPanel(
                    sorts = browse.sorts,
                    onChoose = { sort ->
                        panel = SavedPanel.NONE
                        actions.onSortChange(sort)
                    },
                    modifier = panelModifier,
                )
            }

            SavedPanel.NONE -> {
                Unit
            }
        }
    }
    val bottom: @Composable (Modifier) -> Unit = { bottomModifier ->
        SavedBottomControls(
            content = savedContent,
            query = query,
            undo = lists.undo.takeIf { lists.undoAvailable },
            undoMessage = lists.undoMessage,
            canShowOnMap = selectedPlace != null || shownPoints.isNotEmpty(),
            onUndo = actions.onUndo,
            onChooseSegment = { chosen ->
                val openTracks = actions.onOpenTracks
                if (chosen == SavedSegment.TRACKS && openTracks != null) openTracks() else segment = chosen
            },
            onQueryChange = {
                query = it
                actions.onQueryChange(it)
            },
            onSort = { panel = SavedPanel.SORT },
            onAdd = { panel = SavedPanel.NEW_GROUP },
            onShowOnMap = {
                if (selectedPlace != null) {
                    showOnMap(selectedPlace)
                } else {
                    actions.onShowAllOnMap(shownPoints)
                    actions.onClose()
                }
            },
            modifier = bottomModifier,
        )
    }

    Box(modifier = modifier.statusBarsPadding().navigationBarsPadding().imePadding()) {
        Column(modifier = Modifier.fillMaxSize()) {
            ListScreenHeader(
                colors = LocalShellColors.current,
                title = savedContent.title,
                subtitle = savedContent.subtitle,
                backLabel = lists.close,
                onBack = actions.onClose,
            )
            section(
                Modifier
                    .weight(WEIGHT_ONE)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SCREEN_PADDING_DP.dp),
            )
            bottom(Modifier.padding(horizontal = BAR_MARGIN_DP.dp, vertical = PANEL_GAP_DP.dp))
        }
        if (panel != SavedPanel.NONE) {
            BackHandler { panel = SavedPanel.NONE }
            // The shared sheet owns the scrim, the rounded surface, the drag
            // handle, the close control, the focus request and the paneTitle.
            ShellBottomSheet(
                sheetTitle =
                    when (panel) {
                        SavedPanel.NEW_GROUP -> text.newGroup
                        SavedPanel.RENAME -> text.rename
                        SavedPanel.SORT -> text.sortTitle
                        SavedPanel.NONE -> ""
                    },
                onDismiss = {
                    panel = SavedPanel.NONE
                    renameError = null
                },
                closeLabel = text.cancel,
            ) {
                panelContent(Modifier)
            }
        }
    }
}

private const val SCREEN_MAX_WIDTH_DP = 560
private const val SCREEN_PADDING_DP = 16
private const val BAR_MARGIN_DP = 12
private const val PANEL_GAP_DP = 8
private const val WEIGHT_ONE = 1f

/** Colours the + panel and the colour row offer; a custom hex picker is backlog B-053. */
internal val PRESET_COLOURS: List<String> =
    listOf("#E53935", "#1E88E5", "#43A047", "#FB8C00", "#8E24AA", "#546E7A")
