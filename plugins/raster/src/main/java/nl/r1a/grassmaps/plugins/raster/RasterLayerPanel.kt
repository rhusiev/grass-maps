package nl.r1a.grassmaps.plugins.raster

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.ui.api.LayerRowSpec
import nl.r1a.grassmaps.plugin.ui.api.ListChoiceChips
import nl.r1a.grassmaps.plugin.ui.api.ListIconCircle
import nl.r1a.grassmaps.plugin.ui.api.ListSwitchRow
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.fieldOutline
import kotlin.math.roundToInt

internal const val PANEL_HORIZONTAL_DP = 12
internal const val PANEL_VERTICAL_DP = 6
internal const val PANEL_GAP_DP = 8
private const val BODY_SP = 13
private const val INK_SP = 14
private const val FIELD_SP = 16
private const val EOX_2016_YEAR = 2016
private const val EOX_2018_YEAR = 2018
private const val BUTTON_SP = 15
private const val FIELD_CORNER_DP = 12
private const val FIELD_PADDING_DP = 12
private const val BUTTON_PADDING_DP = 20
private const val PERCENT_WIDTH_DP = 48
private const val SLIDER_HEIGHT_DP = 24
private val TRACK_STROKE: Dp = 4.dp
private val KNOB_RADIUS: Dp = 9.dp
private val KNOB_HOLE_RADIUS: Dp = 6.dp

/**
 * The online map's part of the Layers sheet: the switch with what enabling
 * sends, the source, its transparency and licence, and the areas saved from it.
 *
 * The panel is chrome: the app owns the privacy switch and the layer settings.
 * It offers no underlay placement, because every shipped style has an opaque
 * background and would hide the layer.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun RasterLayerPanel(
    enabled: Boolean,
    source: RasterSource,
    percent: Int,
    onEnabledChange: (Boolean) -> Unit,
    onTransparencyChange: (percent: Int, store: Boolean) -> Unit,
    onCustomSource: (String) -> Unit,
    onPresetChange: (String) -> Unit,
    areaModel: RasterAreaSectionModel,
    areaActions: RasterAreaSectionActions,
    modifier: Modifier = Modifier,
) {
    val colors = LocalShellColors.current
    val presets = RasterPresets.all
    var customChosen by remember(source) { mutableStateOf(presets.none { it.id == source.id }) }
    Column(
        modifier = modifier.padding(horizontal = PANEL_HORIZONTAL_DP.dp, vertical = PANEL_VERTICAL_DP.dp),
        verticalArrangement = Arrangement.spacedBy(PANEL_GAP_DP.dp),
    ) {
        ListSwitchRow(
            title = stringResource(R.string.map_raster_panel_title),
            checked = enabled,
            onChange = onEnabledChange,
            detail = stringResource(R.string.map_raster_sends),
            leading = { ListIconCircle(ShellIcons.Globe, colors.accent) },
        )
        if (enabled) {
            ListChoiceChips(
                labels = presets.map { sourceLabel(it) } + stringResource(R.string.map_raster_custom),
                selectedIndex = if (customChosen) presets.size else presets.indexOfFirst { it.id == source.id },
                onSelect = { index ->
                    customChosen = index == presets.size
                    presets.getOrNull(index)?.let { onPresetChange(it.id) }
                },
            )
            if (customChosen) {
                CustomSource(source, onCustomSource)
            } else if (source.id == RasterPresets.EOX_2016_ID || source.id == RasterPresets.EOX_2018_ID) {
                // One dot is 10 m, so a street is a gray blur that looks like a failed load.
                PanelText(stringResource(R.string.map_raster_satellite_detail), colors.muted)
            }
            TransparencyControl(percent = percent, onTransparencyChange = onTransparencyChange)
            source.licence?.let { LicenceLines(it) }
        }
        RasterAreaSection(areaModel, areaActions)
    }
}

/** The name a person knows a built-in source by; the licence and the map credit name its producer. */
@Composable
internal fun sourceLabel(source: RasterSource): String =
    when (source.id) {
        RasterPresets.EOX_2016_ID -> stringResource(R.string.map_raster_satellite, EOX_2016_YEAR)
        RasterPresets.EOX_2018_ID -> stringResource(R.string.map_raster_satellite, EOX_2018_YEAR)
        else -> source.displayName
    }

/** The address of the user's own tiles. The app stores it only after one tile answers. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun CustomSource(
    source: RasterSource,
    onCustomSource: (String) -> Unit,
) {
    val colors = LocalShellColors.current
    val label = stringResource(R.string.map_raster_custom_hint)
    val shape = RoundedCornerShape(FIELD_CORNER_DP.dp)
    var template by remember(source) {
        mutableStateOf(if (RasterPresets.byId(source.id) == null) source.tileUrlTemplate else "")
    }
    PanelText(label, colors.muted)
    BasicTextField(
        value = template,
        onValueChange = { template = it },
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = LayerRowSpec.ROW_MIN_HEIGHT_DP.dp)
                .clip(shape)
                .background(colors.soft)
                .fieldOutline(colors, shape)
                .padding(FIELD_PADDING_DP.dp)
                .semantics { contentDescription = label },
        textStyle = TextStyle(color = colors.ink, fontSize = FIELD_SP.sp),
        cursorBrush = SolidColor(colors.ink),
        singleLine = true,
    )
    PanelText(stringResource(R.string.map_raster_custom_terms), colors.muted)
    PanelButton(stringResource(R.string.map_raster_custom_use), enabled = template.isNotBlank()) { onCustomSource(template.trim()) }
}

/** The section's own button: quiet, because the map above already shows every other change at once. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun PanelButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            Modifier
                .heightIn(min = LayerRowSpec.ROW_MIN_HEIGHT_DP.dp)
                .clip(CircleShape)
                .background(colors.soft)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = BUTTON_PADDING_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = label,
            style =
                TextStyle(
                    color = if (enabled) colors.ink else colors.muted,
                    fontSize = BUTTON_SP.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
        )
    }
}

/**
 * The opacity slider: its name, a track the user taps or drags, and the
 * percentage in a column of its own, so the track does not change width.
 *
 * Every step of a drag updates the map, and only the value the finger leaves is
 * stored, so a drag does not write the settings file once per frame. A vertical
 * drag that starts on the track scrolls the sheet and leaves the value alone.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun TransparencyControl(
    percent: Int,
    onTransparencyChange: (percent: Int, store: Boolean) -> Unit,
) {
    val label = stringResource(R.string.map_raster_opacity)
    val colors = LocalShellColors.current
    val latest by rememberUpdatedState(onTransparencyChange)
    Row(
        horizontalArrangement = Arrangement.spacedBy(PANEL_HORIZONTAL_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PanelText(label, colors.ink)
        // The track draws at 24 dp, but the whole 48 dp row takes the tap: a
        // thin slider is the hardest control to hit on a phone.
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .heightIn(min = LayerRowSpec.ROW_MIN_HEIGHT_DP.dp)
                    .semantics {
                        contentDescription = label
                        progressBarRangeInfo = ProgressBarRangeInfo(percent.toFloat(), PERCENT_RANGE)
                        setProgress { value ->
                            latest(value.roundToInt().coerceIn(RasterTransparency.MIN_PERCENT, RasterTransparency.MAX_PERCENT), true)
                            true
                        }
                    }.pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            var value = percentAt(down.position.x, size.width)
                            val slide = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() }
                            if (slide == null) {
                                val lifted = currentEvent.changes.none { it.pressed || it.isConsumed }
                                if (lifted) {
                                    latest(value, true)
                                }
                                return@awaitEachGesture
                            }
                            value = percentAt(slide.position.x, size.width)
                            latest(value, false)
                            horizontalDrag(slide.id) { change ->
                                change.consume()
                                value = percentAt(change.position.x, size.width)
                                latest(value, false)
                            }
                            latest(value, true)
                        }
                    },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(SLIDER_HEIGHT_DP.dp),
            ) {
                val centerY = size.height / 2f
                val inset = KNOB_RADIUS.toPx()
                val knob = inset + (size.width - 2 * inset) * percent / RasterTransparency.MAX_PERCENT
                drawLine(colors.line, Offset(inset, centerY), Offset(size.width - inset, centerY), TRACK_STROKE.toPx(), StrokeCap.Round)
                drawLine(colors.accent, Offset(inset, centerY), Offset(knob, centerY), TRACK_STROKE.toPx(), StrokeCap.Round)
                drawCircle(colors.accent, radius = KNOB_RADIUS.toPx(), center = Offset(knob, centerY))
                drawCircle(colors.surface, radius = KNOB_HOLE_RADIUS.toPx(), center = Offset(knob, centerY))
            }
        }
        BasicText(
            text = "$percent\u00A0%",
            style = TextStyle(color = colors.ink, fontSize = INK_SP.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End),
            modifier = Modifier.widthIn(min = PERCENT_WIDTH_DP.dp),
        )
    }
}

/** The percent a track position names, clamped to the control's range. */
private fun percentAt(
    x: Float,
    width: Int,
): Int {
    if (width <= 0) {
        return RasterTransparency.MIN_PERCENT
    }
    val fraction = (x / width).coerceIn(0f, 1f)
    return (fraction * RasterTransparency.MAX_PERCENT).roundToInt()
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun PanelText(
    text: String,
    color: Color,
) {
    BasicText(
        text = text,
        style = TextStyle(color = color, fontSize = BODY_SP.sp),
    )
}

private val PERCENT_RANGE =
    RasterTransparency.MIN_PERCENT.toFloat()..RasterTransparency.MAX_PERCENT.toFloat()
