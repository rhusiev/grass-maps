package nl.r1a.grassmaps.plugins.downloads.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.CatalogPartKind
import nl.r1a.grassmaps.plugin.api.model.DownloadPartRow
import nl.r1a.grassmaps.plugin.api.model.DownloadProblemKind
import nl.r1a.grassmaps.plugin.api.model.DownloadRow
import nl.r1a.grassmaps.plugin.api.model.DownloadRowStatus
import nl.r1a.grassmaps.plugin.api.model.DownloadTransferState
import nl.r1a.grassmaps.plugin.api.model.DownloadsState
import nl.r1a.grassmaps.plugin.api.model.MobileDataPolicy
import nl.r1a.grassmaps.plugin.ui.api.ListChevron
import nl.r1a.grassmaps.plugin.ui.api.ListRow
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.fieldOutline
import nl.r1a.grassmaps.plugin.ui.api.sheetSurface

/**
 * A bottom sheet over the downloads screen. A tap beside it, a drag down on its
 * handle and the system back all close it; the shell owns the last.
 * The rows scroll and [footer] stays in reach below them.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun DownloadsSheet(
    title: String,
    subtitle: String?,
    onClose: () -> Unit,
    footer: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalShellColors.current
    val close = stringResource(R.string.downloads_close)
    val currentClose by rememberUpdatedState(onClose)
    val shape = RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp)
    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
                    .semantics { contentDescription = close },
        )
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().statusBarsPadding().imePadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = maxHeight * SHEET_MAX_SHARE)
                        .sheetSurface(shape)
                        .background(colors.surface, shape)
                        // A tap on the sheet itself must not reach the scrim.
                        .pointerInput(Unit) { detectTapGestures {} }
                        .navigationBarsPadding()
                        .padding(horizontal = SCREEN_PADDING_DP.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(HANDLE_AREA_DP.dp)
                            .pointerInput(Unit) {
                                var dragged = 0f
                                detectVerticalDragGestures(
                                    onDragStart = { dragged = 0f },
                                    onDragEnd = { if (dragged > DISMISS_DRAG_DP.dp.toPx()) currentClose() },
                                ) { _, amount -> dragged += amount }
                            },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(HANDLE_WIDTH_DP.dp, HANDLE_HEIGHT_DP.dp)
                                .background(colors.handle, RoundedCornerShape(HANDLE_HEIGHT_DP.dp)),
                    )
                }
                BasicText(
                    text = title,
                    style = TextStyle(color = colors.ink, fontSize = SHEET_TITLE_SP.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.semantics { heading() },
                )
                if (!subtitle.isNullOrEmpty()) {
                    BodyText(subtitle)
                }
                Column(
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = GAP_DP.dp),
                ) { content() }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = GAP_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(GAP_DP.dp),
                ) { footer() }
            }
        }
    }
}

/** One region: its parts, and removing, downloading or updating it. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RegionSheet(
    row: DownloadRow,
    actions: RowActions,
    onClose: () -> Unit,
    onRemove: (String) -> Unit,
    onAllowDownloads: () -> Unit,
) {
    // A search leaves its keyboard open, and it would cover the sheet's buttons.
    val focus = LocalFocusManager.current
    LaunchedEffect(row.region) { focus.clearFocus() }
    DownloadsSheet(
        title = regionTitle(row, actions.preferUkrainian),
        subtitle = sizeAndDate(row.installedBytes ?: row.bytes, row.dataDate),
        onClose = onClose,
        footer = { RegionSheetActions(row, actions, onRemove, onClose) },
    ) {
        RowState(row)
        // The map's own Download button opens this sheet, so what holds the download back is said and switched here.
        if (!actions.canDownload && row.offered && row.status != DownloadRowStatus.INSTALLED) {
            DownloadsSwitchRow(checked = false, hasMaps = actions.hasMaps, onCheckedChange = { onAllowDownloads() })
        }
        row.parts.forEach { part -> PartRow(part, installable = row.isInstalled, actions = actions) }
        DownloadsScreen.licenceNotices(row).forEach { notice -> BodyText(notice) }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RegionSheetActions(
    row: DownloadRow,
    actions: RowActions,
    onRemove: (String) -> Unit,
    onClose: () -> Unit,
) {
    val wide = Modifier.fillMaxWidth()
    if (row.transfer != null) {
        // The sheet covers the screen's own button, and a first download starts from here.
        if (row.transfer?.state == DownloadTransferState.WAITING_FOR_WIFI) {
            ActionButton(
                text = stringResource(R.string.downloads_use_mobile_data_now),
                onClick = actions.onUseMobileDataNow,
                modifier = wide,
            )
        }
        ActionButton(
            text = stringResource(R.string.downloads_cancel),
            onClick = { actions.onCancel(row.region) },
            modifier = wide,
            quiet = true,
        )
        return
    }
    // Getting a region back costs its whole download, so removing it takes a second tap.
    var removing by remember(row.region) { mutableStateOf(false) }
    if (removing && row.isInstalled) {
        BodyText(stringResource(R.string.downloads_remove_question))
        ActionButton(
            text = stringResource(R.string.downloads_remove_size, sizeText(row.installedBytes ?: row.bytes)),
            onClick = {
                onRemove(row.region)
                // Left open, the sheet would offer the download where the next tap lands.
                onClose()
            },
            modifier = wide,
            destructive = true,
        )
        ActionButton(
            text = stringResource(R.string.downloads_cancel),
            onClick = { removing = false },
            modifier = wide,
            quiet = true,
        )
        return
    }
    if (row.isInstalled) {
        ActionButton(
            text = stringResource(R.string.downloads_remove_region),
            onClick = { removing = true },
            modifier = wide,
            destructive = true,
        )
    }
    if (row.offered && row.status != DownloadRowStatus.INSTALLED) {
        val size = sizeText(row.bytes)
        ActionButton(
            text = stringResource(if (row.isInstalled) R.string.downloads_update_size else R.string.downloads_download, size),
            onClick = { actions.onDownload(row.region) },
            modifier = wide,
            enabled = actions.canDownload,
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun PartRow(
    part: DownloadPartRow,
    installable: Boolean,
    actions: RowActions,
) {
    val colors = LocalShellColors.current
    ListRow(
        icon = partIcon(part.kind),
        tint = if (part.installed) colors.accent else colors.muted,
        title = partLabel(part.kind),
        detail = if (part.bytes > 0L) sizeText(part.bytes) else "",
        end = {
            val downloadId = part.downloadId
            when {
                part.installed -> {
                    // A mark leaves the name its width; the words are for a screen reader.
                    val onPhone = stringResource(R.string.downloads_on_this_phone)
                    Box(modifier = Modifier.semantics { contentDescription = onPhone }) {
                        ShellIcon(icon = ShellIcons.Check, tint = colors.accent, modifier = Modifier.size(PART_MARK_DP.dp))
                    }
                }

                downloadId != null && part.transfer != null -> {
                    ActionButton(
                        text = stringResource(R.string.downloads_cancel),
                        onClick = { actions.onCancel(downloadId) },
                        quiet = true,
                    )
                }

                downloadId != null && installable -> {
                    ActionButton(
                        text = stringResource(R.string.downloads_download_short),
                        onClick = { actions.onDownload(downloadId) },
                        quiet = true,
                        enabled = actions.canDownload,
                    )
                }
            }
        },
    )
}

private const val PART_MARK_DP = 22

private fun partIcon(kind: CatalogPartKind): ImageVector =
    when (kind) {
        CatalogPartKind.MAP -> ShellIcons.MapFolded
        CatalogPartKind.CONTOURS -> ShellIcons.Contours
        CatalogPartKind.SEARCH -> ShellIcons.Search
        CatalogPartKind.ELEVATION, CatalogPartKind.ELEVATION_30M -> ShellIcons.Altitude
        CatalogPartKind.ROUTING -> ShellIcons.Route
        CatalogPartKind.OTHER -> ShellIcons.Layers
    }

/** How maps are kept current and where they come from (canon round 7 `d-download-settings`). */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun DownloadSettingsSheet(
    state: DownloadsState,
    onClose: () -> Unit,
    onSaveServer: (String, String) -> Unit,
    onSetMobileData: (Boolean) -> Unit,
    onSetAutoUpdate: (Boolean) -> Unit,
    onSetDownloadsEnabled: (Boolean) -> Unit,
) {
    val colors = LocalShellColors.current
    // A refused or missing token is why the user came here, so its field stands open.
    var serverOpen by remember {
        val problem = state.catalogProblem?.kind
        mutableStateOf(problem == DownloadProblemKind.TOKEN_REQUIRED || problem == DownloadProblemKind.TOKEN_REJECTED)
    }
    DownloadsSheet(
        title = stringResource(R.string.downloads_settings_title),
        subtitle = null,
        onClose = onClose,
        footer = {
            if (!serverOpen) {
                ActionButton(text = stringResource(R.string.downloads_done), onClick = onClose, modifier = Modifier.fillMaxWidth())
            }
        },
    ) {
        if (serverOpen) {
            ServerForm(serverUrl = state.serverUrl, onSave = onSaveServer)
        } else {
            if (state.downloadsEnabled) {
                DownloadsSwitchRow(checked = true, hasMaps = state.installedRows.isNotEmpty(), onCheckedChange = onSetDownloadsEnabled)
            }
            UpdateSwitches(state, onSetMobileData, onSetAutoUpdate)
            ListRow(
                icon = ShellIcons.Server,
                tint = colors.muted,
                title = stringResource(R.string.downloads_server),
                detail = serverDetail(state),
                onClick = { serverOpen = true },
                end = { ListChevron() },
            )
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun UpdateSwitches(
    state: DownloadsState,
    onSetMobileData: (Boolean) -> Unit,
    onSetAutoUpdate: (Boolean) -> Unit,
) {
    val colors = LocalShellColors.current
    val wifiOnly = state.mobileDataPolicy == MobileDataPolicy.WIFI_ONLY
    SettingsSwitch(
        icon = ShellIcons.Refresh,
        tint = colors.accent,
        label = stringResource(R.string.downloads_auto_update),
        checked = state.autoUpdate,
        onCheckedChange = onSetAutoUpdate,
    )
    SettingsSwitch(
        icon = ShellIcons.Wifi,
        tint = colors.profiles.walk,
        label = stringResource(R.string.downloads_mobile_data_wifi_only),
        checked = wifiOnly,
        onCheckedChange = { onSetMobileData(!it) },
    )
}

@Composable
private fun serverDetail(state: DownloadsState): String {
    val host = state.serverUrl.substringAfter("://").trimEnd('/')
    return if (state.tokenPresent) "$host · ${stringResource(R.string.downloads_token_set)}" else host
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun ServerForm(
    serverUrl: String,
    onSave: (String, String) -> Unit,
) {
    var url by remember(serverUrl) { mutableStateOf(serverUrl) }
    var token by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(GAP_DP.dp)) {
        FormField(label = stringResource(R.string.downloads_server_address), value = url, onChange = { url = it })
        FormField(
            label = stringResource(R.string.downloads_token_field),
            value = token,
            onChange = { token = it },
            placeholder = stringResource(R.string.downloads_token_placeholder),
        )
        BodyText(stringResource(R.string.downloads_server_sees))
        ActionButton(
            text = stringResource(R.string.downloads_save),
            onClick = { onSave(url, token) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun FormField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
) {
    val colors = LocalShellColors.current
    val shape = RoundedCornerShape(CARD_CORNER_DP.dp)
    BodyText(label)
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = colors.ink, fontSize = FIELD_FONT_SP.sp),
        cursorBrush = SolidColor(colors.ink),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ACTION_MIN_HEIGHT_DP.dp)
                .background(colors.soft, shape)
                .fieldOutline(colors, shape)
                .padding(CARD_PADDING_DP.dp)
                .semantics { contentDescription = label },
        decorationBox = { field ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    if (value.isEmpty()) {
                        BasicText(text = placeholder, style = TextStyle(color = colors.muted, fontSize = FIELD_FONT_SP.sp))
                    }
                    field()
                }
            }
        },
    )
}

private const val SHEET_CORNER_DP = 24
private const val SHEET_MAX_SHARE = 0.88f
private const val SHEET_TITLE_SP = 19
private const val HANDLE_AREA_DP = 28
private const val HANDLE_WIDTH_DP = 36
private const val HANDLE_HEIGHT_DP = 4
private const val DISMISS_DRAG_DP = 48
private const val FIELD_FONT_SP = 16
