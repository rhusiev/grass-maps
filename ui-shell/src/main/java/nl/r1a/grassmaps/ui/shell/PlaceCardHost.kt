package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.PlaceCardLink
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.inkOn

/**
 * The place card host entry point (T-0208, bottom sheet in T-0612).
 *
 * It draws only what [placeCardContent] resolved: absent fields are missing
 * rows, never empty ones. Nothing is drawn while [card] is null, so the map
 * screen can keep it composed. The card is a bottom sheet with a handle, the
 * tiles near its foot and the Route action pinned below them. Coordinate rows
 * and the share, copy and open-in buttons arrive on the card model (T-0210);
 * a row whose entry carried a link launches it through [onAction]. [onRoute]
 * sends the place to the route planner and [onSave] stores it as a favourite.
 * [origin] is the last known position or the camera centre; with the place
 * point it gives the subtitle its distance and walking estimate (T-0612).
 * [saved] is whether the library holds the place now: its tile is then a state
 * that cannot be tapped.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun PlaceCardHost(
    card: PlaceCard?,
    strings: Strings,
    saved: Boolean = card?.saved == true,
    origin: GeoPoint? = null,
    units: UnitSystem = UnitSystem.Metric,
    topReserve: Dp = 0.dp,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onAction: (PlaceCardLink) -> Unit = {},
    onRoute: () -> Unit = {},
    onSave: () -> Unit = {},
) {
    val colors = LocalShellColors.current
    val content = card?.let { placeCardContent(it, strings, saved) } ?: return
    if (content.isEmpty) {
        return
    }
    val sheet = placeCardSheet(content, strings, origin, units)
    ShellBottomSheet(
        sheetTitle = strings.resolve(PANE_TITLE_KEY),
        onDismiss = onClose,
        modifier = modifier,
        showHandle = sheet.hasHandle,
        chromeHeight = SHEET_CHROME_HEIGHT_DP.dp,
        topReserve = topReserve,
        scrollIndicator = true,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(SHEET_SECTION_GAP_DP.dp)) {
                CardHeader(content = content, strings = strings, colors = colors, onClose = onClose)
                sheet.subtitle?.let { Line(text = it, style = secondaryStyle(colors)) }
            }
        },
        footer = {
            Tiles(
                tiles = sheet.tiles,
                colors = colors,
                onSave = onSave,
                onAction = onAction,
            )
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                        .background(colors.accent, RoundedCornerShape(ACTION_CORNER_DP.dp))
                        .clickable(role = Role.Button) { invokePlaceCardPrimary(sheet.primaryAction, onRoute) },
                contentAlignment = Alignment.Center,
            ) {
                FittedLabel(
                    text = sheet.routeLabel,
                    style =
                        TextStyle(
                            color = inkOn(colors.accent, colors),
                            fontSize = ROW_FONT_SP.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                        ),
                    modifier = Modifier.padding(horizontal = ACTION_PADDING_DP.dp).fillMaxWidth(),
                )
            }
        },
    ) {
        content.address?.let { Line(text = it, style = secondaryStyle(colors)) }
        content.openingHours?.let { row ->
            LabeledRow(label = row.label, value = row.value, colors = colors, onAction = onAction)
        }
        content.openingState?.let { row ->
            LabeledRow(label = row.label, value = row.value, colors = colors, onAction = onAction)
        }
        CoordinateSection(
            title = strings.resolve(COORDINATES_TITLE),
            rows = sheet.coordinates,
            colors = colors,
            onAction = onAction,
            copyLink = sheet.copyLink,
            copyLabel = strings.resolve(COPY_ACTION_LABEL),
        )
        Section(title = strings.resolve(CONTACT_TITLE), rows = content.contacts, colors = colors, onAction = onAction)
        Section(
            title = strings.resolve(ACCESSIBILITY_TITLE),
            rows = content.accessibility,
            colors = colors,
            onAction = onAction,
        )
        Section(title = strings.resolve(DETAILS_TITLE), rows = content.attributes, colors = colors, onAction = onAction)
    }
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
                        fontWeight = FontWeight.SemiBold,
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

@Suppress("ktlint:standard:function-naming")
@Composable
private fun Section(
    title: String,
    rows: List<PlaceCardRow>,
    colors: ShellColors,
    onAction: (PlaceCardLink) -> Unit,
    trailingAction: PlaceCardLink? = null,
    trailingLabel: String = "",
    stacked: Boolean = false,
) {
    if (rows.isEmpty()) {
        return
    }
    BasicText(
        text = title,
        style = TextStyle(color = colors.muted, fontSize = SECTION_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
    )
    rows.forEachIndexed { index, row ->
        LabeledRow(
            label = row.label,
            value = row.value,
            link = row.link,
            colors = colors,
            onAction = onAction,
            trailingAction = if (index == 0) trailingAction else null,
            trailingLabel = trailingLabel,
            stacked = stacked,
        )
    }
}

/**
 * The coordinate rows with Copy beside the first one. When a number does not
 * fit between its label and Copy, every value goes under its label, so no
 * number breaks and the rows keep one layout.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun CoordinateSection(
    title: String,
    rows: List<PlaceCardRow>,
    colors: ShellColors,
    onAction: (PlaceCardLink) -> Unit,
    copyLink: PlaceCardLink?,
    copyLabel: String,
) {
    if (rows.isEmpty()) {
        return
    }
    val copyWidth = if (copyLink == null) 0.dp else copyTargetWidth(textWidth(copyLabel, copyStyle(colors)))
    val numberWidths = rows.map { row -> row.value.split(' ').maxOf { textWidth(it, valueStyle(colors)) } }
    BoxWithConstraints {
        val stacked = coordinatesStack(maxWidth, copyWidth, numberWidths)
        Column(verticalArrangement = Arrangement.spacedBy(SHEET_SECTION_GAP_DP.dp)) {
            Section(
                title = title,
                rows = rows,
                colors = colors,
                onAction = onAction,
                trailingAction = copyLink,
                trailingLabel = copyLabel,
                stacked = stacked,
            )
        }
    }
}

/** Whether one of [numberWidths] overruns its value column; [copyWidth] narrows only the first row. */
internal fun coordinatesStack(
    rowWidth: Dp,
    copyWidth: Dp,
    numberWidths: List<Dp>,
): Boolean {
    val column = rowWidth - ROW_LABEL_WIDTH_DP.dp
    return numberWidths.withIndex().any { (index, width) -> width > if (index == 0) column - copyWidth else column }
}

/** The Copy target's width beside a value, for a label [labelWidth] wide. */
internal fun copyTargetWidth(labelWidth: Dp): Dp =
    (labelWidth.coerceAtMost(COPY_LABEL_MAX_DP.dp) + (COPY_PADDING_DP * 2).dp)
        .coerceAtLeast(MapControlMetrics.TAP_TARGET_DP.dp)

/** The width of [text] on one line, at the current font scale. */
@Composable
private fun textWidth(
    text: String,
    style: TextStyle,
): Dp {
    val measured = rememberTextMeasurer().measure(text, style, softWrap = false, maxLines = 1)
    return with(LocalDensity.current) { measured.size.width.toDp() }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun LabeledRow(
    label: String,
    value: String,
    colors: ShellColors,
    link: PlaceCardLink? = null,
    onAction: (PlaceCardLink) -> Unit = {},
    trailingAction: PlaceCardLink? = null,
    trailingLabel: String = "",
    stacked: Boolean = false,
) {
    val rowModifier =
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (link == null) 0.dp else MapControlMetrics.TAP_TARGET_DP.dp)
            .then(if (link == null) Modifier else Modifier.clickable(role = Role.Button) { onAction(link) })
    if (stacked) {
        Column(modifier = rowModifier, verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicText(text = label, modifier = Modifier.weight(1f), style = secondaryStyle(colors))
                trailingAction?.let { CopyButton(trailingLabel, colors, Dp.Infinity) { onAction(it) } }
            }
            BasicText(text = value, style = valueStyle(colors))
        }
    } else {
        Row(modifier = rowModifier, verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = label,
                // A long label wraps before it touches the value.
                modifier = Modifier.width(ROW_LABEL_WIDTH_DP.dp).padding(end = ROW_LABEL_GAP_DP.dp),
                style = secondaryStyle(colors),
            )
            BasicText(text = value, modifier = Modifier.weight(1f), style = valueStyle(colors))
            trailingAction?.let { CopyButton(trailingLabel, colors, COPY_LABEL_MAX_DP.dp) { onAction(it) } }
        }
    }
}

/**
 * The Copy action at its label's own width, up to [maxLabelWidth]. A longer
 * label shrinks there, so it leaves the value beside it its column.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun CopyButton(
    text: String,
    colors: ShellColors,
    maxLabelWidth: Dp,
    onClick: () -> Unit,
) {
    val style = copyStyle(colors)
    Box(
        modifier =
            Modifier
                .sizeIn(minWidth = MapControlMetrics.TAP_TARGET_DP.dp, minHeight = MapControlMetrics.TAP_TARGET_DP.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = COPY_PADDING_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        FittedLabel(text = text, style = style, modifier = Modifier.width(textWidth(text, style).coerceAtMost(maxLabelWidth)))
    }
}

/**
 * The single row of Save, Share and Open tiles above the pinned Route action.
 * When a label does not fit beside its icon, every tile puts the icon above
 * the label. The labels share one size, which shrinks only when the longest
 * still overruns its tile. The saved state keeps its slot without the fill and
 * the tap, so it does not read as a button.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun Tiles(
    tiles: List<PlaceCardTile>,
    colors: ShellColors,
    onSave: () -> Unit,
    onAction: (PlaceCardLink) -> Unit,
) {
    if (tiles.isEmpty()) {
        return
    }
    val style = TextStyle(color = colors.ink, fontSize = TILE_FONT_SP.sp, fontWeight = FontWeight.Medium)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints {
        val slot = tileLabelSlot(maxWidth, tiles.size)
        val longest = { sp: Float ->
            tiles.maxOf { measurer.measure(it.label, style.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width }
        }
        val stacked = with(density) { longest(TILE_FONT_SP.toFloat()).toDp() } > slot - TILE_ICON_DP.dp - TILE_ICON_GAP_DP.dp
        val fittedSp = fitFontSp(with(density) { slot.roundToPx() }, TILE_FONT_SP.toFloat(), longest)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TILE_GAP_DP.dp),
        ) {
            tiles.forEach { tile ->
                Tile(
                    tile = tile,
                    colors = colors,
                    labelStyle = if (stacked) style.copy(fontSize = fittedSp.sp) else style,
                    stacked = stacked,
                    modifier = Modifier.weight(1f),
                    onClick = tileEffect(tile, onSave, onAction),
                )
            }
        }
    }
}

/** What a tap on [tile] runs; null for the saved state, which is not a control. */
internal fun tileEffect(
    tile: PlaceCardTile,
    onSave: () -> Unit,
    onAction: (PlaceCardLink) -> Unit,
): (() -> Unit)? =
    when (tile.action) {
        PlaceCardTileAction.Save -> onSave
        PlaceCardTileAction.Saved -> null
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
    stacked: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)?,
) {
    val tileModifier =
        modifier
            .heightIn(min = TILE_TARGET_DP.dp)
            .then(
                if (onClick == null) {
                    // TalkBack speaks the state when the save succeeds.
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
                } else {
                    Modifier
                        .background(colors.soft, RoundedCornerShape(ACTION_CORNER_DP.dp))
                        .clickable(role = Role.Button, onClick = onClick)
                },
            ).padding(horizontal = TILE_PADDING_DP.dp)
    val icon = @Composable { ShellIcon(tileIcon(tile.action), colors.ink, Modifier.size(TILE_ICON_DP.dp)) }
    val label = @Composable { BasicText(text = tile.label, style = labelStyle, softWrap = false, maxLines = 1) }
    if (stacked) {
        Column(
            modifier = tileModifier.padding(vertical = TILE_PADDING_DP.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            icon()
            label()
        }
    } else {
        Row(
            modifier = tileModifier,
            horizontalArrangement = Arrangement.spacedBy(TILE_ICON_GAP_DP.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            label()
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun Line(
    text: String,
    style: TextStyle,
) {
    BasicText(text = text, style = style)
}

private fun secondaryStyle(colors: ShellColors): TextStyle = TextStyle(color = colors.muted, fontSize = ROW_FONT_SP.sp)

private fun valueStyle(colors: ShellColors): TextStyle = TextStyle(color = colors.ink, fontSize = ROW_FONT_SP.sp)

private fun copyStyle(colors: ShellColors): TextStyle = TextStyle(color = colors.accent, fontSize = ACTION_FONT_SP.sp)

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

private const val CONTACT_TITLE = "place_card_contact"
private const val ACCESSIBILITY_TITLE = "place_card_accessibility"
private const val DETAILS_TITLE = "place_card_details"
private const val CLOSE_DESCRIPTION = "place_card_close"
private const val PANE_TITLE_KEY = "place_card_pane_title"

private const val SHEET_CHROME_HEIGHT_DP = 300
private const val TILE_TARGET_DP = 48
private const val TILE_GAP_DP = 8
private const val TILE_PADDING_DP = 4
private const val TILE_ICON_GAP_DP = 6
private const val TILE_ICON_DP = 20
private const val TILE_VIEWPORT = 24f
private const val TILE_ICON_STROKE = 2f
private const val TILE_FONT_SP = 13
private const val ROW_LABEL_WIDTH_DP = 132
private const val ROW_LABEL_GAP_DP = 8
private const val ACTION_CORNER_DP = 8
private const val ACTION_PADDING_DP = 16
private const val COPY_PADDING_DP = 4
private const val COPY_LABEL_MAX_DP = 80
private const val HEADER_GAP_DP = 8
private const val TITLE_FONT_SP = 20
private const val TITLE_MAX_LINES = 3
private const val SECTION_FONT_SP = 13
private const val ROW_FONT_SP = 15
private const val ACTION_FONT_SP = 12
