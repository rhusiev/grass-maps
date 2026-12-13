package nl.r1a.grassmaps.plugin.ui.api

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A scroll thumb's [top] and [length] in px along a track as tall as the scrolling rows. */
internal data class ScrollThumb(
    val top: Float,
    val length: Float,
)

/**
 * The thumb for rows scrolled [scrollPx] of [maxScrollPx] in a [viewportPx]
 * tall view, or null when the rows fit. Its length is the visible share of the
 * rows, at least [minLengthPx].
 */
internal fun scrollThumb(
    viewportPx: Float,
    maxScrollPx: Float,
    scrollPx: Float,
    minLengthPx: Float,
): ScrollThumb? {
    if (maxScrollPx <= 0f || viewportPx <= 0f) return null
    val length = (viewportPx * viewportPx / (viewportPx + maxScrollPx)).coerceIn(minOf(minLengthPx, viewportPx), viewportPx)
    val top = (viewportPx - length) * (scrollPx / maxScrollPx).coerceIn(0f, 1f)
    return ScrollThumb(top, length)
}

/**
 * A track and thumb in the [endPadding] beside this content while [state] can
 * scroll, so content that opens on whole rows still shows that more lies below.
 * Put it before `verticalScroll`, so it does not scroll away.
 */
fun Modifier.scrollIndicator(
    state: ScrollState,
    colors: ShellColors,
    endPadding: Dp,
): Modifier =
    drawWithContent {
        drawContent()
        val width = SCROLL_TRACK_WIDTH_DP.dp.toPx()
        val thumb =
            scrollThumb(size.height, state.maxValue.toFloat(), state.value.toFloat(), SCROLL_THUMB_MIN_DP.dp.toPx())
                ?: return@drawWithContent
        val x = size.width + (endPadding.toPx() - width) / 2
        val corner = CornerRadius(width / 2)
        drawRoundRect(colors.soft, Offset(x, 0f), Size(width, size.height), corner)
        drawRoundRect(colors.muted, Offset(x, thumb.top), Size(width, thumb.length), corner)
    }

private const val SCROLL_TRACK_WIDTH_DP = 4
private const val SCROLL_THUMB_MIN_DP = 24
