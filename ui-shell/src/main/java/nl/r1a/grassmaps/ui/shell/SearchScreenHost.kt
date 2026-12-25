package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.ScreenOffset
import nl.r1a.grassmaps.plugin.api.provider.PlaceHit
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.LightShellColors
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.chipOutline
import nl.r1a.grassmaps.plugin.ui.api.floatingSurface
import nl.r1a.grassmaps.plugin.ui.api.inkOn
import kotlin.math.roundToLong

/** The expanded card opens in the bottom thumb area, just above the keyboard. */
private val SEARCH_EXPANDED_ANCHOR: Alignment = Alignment.BottomCenter

/**
 * The search screen (T-0203): one field for everything, the result list, and
 * the map markers of the same result set.
 *
 * The screen owns no query path. Each keystroke leaves through
 * [onQueryChange] and comes back as [hits]; the list and the markers are built
 * once by [searchScreenContent] from that one list, so they cannot disagree.
 * Tapping a row asks for the place card through [onSelect] with the provider id.
 *
 * A keystroke writes nothing to the search history. The field's Search action
 * calls [onSubmit] with the field's text, and a row tap calls [onPick] with the
 * row's name; those are the two events the shell may store. [onSelect] and
 * [onPick] both fire on a row tap, one for the place and one for the history.
 *
 * The results' pins on the map are [SearchResultPins], which the app composes
 * under its map buttons. [camera] is the live map camera.
 *
 * [cardModifier] adds edge padding to the field and the list; the app gives the
 * open list a top anchor and the closed field bottom-bar padding.
 * [collapsedAnchor] places only the closed field in this Box, so the open list
 * keeps its readable position above the keyboard. A host with
 * [showCollapsedField] false draws no closed field at all; the app's single
 * bottom bar supplies that entry point.
 * [onCollapsedCardSize] receives the size of the closed field, so a screen can
 * place its own elements below it at any font scale. When no offline index is
 * mounted, the line under the field offers [onOpenDownloads] as the next step;
 * the screen never turns downloads or online search on by itself.
 *
 * [strings] names a row's kind; a host without it leaves the kind out.
 * [distanceOrigin] is where the user is, and the map centre stands in for it
 * until a fix arrives. A list of [resultLimit] rows was cut off there, so its
 * header does not call them all the matches there are.
 *
 * [openStates] holds the open state of the hits whose hours are known. With any,
 * the "Open now" chip switches [openNow]; the caller then passes only open hits,
 * so the list and the pins stay one result set.
 *
 * A new [resetKey] empties the field when the owner cleared the search.
 *
 * An empty field offers [recentSearches] and [SEARCH_QUICK_KINDS]. Both only
 * type their text into the field, so they take the same path as a keystroke.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun SearchScreenHost(
    hits: List<PlaceHit>,
    expanded: Boolean,
    showCollapsedField: Boolean = true,
    onExpandedChange: (Boolean) -> Unit,
    loading: Boolean,
    failed: Boolean,
    camera: Camera,
    onQueryChange: (String) -> Unit,
    onSelect: (String) -> Unit,
    onSubmit: (String) -> Unit,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    onShowOnMap: () -> Unit = {},
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    collapsedAnchor: Alignment = Alignment.TopStart,
    onlineSearchEnabled: Boolean = false,
    positionAllowed: Boolean = false,
    onEnableOnlineSearch: () -> Unit = {},
    onDisableOnlineSearch: () -> Unit = {},
    onAllowPosition: (Boolean) -> Unit = {},
    strings: Strings? = null,
    distanceOrigin: GeoPoint? = null,
    resultLimit: Int = Int.MAX_VALUE,
    openStates: Map<String, SearchOpenState> = emptyMap(),
    openNow: Boolean = false,
    onOpenNowChange: (Boolean) -> Unit = {},
    recentSearches: List<String> = emptyList(),
    onClearRecent: () -> Unit = {},
    resetKey: Any? = null,
    onlineStopped: Boolean = false,
    onCollapsedCardSize: (IntSize) -> Unit = {},
    onOpenDownloads: () -> Unit = {},
) {
    val colors = LocalShellColors.current
    val labels =
        SearchScreenLabels(
            title = stringResource(R.string.search_title),
            hint = stringResource(R.string.search_hint),
            close = stringResource(R.string.search_close),
            noMatches = stringResource(R.string.search_no_matches),
            noneOpen = stringResource(R.string.search_none_open),
            notReady = stringResource(R.string.search_not_ready),
            notReadyAction = stringResource(R.string.search_not_ready_action),
            loading = stringResource(R.string.search_loading),
            onlineOffSendsPosition = stringResource(R.string.search_online_off_sends_position),
            onlineOffNoPosition = stringResource(R.string.search_online_off_no_position),
            onlineOnSendsPosition = stringResource(R.string.search_online_on_sends_position),
            onlineOnNoPosition = stringResource(R.string.search_online_on_no_position),
            onlineEnable = stringResource(R.string.search_online_enable),
            onlineDisable = stringResource(R.string.search_online_disable),
            onlineBadge = stringResource(R.string.search_online_badge),
            onlineStopped = stringResource(R.string.search_online_stopped),
            onlineStoppedWithOnline = stringResource(R.string.search_online_stopped_with_online),
            onlineStoppedNoResults = stringResource(R.string.search_online_stopped_no_results),
            positionAllow = stringResource(R.string.search_position_allow),
            positionStop = stringResource(R.string.search_position_stop),
        )
    val onlineNotice = searchOnlineNotice(labels, onlineSearchEnabled, positionAllowed)
    // The field keeps its own text. A keystroke travels to the session and back
    // asynchronously, so waiting for the round trip before drawing the character
    // would drop characters typed quickly. The session's query is only the
    // search text; the field is the user's.
    var typed by remember(resetKey) { mutableStateOf("") }
    val content =
        searchScreenContent(
            hits = hits,
            query = typed,
            loading = loading,
            failed = failed,
            labels = labels,
            online = onlineNotice,
            onlineStopped = onlineStopped,
            origin = distanceOrigin ?: camera.center,
            openStates = openStates,
            openNow = openNow,
        )
    val focusRequester = remember { FocusRequester() }

    Box(modifier = modifier.fillMaxSize()) {
        if (!expanded) {
            if (showCollapsedField) {
                BasicText(
                    text = content.labels.title,
                    style = TextStyle(color = colors.ink, fontSize = FIELD_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
                    modifier =
                        Modifier
                            .align(collapsedAnchor)
                            .then(cardModifier)
                            .onSizeChanged(onCollapsedCardSize)
                            .background(colors.glass, RoundedCornerShape(PANEL_CORNER_DP.dp))
                            .clickable(role = Role.Button) { onExpandedChange(true) }
                            .padding(FIELD_PADDING_DP.dp),
                )
            }
        } else {
            LaunchedEffect(Unit) { focusRequester.requestFocus() }
            var onlineOpen by remember { mutableStateOf(false) }
            val type: (String) -> Unit = {
                typed = it
                onQueryChange(it)
            }
            // The wrapper reserves the keyboard's space; the card aligns inside
            // it, so the query stays just above the keyboard while markers keep
            // using the full map viewport in the outer Box.
            Box(modifier = Modifier.fillMaxSize().imePadding()) {
                Column(
                    modifier =
                        cardModifier
                            .align(SEARCH_EXPANDED_ANCHOR)
                            .statusBarsPadding()
                            .widthIn(max = PANEL_MAX_WIDTH_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                ) {
                    if (onlineOpen) {
                        SearchCard(Modifier.weight(WEIGHT_ONE, fill = false)) {
                            content.online?.let { notice ->
                                OnlineSearchNotice(notice, onEnableOnlineSearch, onDisableOnlineSearch, onAllowPosition)
                            }
                        }
                    } else if (typed.isBlank()) {
                        if (recentSearches.isNotEmpty()) {
                            SearchCard(Modifier.weight(WEIGHT_ONE, fill = false)) {
                                RecentSearches(recentSearches, onPickRecent = type, onClear = onClearRecent)
                            }
                        }
                    } else if (content.hasList) {
                        // Only the card scrolls. The chips and the query stay
                        // pinned below it, so a long result list never pushes
                        // them out of the thumb area.
                        SearchCard(Modifier.weight(WEIGHT_ONE, fill = false), resetKey = typed) {
                            SearchResults(
                                content = content,
                                resultLimit = resultLimit,
                                strings = strings,
                                onSelect = { row ->
                                    onSelect(row.id)
                                    onPick(row.title(strings))
                                },
                                onOpenDownloads = onOpenDownloads,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                    ) {
                        if (typed.isBlank() && strings != null) {
                            SEARCH_QUICK_KINDS.forEach { kind ->
                                val label = placeKindLabel(kind, strings)
                                val icon = searchCategoryIconKey(kind)
                                SearchChip(
                                    text = label,
                                    icon = icon.icon(),
                                    iconTint = icon.tint(colors),
                                    onClick = {
                                        onlineOpen = false
                                        type(label)
                                    },
                                )
                            }
                        }
                        if (content.count > 0) {
                            SearchChip(
                                text = stringResource(R.string.search_chip_show_on_map, content.count),
                                icon = ShellIcons.Pin,
                                iconTint = colors.accent,
                                onClick = onShowOnMap,
                            )
                        }
                        if (typed.isNotBlank() && (openNow || openStates.isNotEmpty())) {
                            SearchChip(
                                text = stringResource(R.string.search_chip_open_now),
                                icon = ShellIcons.Clock,
                                iconTint = if (openNow) colors.accent else null,
                                selected = openNow,
                                toggles = true,
                                onClick = { onOpenNowChange(!openNow) },
                            )
                        }
                        SearchChip(
                            text = stringResource(if (onlineSearchEnabled) R.string.search_online_on else R.string.search_online_off),
                            icon = ShellIcons.Globe,
                            iconTint = if (onlineSearchEnabled) colors.accent else colors.muted,
                            selected = onlineOpen,
                            onClick = { onlineOpen = !onlineOpen },
                        )
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .floatingSurface(colors, CircleShape)
                                .background(colors.surface, CircleShape)
                                .padding(horizontal = FIELD_INSET_DP.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SearchFieldButton(ShellIcons.ChevronLeft, content.labels.close) {
                            onExpandedChange(false)
                            typed = ""
                            onClear()
                        }
                        // An earlier query opens selected, so the first key replaces it.
                        var field by remember { mutableStateOf(TextFieldValue(typed, TextRange(0, typed.length))) }
                        BasicTextField(
                            value = if (field.text == typed) field else TextFieldValue(typed, TextRange(typed.length)),
                            onValueChange = { changed ->
                                field = changed
                                if (changed.text != typed) {
                                    type(changed.text)
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSubmit(typed) }),
                            textStyle = TextStyle(color = colors.ink, fontSize = FIELD_FONT_SP.sp),
                            cursorBrush = SolidColor(colors.accent),
                            modifier =
                                Modifier
                                    .weight(WEIGHT_ONE)
                                    .focusRequester(focusRequester)
                                    .semantics { contentDescription = content.labels.hint },
                            decorationBox = { innerField ->
                                Box(
                                    modifier = Modifier.heightIn(min = FIELD_HEIGHT_DP.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (typed.isEmpty()) {
                                        // The field already carries this hint as its label; the
                                        // drawn copy must not be a second announcement.
                                        BasicText(
                                            text = content.labels.hint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = TextStyle(color = colors.muted, fontSize = FIELD_FONT_SP.sp),
                                            modifier = Modifier.clearAndSetSemantics {},
                                        )
                                    }
                                    innerField()
                                }
                            },
                        )
                        if (typed.isNotEmpty()) {
                            SearchFieldButton(ShellIcons.Close, stringResource(R.string.search_field_clear)) {
                                typed = ""
                                onClear()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The card above the field. It is opaque, so the map rail cannot show through its text. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchCard(
    modifier: Modifier,
    resetKey: Any? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalShellColors.current
    // Every new query starts at its best match, not where the last list was left.
    val scroll = remember(resetKey) { ScrollState(0) }
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .floatingSurface(colors, RoundedCornerShape(PANEL_CORNER_DP.dp))
                .background(colors.surface, RoundedCornerShape(PANEL_CORNER_DP.dp))
                .heightIn(max = PANEL_MAX_HEIGHT_DP.dp)
                .verticalScroll(scroll)
                .padding(PANEL_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        content = content,
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchResults(
    content: SearchScreenContent,
    resultLimit: Int,
    strings: Strings?,
    onSelect: (SearchResultRow) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    val colors = LocalShellColors.current
    if (content.count > 0) {
        val count = searchResultCount(content.rows)
        BasicText(
            text =
                if (count.count >= resultLimit) {
                    stringResource(R.string.search_result_count_capped, count.count)
                } else {
                    pluralStringResource(
                        searchCountPlural(count.kind),
                        count.count,
                        count.count.toString(),
                    )
                },
            style = secondaryStyle(colors),
        )
    }
    content.rows.forEach { row ->
        SearchResultRowContent(
            row = row,
            title = row.title(strings),
            // A place named by its kind does not say it twice.
            kindLabel = row.kind?.takeIf { row.name.isNotBlank() }?.let { kind -> strings?.let { placeKindLabel(kind, it) } },
            onlineBadge = content.labels.onlineBadge,
            onSelect = { onSelect(row) },
        )
    }
    if (content.loading && content.rows.isEmpty()) {
        BasicText(text = content.labels.loading, style = secondaryStyle(colors))
    }
    content.message?.let { message -> BasicText(text = message, style = secondaryStyle(colors)) }
    content.notReady?.let { notice ->
        BasicText(text = notice.explanation, style = secondaryStyle(colors))
        NoticeActionButton(notice.action) {
            runNotReadyAction(notice.actionKind, onOpenDownloads)
        }
    }
}

/** What online search sends and to whom, with the actions that change it. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun OnlineSearchNotice(
    notice: SearchOnlineNotice,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onAllowPosition: (Boolean) -> Unit,
) {
    BasicText(text = notice.text, style = secondaryStyle(LocalShellColors.current))
    notice.action?.let { action ->
        NoticeActionButton(action) {
            when (notice.actionKind) {
                SearchOnlineAction.ENABLE -> onEnable()
                SearchOnlineAction.ALLOW_POSITION -> onAllowPosition(true)
                SearchOnlineAction.STOP_POSITION -> onAllowPosition(false)
            }
        }
    }
    notice.offAction?.let { action -> NoticeActionButton(action, onDisable) }
}

/** The searches the user submitted or picked before; they never leave the phone. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun RecentSearches(
    searches: List<String>,
    onPickRecent: (String) -> Unit,
    onClear: () -> Unit,
) {
    val colors = LocalShellColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        BasicText(
            text = stringResource(R.string.search_recent),
            style = secondaryStyle(colors),
            modifier = Modifier.weight(WEIGHT_ONE),
        )
        BasicText(
            text = stringResource(R.string.search_recent_clear),
            style = TextStyle(color = colors.accent, fontSize = DETAIL_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
            modifier =
                Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onClear)
                    .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                    .padding(horizontal = ACTION_PADDING_DP.dp)
                    .wrapContentHeight(Alignment.CenterVertically),
        )
    }
    searches.take(RECENT_LIMIT).forEach { text ->
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(ACTION_CORNER_DP.dp))
                    .clickable(role = Role.Button) { onPickRecent(text) }
                    .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                    .padding(vertical = ROW_PADDING_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CategoryBadge(ShellIcons.Clock, colors.muted)
            BasicText(
                text = text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = colors.ink, fontSize = ROW_FONT_SP.sp),
                modifier = Modifier.padding(start = ACTION_PADDING_DP.dp),
            )
        }
    }
}

/** A round button inside the field, with the full tap target. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchFieldButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(MapControlMetrics.TAP_TARGET_DP.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon = icon, tint = LocalShellColors.current.ink, modifier = Modifier.size(FIELD_ICON_DP.dp))
    }
}

/** A category glyph on a disc of its own colour. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun CategoryBadge(
    icon: ImageVector,
    tint: Color,
) {
    Box(
        modifier =
            Modifier
                .size(CATEGORY_ICON_DP.dp)
                .background(tint.copy(alpha = CATEGORY_ICON_TINT), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon = icon, tint = tint, modifier = Modifier.size(CATEGORY_ICON_GLYPH_DP.dp))
    }
}

/**
 * The results' pins, one per hit, for as long as the hits stand. They belong
 * under the map buttons, so a pin never covers a control.
 *
 * [SearchMarkerProjection] is the map's own Web-Mercator model. [camera] and
 * [viewport] are the live map values, and [anchorOffset] is the same position
 * offset the map host was given. [openedPlace] gets no pin, because its own
 * [PlacePin] stands there.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun SearchResultPins(
    hits: List<PlaceHit>,
    camera: Camera,
    viewport: IntSize,
    anchorOffset: ScreenOffset,
    openedPlace: GeoPoint?,
    strings: Strings,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = remember(hits) { searchResultView(hits) }
    Box(modifier = modifier.fillMaxSize()) {
        view.markers.zip(view.rows).forEach { (marker, row) ->
            if (marker.position != openedPlace) {
                SearchMarkerDot(
                    marker = marker,
                    camera = camera,
                    viewport = viewport,
                    anchorOffset = anchorOffset,
                    description = row.title(strings),
                    onSelect = { onSelect(marker.id) },
                )
            }
        }
    }
}

/**
 * One marker: the row's glyph in white on a disc of its category colour. A tap
 * opens the same place as the row. Off-screen markers are skipped rather than
 * clamped to the edge, so the map never shows a result at a place it is not.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchMarkerDot(
    marker: SearchMarker,
    camera: Camera,
    viewport: IntSize,
    anchorOffset: ScreenOffset,
    description: String,
    onSelect: () -> Unit,
) {
    val density = LocalDensity.current
    val offset =
        remember(marker, camera, viewport, anchorOffset, density) {
            val widthDp = with(density) { viewport.width.toDp().value }
            val heightDp = with(density) { viewport.height.toDp().value }
            SearchMarkerProjection.offset(
                position = marker.position,
                camera = camera,
                viewportWidthDp = widthDp,
                viewportHeightDp = heightDp,
                anchor = anchorOffset,
            )
        }
    if (!offset.visible) {
        return
    }
    // The marker draws the row's derived glyph, so a kind cannot read as one
    // category in the list and another on the map.
    val target = MapControlMetrics.TAP_TARGET_DP
    Box(
        modifier =
            Modifier
                .offset {
                    IntOffset(
                        x = (offset.xDp - target / 2f).dp.roundToPx(),
                        y = (offset.yDp - target / 2f).dp.roundToPx(),
                    )
                }.size(target.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onSelect)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(MARKER_SIZE_DP.dp)
                    .background(Color.White, CircleShape)
                    .padding(MARKER_RING_DP.dp)
                    .background(marker.iconKey.markerFill(), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ShellIcon(icon = marker.iconKey.icon(), tint = Color.White, modifier = Modifier.size(MARKER_GLYPH_DP.dp))
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchResultRowContent(
    row: SearchResultRow,
    title: String,
    kindLabel: String?,
    onlineBadge: String,
    onSelect: () -> Unit,
) {
    val colors = LocalShellColors.current
    val tint = row.iconKey.tint(colors)
    // Beside large text the distance column leaves the name a few letters per line.
    val factsBelow = LocalDensity.current.fontScale > FACTS_BESIDE_MAX_FONT_SCALE
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(ACTION_CORNER_DP.dp))
                .clickable(role = Role.Button, onClick = onSelect)
                .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                .padding(vertical = ROW_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(row.iconKey.icon(), tint)
        Column(
            modifier =
                Modifier
                    .weight(WEIGHT_ONE)
                    .padding(horizontal = ACTION_PADDING_DP.dp),
        ) {
            BasicText(
                text = title,
                maxLines = ROW_NAME_LINES,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = colors.ink, fontSize = ROW_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
            )
            // A coordinate row has no kind or address; its detail is the only text.
            val place = searchResultMetadata(row) ?: row.detail?.takeUnless { it.equals(title, ignoreCase = true) }
            val parts = listOfNotNull(place, onlineBadge.takeIf { row.online })
            val line =
                buildAnnotatedString {
                    kindLabel?.let { label ->
                        withStyle(SpanStyle(color = tint, fontWeight = FontWeight.SemiBold)) { append(label) }
                    }
                    parts.forEach { part ->
                        if (length > 0) {
                            append(LINE_SEPARATOR)
                        }
                        append(part)
                    }
                }
            if (line.isNotEmpty()) {
                BasicText(text = line, style = secondaryStyle(colors))
            }
            if (factsBelow) {
                SearchResultFacts(row)
            }
        }
        if (!factsBelow) {
            Column(horizontalAlignment = Alignment.End) { SearchResultFacts(row) }
        }
    }
}

/** How far a result is and whether it is open now, one fact per line. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchResultFacts(row: SearchResultRow) {
    val colors = LocalShellColors.current
    row.distanceMeters?.let { meters ->
        BasicText(
            text = searchDistanceText(meters),
            style = TextStyle(color = colors.ink, fontSize = DETAIL_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
        )
    }
    row.openState?.let { state ->
        val tone = if (state.isOpen) colors.accent else colors.danger
        BasicText(text = state.label, style = secondaryStyle(colors).copy(color = tone, fontWeight = FontWeight.SemiBold))
        state.change?.let { BasicText(text = it, style = secondaryStyle(colors)) }
    }
}

private fun SearchResultRow.title(strings: Strings?): String = strings?.let { placeTitle(name, kind, it) } ?: name

/** The canon's distance precision, from the same unit rules the map sheets use. */
@Composable
private fun searchDistanceText(meters: Double): String =
    if (meters < METRES_PER_KILOMETRE) {
        stringResource(R.string.search_result_distance_metres, meters.roundToLong())
    } else {
        stringResource(R.string.search_result_distance_kilometres, meters / METRES_PER_KILOMETRE)
    }

/**
 * One privacy or region action, drawn as a filled, bordered button with a
 * 48 dp target. The copy comes straight from the caller, so the data-transparency
 * line is never rewritten to make it fit the chrome.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun NoticeActionButton(
    text: String,
    onClick: () -> Unit,
) {
    val colors = LocalShellColors.current
    BasicText(
        text = text,
        style = TextStyle(color = colors.ink, fontSize = DETAIL_FONT_SP.sp),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                .background(colors.soft, RoundedCornerShape(ACTION_CORNER_DP.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ACTION_PADDING_DP.dp)
                .wrapContentHeight(Alignment.CenterVertically),
    )
}

/**
 * One chip over the map. The pill is lower than the tap target around it, and a
 * chip with no [onClick] is a quiet state indicator that cannot be pressed.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SearchChip(
    text: String,
    icon: ImageVector,
    iconTint: Color? = null,
    selected: Boolean = false,
    /** Whether a tap switches the chip on and off, so that a screen reader says its state. */
    toggles: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = LocalShellColors.current
    val fill = if (selected) colors.selectedChip else colors.surface
    val label = if (selected) inkOn(fill, colors) else colors.ink
    val pressable =
        when {
            onClick == null -> Modifier
            toggles -> Modifier.toggleable(value = selected, role = Role.Checkbox, onValueChange = { onClick() })
            else -> Modifier.clickable(role = Role.Button, onClick = onClick)
        }
    Box(
        modifier =
            Modifier
                .clip(CircleShape)
                .then(pressable)
                .heightIn(min = CHIP_HEIGHT_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = CHIP_FACE_DP.dp)
                    .background(fill, CircleShape)
                    .chipOutline(colors, CircleShape)
                    .padding(horizontal = ACTION_PADDING_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
        ) {
            ShellIcon(
                icon = icon,
                tint = if (selected) label else iconTint ?: label,
                modifier = Modifier.size(CHIP_ICON_DP.dp),
            )
            BasicText(
                text = text,
                maxLines = 1,
                style = TextStyle(color = label, fontSize = DETAIL_FONT_SP.sp, fontWeight = FontWeight.Medium),
            )
        }
    }
}

/**
 * The plural resource for the count header. A shared kind the shell can name
 * gets its own noun; every other set keeps the generic result word.
 */
private fun searchCountPlural(kind: String?): Int =
    when (searchKindCountKey(kind)) {
        "search_count_pharmacy" -> R.plurals.search_count_pharmacy
        "search_count_cafe" -> R.plurals.search_count_cafe
        "search_count_supermarket" -> R.plurals.search_count_supermarket
        "search_count_drinking_water" -> R.plurals.search_count_drinking_water
        "search_count_toilets" -> R.plurals.search_count_toilets
        "search_count_shelter" -> R.plurals.search_count_shelter
        "search_count_viewpoint" -> R.plurals.search_count_viewpoint
        "search_count_campsite" -> R.plurals.search_count_campsite
        "search_count_picnic_site" -> R.plurals.search_count_picnic_site
        else -> R.plurals.search_result_count
    }

/** The drawn shell glyph for a derived category, with the pin as the fallback. */
internal fun SearchCategoryIconKey.icon(): ImageVector =
    when (this) {
        SearchCategoryIconKey.Pin -> ShellIcons.Pin
        SearchCategoryIconKey.Water -> ShellIcons.Drop
        SearchCategoryIconKey.Street -> ShellIcons.Street
        SearchCategoryIconKey.Address -> ShellIcons.Home
        SearchCategoryIconKey.Pharmacy -> ShellIcons.Pharmacy
        SearchCategoryIconKey.Coffee -> ShellIcons.Coffee
        SearchCategoryIconKey.Park -> ShellIcons.Tree
    }

/** The category colour from the palette; kinds without one stay neutral. */
internal fun SearchCategoryIconKey.tint(colors: ShellColors): Color =
    when (this) {
        SearchCategoryIconKey.Pin, SearchCategoryIconKey.Water, SearchCategoryIconKey.Park -> colors.accent
        SearchCategoryIconKey.Street, SearchCategoryIconKey.Address -> colors.muted
        SearchCategoryIconKey.Pharmacy -> colors.categories.pharmacy
        SearchCategoryIconKey.Coffee -> colors.categories.coffee
    }

/** A marker lies on the map in either theme, so it keeps the light palette's fill under its white glyph. */
internal fun SearchCategoryIconKey.markerFill(): Color = tint(LightShellColors)

private fun secondaryStyle(colors: ShellColors): TextStyle = TextStyle(color = colors.muted, fontSize = DETAIL_FONT_SP.sp)

private const val FACTS_BESIDE_MAX_FONT_SCALE = 1.3f
private const val LINE_SEPARATOR = " · "
private const val WEIGHT_ONE = 1f
private const val RECENT_LIMIT = 6
private const val ROW_NAME_LINES = 2

// The canon glass radius, from round9/_build/common.py's .glass rule.
private const val PANEL_CORNER_DP = 16
private const val PANEL_PADDING_DP = 12
private const val PANEL_MAX_WIDTH_DP = 420
private const val PANEL_MAX_HEIGHT_DP = 560
private const val FIELD_PADDING_DP = 8
private const val FIELD_INSET_DP = 4
private const val FIELD_HEIGHT_DP = 52
private const val FIELD_ICON_DP = 22
private const val ROW_GAP_DP = 4
private const val ROW_PADDING_DP = 6

private const val CHIP_HEIGHT_DP = 48
private const val CHIP_FACE_DP = 34
private const val CHIP_ICON_DP = 16
private const val CHIP_GAP_DP = 6
private const val ACTION_CORNER_DP = 10
private const val ACTION_PADDING_DP = 12
private const val CATEGORY_ICON_DP = 38
private const val CATEGORY_ICON_GLYPH_DP = 20
private const val CATEGORY_ICON_TINT = 0.1f
private const val METRES_PER_KILOMETRE = 1_000.0
private const val MARKER_SIZE_DP = 26
private const val MARKER_RING_DP = 2
private const val MARKER_GLYPH_DP = 14
private const val FIELD_FONT_SP = 16
private const val ROW_FONT_SP = 15
private const val DETAIL_FONT_SP = 13
