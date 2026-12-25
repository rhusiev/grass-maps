package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.ui.api.LayerRowSpec
import nl.r1a.grassmaps.plugin.ui.api.LayerStyleRow
import nl.r1a.grassmaps.plugin.ui.api.ListChoiceChips
import nl.r1a.grassmaps.plugin.ui.api.ListSectionLabel
import nl.r1a.grassmaps.plugin.ui.api.ListSwitchRow
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.StyleSwatch
import nl.r1a.grassmaps.plugin.ui.api.choiceOutline
import nl.r1a.grassmaps.plugin.ui.api.dashedOutline
import nl.r1a.grassmaps.plugin.ui.api.switchOutline

private const val BADGE_DP = 38
private const val BADGE_ICON_DP = 20
private const val BADGE_TINT = 0.1f
private const val SECTION_PADDING_DP = 12
private const val ROW_GAP_DP = 6
private const val LABEL_FONT_SP = 13
private const val RADIO_SIZE_DP = 20
private const val RADIO_DOT_DP = 10
private const val STYLE_TILE_MIN_WIDTH_DP = 76
private const val THUMB_HEIGHT_DP = 64
private const val TILE_CORNER_DP = 12
private const val BADGE_INSET_DP = 4
private const val MORE_PLUS_FONT_SP = 24
private const val PARK_WIDTH_FRACTION = 0.58f
private const val PARK_TOP_FRACTION = 0.12f
private const val PARK_HEIGHT_FRACTION = 0.88f
private const val ROAD_LEFT_FRACTION = 0.74f
private const val ROAD_WIDTH_DP = 9
private const val TRAIL_STROKE_DP = 2
private const val TRAIL_DASH_ON_DP = 5
private const val TRAIL_DASH_OFF_DP = 4
private const val TRAIL_START_X_FRACTION = 0.1f
private const val TRAIL_START_Y_FRACTION = 0.7f
private const val TRAIL_END_X_FRACTION = 0.5f
private const val TRAIL_END_Y_FRACTION = 0.18f

/**
 * The Layers card's sheet anchor and chrome.
 *
 * The card used to be an anchored popup at the Layers button. It is a sheet at
 * the foot of the screen now, with the same handle the other shell sheets use.
 */
val LAYERS_SHEET_ANCHOR: Alignment = Alignment.BottomCenter
const val LAYERS_SHEET_HAS_HANDLE = true

/**
 * The full-screen destination behind the Layers card's "More..." row.
 *
 * The map's all-profiles grid button already opens `ProfilesScreenSession`,
 * so the new row reuses that entry point and no screen is added. The theme
 * settings screen has a session too, but only its debug command opens it.
 */
const val LAYERS_MORE_ENTRY_POINT = "all_profiles"

/**
 * What lies behind the Layers sheet. Round 9 `k-layers`, like the chevron
 * sheet's `k-half`, leaves the map undimmed: the sheet changes the map, so
 * the map stays visible while it does.
 */
val LAYERS_SHEET_BACKDROP: SheetBackdrop = SheetBackdrop.Clear

/**
 * The Layers card as a bottom sheet.
 *
 * The host supplies the plugin rows; this composable supplies only the sheet
 * chrome. The rows keep their own state and persistence. `k-layers` has no
 * title row and no top close control: the drag handle is the dismiss control,
 * as in the chevron sheet, and [paneTitle] names the pane for a screen reader.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun LayersSheet(
    paneTitle: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ShellBottomSheet(
        sheetTitle = paneTitle,
        onDismiss = onDismiss,
        anchor = LAYERS_SHEET_ANCHOR,
        backdrop = LAYERS_SHEET_BACKDROP,
        showHandle = LAYERS_SHEET_HAS_HANDLE,
        handleLabel = closeLabel,
        chromeHeight = dismissHandleChromeHeight(footer = 0.dp),
        content = content,
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
fun LayerSection(
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = SECTION_PADDING_DP.dp, vertical = ROW_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
    ) {
        if (title != null) ListSectionLabel(title)
        content()
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
fun LayerToggle(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    hint: String? = null,
    icon: Painter? = null,
    iconTint: Color = LocalShellColors.current.muted,
) {
    ListSwitchRow(
        title = label,
        checked = checked,
        onChange = onChange,
        detail = hint,
        leading = icon?.let { painter -> { LayerBadge(painter, iconTint) } },
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun LayerBadge(
    icon: Painter,
    tint: Color,
) {
    Box(
        modifier = Modifier.size(BADGE_DP.dp).background(tint.copy(alpha = BADGE_TINT), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = icon,
            contentDescription = null,
            modifier = Modifier.size(BADGE_ICON_DP.dp),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
fun LayerMarkerShapeOptions(
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
) {
    LayerLabel(title, LocalShellColors.current.muted)
    ListChoiceChips(labels, selectedIndex, onSelect)
}

@Suppress("ktlint:standard:function-naming")
@Composable
fun LayerStyleChoices(
    rows: List<LayerStyleRow>,
    moreLabel: String,
    onSelect: (Int) -> Unit,
    onMore: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        verticalAlignment = Alignment.Top,
    ) {
        rows.forEachIndexed { index, row ->
            LayerStyleThumbnail(row = row) { onSelect(index) }
        }
        MoreStyleTile(label = moreLabel, onClick = onMore)
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RowScope.LayerStyleThumbnail(
    row: LayerStyleRow,
    onSelect: () -> Unit,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            Modifier
                .weight(1f)
                .sizeIn(minWidth = STYLE_TILE_MIN_WIDTH_DP.dp, minHeight = LayerRowSpec.ROW_MIN_HEIGHT_DP.dp)
                .selectable(selected = row.selected, role = Role.RadioButton, onClick = onSelect),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(THUMB_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(TILE_CORNER_DP.dp)),
            ) {
                StylePreview(row, colors)
                Box(
                    Modifier
                        .fillMaxSize()
                        .choiceOutline(
                            colors,
                            RoundedCornerShape(TILE_CORNER_DP.dp),
                            selection = if (row.selected) colors.accent else null,
                        ),
                )
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(BADGE_INSET_DP.dp)
                        .background(colors.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    LayerStyleRadio(row.selected)
                }
            }
            FittedTileText(row.name, colors.ink, LABEL_FONT_SP.toFloat(), textAlign = TextAlign.Center)
            FittedTileText(row.hint, colors.muted, LABEL_FONT_SP.toFloat(), textAlign = TextAlign.Center)
        }
    }
}

/** The land, park, main road and path of a map style, as its style file colours them. */
internal class StylePreviewPalette(
    val land: Color,
    val park: Color,
    val road: Color,
    val path: Color,
)

internal fun stylePreviewPalette(
    swatch: StyleSwatch,
    dark: Boolean,
): StylePreviewPalette =
    when (swatch) {
        StyleSwatch.MEADOW -> if (dark) MEADOW_DARK else MEADOW_LIGHT
        StyleSwatch.TRAIL -> if (dark) TRAIL_DARK else TRAIL_LIGHT
    }

private val MEADOW_LIGHT = StylePreviewPalette(Color(0xFFEEEAE4), Color(0xFFC8E7B4), Color(0xFFF6B562), Color(0xFF7D7268))
private val MEADOW_DARK = StylePreviewPalette(Color(0xFF161C26), Color(0xFF22392C), Color(0xFFA58058), Color(0xFF8E9AA6))
private val TRAIL_LIGHT = StylePreviewPalette(Color(0xFFF3EEE8), Color(0xFFD4EEB4), Color(0xFFFF8FAA), Color(0xFF1F1A17))
private val TRAIL_DARK = StylePreviewPalette(Color(0xFF10201F), Color(0xFF173A2E), Color(0xFFD97790), Color(0xFF9A9A9A))

@Suppress("ktlint:standard:function-naming")
@Composable
private fun StylePreview(
    row: LayerStyleRow,
    colors: ShellColors,
) {
    val palette = stylePreviewPalette(row.swatch, colors.dark)
    Canvas(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(THUMB_HEIGHT_DP.dp)
                .clip(RoundedCornerShape(TILE_CORNER_DP.dp)),
    ) {
        drawRect(palette.land)
        drawRect(
            color = palette.park,
            topLeft = Offset(0f, size.height * PARK_TOP_FRACTION),
            size = Size(size.width * PARK_WIDTH_FRACTION, size.height * PARK_HEIGHT_FRACTION),
        )
        drawRect(
            color = palette.road,
            topLeft = Offset(size.width * ROAD_LEFT_FRACTION, 0f),
            size = Size(ROAD_WIDTH_DP.dp.toPx(), size.height),
        )
        drawLine(
            color = palette.path,
            start = Offset(size.width * TRAIL_START_X_FRACTION, size.height * TRAIL_START_Y_FRACTION),
            end = Offset(size.width * TRAIL_END_X_FRACTION, size.height * TRAIL_END_Y_FRACTION),
            strokeWidth = TRAIL_STROKE_DP.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(TRAIL_DASH_ON_DP.dp.toPx(), TRAIL_DASH_OFF_DP.dp.toPx())),
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RowScope.MoreStyleTile(
    label: String,
    onClick: () -> Unit,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            Modifier
                .weight(1f)
                .sizeIn(minWidth = STYLE_TILE_MIN_WIDTH_DP.dp, minHeight = LayerRowSpec.ROW_MIN_HEIGHT_DP.dp)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(THUMB_HEIGHT_DP.dp)
                        .clip(RoundedCornerShape(TILE_CORNER_DP.dp))
                        .background(colors.surface)
                        .dashedOutline(colors, TILE_CORNER_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                BasicText(
                    text = "+",
                    style = TextStyle(color = colors.ink, fontSize = MORE_PLUS_FONT_SP.sp),
                )
            }
            LayerLabel(label, colors.ink, align = TextAlign.Center)
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun LayerStyleRadio(selected: Boolean) {
    val colors = LocalShellColors.current
    Box(
        modifier = Modifier.size(RADIO_SIZE_DP.dp).switchOutline(colors, selected, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Box(Modifier.size(RADIO_DOT_DP.dp).background(colors.accent, CircleShape))
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun LayerLabel(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    align: TextAlign = TextAlign.Start,
) {
    BasicText(text = text, style = TextStyle(color = color, fontSize = LABEL_FONT_SP.sp, textAlign = align), modifier = modifier)
}
