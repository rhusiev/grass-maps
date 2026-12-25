package nl.r1a.grassmaps.plugins.downloads.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.CatalogPartKind
import nl.r1a.grassmaps.plugin.api.model.CatalogRegionKind
import nl.r1a.grassmaps.plugin.api.model.DownloadPartRow
import nl.r1a.grassmaps.plugin.api.model.DownloadProblemKind
import nl.r1a.grassmaps.plugin.api.model.DownloadRow
import nl.r1a.grassmaps.plugin.api.model.DownloadRowStatus
import nl.r1a.grassmaps.plugin.api.model.DownloadsState
import nl.r1a.grassmaps.plugin.api.model.FirstRunOffer
import nl.r1a.grassmaps.plugin.api.model.FirstRunOfferKind
import nl.r1a.grassmaps.plugin.api.model.MobileDataPolicy
import nl.r1a.grassmaps.plugin.ui.api.ListBarButton
import nl.r1a.grassmaps.plugin.ui.api.ListBottomBar
import nl.r1a.grassmaps.plugin.ui.api.ListIconButton
import nl.r1a.grassmaps.plugin.ui.api.ListScreenHeader
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.dashedOutline
import nl.r1a.grassmaps.plugin.ui.api.listScreenBackground

/**
 * The downloads screen (T-0504, canon round 7 `d-downloads`), drawn from the
 * published state.
 *
 * The screen reads no store and keeps no facts: [state] carries every row, its
 * parts, its sizes, its data date, its transfer and its typed problem, and the
 * callbacks go back to the plugin's commands. The shell hosts this content and
 * owns the route, the region sheet and whether the settings sheet is open.
 *
 * What is read stands at the top: the mini-map and the maps on this phone.
 * Search, "update all" and the settings stand in the bar at the bottom.
 *
 * [showSettings] opens the settings sheet, where the server and its token are
 * set. The token is a write-only field: the state says only whether one is
 * stored ([DownloadsState.tokenPresent]), and the entered value goes straight
 * to [onSaveServer]. [freeBytes] is the space left for maps, or null when the
 * shell cannot tell.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun DownloadsScreenContent(
    state: DownloadsState,
    preferUkrainian: Boolean,
    showSettings: Boolean,
    onClose: () -> Unit,
    onOpenRegion: (String) -> Unit,
    onCloseSheet: () -> Unit,
    onDownload: (String) -> Unit,
    onCancel: (String) -> Unit,
    onRemove: (String) -> Unit,
    onUpdateAll: () -> Unit,
    onSaveServer: (String, String) -> Unit,
    onToggleSettings: () -> Unit,
    modifier: Modifier = Modifier,
    freeBytes: Long? = null,
    onSetMobileData: (Boolean) -> Unit = {},
    onUseMobileDataNow: () -> Unit = {},
    onSetAutoUpdate: (Boolean) -> Unit = {},
    onSetDownloadsEnabled: (Boolean) -> Unit = {},
    onSearch: (String) -> Unit = {},
) {
    val colors = LocalShellColors.current
    val actions = RowActions(state, preferUkrainian, onOpenRegion, onDownload, onCancel)
    Box(modifier = modifier.background(listScreenBackground(colors))) {
        Column(
            modifier =
                Modifier
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .widthIn(max = MAX_WIDTH_DP.dp),
        ) {
            ListScreenHeader(
                colors = colors,
                title = stringResource(R.string.downloads_title),
                subtitle = headerSubtitle(state, freeBytes),
                backLabel = stringResource(R.string.downloads_close),
                onBack = onClose,
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = SCREEN_PADDING_DP.dp),
                verticalArrangement = Arrangement.spacedBy(GAP_DP.dp),
            ) {
                if (state.query.isNotBlank()) {
                    SearchResults(state, actions)
                } else {
                    if (!state.downloadsEnabled) {
                        DownloadsSwitchRow(checked = false, onCheckedChange = onSetDownloadsEnabled)
                    }
                    Notices(state, onUseMobileDataNow, onToggleSettings)
                    if (state.outlines.isNotEmpty()) {
                        RegionsMiniMapCard(state = state, onTapRegion = onOpenRegion)
                    }
                    RegionLists(state, actions)
                }
            }
            DownloadsActionBar(
                state = state,
                onSearch = onSearch,
                onUpdateAll = onUpdateAll,
                onToggleSettings = onToggleSettings,
            )
        }
        val selected = state.selected
        when {
            showSettings -> {
                DownloadSettingsSheet(
                    state = state,
                    onClose = onToggleSettings,
                    onSaveServer = onSaveServer,
                    onSetMobileData = onSetMobileData,
                    onSetAutoUpdate = onSetAutoUpdate,
                    onSetDownloadsEnabled = onSetDownloadsEnabled,
                )
            }

            selected != null -> {
                RegionSheet(
                    row = selected,
                    actions = actions,
                    onClose = onCloseSheet,
                    onRemove = onRemove,
                )
            }
        }
    }
}

/** What every region row needs besides the row itself. */
internal class RowActions(
    private val state: DownloadsState,
    val preferUkrainian: Boolean,
    val onOpen: (String) -> Unit,
    val onDownload: (String) -> Unit,
    val onCancel: (String) -> Unit,
) {
    /** A transfer can start only while the privacy switch lets the app reach the server. */
    val canDownload: Boolean get() = state.downloadsEnabled
}

/** The space left and how the maps stay current; the server's address lives in the settings. */
@Composable
private fun headerSubtitle(
    state: DownloadsState,
    freeBytes: Long?,
): String {
    val free = freeBytes?.let { stringResource(R.string.downloads_free_space, sizeText(it)) }
    val updates =
        when {
            !state.downloadsEnabled -> null
            !state.autoUpdate -> stringResource(R.string.downloads_updates_manual)
            state.mobileDataPolicy == MobileDataPolicy.WIFI_ONLY -> stringResource(R.string.downloads_updates_wifi)
            else -> stringResource(R.string.downloads_updates_any)
        }
    return listOfNotNull(free, updates).joinToString(" · ")
}

/** The one-line messages above the lists, each beside the action that resolves it. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun Notices(
    state: DownloadsState,
    onUseMobileDataNow: () -> Unit,
    onToggleSettings: () -> Unit,
) {
    CatalogStatus(state)
    if (state.downloadsEnabled && state.catalogProblem?.kind in TOKEN_PROBLEMS) {
        ActionButton(text = stringResource(R.string.downloads_token_settings), onClick = onToggleSettings, quiet = true)
    }
    if (state.waitingForWifi) {
        ActionButton(text = stringResource(R.string.downloads_use_mobile_data_now), onClick = onUseMobileDataNow, quiet = true)
    }
    if (state.appliesAtNextStart) {
        BodyText(stringResource(R.string.downloads_applies_at_next_start))
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchResults(
    state: DownloadsState,
    actions: RowActions,
) {
    if (state.searchResults.isNotEmpty()) {
        SectionLabel(stringResource(R.string.downloads_search_results))
        state.searchResults.forEach { row -> RegionRow(row, actions) }
    } else if (state.catalogLoaded) {
        BodyText(stringResource(R.string.downloads_search_empty))
    } else {
        // Without the list nobody knows whether the server has the region.
        CatalogStatus(state)
        if (!state.downloadsEnabled) {
            BodyText(stringResource(R.string.downloads_failed_switch_off))
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RegionLists(
    state: DownloadsState,
    actions: RowActions,
) {
    state.nearMe?.let { row -> NearMeCard(row, actions) }
    if (state.firstRun.isNotEmpty() && state.installedRows.isEmpty()) {
        SectionLabel(stringResource(R.string.downloads_first_run_title))
        state.firstRun.forEach { offer -> FirstRunRow(offer, actions) }
    }
    if (state.installedRows.isNotEmpty()) {
        SectionLabel(
            stringResource(R.string.downloads_section_count, stringResource(R.string.downloads_on_this_phone), state.installedRows.size),
        )
        state.installedRows.forEach { row -> RegionRow(row, actions) }
    }
    if (state.availableRows.isNotEmpty()) {
        SectionLabel(
            stringResource(R.string.downloads_section_count, stringResource(R.string.downloads_available), state.availableRows.size),
        )
        state.availableRows.forEach { row -> RegionRow(row, actions) }
    }
}

/** The bar at the bottom: the region search and the two screen-wide actions. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun DownloadsActionBar(
    state: DownloadsState,
    onSearch: (String) -> Unit,
    onUpdateAll: () -> Unit,
    onToggleSettings: () -> Unit,
) {
    // The text is the user's own, so it lives here and goes out on every change.
    var text by remember { mutableStateOf(state.query) }
    ListBottomBar(
        colors = LocalShellColors.current,
        placeholder = stringResource(R.string.downloads_search_hint),
        query = text,
        onQueryChange = {
            text = it
            onSearch(it)
        },
        buttons =
            listOf(
                ListBarButton(
                    icon = ShellIcons.Refresh,
                    label = stringResource(R.string.downloads_update_all),
                    enabled = state.downloadsEnabled,
                    onClick = onUpdateAll,
                ),
                ListBarButton(
                    icon = ShellIcons.Tune,
                    label = stringResource(R.string.downloads_settings_title),
                    onClick = onToggleSettings,
                ),
            ),
        modifier = Modifier.padding(horizontal = BAR_MARGIN_DP.dp, vertical = GAP_DP.dp),
    )
}

/** The oblast the phone is in, offered while it is not on the phone. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun NearMeCard(
    row: DownloadRow,
    actions: RowActions,
) {
    val colors = LocalShellColors.current
    Box(modifier = Modifier.fillMaxWidth().dashedOutline(colors, CARD_CORNER_DP.dp).padding(horizontal = GAP_DP.dp)) {
        ListRow(
            icon = ShellIcons.Locate,
            tint = colors.accent,
            title = regionTitle(row, actions.preferUkrainian),
            detail = stringResource(R.string.downloads_you_are_here) + " · " + sizeText(row.bytes),
            onClick = { actions.onOpen(row.region) },
            body = { RowState(row) },
            end = { RowEnd(row, actions) },
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun FirstRunRow(
    offer: FirstRunOffer,
    actions: RowActions,
) {
    val colors = LocalShellColors.current
    val name = offer.name(actions.preferUkrainian) ?: offer.region
    val title =
        when (offer.kind) {
            FirstRunOfferKind.WORLD -> stringResource(R.string.downloads_world_overview)
            FirstRunOfferKind.REGION -> name
            FirstRunOfferKind.ROUTING -> stringResource(R.string.downloads_routing_for, name)
            FirstRunOfferKind.ELEVATION_30M -> stringResource(R.string.downloads_elevation_30m_for, name)
        }
    val detail =
        when (offer.kind) {
            FirstRunOfferKind.WORLD -> stringResource(R.string.downloads_world_detail)
            FirstRunOfferKind.REGION -> stringResource(R.string.downloads_you_are_here)
            FirstRunOfferKind.ROUTING -> stringResource(R.string.downloads_routing_detail)
            FirstRunOfferKind.ELEVATION_30M -> stringResource(R.string.downloads_elevation_30m_detail)
        }
    val target = offer.downloadId ?: offer.region
    ListRow(
        icon = offerIcon(offer.kind),
        tint = colors.accent,
        title = title,
        detail = detail,
        body = {
            BodyText(sizeText(offer.bytes))
            offer.transfer?.let { transfer -> TransferLine(transfer) }
            // Labels only: the row keeps its one download or cancel action.
            PartPills(DownloadsScreen.partPills(offer))
        },
        end = {
            when {
                offer.transfer != null -> CancelButton { actions.onCancel(target) }

                offer.installed -> UpToDate(stringResource(R.string.downloads_on_this_phone))

                // The routing part comes inside the region's own package.
                offer.kind != FirstRunOfferKind.ROUTING -> DownloadButton(title, actions.canDownload) { actions.onDownload(target) }
            }
        },
    )
}

private fun offerIcon(kind: FirstRunOfferKind): ImageVector =
    when (kind) {
        FirstRunOfferKind.WORLD -> ShellIcons.Globe
        FirstRunOfferKind.REGION -> ShellIcons.Locate
        FirstRunOfferKind.ROUTING -> ShellIcons.Route
        FirstRunOfferKind.ELEVATION_30M -> ShellIcons.Altitude
    }

/** One region. The whole row opens its sheet; the control at its end does the one likely thing. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun RegionRow(
    row: DownloadRow,
    actions: RowActions,
) {
    ListRow(
        icon = rowIcon(row),
        tint = rowTint(row),
        title = regionTitle(row, actions.preferUkrainian),
        detail = sizeAndDate(row.installedBytes ?: row.bytes, row.dataDate),
        onClick = { actions.onOpen(row.region) },
        body = {
            RowState(row)
            if (row.isInstalled) {
                InstalledPartPills(row.parts)
            }
        },
        end = { RowEnd(row, actions) },
    )
}

/** The world package has one name everywhere, whatever the server's list calls it. */
@Composable
internal fun regionTitle(
    row: DownloadRow,
    preferUkrainian: Boolean,
): String =
    if (row.kind == CatalogRegionKind.WORLD) {
        stringResource(R.string.downloads_world_overview)
    } else {
        row.name(preferUkrainian) ?: row.region
    }

private fun rowIcon(row: DownloadRow): ImageVector =
    when {
        row.status == DownloadRowStatus.DOWNLOADING || row.status == DownloadRowStatus.UPDATE_AVAILABLE -> ShellIcons.Refresh
        row.status == DownloadRowStatus.FAILED -> ShellIcons.Warning
        row.kind == CatalogRegionKind.WORLD -> ShellIcons.Globe
        row.status == DownloadRowStatus.INSTALLED -> ShellIcons.Check
        else -> ShellIcons.Download
    }

@Composable
private fun rowTint(row: DownloadRow): Color {
    val colors = LocalShellColors.current
    return when (row.status) {
        DownloadRowStatus.INSTALLED -> colors.accent
        DownloadRowStatus.DOWNLOADING -> colors.profiles.walk
        DownloadRowStatus.UPDATE_AVAILABLE, DownloadRowStatus.FAILED -> colors.amberIcon
        DownloadRowStatus.AVAILABLE -> colors.muted
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RowState(row: DownloadRow) {
    row.transfer?.let { transfer -> TransferLine(transfer) }
    row.problem
        ?.takeIf { it.kind != DownloadProblemKind.SWITCH_OFF }
        ?.let { problem -> ProblemLine(problem) }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RowEnd(
    row: DownloadRow,
    actions: RowActions,
) {
    val download = { actions.onDownload(row.region) }
    when {
        row.transfer != null -> {
            CancelButton { actions.onCancel(row.region) }
        }

        // A pack the loaded list does not carry has nothing to compare with.
        !row.offered -> {
            Unit
        }

        else -> {
            when (row.status) {
                DownloadRowStatus.INSTALLED -> {
                    UpToDate(stringResource(R.string.downloads_up_to_date))
                }

                DownloadRowStatus.UPDATE_AVAILABLE -> {
                    ActionButton(
                        text = stringResource(R.string.downloads_update),
                        onClick = download,
                        quiet = true,
                        enabled = actions.canDownload,
                    )
                }

                DownloadRowStatus.FAILED -> {
                    ActionButton(
                        text = stringResource(R.string.downloads_retry),
                        onClick = download,
                        quiet = true,
                        enabled = actions.canDownload,
                    )
                }

                DownloadRowStatus.AVAILABLE, DownloadRowStatus.DOWNLOADING -> {
                    DownloadButton(regionTitle(row, actions.preferUkrainian), actions.canDownload, download)
                }
            }
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun CancelButton(onClick: () -> Unit) {
    ListIconButton(
        colors = LocalShellColors.current,
        icon = ShellIcons.Close,
        label = stringResource(R.string.downloads_cancel),
        onClick = onClick,
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun DownloadButton(
    name: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalShellColors.current
    ListIconButton(
        colors = colors,
        icon = ShellIcons.Download,
        label = stringResource(R.string.downloads_download, name),
        enabled = enabled,
        tint = colors.accent,
        onClick = onClick,
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun UpToDate(text: String) {
    BasicText(
        text = text,
        style = TextStyle(color = LocalShellColors.current.accent, fontSize = BODY_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
        modifier = Modifier.widthIn(max = STATUS_MAX_WIDTH_DP.dp),
    )
}

/**
 * A list row: an icon in a tinted circle, the name over one quiet line, what
 * [body] adds below them, and the control at the [end].
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun ListRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    detail: String,
    onClick: (() -> Unit)? = null,
    body: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
) {
    val row = Modifier.fillMaxWidth().clip(RoundedCornerShape(ROW_CORNER_DP.dp))
    Row(
        modifier =
            (if (onClick == null) row else row.clickable(role = Role.Button, onClick = onClick))
                .padding(vertical = GAP_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconCircle(icon, tint)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TEXT_GAP_DP.dp)) {
            BasicText(
                text = title,
                style =
                    TextStyle(
                        color = LocalShellColors.current.ink,
                        fontSize = ROW_TITLE_FONT_SP.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
            )
            if (detail.isNotEmpty()) {
                BodyText(detail)
            }
            body()
        }
        end()
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun CatalogStatus(state: DownloadsState) {
    val key = DownloadsProblemText.catalogKey(state) ?: return
    val text =
        if (key == R.string.downloads_failed_server) {
            stringResource(key, state.catalogProblem?.status.toString())
        } else {
            stringResource(key)
        }
    val colors = LocalShellColors.current
    val color =
        when (key) {
            R.string.downloads_empty, R.string.downloads_catalog_offline, R.string.downloads_no_connection -> colors.muted
            else -> colors.danger
        }
    BasicText(text = text, style = TextStyle(color = color, fontSize = BODY_FONT_SP.sp))
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun SectionLabel(text: String) {
    BasicText(
        text = text.uppercase(),
        style =
            TextStyle(
                color = LocalShellColors.current.muted,
                fontSize = LABEL_FONT_SP.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = LABEL_SPACING_SP.sp,
            ),
        modifier = Modifier.padding(top = GAP_DP.dp).semantics { heading() },
    )
}

/** The optional parts an installed region has or could still get; the row's sheet adds one. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun InstalledPartPills(parts: List<DownloadPartRow>) {
    val optional = parts.filter { it.kind == CatalogPartKind.ROUTING || it.kind == CatalogPartKind.ELEVATION_30M }
    if (optional.isEmpty()) {
        return
    }
    PillRow {
        for (part in optional) {
            val label = partLabel(part.kind)
            Pill(
                text = if (part.bytes > 0L) "$label · ${sizeText(part.bytes)}" else label,
                icon = if (part.installed) ShellIcons.Check else ShellIcons.Plus,
                active = part.installed,
            )
        }
    }
}

/** The part names as pills: labels inside the first-run row, never a second download action. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun PartPills(kinds: List<CatalogPartKind>) {
    if (kinds.isEmpty()) {
        return
    }
    PillRow { kinds.forEach { kind -> Pill(text = partLabel(kind)) } }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun PillRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PILL_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(PILL_GAP_DP.dp),
    ) { content() }
}

private val TOKEN_PROBLEMS = setOf(DownloadProblemKind.TOKEN_REQUIRED, DownloadProblemKind.TOKEN_REJECTED)

internal const val SCREEN_PADDING_DP = 16
internal const val GAP_DP = 8
internal const val CARD_CORNER_DP = 16
internal const val BODY_FONT_SP = 13
internal const val ROW_TITLE_FONT_SP = 15
private const val MAX_WIDTH_DP = 720
private const val BAR_MARGIN_DP = 12
private const val ROW_CORNER_DP = 12
private const val ROW_GAP_DP = 12
private const val TEXT_GAP_DP = 2
private const val PILL_GAP_DP = 6
private const val LABEL_FONT_SP = 12
private const val LABEL_SPACING_SP = 0.5f
private const val STATUS_MAX_WIDTH_DP = 120
