package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp

/**
 * One line of text in a slot of fixed width. It keeps [style]'s size while it
 * fits, and shrinks only as far as the slot needs at a large font scale, so
 * the label is never cut to "Sea…" or wrapped. It sets no height. The
 * [modifier] must give the text its slot width (a weight or a width).
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun FittedLabel(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    var availablePx by remember { mutableIntStateOf(0) }
    val measurer = rememberTextMeasurer()
    val fittedSp =
        fitFontSp(availablePx, style.fontSize.value) { sp ->
            measurer.measure(text, style.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width
        }
    BasicText(
        text = text,
        style = style.copy(fontSize = fittedSp.sp),
        softWrap = false,
        maxLines = 1,
        modifier = modifier.onSizeChanged { availablePx = it.width },
    )
}
