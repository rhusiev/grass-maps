package nl.r1a.grassmaps.map

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.DisplaySnapshot
import nl.r1a.grassmaps.plugin.api.model.MapCredits
import nl.r1a.grassmaps.plugin.api.model.NOTICE_REGISTRY
import nl.r1a.grassmaps.plugin.api.model.NoticePolicy
import nl.r1a.grassmaps.plugin.api.model.activeNotices
import nl.r1a.grassmaps.plugin.api.model.collapsedShorts
import nl.r1a.grassmaps.plugin.api.model.popupNotices
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.scrollIndicator
import nl.r1a.grassmaps.plugin.ui.api.sheetSurface
import org.maplibre.compose.map.MapStyleState
import org.maplibre.compose.overlay.AttributionLinks
import org.maplibre.compose.overlay.attributions

/**
 * The collapsed line, derived from the [NOTICE_REGISTRY] and [snapshot]: the
 * short text of every active [NoticePolicy.ALWAYS_SHORT] row, then the short
 * form of any engine credit the registry does not declare. A declared credit
 * draws only while its own row is active, so the engine naming a loaded but
 * undrawn source (contours off, satellite off) adds no segment. Copernicus and
 * MapLibre are [NoticePolicy.POPUP_ONLY]: the line never names them.
 */
internal fun lineCredits(
    snapshot: DisplaySnapshot,
    engineCredits: List<String>,
): List<String> {
    val active = activeNotices(snapshot)
    val activeFulls = active.map { it.full }.toSet()
    val shorts = collapsedShorts(active).toMutableList<String?>()
    for (credit in engineCredits) {
        val normal = normaliseCredit(credit)
        val known = NOTICE_REGISTRY.firstOrNull { it.full == normal }
        if (known != null) {
            if (known.policy == NoticePolicy.ALWAYS_SHORT && normal in activeFulls) shorts += known.short
        } else {
            shorts += normal.replace(HTML_TAG, "").trim()
        }
    }
    return shorts.filter { !it.isNullOrEmpty() }.filterNotNull().distinct()
}

/**
 * An engine credit naming OpenStreetMap becomes the one
 * `MapCredits.OPENSTREETMAP` entry, and one naming the Copernicus DEM, GLO-30
 * or WorldDEM-30 becomes `MapCredits.COPERNICUS_DEM`. An EOX credit stays
 * whole: it names "Copernicus Sentinel data", which is not the DEM.
 */
internal fun normaliseCredit(credit: String): String =
    when {
        credit.contains(MapCredits.EOX_NAME) -> credit
        credit.contains(OPENSTREETMAP_NAME, ignoreCase = true) -> MapCredits.OPENSTREETMAP
        COPERNICUS_NAMES.any { credit.contains(it, ignoreCase = true) } -> MapCredits.COPERNICUS_DEM
        else -> credit
    }

/** The one short line shown on the map: [shorts] joined with middots. */
internal fun collapsedLabel(shorts: List<String>): String = shorts.joinToString(COLLAPSED_SEPARATOR)

/**
 * The texts of the open card: every declared full text, whatever the map
 * draws now, then any engine credit the registry does not declare. The card
 * is the app's legal notice, so a layer switch never shortens it.
 */
internal fun cardTexts(engineCredits: List<String>): List<String> {
    val knownFulls = NOTICE_REGISTRY.map { it.full }.toSet()
    val extra = engineCredits.map(::normaliseCredit).filter { it.isNotEmpty() && it !in knownFulls }.distinct()
    return popupNotices() + extra
}

/**
 * The map's visible credit: one short line, "(c) OpenStreetMap contributors",
 * plus "EOxCloudless" while satellite imagery is on. The OSM policy asks for a
 * visible credit, so this is text on the map and not a hidden info button. A
 * tap on the line opens a card with every full notice and its links
 * ([cardTexts]), and a second tap closes it. Copernicus and MapLibre live only
 * in the card. A map with no credited data draws nothing.
 *
 * This is the only credit surface. The engine draws neither its attribution
 * button nor its logo: the overlay slot below stays empty, so the credits
 * never appear twice. The line sits at the bottom start, clear of the app's
 * scale bar at the bottom end. [bottomInset] is
 * how far the app's bottom bars and sheets reach up from the window edge: the
 * line rises above them, so a trip bar or a route sheet never hides it. The
 * top row is not free: the search field, the selected-point label and the
 * navigation turn card all use it. [topLimit] is the highest the line may
 * rise, from the top: a tall sheet at a large font scale never pushes it into
 * the widgets above. [onReach] receives, in pixels, how far the line or its open
 * card reaches up from this overlay's bottom, so centred notices can sit above
 * it; 0 when nothing is drawn. [onLineHeight] receives the closed line's own
 * height in pixels and [onMarkHeight] the height with the open card above it, so
 * the host can keep room for either; 0 when nothing is drawn. The line and its
 * open card take at most [maxOpenHeight]: the card scrolls beside a scroll bar and
 * the line that closes it stays whole. [openToEnd] lets the open card use the
 * full width, where the host has nothing at the bottom end beside it.
 *
 * This is ordinary Compose content drawn over the map, never a node inside it.
 * The map's content lambda accepts map nodes only, so a layout emitted there
 * crashes the applier with `LayoutNode cannot be cast to MapNode` (cadence 38).
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun MapAttributionOverlay(
    style: MapStyleState,
    snapshot: DisplaySnapshot,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
    topLimit: Dp = 0.dp,
    maxOpenHeight: Dp = Dp.Unspecified,
    openToEnd: Boolean = false,
    onReach: (Int) -> Unit = {},
    onLineHeight: (Int) -> Unit = {},
    onMarkHeight: (Int) -> Unit = {},
) {
    val engineCredits = style.attributions()
    val credits = lineCredits(snapshot, engineCredits)
    if (credits.isEmpty()) {
        SideEffect {
            onReach(0)
            onLineHeight(0)
            onMarkHeight(0)
        }
        return
    }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val colors = LocalShellColors.current
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .notAbove(topLimit)
                    .padding(
                        start = ATTRIBUTION_MARGIN_DP.dp,
                        end = (if (expanded && openToEnd) ATTRIBUTION_MARGIN_DP else ATTRIBUTION_END_CLEARANCE_DP).dp,
                        bottom = maxOf(ATTRIBUTION_BOTTOM_INSET_DP.dp, bottomInset + ATTRIBUTION_CLEARANCE_DP.dp),
                    ).heightIn(max = if (expanded) maxOpenHeight else Dp.Unspecified)
                    .onSizeChanged { mark -> onMarkHeight(mark.height) }
                    .onGloballyPositioned { line ->
                        line.parentLayoutCoordinates?.let { box ->
                            onReach(box.size.height - box.localBoundingBoxOf(line).top.toInt())
                        }
                    },
        ) {
            if (expanded) {
                val scroll = rememberScrollState()
                AttributionLinks(
                    attributions = cardTexts(engineCredits),
                    modifier =
                        Modifier
                            .weight(1f, fill = false)
                            .then(creditSurface(colors))
                            .scrollIndicator(scroll, colors, endPadding = ATTRIBUTION_HORIZONTAL_PADDING_DP.dp)
                            .verticalScroll(scroll),
                    textStyle = creditTextStyle(colors),
                    // Off, the library draws each credit on one line and cuts a long one.
                    breakWithinAttribution = true,
                )
            }
            BasicText(
                text = collapsedLabel(credits),
                style = creditTextStyle(colors),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .onSizeChanged { line -> onLineHeight(line.height) }
                        .then(creditSurface(colors))
                        .clickable(role = Role.Button) { expanded = !expanded },
            )
        }
    }
}

/**
 * How far a bottom-aligned mark [heightPx] tall moves down in a parent
 * [parentHeightPx] tall, so its top stays at or below [topLimitPx].
 */
internal fun markShiftPx(
    parentHeightPx: Int,
    heightPx: Int,
    topLimitPx: Int,
): Int = (topLimitPx - (parentHeightPx - heightPx)).coerceAtLeast(0)

/**
 * Keeps this bottom-aligned mark's top at or below [topLimit] from its
 * parent's top. Where the bottom chrome lifts it higher, the mark moves down
 * and lies under that chrome instead of over the widgets. The mark is measured
 * without a height limit: a bottom inset close to the parent's height would
 * otherwise cut the mark's own text.
 */
internal fun Modifier.notAbove(topLimit: Dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(maxHeight = Constraints.Infinity))
        val height = constraints.constrainHeight(placeable.height)
        val shift =
            if (constraints.hasBoundedHeight) {
                markShiftPx(constraints.maxHeight, placeable.height, topLimit.roundToPx())
            } else {
                0
            }
        layout(placeable.width, height) { placeable.place(0, height - placeable.height + shift) }
    }

private fun creditTextStyle(colors: ShellColors) = TextStyle(color = colors.ink, fontSize = ATTRIBUTION_FONT_SP.sp)

private fun creditSurface(colors: ShellColors): Modifier =
    Modifier
        .sheetSurface(RoundedCornerShape(ATTRIBUTION_CORNER_DP.dp))
        .background(colors.glass, RoundedCornerShape(ATTRIBUTION_CORNER_DP.dp))
        .padding(horizontal = ATTRIBUTION_HORIZONTAL_PADDING_DP.dp, vertical = ATTRIBUTION_VERTICAL_PADDING_DP.dp)

private const val OPENSTREETMAP_NAME = "OpenStreetMap"
private val COPERNICUS_NAMES = listOf("Copernicus DEM", "GLO-30", "WorldDEM-30")

private const val COLLAPSED_SEPARATOR = " \u00B7 "
private val HTML_TAG = Regex("<[^>]*>")

// The credit sits at the bottom start with a 40 dp inset from the window edge,
// clear of the bottom chrome the host reports.
private const val ATTRIBUTION_BOTTOM_INSET_DP = 40

// The app's scale bar sits at the bottom end, about 90 dp wide with its margin.
// The credit line stops before it, so a long line never runs under the bar.
private const val ATTRIBUTION_END_CLEARANCE_DP = 100

// The gap between the credit line and the bar or sheet it rises above.
private const val ATTRIBUTION_CLEARANCE_DP = 4

private const val ATTRIBUTION_FONT_SP = 10
private const val ATTRIBUTION_MARGIN_DP = 4
private const val ATTRIBUTION_CORNER_DP = 4
private const val ATTRIBUTION_HORIZONTAL_PADDING_DP = 6
private const val ATTRIBUTION_VERTICAL_PADDING_DP = 2
