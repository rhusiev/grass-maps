package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import nl.r1a.grassmaps.plugin.api.model.Camera
import nl.r1a.grassmaps.plugin.api.model.PlaceCard
import nl.r1a.grassmaps.plugin.api.model.ScreenOffset
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import kotlin.math.roundToInt

/**
 * The opened place on the map: a teardrop in the category's colour whose tip
 * stands on the place. It is larger than a result marker, so the place on the
 * card stands out from the results around it. It draws like those markers, from
 * [SearchMarkerProjection], and is no control: the open card holds the actions.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun PlacePin(
    card: PlaceCard,
    camera: Camera,
    viewport: IntSize,
    anchorOffset: ScreenOffset,
    modifier: Modifier = Modifier,
) {
    val position = card.position ?: return
    val density = LocalDensity.current
    val offset =
        with(density) {
            SearchMarkerProjection.offset(
                position = position,
                camera = camera,
                viewportWidthDp = viewport.width.toDp().value,
                viewportHeightDp = viewport.height.toDp().value,
                anchor = anchorOffset,
            )
        }
    if (!offset.visible) {
        return
    }
    val iconKey = if (card.saved) SearchCategoryIconKey.Pin else searchCategoryIconKey(card.kind)
    val fill = iconKey.markerFill()
    val outline = remember(density) { with(density) { teardrop(PIN_WIDTH_DP.dp.toPx(), PIN_HEIGHT_DP.dp.toPx(), PIN_RING_DP.dp.toPx()) } }
    Box(
        modifier =
            modifier
                .offset {
                    IntOffset(
                        x = (offset.xDp.dp.toPx() - PIN_WIDTH_DP.dp.toPx() / 2).roundToInt(),
                        y = (offset.yDp.dp.toPx() - PIN_HEIGHT_DP.dp.toPx()).roundToInt(),
                    )
                }.size(width = PIN_WIDTH_DP.dp, height = PIN_HEIGHT_DP.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Canvas(Modifier.size(width = PIN_WIDTH_DP.dp, height = PIN_HEIGHT_DP.dp)) {
            drawPath(outline, Color.White, style = Stroke(width = PIN_RING_DP.dp.toPx() * 2, join = StrokeJoin.Round))
            drawPath(outline, fill)
        }
        ShellIcon(
            icon = iconKey.icon(),
            tint = Color.White,
            modifier = Modifier.padding(top = ((PIN_WIDTH_DP - PIN_GLYPH_DP) / 2).dp).size(PIN_GLYPH_DP.dp),
        )
    }
}

/** A round head over a point at the bottom centre, inset by [ring] for the white outline. */
private fun teardrop(
    width: Float,
    height: Float,
    ring: Float,
): Path =
    Path().apply {
        val radius = width / 2 - ring
        val centre = width / 2
        val tip = height - ring
        arcTo(Rect(centre - radius, ring, centre + radius, ring + radius * 2), HEAD_START_DEGREES, HEAD_SWEEP_DEGREES, forceMoveTo = true)
        quadraticTo(centre + radius * TAIL_WAIST, tip - radius * TAIL_WAIST, centre, tip)
        quadraticTo(
            centre - radius * TAIL_WAIST,
            tip - radius * TAIL_WAIST,
            centre - radius * HEAD_EDGE_X,
            ring + radius * (1 + HEAD_EDGE_Y),
        )
        close()
    }

private const val PIN_WIDTH_DP = 32
private const val PIN_HEIGHT_DP = 42
private const val PIN_RING_DP = 2
private const val PIN_GLYPH_DP = 16

// The head runs clockwise from 150 to 390 degrees, and the two edges below it
// meet at the tip. The edge factors are the cosine and sine of 30 degrees.
private const val HEAD_START_DEGREES = 150f
private const val HEAD_SWEEP_DEGREES = 240f
private const val HEAD_EDGE_X = 0.866f
private const val HEAD_EDGE_Y = 0.5f
private const val TAIL_WAIST = 0.55f
