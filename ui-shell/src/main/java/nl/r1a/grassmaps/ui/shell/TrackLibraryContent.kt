package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.layout.size
import nl.r1a.grassmaps.plugin.api.model.RichText
import nl.r1a.grassmaps.plugin.api.model.RichTextStyle
import nl.r1a.grassmaps.plugin.api.model.TrackKind
import nl.r1a.grassmaps.plugin.api.model.TrackLibraryAction
import nl.r1a.grassmaps.plugin.api.model.TrackLibraryRow
import nl.r1a.grassmaps.plugin.api.model.TrackLibraryState
import nl.r1a.grassmaps.plugin.api.model.TrackSort
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One folder tile: the id the filter uses, its name and its derived summary. */
data class TrackFolderRow(
    val id: String?,
    val name: String,
    val summary: String,
    val selected: Boolean,
)

/** One list row with every value already formatted and safe to draw. */
data class TrackLibraryRowContent(
    val id: String,
    val name: String,
    val meta: String,
    val listId: String?,
    val listName: String?,
    val description: RichText?,
    val colour: Long?,
    val hidden: Boolean = false,
    val hiddenNotice: String? = null,
    val linkActions: List<TrackLinkAction> = emptyList(),
)

/**
 * One link a screen reader can activate from a row: [label] names the text the
 * run draws, and [href] is the sanitised address the tap would open.
 */
data class TrackLinkAction(
    val label: String,
    val href: String,
)

/** One sort choice the screen offers, with its resolved label. */
data class TrackSortRow(
    val sort: TrackSort,
    val label: String,
    val selected: Boolean,
)

/**
 * The actions of the library's bottom bar (round 8 `x-tracks`) in their fixed
 * order. The canon's map action is not offered: the library has no command
 * that shows a folder on the map.
 */
enum class TrackBarAction {
    SEARCH,
    SORT,
    IMPORT,
    ADD,
}

data class TrackBarActionRow(
    val action: TrackBarAction,
    val label: String,
)

/**
 * The whole library screen's text, ready to draw. [sortSummary] names the
 * order in use for the read-only line above the rows; [barActions] are the
 * bottom bar's controls, which hold search, sort, import and new folder.
 */
data class TrackLibraryContent(
    val title: String,
    val subtitle: String,
    val close: String,
    val undo: String,
    val undoMessage: String?,
    val allTracks: String,
    val newFolder: String,
    val renameFolder: String,
    val sort: String,
    val sorts: List<TrackSortRow>,
    val sortSummary: String,
    val barActions: List<TrackBarActionRow>,
    val search: String,
    val searchHint: String,
    val listTitle: String,
    val listSummary: String,
    val empty: String?,
    val noMatches: String?,
    val folders: List<TrackFolderRow>,
    val rows: List<TrackLibraryRowContent>,
)

/**
 * One action in the selected-track bar: Move, Rename, Share, Save or Delete, in
 * that fixed order. Save hands the selected track to the system document picker
 * (T-0410); the close control leaves the selection (T-0414).
 */
enum class TrackSelectionActionKind {
    MOVE,
    RENAME,
    SHARE,
    SAVE,
    DELETE,
}

data class TrackSelectionAction(
    val kind: TrackSelectionActionKind,
    val label: String,
)

/** The bottom bar of one selected track, with every label resolved. */
data class TrackSelectionBarContent(
    val title: String,
    val close: String,
    val actions: List<TrackSelectionAction>,
)

/** The confirmation that shows a description link's full address before opening it. */
data class TrackLinkPromptContent(
    val title: String,
    val address: String,
    val open: String,
    val cancel: String,
)

/** One folder choice in the edit sheet. [id] is null for "no folder". */
data class TrackFolderChoice(
    val id: String?,
    val name: String,
    val selected: Boolean,
)

/** The edit sheet of one track, with every label resolved. */
data class TrackEditContent(
    val title: String,
    val nameLabel: String,
    val name: String,
    val folderLabel: String,
    val folders: List<TrackFolderChoice>,
    val newFolder: String,
    val descriptionLabel: String,
    val description: String,
    val descriptionNote: String,
    val visibilityLabel: String,
    val visibilityNote: String,
    val showOnMap: Boolean,
    val cancel: String,
    val save: String,
)

/** The new-folder and rename-folder sheet, with every label resolved. */
data class TrackFolderSheetContent(
    val title: String,
    val nameLabel: String,
    val name: String,
    val cancel: String,
    val save: String,
)

/**
 * The library screen's text (T-0414), resolved once for the active language.
 *
 * The plugin publishes the filtered, sorted and rendered rows; this resolver
 * only formats their numbers and dates and turns labels into the active
 * language. The description is already sanitised plain text, so the screen
 * never draws markup.
 */
fun trackLibraryContent(
    state: TrackLibraryState,
    strings: Strings,
    locale: Locale = Locale.getDefault(),
): TrackLibraryContent {
    val browse = state.browse
    val selected = state.folders.firstOrNull { folder -> folder.id == browse.selectedListId }
    val allDistance = state.tracks.sumOf { track -> track.distanceMeters }
    val listTrackCount = state.tracks.count { track -> selected == null || track.listId == selected.id }
    val listTitle = selected?.name ?: strings.resolve(TRACK_LIBRARY_ALL_TRACKS_KEY)
    val listSummary =
        strings.resolveQuantity(
            TRACK_LIBRARY_LIST_SUMMARY_KEY,
            listTrackCount,
            listOf(
                listTrackCount.toString(),
                UnitText.distance(allDistanceFor(state, selected?.id), UnitSystem.Metric, strings, locale),
                ascentValue(allAscentFor(state, selected?.id), strings),
            ),
        )
    val folderCount = state.folders.size
    val foldersPhrase = strings.resolveQuantity(TRACK_LIBRARY_FOLDERS_KEY, folderCount, listOf(folderCount.toString()))
    val searchHint = strings.resolveQuantity(TRACK_LIBRARY_SEARCH_HINT_KEY, state.tracks.size, listOf(state.tracks.size.toString()))
    return TrackLibraryContent(
        title = strings.resolve(TRACK_LIBRARY_TITLE_KEY),
        subtitle =
            strings.resolveQuantity(
                if (folderCount == 0) TRACK_LIBRARY_SUBTITLE_NO_FOLDER_KEY else TRACK_LIBRARY_SUBTITLE_KEY,
                state.tracks.size,
                listOfNotNull(state.tracks.size.toString(), foldersPhrase.takeIf { folderCount > 0 }),
            ),
        close = strings.resolve(TRACK_LIBRARY_CLOSE_KEY),
        undo = strings.resolve(TRACK_LIBRARY_UNDO_KEY),
        undoMessage = if (state.undoAvailable) undoMessage(state.lastAction, strings) else null,
        allTracks = strings.resolve(TRACK_LIBRARY_ALL_TRACKS_KEY),
        newFolder = strings.resolve(TRACK_LIBRARY_NEW_FOLDER_KEY),
        renameFolder = strings.resolve(TRACK_LIBRARY_RENAME_FOLDER_KEY),
        sort = strings.resolve(TRACK_LIBRARY_SORT_KEY),
        sorts =
            TrackSort.entries.map { sort ->
                TrackSortRow(
                    sort = sort,
                    label = strings.resolve(trackSortKey(sort)),
                    selected = sort == browse.sort,
                )
            },
        sortSummary = strings.resolve(trackSortKey(browse.sort)),
        barActions =
            listOf(
                TrackBarActionRow(TrackBarAction.SEARCH, searchHint),
                TrackBarActionRow(TrackBarAction.SORT, strings.resolve(TRACK_LIBRARY_SORT_KEY)),
                TrackBarActionRow(TrackBarAction.IMPORT, strings.resolve(TRACK_LIBRARY_IMPORT_KEY)),
                TrackBarActionRow(TrackBarAction.ADD, strings.resolve(TRACK_LIBRARY_NEW_FOLDER_KEY)),
            ),
        search = strings.resolve(TRACK_LIBRARY_SEARCH_KEY),
        searchHint = searchHint,
        listTitle = listTitle,
        listSummary = listSummary,
        empty = if (state.tracks.isEmpty()) strings.resolve(TRACK_LIBRARY_EMPTY_KEY) else null,
        noMatches = if (browse.rows.isEmpty() && state.tracks.isNotEmpty()) strings.resolve(TRACK_LIBRARY_NO_MATCHES_KEY) else null,
        folders =
            listOf(
                TrackFolderRow(
                    id = null,
                    name = strings.resolve(TRACK_LIBRARY_ALL_TRACKS_KEY),
                    summary =
                        strings.resolveQuantity(
                            TRACK_LIBRARY_FOLDER_SUMMARY_KEY,
                            state.tracks.size,
                            listOf(state.tracks.size.toString(), UnitText.distance(allDistance, UnitSystem.Metric, strings, locale)),
                        ),
                    selected = browse.selectedListId == null,
                ),
            ) +
                state.folders.map { folder ->
                    TrackFolderRow(
                        id = folder.id,
                        name = folder.name,
                        summary =
                            strings.resolveQuantity(
                                TRACK_LIBRARY_FOLDER_SUMMARY_KEY,
                                folder.trackCount,
                                listOf(
                                    folder.trackCount.toString(),
                                    UnitText.distance(folder.distanceMeters, UnitSystem.Metric, strings, locale),
                                ),
                            ),
                        selected = folder.id == browse.selectedListId,
                    )
                },
        rows = browse.rows.map { row -> trackRowContent(row, strings, locale) },
    )
}

/**
 * The row a sheet may act on. A selected id that the current browse view no
 * longer contains has no row, so the caller closes the sheet instead of
 * binding it to a different track (T-0414).
 */
internal fun selectedLibraryRow(
    rows: List<TrackLibraryRowContent>,
    selectedId: String?,
): TrackLibraryRowContent? = rows.firstOrNull { row -> row.id == selectedId }

/**
 * The bottom bar of the selected track. The five actions keep the design's
 * fixed order with the destructive one last, and the close control is the only
 * way back to the browsing view (T-0414, T-0410).
 */
fun trackSelectionBarContent(strings: Strings): TrackSelectionBarContent =
    TrackSelectionBarContent(
        title = strings.resolve(TRACK_LIBRARY_SELECTION_TITLE_KEY, listOf(SINGLE_SELECTION.toString())),
        close = strings.resolve(TRACK_LIBRARY_LEAVE_SELECTION_KEY),
        actions =
            listOf(
                TrackSelectionAction(TrackSelectionActionKind.MOVE, strings.resolve(TRACK_LIBRARY_ACTION_MOVE_KEY)),
                TrackSelectionAction(TrackSelectionActionKind.RENAME, strings.resolve(TRACK_LIBRARY_ACTION_RENAME_KEY)),
                TrackSelectionAction(TrackSelectionActionKind.SHARE, strings.resolve(TRACK_LIBRARY_ACTION_SHARE_KEY)),
                TrackSelectionAction(TrackSelectionActionKind.SAVE, strings.resolve(TRACK_LIBRARY_ACTION_SAVE_KEY)),
                TrackSelectionAction(TrackSelectionActionKind.DELETE, strings.resolve(TRACK_LIBRARY_ACTION_DELETE_KEY)),
            ),
    )

/** The link confirmation: the full address is shown before the host opens it. */
fun trackLinkPromptContent(
    address: String,
    strings: Strings,
): TrackLinkPromptContent =
    TrackLinkPromptContent(
        title = strings.resolve(TRACK_LIBRARY_LINK_TITLE_KEY),
        address = address,
        open = strings.resolve(TRACK_LIBRARY_LINK_OPEN_KEY),
        cancel = strings.resolve(TRACK_LIBRARY_CANCEL_KEY),
    )

/** The edit sheet of one row, with its current folder selected. */
fun trackEditContent(
    row: TrackLibraryRowContent,
    state: TrackLibraryState,
    strings: Strings,
): TrackEditContent =
    TrackEditContent(
        title = strings.resolve(TRACK_LIBRARY_EDIT_TITLE_KEY),
        nameLabel = strings.resolve(TRACK_LIBRARY_NAME_KEY),
        name = row.name,
        folderLabel = strings.resolve(TRACK_LIBRARY_FOLDER_KEY),
        folders =
            listOf(
                TrackFolderChoice(
                    id = null,
                    name = strings.resolve(TRACK_LIBRARY_NO_FOLDER_KEY),
                    selected = row.listId == null,
                ),
            ) +
                state.folders.map { folder ->
                    TrackFolderChoice(
                        id = folder.id,
                        name = folder.name,
                        selected = folder.id == row.listId,
                    )
                },
        newFolder = strings.resolve(TRACK_LIBRARY_NEW_FOLDER_KEY),
        descriptionLabel = strings.resolve(TRACK_LIBRARY_DESCRIPTION_KEY),
        description = state.tracks.firstOrNull { track -> track.id == row.id }?.description ?: row.description?.text.orEmpty(),
        descriptionNote = strings.resolve(TRACK_LIBRARY_DESCRIPTION_NOTE_KEY),
        visibilityLabel = strings.resolve(TRACK_LIBRARY_SHOW_ON_MAP_KEY),
        visibilityNote = strings.resolve(TRACK_LIBRARY_SHOW_ON_MAP_NOTE_KEY),
        showOnMap = !row.hidden,
        cancel = strings.resolve(TRACK_LIBRARY_CANCEL_KEY),
        save = strings.resolve(TRACK_LIBRARY_SAVE_KEY),
    )

/** The new-folder or rename-folder sheet. */
fun trackFolderSheetContent(
    title: String,
    currentName: String,
    strings: Strings,
): TrackFolderSheetContent =
    TrackFolderSheetContent(
        title = title,
        nameLabel = strings.resolve(TRACK_LIBRARY_FOLDER_NAME_KEY),
        name = currentName,
        cancel = strings.resolve(TRACK_LIBRARY_CANCEL_KEY),
        save = strings.resolve(TRACK_LIBRARY_SAVE_KEY),
    )

internal fun trackSortKey(sort: TrackSort): String =
    when (sort) {
        TrackSort.NEWEST -> TRACK_LIBRARY_SORT_NEWEST_KEY
        TrackSort.NEAREST -> TRACK_LIBRARY_SORT_NEAREST_KEY
        TrackSort.NAME -> TRACK_LIBRARY_SORT_NAME_KEY
        TrackSort.DISTANCE -> TRACK_LIBRARY_SORT_DISTANCE_KEY
    }

private fun trackRowContent(
    row: TrackLibraryRow,
    strings: Strings,
    locale: Locale,
): TrackLibraryRowContent {
    val parts = mutableListOf<String>()
    // A saved route says so, because the library otherwise shows one kind of
    // thing: a line. A travelled or imported track needs no label - it is the
    // default - and the row stays quiet (T-0411).
    if (row.kind == TrackKind.Route) {
        parts += strings.resolve(TRACK_LIBRARY_KIND_ROUTE_KEY)
    }
    if (row.distanceMeters > 0.0) {
        parts += UnitText.distance(row.distanceMeters, UnitSystem.Metric, strings, locale)
    }
    if (row.ascentMeters > 0.0) {
        parts += ascentText(row.ascentMeters, strings)
    }
    row.durationMillis?.let { millis -> parts += durationText(millis / MILLIS_PER_SECOND, strings) }
    if (row.savedAtMillis > 0L) {
        parts += dateText(row.savedAtMillis, locale)
    }
    return TrackLibraryRowContent(
        id = row.id,
        name = row.name?.takeIf { it.isNotBlank() } ?: strings.resolve(TRACK_LIBRARY_UNTITLED_KEY),
        meta = parts.joinToString(META_SEPARATOR),
        listId = row.listId,
        listName = row.listName,
        description = row.description,
        colour = row.colour?.let(::favouriteColour),
        hidden = row.hidden,
        hiddenNotice = if (row.hidden) strings.resolve(TRACK_CARD_HIDDEN_KEY) else null,
        linkActions = descriptionLinkActions(row.description, strings),
    )
}

/**
 * The actions a row offers for the links in its description. TalkBack cannot
 * reach a run inside a drawn text, so each link becomes one labelled action on
 * the row node; the label names the run's visible text, because the address
 * alone would read as a URL and a blank run would read as nothing.
 */
internal fun descriptionLinkActions(
    description: RichText?,
    strings: Strings,
): List<TrackLinkAction> {
    if (description == null) return emptyList()
    return description.spans.mapNotNull { span ->
        if (span.style != RichTextStyle.LINK) return@mapNotNull null
        val href = span.href ?: return@mapNotNull null
        val run =
            description.text
                .substring(span.start, span.end)
                .trim()
                .ifEmpty { href }
        TrackLinkAction(label = strings.resolve(TRACK_LIBRARY_LINK_ACTION_KEY, listOf(run)), href = href)
    }
}

private fun undoMessage(
    action: TrackLibraryAction,
    strings: Strings,
): String? =
    when (action) {
        TrackLibraryAction.NONE -> null
        TrackLibraryAction.FOLDER_CREATED -> strings.resolve(TRACK_LIBRARY_UNDO_CREATED_FOLDER_KEY)
        TrackLibraryAction.FOLDER_RENAMED -> strings.resolve(TRACK_LIBRARY_UNDO_RENAMED_FOLDER_KEY)
        TrackLibraryAction.TRACK_EDITED -> strings.resolve(TRACK_LIBRARY_UNDO_EDITED_TRACK_KEY)
        TrackLibraryAction.TRACK_MOVED -> strings.resolve(TRACK_LIBRARY_UNDO_MOVED_TRACK_KEY)
        TrackLibraryAction.TRACK_DELETED -> strings.resolve(TRACK_LIBRARY_UNDO_DELETED_TRACK_KEY)
    }

private fun allDistanceFor(
    state: TrackLibraryState,
    listId: String?,
): Double = state.tracks.filter { track -> listId == null || track.listId == listId }.sumOf { track -> track.distanceMeters }

private fun allAscentFor(
    state: TrackLibraryState,
    listId: String?,
): Double = state.tracks.filter { track -> listId == null || track.listId == listId }.sumOf { track -> track.ascentMeters }

internal fun ascentText(
    meters: Double,
    strings: Strings,
): String = ASCENT_PREFIX + ascentValue(meters, strings)

private fun ascentValue(
    meters: Double,
    strings: Strings,
): String = UnitText.elevation(meters, UnitSystem.Metric, strings)

private fun dateText(
    millis: Long,
    locale: Locale,
): String = DateTimeFormatter.ofPattern(DATE_PATTERN, locale).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

internal const val TRACK_LIBRARY_TITLE_KEY = "track_library_title"
internal const val TRACK_LIBRARY_CLOSE_KEY = "track_library_close"
internal const val TRACK_LIBRARY_SUBTITLE_KEY = "track_library_subtitle"
internal const val TRACK_LIBRARY_SUBTITLE_NO_FOLDER_KEY = "track_library_subtitle_no_folder"
internal const val TRACK_LIBRARY_FOLDERS_KEY = "track_library_folders"
internal const val TRACK_LIBRARY_ALL_TRACKS_KEY = "track_library_all_tracks"
internal const val TRACK_LIBRARY_NEW_FOLDER_KEY = "track_library_new_folder"
internal const val TRACK_LIBRARY_RENAME_FOLDER_KEY = "track_library_rename_folder"
internal const val TRACK_LIBRARY_FOLDER_SUMMARY_KEY = "track_library_folder_summary"
internal const val TRACK_LIBRARY_LIST_SUMMARY_KEY = "track_library_list_summary"
internal const val TRACK_LIBRARY_SEARCH_KEY = "track_library_search"
internal const val TRACK_LIBRARY_SEARCH_HINT_KEY = "track_library_search_hint"
internal const val TRACK_LIBRARY_SORT_KEY = "track_library_sort"
internal const val TRACK_LIBRARY_SORT_NEWEST_KEY = "track_library_sort_newest"
internal const val TRACK_LIBRARY_SORT_NEAREST_KEY = "track_library_sort_nearest"
internal const val TRACK_LIBRARY_SORT_NAME_KEY = "track_library_sort_name"
internal const val TRACK_LIBRARY_SORT_DISTANCE_KEY = "track_library_sort_distance"
internal const val TRACK_LIBRARY_TRACK_ACTIONS_KEY = "track_library_track_actions"
internal const val TRACK_LIBRARY_IMPORT_KEY = "track_library_import"
internal const val TRACK_LIBRARY_EMPTY_KEY = "track_library_empty"
internal const val TRACK_LIBRARY_NO_MATCHES_KEY = "track_library_no_matches"
internal const val TRACK_LIBRARY_UNTITLED_KEY = "track_analysis_untitled"
internal const val TRACK_LIBRARY_UNDO_KEY = "track_library_undo"
internal const val TRACK_LIBRARY_UNDO_CREATED_FOLDER_KEY = "track_library_undo_created_folder"
internal const val TRACK_LIBRARY_UNDO_RENAMED_FOLDER_KEY = "track_library_undo_renamed_folder"
internal const val TRACK_LIBRARY_UNDO_EDITED_TRACK_KEY = "track_library_undo_edited_track"
internal const val TRACK_LIBRARY_UNDO_MOVED_TRACK_KEY = "track_library_undo_moved_track"
internal const val TRACK_LIBRARY_UNDO_DELETED_TRACK_KEY = "track_library_undo_deleted_track"
internal const val TRACK_LIBRARY_ACTION_MOVE_KEY = "track_library_action_move"
internal const val TRACK_LIBRARY_ACTION_RENAME_KEY = "track_library_action_rename"
internal const val TRACK_LIBRARY_ACTION_SHARE_KEY = "track_library_action_share"
internal const val TRACK_LIBRARY_ACTION_SAVE_KEY = "track_library_action_save"
internal const val TRACK_LIBRARY_ACTION_DELETE_KEY = "track_library_action_delete"
internal const val TRACK_LIBRARY_SELECTION_TITLE_KEY = "track_library_selection_title"
internal const val TRACK_LIBRARY_LEAVE_SELECTION_KEY = "track_library_leave_selection"
internal const val TRACK_LIBRARY_LINK_TITLE_KEY = "track_library_link_title"
internal const val TRACK_LIBRARY_LINK_OPEN_KEY = "track_library_link_open"
internal const val TRACK_LIBRARY_LINK_ACTION_KEY = "track_library_link_action"
internal const val TRACK_LIBRARY_NO_FOLDER_KEY = "track_library_no_folder"
internal const val TRACK_LIBRARY_KIND_ROUTE_KEY = "track_library_kind_route"
internal const val TRACK_LIBRARY_EDIT_TITLE_KEY = "track_library_edit_title"
internal const val TRACK_LIBRARY_NAME_KEY = "track_library_name"
internal const val TRACK_LIBRARY_FOLDER_KEY = "track_library_folder"
internal const val TRACK_LIBRARY_DESCRIPTION_KEY = "track_library_description"
internal const val TRACK_LIBRARY_DESCRIPTION_NOTE_KEY = "track_library_description_note"
internal const val TRACK_LIBRARY_SHOW_ON_MAP_KEY = "track_library_show_on_map"
internal const val TRACK_LIBRARY_SHOW_ON_MAP_NOTE_KEY = "track_library_show_on_map_note"
internal const val TRACK_LIBRARY_CANCEL_KEY = "track_library_cancel"
internal const val TRACK_LIBRARY_SAVE_KEY = "track_library_save"
internal const val TRACK_LIBRARY_FOLDER_NAME_KEY = "track_library_folder_name"
internal const val TRACK_LIBRARY_CREATE_FOLDER_TITLE_KEY = "track_library_create_folder_title"
internal const val TRACK_LIBRARY_RENAME_FOLDER_TITLE_KEY = "track_library_rename_folder_title"

private const val META_SEPARATOR = " · "
private const val ASCENT_PREFIX = "↑"
private const val DATE_PATTERN = "d MMM"
private const val MILLIS_PER_SECOND = 1_000.0
private const val SINGLE_SELECTION = 1
