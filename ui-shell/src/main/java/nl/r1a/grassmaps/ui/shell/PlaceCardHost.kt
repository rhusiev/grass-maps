package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardAction
import nl.r1a.grassmaps.plugin.api.model.PlaceCardLink
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.inkOn

/**
 * The place card host entry point (T-0208, bottom sheet in T-0612).
 *
 * It draws only what [placeCardContent] resolved: absent fields are missing
 * rows, never empty ones. Nothing is drawn while [card] is null, so the map
 * screen can keep it composed. The card follows `round9/k-place`: the map
 * stays undimmed above the sheet, so the place's own [PlacePin] shows, the
 * facts are one row each behind an icon, and the tiles and the Route action
 * stay pinned below them. A row whose entry carried a link launches it through
 * [onAction]. [onRoute] sends the place to the route planner and [onSave]
 * stores it as a favourite. [origin] is the last known position; with the place
 * point it gives the distance and the time in [profile]'s pace (T-0612).
 * [modeIcon] is that profile's glyph. [saved] is whether the library holds the
 * place now: its tile then names that state and runs [onOpenSaved].
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun PlaceCardHost(
    card: PlaceCard?,
    strings: Strings,
    profile: RouteProfile,
    modeIcon: Painter,
    saved: Boolean = card?.saved == true,
    origin: GeoPoint? = null,
    units: UnitSystem = UnitSystem.Metric,
    topReserve: Dp = 0.dp,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onAction: (PlaceCardLink) -> Unit = {},
    onRoute: () -> Unit = {},
    onSave: () -> Unit = {},
    onOpenSaved: () -> Unit = {},
) {
    val colors = LocalShellColors.current
    val content = card?.let { placeCardContent(it, strings, saved) } ?: return
    if (content.isEmpty) {
        return
    }
    val sheet = placeCardSheet(content, strings, origin, units, profile)
    ShellBottomSheet(
        sheetTitle = strings.resolve(PANE_TITLE_KEY),
        onDismiss = onClose,
        modifier = modifier,
        backdrop = SheetBackdrop.Clear,
        showHandle = sheet.hasHandle,
        chromeHeight = SHEET_CHROME_HEIGHT_DP.dp,
        topReserve = maxOf(topReserve, mapReserve()),
        scrollIndicator = true,
        header = {
            Column {
                CardHeader(content = content, strings = strings, colors = colors, onClose = onClose)
                KindLine(content = content, eta = sheet.eta, routeColor = routeProfileColor(profile), modeIcon = modeIcon)
                OpeningLine(content = content, colors = colors)
            }
        },
        footer = {
            Tiles(
                tiles = sheet.tiles,
                colors = colors,
                openSavedLabel = strings.resolve(OPEN_SAVED_KEY),
                onSave = onSave,
                onOpenSaved = onOpenSaved,
                onAction = onAction,
            )
            RouteButton(label = sheet.routeLabel, fill = routeProfileColor(profile), colors = colors) {
                invokePlaceCardPrimary(sheet.primaryAction, onRoute)
            }
        },
    ) {
        Column {
            content.address?.let { FactRow(icon = ShellIcons.Pin, value = it, colors = colors) }
            CoordinateRow(rows = sheet.coordinates, copyLink = sheet.copyLink, strings = strings, colors = colors, onAction = onAction)
            content.contacts.forEach { row ->
                FactRow(
                    icon = contactIcon(row.link?.action),
                    value = row.value,
                    colors = colors,
                    description = strings.resolve(LABELLED_KEY, listOf(row.label, row.value)),
                    onClick = row.link?.let { link -> { onAction(link) } },
                )
            }
            // One icon per group: a repeated glyph would read as separate topics.
            content.accessibility.forEachIndexed { index, row ->
                FactRow(
                    icon = ShellIcons.Wheelchair.takeIf { index == 0 },
                    value = strings.resolve(LABELLED_KEY, listOf(row.label, row.value)),
                    colors = colors,
                    onClick = row.link?.let { link -> { onAction(link) } },
                )
            }
            content.attributes.forEachIndexed { index, row ->
                FactRow(
                    icon = ShellIcons.Tag.takeIf { index == 0 },
                    value = strings.resolve(LABELLED_KEY, listOf(row.label, row.value)),
                    colors = colors,
                    onClick = row.link?.let { link -> { onAction(link) } },
                )
            }
        }
    }
}

/**
 * The part of the screen that stays map, so the opened place shows above its
 * card. At a large font scale the sheet needs that height for its own rows.
 */
@Composable
private fun mapReserve(): Dp =
    if (LocalDensity.current.fontScale > MAP_RESERVE_MAX_FONT_SCALE) {
        0.dp
    } else {
        (LocalConfiguration.current.screenHeightDp * MAP_RESERVE_FRACTION).dp
    }

@Suppress("ktlint:standard:function-naming")
@Composable
private fun CardHeader(
    content: PlaceCardContent,
    strings: Strings,
    colors: ShellColors,
    onClose: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(HEADER_GAP_DP.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content.name?.let { name ->
            BasicText(
                text = name,
                style =
                    TextStyle(
                        color = colors.ink,
                        fontSize = TITLE_FONT_SP.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                maxLines = TITLE_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
                // The name takes what the close button leaves, so a long one wraps instead of pushing it out.
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        SheetCloseButton(label = strings.resolve(CLOSE_DESCRIPTION), onClick = onClose)
    }
}

/** The category in its colour, the distance, and the time behind the profile's glyph. It wraps at a large font. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun KindLine(
    content: PlaceCardContent,
    eta: PlaceCardEta?,
    routeColor: Color,
    modeIcon: Painter,
) {
    if (content.kind == null && eta == null) {
        return
    }
    val colors = LocalShellColors.current
    val style = TextStyle(color = colors.muted, fontSize = DETAIL_FONT_SP.sp)
    val line =
        buildAnnotatedString {
            content.kind?.let { kind ->
                withStyle(SpanStyle(color = content.iconKey.tint(colors), fontWeight = FontWeight.SemiBold)) { append(kind) }
            }
            eta?.let {
                if (length > 0) append(SEPARATOR)
                append(it.distanceText)
                if (it.timeText != null) append(SEPARATOR)
            }
        }
    FlowRow(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text = line, style = style)
        eta?.timeText?.let { time ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = modeIcon,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(routeColor),
                    modifier = Modifier.padding(end = MODE_ICON_GAP_DP.dp).size(MODE_ICON_DP.dp).clearAndSetSemantics {},
                )
                BasicText(text = time, style = style)
            }
        }
    }
}

/**
 * "Open · closes 22:00 · daily 08:00-22:00". Hours the app cannot read are
 * shown as the mapper wrote them, without a state.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun OpeningLine(
    content: PlaceCardContent,
    colors: ShellColors,
) {
    val hours = content.openingHours ?: return
    val stateColor =
        when (content.open) {
            true -> colors.accent
            false -> colors.danger
            null -> colors.muted
        }
    Row(
        modifier = Modifier.padding(top = OPENING_TOP_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(OPENING_ICON_GAP_DP.dp),
    ) {
        ShellIcon(ShellIcons.Clock, stateColor, Modifier.padding(top = OPENING_ICON_TOP_DP.dp).size(OPENING_ICON_DP.dp))
        BasicText(
            text =
                buildAnnotatedString {
                    if (content.open != null) {
                        content.openingState?.let { state ->
                            withStyle(SpanStyle(color = stateColor, fontWeight = FontWeight.SemiBold)) { append(state.value) }
                            append(SEPARATOR)
                        }
                        content.openingChange?.let { append(it + SEPARATOR) }
                    }
                    withStyle(SpanStyle(color = colors.muted)) { append(hours.value) }
                },
            style = TextStyle(color = colors.ink, fontSize = OPENING_FONT_SP.sp),
            maxLines = OPENING_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One fact behind its icon, with [caption] under it and [trailing] at the end.
 * A row without [icon] continues the group above it and keeps its indent.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun FactRow(
    icon: ImageVector?,
    value: String,
    colors: ShellColors,
    caption: String? = null,
    description: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = FACT_ROW_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = if (onClick == null) FACT_ROW_DP.dp else MapControlMetrics.TAP_TARGET_DP.dp)
                    .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
                    .then(if (description == null) Modifier else Modifier.clearAndSetSemantics { contentDescription = description })
                    .padding(vertical = FACT_PADDING_DP.dp),
            horizontalArrangement = Arrangement.spacedBy(FACT_GAP_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(FACT_ICON_DP.dp)) {
                icon?.let { ShellIcon(it, colors.muted, Modifier.size(FACT_ICON_DP.dp)) }
            }
            Column {
                BasicText(text = value, style = TextStyle(color = colors.ink, fontSize = FACT_FONT_SP.sp))
                caption?.let { BasicText(text = it, style = TextStyle(color = colors.muted, fontSize = CAPTION_FONT_SP.sp)) }
            }
        }
        trailing()
    }
}

/** One notation at a time: a tap on the row shows the next one, and Copy takes the one shown. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun CoordinateRow(
    rows: List<PlaceCardRow>,
    copyLink: PlaceCardLink?,
    strings: Strings,
    colors: ShellColors,
    onAction: (PlaceCardLink) -> Unit,
) {
    if (rows.isEmpty()) {
        return
    }
    var shown by remember(rows) { mutableIntStateOf(0) }
    val row = rows[shown]
    val next = (shown + 1) % rows.size
    FactRow(
        icon = ShellIcons.Gps,
        value = row.value,
        caption = if (rows.size == 1) row.label else strings.resolve(NEXT_NOTATION_KEY, listOf(row.label, rows[next].label)),
        colors = colors,
        onClick = if (rows.size == 1) null else ({ shown = next }),
    ) {
        copyLink?.let { link ->
            RoundIconButton(icon = ShellIcons.Copy, label = strings.resolve(COPY_DESCRIPTION), tint = colors.ink) {
                onAction(copiedNotation(link, rows, shown))
            }
        }
    }
}

/** The first notation keeps the link the card was built with; another one copies its own text. */
internal fun copiedNotation(
    link: PlaceCardLink,
    rows: List<PlaceCardRow>,
    shown: Int,
): PlaceCardLink = if (shown == 0) link else link.copy(target = rows[shown].value)

private fun contactIcon(action: PlaceCardAction?): ImageVector =
    when (action) {
        PlaceCardAction.CALL -> ShellIcons.Phone
        PlaceCardAction.SEND_EMAIL -> ShellIcons.Mail
        else -> ShellIcons.Globe
    }

/** The one filled button, in the colour of the profile the route will use. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun RouteButton(
    label: String,
    fill: Color,
    colors: ShellColors,
    onClick: () -> Unit,
) {
    val ink = inkOn(fill, colors)
    val style = TextStyle(color = ink, fontSize = ROUTE_FONT_SP.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = ROUTE_HEIGHT_DP.dp)
                .background(fill, RoundedCornerShape(ROUTE_CORNER_DP.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ROUTE_PADDING_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        val slot = maxWidth - ROUTE_ICON_DP.dp - ROUTE_ICON_GAP_DP.dp
        val measurer = rememberTextMeasurer()
        val fittedSp =
            fitFontSp(with(LocalDensity.current) { slot.roundToPx() }, ROUTE_FONT_SP.toFloat()) { sp ->
                measurer.measure(label, style.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width
            }
        Row(
            horizontalArrangement = Arrangement.spacedBy(ROUTE_ICON_GAP_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ShellIcon(ShellIcons.Route, ink, Modifier.size(ROUTE_ICON_DP.dp))
            BasicText(text = label, style = style.copy(fontSize = fittedSp.sp), softWrap = false, maxLines = 1)
        }
    }
}

/**
 * The row of Save, Share and Open tiles above the pinned Route action, each an
 * icon over its label. The labels share one size, which shrinks only when the
 * longest overruns its tile. The saved state keeps the slot of Save and opens
 * the saved places.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun Tiles(
    tiles: List<PlaceCardTile>,
    colors: ShellColors,
    openSavedLabel: String,
    onSave: () -> Unit,
    onOpenSaved: () -> Unit,
    onAction: (PlaceCardLink) -> Unit,
) {
    if (tiles.isEmpty()) {
        return
    }
    val style = TextStyle(color = colors.ink, fontSize = TILE_FONT_SP.sp, fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints {
        val slot = tileLabelSlot(maxWidth, tiles.size)
        val fittedSp =
            fitFontSp(with(density) { slot.roundToPx() }, TILE_FONT_SP.toFloat()) { sp ->
                tiles.maxOf { measurer.measure(it.label, style.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width }
            }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TILE_GAP_DP.dp),
        ) {
            tiles.forEach { tile ->
                Tile(
                    tile = tile,
                    colors = colors,
                    labelStyle = style.copy(fontSize = fittedSp.sp),
                    modifier = Modifier.weight(1f),
                    openSavedLabel = openSavedLabel,
                    onClick = tileEffect(tile, onSave, onOpenSaved, onAction),
                )
            }
        }
    }
}

/** What a tap on [tile] runs. */
internal fun tileEffect(
    tile: PlaceCardTile,
    onSave: () -> Unit,
    onOpenSaved: () -> Unit,
    onAction: (PlaceCardLink) -> Unit,
): () -> Unit =
    when (tile.action) {
        PlaceCardTileAction.Save -> onSave
        PlaceCardTileAction.Saved -> onOpenSaved
        PlaceCardTileAction.Share, PlaceCardTileAction.Open -> { -> tile.link?.let(onAction) ?: Unit }
    }

/** The width inside the padding of one of [count] equal tiles in a row [rowWidth] wide. */
internal fun tileLabelSlot(
    rowWidth: Dp,
    count: Int,
): Dp = (rowWidth - TILE_GAP_DP.dp * (count - 1)) / count - (TILE_PADDING_DP * 2).dp

@Suppress("ktlint:standard:function-naming")
@Composable
private fun Tile(
    tile: PlaceCardTile,
    colors: ShellColors,
    labelStyle: TextStyle,
    openSavedLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val saved = tile.action == PlaceCardTileAction.Saved
    Column(
        modifier =
            modifier
                .heightIn(min = TILE_TARGET_DP.dp)
                .background(colors.soft, RoundedCornerShape(TILE_CORNER_DP.dp))
                .clickable(role = Role.Button, onClickLabel = openSavedLabel.takeIf { saved }, onClick = onClick)
                // TalkBack speaks the state when the save succeeds.
                .semantics { if (saved) liveRegion = LiveRegionMode.Polite }
                .padding(TILE_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(TILE_ICON_GAP_DP.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ShellIcon(tileIcon(tile.action), colors.ink, Modifier.size(TILE_ICON_DP.dp))
        BasicText(text = tile.label, style = labelStyle, softWrap = false, maxLines = 1)
    }
}

// ShellIcons has no bookmark/share/open glyph, and the icon set belongs to
// plugin-ui-api. These three vectors follow the place-card prototype paths so
// the shell can draw its own tiles without editing another module.
private val SAVE_TILE_ICON =
    tileIcon("place_card_save") {
        stroked { bookmark() }
    }

private val SAVED_TILE_ICON =
    tileIcon("place_card_saved") {
        stroked(filled = true) { bookmark() }
    }

private val SHARE_TILE_ICON =
    tileIcon("place_card_share") {
        stroked {
            moveTo(12f, 15f)
            lineTo(12f, 4f)
            moveTo(8f, 8f)
            lineTo(12f, 4f)
            lineTo(16f, 8f)
            moveTo(5f, 13f)
            lineTo(5f, 19.5f)
            lineTo(19f, 19.5f)
            lineTo(19f, 13f)
        }
    }

private val OPEN_TILE_ICON =
    tileIcon("place_card_open") {
        stroked {
            moveTo(14f, 4.5f)
            lineTo(19.5f, 4.5f)
            lineTo(19.5f, 10f)
            moveTo(19.5f, 4.5f)
            lineTo(11f, 13f)
            moveTo(18f, 14f)
            lineTo(18f, 18.5f)
            lineTo(5.5f, 18.5f)
            lineTo(5.5f, 6f)
            lineTo(10f, 6f)
        }
    }

private fun tileIcon(action: PlaceCardTileAction): ImageVector =
    when (action) {
        PlaceCardTileAction.Save -> SAVE_TILE_ICON
        PlaceCardTileAction.Saved -> SAVED_TILE_ICON
        PlaceCardTileAction.Share -> SHARE_TILE_ICON
        PlaceCardTileAction.Open -> OPEN_TILE_ICON
    }

private fun tileIcon(
    name: String,
    build: ImageVector.Builder.() -> Unit,
): ImageVector =
    ImageVector
        .Builder(
            name = name,
            defaultWidth = TILE_ICON_DP.dp,
            defaultHeight = TILE_ICON_DP.dp,
            viewportWidth = TILE_VIEWPORT,
            viewportHeight = TILE_VIEWPORT,
        ).apply(build)
        .build()

private fun PathBuilder.bookmark() {
    moveTo(7f, 3.5f)
    lineTo(17f, 3.5f)
    lineTo(17f, 21f)
    lineTo(12f, 17f)
    lineTo(7f, 21f)
    close()
}

private fun ImageVector.Builder.stroked(
    filled: Boolean = false,
    block: PathBuilder.() -> Unit,
) {
    path(
        fill = if (filled) SolidColor(Color.White) else null,
        stroke = SolidColor(Color.White),
        strokeLineWidth = TILE_ICON_STROKE,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    ) { block() }
}

private const val CLOSE_DESCRIPTION = "place_card_close"
private const val PANE_TITLE_KEY = "place_card_pane_title"
private const val OPEN_SAVED_KEY = "map_sheet_saved_all_description"
private const val COPY_DESCRIPTION = "share.copy_coordinates"
private const val NEXT_NOTATION_KEY = "place_card_coordinate_next"
private const val LABELLED_KEY = "place_card_labelled"
private const val SEPARATOR = " · "

private const val SHEET_CHROME_HEIGHT_DP = 300
private const val MAP_RESERVE_FRACTION = 0.36f
private const val MAP_RESERVE_MAX_FONT_SCALE = 1.4f
private const val HEADER_GAP_DP = 8
private const val TITLE_FONT_SP = 22
private const val TITLE_MAX_LINES = 3
private const val DETAIL_FONT_SP = 14
private const val MODE_ICON_DP = 16
private const val MODE_ICON_GAP_DP = 4
private const val OPENING_TOP_DP = 8
private const val OPENING_ICON_GAP_DP = 6
private const val OPENING_ICON_DP = 17
private const val OPENING_ICON_TOP_DP = 1
private const val OPENING_FONT_SP = 14
private const val OPENING_MAX_LINES = 4
private const val FACT_ROW_DP = 40
private const val FACT_PADDING_DP = 6
private const val FACT_GAP_DP = 12
private const val FACT_ICON_DP = 20
private const val FACT_FONT_SP = 15
private const val CAPTION_FONT_SP = 12
private const val TILE_TARGET_DP = 58
private const val TILE_CORNER_DP = 16
private const val TILE_GAP_DP = 8
private const val TILE_PADDING_DP = 4
private const val TILE_ICON_GAP_DP = 3
private const val TILE_ICON_DP = 21
private const val TILE_VIEWPORT = 24f
private const val TILE_ICON_STROKE = 2f
private const val TILE_FONT_SP = 13
private const val ROUTE_HEIGHT_DP = 50
private const val ROUTE_CORNER_DP = 25
private const val ROUTE_PADDING_DP = 16
private const val ROUTE_ICON_DP = 19
private const val ROUTE_ICON_GAP_DP = 8
private const val ROUTE_FONT_SP = 17
