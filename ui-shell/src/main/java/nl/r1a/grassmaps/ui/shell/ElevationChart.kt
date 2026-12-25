package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.DarkShellColors
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartAxis
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartRange
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartState
import nl.r1a.grassmaps.plugin.ui.api.LightShellColors
import nl.r1a.grassmaps.plugin.ui.api.OutlineColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.chipOutline
import java.time.ZoneId
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * The round-10 elevation chart (T-0404), drawn from the analysis engine's
 * profile. It sits behind a Details toggle; the axis chips stay beside the
 * chart, as the design places them.
 *
 * With [onRange] the chart is also the range selector (T-0405): a drag across
 * the plot reports the selected distance range, and the chart draws the band
 * and its two handles for the range in [ElevationChartState.selection]. A
 * chart without [onRange] stays read-only, as the route preview's does.
 *
 * Colours are the validated round-10 palette: seven stops from the steepest
 * descent to the steepest climb on the hike scale, a hairline grid and a dark
 * line over the filled area. The area is coloured by slope by default; the
 * colour chips beside the axis chips switch it to the track's own altitude,
 * which maps the lowest to highest sample onto the same seven stops. The
 * design draws no colour selector and no elevation ramp, so both the chip row
 * and the normalisation are ours (T-0408). The light and dark palettes are two
 * sets of the same roles; the surface follows the theme so the chart reads on
 * either.
 */
internal data class ElevationChartPalette(
    val surface: Color,
    val line: Color,
    val grid: Color,
    val label: Color,
    val slope: List<Color>,
    val chip: Color,
    /** The shell tokens: the chips stroke with [OutlineColors.chip]. */
    val tokens: ShellColors,
    val chipText: Color,
    val chipSelected: Color,
    val chipSelectedText: Color,
    val bandFill: Color,
    val bandBorder: Color,
    val bandHandle: Color,
)

/** The validated round-10 chart palette for the given theme. */
internal fun elevationChartPalette(dark: Boolean): ElevationChartPalette = if (dark) DARK_PALETTE else LIGHT_PALETTE

/**
 * The round-10 surface and way-type colours (T-0406), in the given theme.
 *
 * Ground and Path are the same green and Gravel and Track the same amber in both
 * themes, because the design shares one colour per material and one per way
 * class rather than inventing a fifth one. Steps has no entry: it is drawn as
 * the design's stripes, not as a colour.
 */
internal fun elevationStripColour(
    band: ElevationStripBand,
    dark: Boolean,
): Color = (if (dark) DARK_STRIP_BANDS else LIGHT_STRIP_BANDS).getValue(band)

/** The colour of the design's 45° stripes, light or dark (T-0406). */
internal fun elevationStripStripeColour(dark: Boolean): Color = if (dark) STRIPE_DARK else STRIPE_LIGHT

/** The tones of the percentages block under the strips (T-0406). */
internal data class ElevationStripSummaryPalette(
    val surface: Color,
    val label: Color,
    val value: Color,
)

/** The percentages block's tones; the design draws it in both themes (T-0406). */
internal fun elevationStripSummaryPalette(dark: Boolean): ElevationStripSummaryPalette = if (dark) DARK_SUMMARY else LIGHT_SUMMARY

private val LIGHT_STRIP_BANDS =
    mapOf(
        ElevationStripBand.Asphalt to Color(0xFF4A3AA7),
        ElevationStripBand.Paving to Color(0xFFE87BA4),
        ElevationStripBand.Ground to Color(0xFF008300),
        ElevationStripBand.Gravel to Color(0xFFEDA100),
        ElevationStripBand.Street to Color(0xFF2A78D6),
        ElevationStripBand.Footway to Color(0xFFE87BA4),
        ElevationStripBand.Path to Color(0xFF008300),
        ElevationStripBand.Track to Color(0xFFEDA100),
    )

private val DARK_STRIP_BANDS =
    mapOf(
        ElevationStripBand.Asphalt to Color(0xFF9085E9),
        ElevationStripBand.Paving to Color(0xFFD55181),
        ElevationStripBand.Ground to Color(0xFF008300),
        ElevationStripBand.Gravel to Color(0xFFC98500),
        ElevationStripBand.Street to Color(0xFF3987E5),
        ElevationStripBand.Footway to Color(0xFFD55181),
        ElevationStripBand.Path to Color(0xFF008300),
        ElevationStripBand.Track to Color(0xFFC98500),
    )

private val STRIPE_LIGHT = Color(0xFF202124)
private val STRIPE_DARK = Color(0xFFE8EAED)

private val LIGHT_SUMMARY =
    ElevationStripSummaryPalette(
        surface = Color(0xFFF2F1EE),
        label = LightShellColors.muted,
        value = Color(0xFF202124),
    )

private val DARK_SUMMARY =
    ElevationStripSummaryPalette(
        surface = Color(0xFF2F343A),
        label = Color(0xFF9AA0A6),
        value = Color(0xFFE8EAED),
    )

private val LIGHT_PALETTE =
    ElevationChartPalette(
        surface = Color(0xFFFFFFFF),
        line = Color(0xFF202124),
        grid = Color(0x14000000),
        label = LightShellColors.muted,
        slope =
            listOf(
                Color(0xFF0D366B),
                Color(0xFF256ABF),
                Color(0xFF6DA7EC),
                Color(0xFFD8D6D0),
                Color(0xFFEE8C80),
                Color(0xFFD9473E),
                Color(0xFF8F1D1A),
            ),
        chip = Color(0xFFFFFFFF),
        tokens = LightShellColors,
        chipText = Color(0xFF202124),
        chipSelected = Color(0xFF202124),
        chipSelectedText = Color(0xFFFFFFFF),
        bandFill = Color(0x14202124),
        bandBorder = Color(0x80202124),
        bandHandle = Color(0xFF202124),
    )

private val DARK_PALETTE =
    ElevationChartPalette(
        surface = Color(0xFF24282D),
        line = Color(0xFFE8EAED),
        grid = Color(0x1AFFFFFF),
        label = Color(0xFF9AA0A6),
        slope =
            listOf(
                Color(0xFFB7D3F6),
                Color(0xFF5598E7),
                Color(0xFF1F5AA3),
                Color(0xFF7C7F84),
                Color(0xFFB03A34),
                Color(0xFFEE6F65),
                Color(0xFFFFC4BC),
            ),
        chip = Color(0x00000000),
        tokens = DarkShellColors,
        chipText = Color(0xFFE8EAED),
        chipSelected = Color(0xFFFFFFFF),
        chipSelectedText = Color(0xFF202124),
        bandFill = Color(0x1FFFFFFF),
        bandBorder = Color(0x80E8EAED),
        bandHandle = Color(0xFFE8EAED),
    )

/**
 * The chart card: the title and axis chips above the plot, nothing else. A
 * profile with no drawable samples draws nothing at all.
 */
@Suppress("ktlint:standard:function-naming")
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElevationChart(
    state: ElevationChartState,
    strings: Strings,
    dark: Boolean,
    onAxis: (ElevationChartAxis) -> Unit,
    modifier: Modifier = Modifier,
    locale: Locale = Locale.getDefault(),
    zone: ZoneId = ZoneId.systemDefault(),
    onRange: ((ElevationChartRange?) -> Unit)? = null,
    units: UnitSystem = UnitSystem.Metric,
    showColour: Boolean = true,
    showAlong: Boolean = false,
    summary: String? = null,
    onClearRange: (() -> Unit)? = null,
) {
    var colour by remember { mutableStateOf(ElevationChartColour.Slope) }
    val content =
        remember(state, strings, locale, zone, colour, units, showColour) {
            elevationChartContent(state, strings, locale, zone, colour, units, showColour)
        }
    if (content == null) {
        return
    }
    val palette = elevationChartPalette(dark)
    val latestState by rememberUpdatedState(state)
    val latestOnRange by rememberUpdatedState(onRange)
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(CHART_CORNER_DP.dp))
                .padding(CHART_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(CHART_GAP_DP.dp),
    ) {
        if (showAlong) {
            // The round-10 route details puts the axis chips under SHOW ALONG and
            // the engine's up/down/steepest summary beside the Elevation title.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = strings.resolve(SHOW_ALONG_KEY).uppercase(locale),
                    style = sectionStyle(palette),
                )
                Box(Modifier.weight(1f))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                ) {
                    content.axes.forEach { chip ->
                        ElevationChip(
                            label = chip.label,
                            selected = chip.selected,
                            palette = palette,
                            onClick = { onAxis(chip.axis) },
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(text = content.title.uppercase(locale), style = sectionStyle(palette))
                if (summary != null) {
                    Box(Modifier.weight(1f))
                    BasicText(
                        text = summary,
                        style = TextStyle(color = palette.label, fontSize = SUMMARY_FONT_SP.sp),
                    )
                }
            }
        } else {
            BasicText(text = content.title.uppercase(locale), style = sectionStyle(palette))
            // One axis is no choice: a line without times has only its distance.
            if (content.axes.size > 1) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                ) {
                    content.axes.forEach { chip ->
                        ElevationChip(
                            label = chip.label,
                            selected = chip.selected,
                            palette = palette,
                            onClick = { onAxis(chip.axis) },
                        )
                    }
                }
            }
            if (showColour) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
                ) {
                    content.colours.forEach { chip ->
                        ElevationChip(
                            label = chip.label,
                            selected = chip.selected,
                            palette = palette,
                            onClick = { colour = chip.colour },
                        )
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier =
                    Modifier
                        .widthIn(min = Y_LABEL_WIDTH_DP.dp)
                        .height(PLOT_HEIGHT_DP.dp)
                        .padding(end = LABEL_GAP_DP.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                content.yTicks.forEach { tick ->
                    BasicText(
                        text = tick.label,
                        style = TextStyle(color = palette.label, fontSize = LABEL_FONT_SP.sp),
                        softWrap = false,
                    )
                }
            }
            val drag =
                if (onRange == null) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        var anchor: Float? = null
                        detectDragGestures(
                            onDragStart = { offset ->
                                anchor = (offset.x / size.width).coerceIn(0f, 1f)
                            },
                            onDragCancel = { anchor = null },
                            onDragEnd = { anchor = null },
                            onDrag = { change, _ ->
                                val start = anchor ?: return@detectDragGestures
                                change.consume()
                                val callback = latestOnRange ?: return@detectDragGestures
                                val selected = selectedRange(latestState, start, change.position.x / size.width)
                                if (selected != null) {
                                    callback(selected)
                                }
                            },
                        )
                    }
                }
            Canvas(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(PLOT_HEIGHT_DP.dp)
                        .semantics { contentDescription = content.title }
                        .then(drag),
            ) {
                val width = size.width
                val height = size.height
                content.yTicks.forEach { tick ->
                    val y = tick.fraction * height
                    drawLine(
                        color = palette.grid,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = GRID_STROKE_PX,
                    )
                }
                content.fills.forEach { fill ->
                    val colourAtBin = palette.slope[fill.bin.coerceIn(0, palette.slope.lastIndex)]
                    val path =
                        Path().apply {
                            moveTo(fill.startFraction * width, height)
                            lineTo(fill.startFraction * width, fill.startY * height)
                            lineTo(fill.endFraction * width, fill.endY * height)
                            lineTo(fill.endFraction * width, height)
                            close()
                        }
                    drawPath(path, colourAtBin)
                }
                val line =
                    Path().apply {
                        content.line.forEachIndexed { index, point ->
                            if (index == 0) {
                                moveTo(point.x * width, point.y * height)
                            } else {
                                lineTo(point.x * width, point.y * height)
                            }
                        }
                    }
                drawPath(line, palette.line, style = Stroke(width = LINE_STROKE_PX))
                content.band?.let { band -> drawBand(band, palette, width, height) }
            }
        }
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = Y_LABEL_WIDTH_DP.dp + LABEL_GAP_DP.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            content.xTicks.forEach { tick ->
                BasicText(text = tick.label, style = TextStyle(color = palette.label, fontSize = LABEL_FONT_SP.sp))
            }
        }
        ElevationChartScaleLegend(
            legend = content.legend,
            palette = palette,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(start = Y_LABEL_WIDTH_DP.dp + LABEL_GAP_DP.dp),
        )
        // The round-10 details carry the range row under the legend and above
        // the strips. A chart without a Clear action draws no row: the track
        // analysis view composes its own from the same engine statistics.
        if (onClearRange != null) {
            val rangeRow =
                remember(state, strings, locale, units) {
                    trackAnalysisRangeRow(state, strings, locale, units)
                }
            if (rangeRow != null) {
                ElevationRangeRow(row = rangeRow, onClear = onClearRange)
            }
        }
        val strips = remember(state, strings, locale) { elevationStripRows(state, strings, locale) }
        if (strips.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(STRIP_ROW_GAP_DP.dp)) {
                strips.forEach { strip ->
                    StripRow(row = strip, dark = dark, palette = palette, locale = locale)
                }
                StripSummary(rows = strips, dark = dark)
            }
        }
    }
}

/**
 * The selected range's line and its Clear action, as the round-10 route
 * details draw them. The text is the engine's own range statistics; the only
 * thing this row adds is the action that drops the user's drag selection.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun ElevationRangeRow(
    row: TrackRangeRow,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
    ) {
        BasicText(
            text = row.text,
            modifier = Modifier.weight(1f),
            style = TextStyle(color = ROUTE_STATUS_COLOR, fontSize = CHIP_FONT_SP.sp),
        )
        BasicText(
            text = row.clearLabel,
            style =
                TextStyle(
                    color = ROUTE_ACTION_COLOR,
                    fontSize = CHIP_FONT_SP.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
            modifier =
                Modifier
                    .clickable(role = Role.Button, onClick = onClear)
                    .sizeIn(minWidth = MapControlMetrics.TAP_TARGET_DP.dp, minHeight = MapControlMetrics.TAP_TARGET_DP.dp)
                    .padding(horizontal = CHIP_PADDING_HORIZONTAL_DP.dp)
                    .semantics { contentDescription = row.clearLabel },
        )
    }
}

/**
 * The scale under the plot: the seven stops side by side, then the caption the
 * chosen mode uses. The bar is the same ramp in both modes, so a user can read
 * a filled slice's colour against it.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun ElevationChartScaleLegend(
    legend: ElevationChartLegend,
    palette: ElevationChartPalette,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(LEGEND_CAPTION_GAP_DP.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(LEGEND_BAR_HEIGHT_DP.dp)
                    .clip(RoundedCornerShape(LEGEND_BAR_CORNER_DP.dp)),
        ) {
            legend.bins.forEach { bin ->
                Box(
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(palette.slope[bin.coerceIn(0, palette.slope.lastIndex)]),
                )
            }
        }
        BasicText(
            text = legend.caption,
            style = TextStyle(color = palette.label, fontSize = LEGEND_FONT_SP.sp),
        )
    }
}

/**
 * One strip: the class title, its legend, and the strip itself drawn over the
 * chart's own plot width so a boundary sits under the elevation it ends.
 *
 * A piece shorter than the design's 2 px gap is not drawn; the legend still
 * counts it, because the percentage comes from the distance, not from the
 * pixels.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun StripRow(
    row: ElevationStripRow,
    dark: Boolean,
    palette: ElevationChartPalette,
    locale: Locale,
) {
    Column(verticalArrangement = Arrangement.spacedBy(STRIP_LEGEND_GAP_DP.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText(
                text = row.title.uppercase(locale),
                modifier = Modifier.width(STRIP_TITLE_WIDTH_DP.dp),
                style =
                    TextStyle(
                        color = palette.label,
                        fontSize = STRIP_TITLE_FONT_SP.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = TITLE_LETTER_SPACING_SP.sp,
                    ),
            )
            StripLegend(entries = row.legend, dark = dark, palette = palette, modifier = Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(Y_LABEL_WIDTH_DP.dp + LABEL_GAP_DP.dp))
            Canvas(
                modifier =
                    Modifier
                        .weight(1f)
                        .height(STRIP_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(STRIP_CORNER_DP.dp))
                        .semantics { contentDescription = row.title },
            ) {
                val gap = STRIP_SEGMENT_GAP_DP.dp.toPx()
                row.pieces.forEachIndexed { index, piece ->
                    val start = piece.startFraction * size.width
                    val end =
                        (piece.endFraction * size.width).let { boundary ->
                            if (index == row.pieces.lastIndex) boundary else boundary - gap
                        }
                    if (end - start > 0f) {
                        drawStripPiece(piece = piece, start = start, end = end, dark = dark, palette = palette)
                    }
                }
            }
        }
    }
}

/** The legend: one swatch and one label per class that occurs, in distance order. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("ktlint:standard:function-naming")
@Composable
private fun StripLegend(
    entries: List<ElevationStripLegendEntry>,
    dark: Boolean,
    palette: ElevationChartPalette,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(LEGEND_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(LEGEND_ROW_GAP_DP.dp),
    ) {
        entries.forEach { entry ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(LEGEND_SWATCH_GAP_DP.dp),
            ) {
                Canvas(
                    modifier =
                        Modifier
                            .size(LEGEND_SWATCH_DP.dp)
                            .clip(RoundedCornerShape(LEGEND_SWATCH_CORNER_DP.dp)),
                ) {
                    if (entry.band.isStriped) {
                        drawStripedSurface(palette.surface, elevationStripStripeColour(dark), 0f, size.width)
                    } else {
                        drawRect(elevationStripColour(entry.band, dark))
                    }
                }
                BasicText(
                    text = entry.label,
                    style = TextStyle(color = palette.label, fontSize = LEGEND_FONT_SP.sp),
                )
            }
        }
    }
}

/** One piece of a strip: its colour, or the design's stripes on the chart's surface. */
private fun DrawScope.drawStripPiece(
    piece: ElevationStripPiece,
    start: Float,
    end: Float,
    dark: Boolean,
    palette: ElevationChartPalette,
) {
    clipRect(left = start, top = 0f, right = end, bottom = size.height) {
        if (piece.striped) {
            drawStripedSurface(palette.surface, elevationStripStripeColour(dark), start, end)
        } else {
            drawRect(
                color = elevationStripColour(piece.band, dark),
                topLeft = Offset(start, 0f),
                size = Size(end - start, size.height),
            )
        }
    }
}

/** The design's 45° stripes: a 4 dp period with a 1.6 dp stroke, over [surface]. */
private fun DrawScope.drawStripedSurface(
    surface: Color,
    stripe: Color,
    start: Float,
    end: Float,
) {
    drawRect(
        color = surface,
        topLeft = Offset(start, 0f),
        size = Size(end - start, size.height),
    )
    val height = size.height
    val period = STRIPE_PERIOD_DP.dp.toPx()
    val stroke = STRIPE_STROKE_DP.dp.toPx()
    var x = start - height
    while (x < end) {
        drawLine(
            color = stripe,
            start = Offset(x, height),
            end = Offset(x + height, 0f),
            strokeWidth = stroke,
        )
        x += period
    }
}

/** The percentages block under the two strips, as the round-10 route details draws it. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun StripSummary(
    rows: List<ElevationStripRow>,
    dark: Boolean,
) {
    val palette = elevationStripSummaryPalette(dark)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(palette.surface, RoundedCornerShape(STRIP_SUMMARY_CORNER_DP.dp))
                .padding(horizontal = STRIP_SUMMARY_PADDING_HORIZONTAL_DP.dp, vertical = STRIP_SUMMARY_PADDING_VERTICAL_DP.dp),
        verticalArrangement = Arrangement.spacedBy(STRIP_SUMMARY_LINE_GAP_DP.dp),
    ) {
        rows.forEach { row ->
            BasicText(
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(color = palette.value, fontWeight = FontWeight.Bold)) {
                            append(row.title)
                        }
                        append(STRIP_SEPARATOR)
                        append(row.summary)
                    },
                style = TextStyle(color = palette.label, fontSize = STRIP_SUMMARY_FONT_SP.sp),
            )
        }
    }
}

/**
 * The selected range's distance when a drag runs from [anchor] to [current],
 * both fractions across the plot. Null when the drag is too short to be a
 * range, which leaves the previous selection alone.
 */
private fun selectedRange(
    state: ElevationChartState,
    anchor: Float,
    current: Float,
): ElevationChartRange? {
    val low = min(anchor.coerceIn(0f, 1f), current.coerceIn(0f, 1f))
    val high = max(anchor.coerceIn(0f, 1f), current.coerceIn(0f, 1f))
    if (high - low < MINIMUM_RANGE_SHARE) {
        return null
    }
    val start = elevationDistanceAt(state, low) ?: return null
    val end = elevationDistanceAt(state, high) ?: return null
    if (end - start <= 0.0) {
        return null
    }
    return ElevationChartRange(startMeters = start, endMeters = end)
}

/** The design's selection band: a faint fill, a dashed edge and a handle at each end. */
private fun DrawScope.drawBand(
    band: ElevationChartBand,
    palette: ElevationChartPalette,
    width: Float,
    height: Float,
) {
    val left = (band.startFraction * width).coerceIn(0f, width)
    val right = (band.endFraction * width).coerceIn(0f, width)
    if (right - left <= 0f) {
        return
    }
    drawRect(
        color = palette.bandFill,
        topLeft = Offset(left, 0f),
        size = Size(right - left, height),
    )
    drawRect(
        color = palette.bandBorder,
        topLeft = Offset(left, 0f),
        size = Size(right - left, height),
        style =
            Stroke(
                width = BAND_BORDER_DP.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(DASH_ON_DP.dp.toPx(), DASH_OFF_DP.dp.toPx())),
            ),
    )
    val handleWidth = HANDLE_WIDTH_DP.dp.toPx()
    val handleHeight = HANDLE_HEIGHT_DP.dp.toPx()
    val top = (height - handleHeight) / 2f
    listOf(left, right).forEach { x ->
        drawRoundRect(
            color = palette.bandHandle,
            topLeft = Offset((x - handleWidth / 2f).coerceIn(0f, width - handleWidth), top),
            size = Size(handleWidth, handleHeight),
            cornerRadius = CornerRadius(handleWidth / 2f),
        )
    }
}

/** The inverse contrast choice for a climb badge's number. */
internal fun elevationBadgeInk(background: Color): Color =
    if (contrastRatio(background, BADGE_INK_DARK) >= contrastRatio(background, BADGE_INK_LIGHT)) {
        BADGE_INK_DARK
    } else {
        BADGE_INK_LIGHT
    }

private fun contrastRatio(
    first: Color,
    second: Color,
): Double {
    val a = relativeLuminance(first)
    val b = relativeLuminance(second)
    return (max(a, b) + 0.05) / (min(a, b) + 0.05)
}

private fun relativeLuminance(color: Color): Double =
    LUMA_RED * linear(color.red) + LUMA_GREEN * linear(color.green) + LUMA_BLUE * linear(color.blue)

private fun linear(channel: Float): Double {
    val value = channel.toDouble()
    return if (value <= LINEAR_THRESHOLD) value / LINEAR_SCALE else ((value + LINEAR_OFFSET) / LINEAR_DIVISOR).pow(GAMMA)
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun ElevationChip(
    label: String,
    selected: Boolean,
    palette: ElevationChartPalette,
    onClick: () -> Unit,
) {
    val background = if (selected) palette.chipSelected else palette.chip
    val text = if (selected) palette.chipSelectedText else palette.chipText
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .chipOutline(palette.tokens, CHIP_SHAPE, selection = if (selected) palette.chipSelected else null)
                .background(background, CHIP_SHAPE)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .sizeIn(minWidth = MapControlMetrics.TAP_TARGET_DP.dp, minHeight = MapControlMetrics.TAP_TARGET_DP.dp)
                .padding(horizontal = CHIP_PADDING_HORIZONTAL_DP.dp, vertical = CHIP_PADDING_VERTICAL_DP.dp),
    ) {
        BasicText(
            text = label,
            style = TextStyle(color = text, fontSize = CHIP_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

/**
 * The row that opens and closes the analysis. The chart is behind it, so the
 * panel keeps its compact shape until the user asks for the details.
 *
 * The default ink is the route panel's on-surface token: the panel stays dark
 * in both themes, so its ink stays white. A host that draws the toggle on a
 * light surface passes that surface's ink instead.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun AnalysisDetailsToggle(
    expanded: Boolean,
    strings: Strings,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colour: Color = ROUTE_VALUE_COLOR,
) {
    val key = if (expanded) DETAILS_HIDE_KEY else DETAILS_SHOW_KEY
    Row(
        modifier =
            modifier
                .clickable(role = Role.Button, onClick = onClick)
                .sizeIn(minWidth = MapControlMetrics.TAP_TARGET_DP.dp, minHeight = MapControlMetrics.TAP_TARGET_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
    ) {
        BasicText(
            text = strings.resolve(key),
            style = TextStyle(color = colour, fontSize = DETAILS_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
        )
        // The chevron is decoration; the label is the action.
        ShellIcon(
            icon = if (expanded) ShellIcons.ChevronUp else ShellIcons.ChevronDown,
            tint = colour,
            modifier = Modifier.size(DETAILS_ICON_DP.dp),
        )
    }
}

private const val DETAILS_SHOW_KEY = "elevation_chart_details_show"
private const val DETAILS_HIDE_KEY = "elevation_chart_details_hide"

/** Shared with the details sheet's pinned Hide details action. */
internal const val ROUTE_DETAILS_HIDE_KEY = DETAILS_HIDE_KEY

private const val CHART_CORNER_DP = 12
private const val CHART_PADDING_DP = 10
private const val CHART_GAP_DP = 6
private const val PLOT_HEIGHT_DP = 140
private const val Y_LABEL_WIDTH_DP = 34
private const val LABEL_GAP_DP = 6
private const val TITLE_FONT_SP = 11
private const val SUMMARY_FONT_SP = 11
private const val TITLE_LETTER_SPACING_SP = 0.5f
private const val LABEL_FONT_SP = 10
private const val CHIP_FONT_SP = 12
private const val CHIP_GAP_DP = 6
private const val CHIP_PADDING_HORIZONTAL_DP = 10
private const val CHIP_PADDING_VERTICAL_DP = 5
private const val DETAILS_FONT_SP = 14
private const val DETAILS_ICON_DP = 18
private const val GRID_STROKE_PX = 1f
private const val LINE_STROKE_PX = 1.6f
private const val BAND_BORDER_DP = 1f
private const val DASH_ON_DP = 3f
private const val DASH_OFF_DP = 2f
private const val HANDLE_WIDTH_DP = 6f
private const val HANDLE_HEIGHT_DP = 18f

private const val STRIP_ROW_GAP_DP = 8
private const val STRIP_LEGEND_GAP_DP = 3
private const val STRIP_TITLE_WIDTH_DP = 62
private const val STRIP_TITLE_FONT_SP = 11
private const val STRIP_HEIGHT_DP = 12
private const val STRIP_CORNER_DP = 6
private const val STRIP_SEGMENT_GAP_DP = 2
private const val STRIPE_PERIOD_DP = 4f
private const val STRIPE_STROKE_DP = 1.6f
private const val LEGEND_GAP_DP = 8
private const val LEGEND_ROW_GAP_DP = 2
private const val LEGEND_SWATCH_DP = 7
private const val LEGEND_SWATCH_CORNER_DP = 2
private const val LEGEND_SWATCH_GAP_DP = 4
private const val LEGEND_FONT_SP = 11
private const val LEGEND_BAR_HEIGHT_DP = 8
private const val LEGEND_BAR_CORNER_DP = 4
private const val LEGEND_CAPTION_GAP_DP = 3
private const val STRIP_SUMMARY_CORNER_DP = 12
private const val STRIP_SUMMARY_PADDING_HORIZONTAL_DP = 11
private const val STRIP_SUMMARY_PADDING_VERTICAL_DP = 8
private const val STRIP_SUMMARY_LINE_GAP_DP = 2
private const val STRIP_SUMMARY_FONT_SP = 10.5f

/** The section label above the axis chips in the route-details composition. */
private const val SHOW_ALONG_KEY = "route_details_show_along"

/** The section label style shared by SHOW ALONG and Elevation. */
private fun sectionStyle(palette: ElevationChartPalette): TextStyle =
    TextStyle(
        color = palette.label,
        fontSize = TITLE_FONT_SP.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = TITLE_LETTER_SPACING_SP.sp,
    )

/** A drag shorter than this share of the plot is a tap, not a range. */
private const val MINIMUM_RANGE_SHARE = 0.02f

/** The two number colours a climb badge chooses between, and the sRGB constants of the choice. */
private val BADGE_INK_DARK = Color(0xFF202124)
private val BADGE_INK_LIGHT = Color(0xFFFFFFFF)
private const val LUMA_RED = 0.2126
private const val LUMA_GREEN = 0.7152
private const val LUMA_BLUE = 0.0722
private const val LINEAR_THRESHOLD = 0.03928
private const val LINEAR_SCALE = 12.92
private const val LINEAR_OFFSET = 0.055
private const val LINEAR_DIVISOR = 1.055
private const val GAMMA = 2.4

private val CHIP_SHAPE = RoundedCornerShape(20.dp)
