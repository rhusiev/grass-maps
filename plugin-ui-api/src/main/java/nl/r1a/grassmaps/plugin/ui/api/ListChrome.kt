package nl.r1a.grassmaps.plugin.ui.api

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The header of a full list screen (canon `.hdr`): the back chevron, the title
 * and one quiet line below it. It is read more than pressed, so it keeps no
 * other control. Place it at the full screen width: it owns its side padding,
 * and the chevron's 48 dp target starts at the screen edge.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListScreenHeader(
    colors: ShellColors,
    title: String,
    subtitle: String?,
    backLabel: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(end = HEADER_END_DP.dp, top = HEADER_PADDING_DP.dp, bottom = HEADER_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListIconButton(colors = colors, icon = ShellIcons.ChevronLeft, label = backLabel, filled = false, onClick = onBack)
        Column(modifier = Modifier.weight(ListChromeMetrics.WEIGHT_ONE)) {
            BasicText(
                text = title,
                style = TextStyle(color = colors.ink, fontSize = HEADER_TITLE_SP.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.semantics { heading() },
            )
            if (!subtitle.isNullOrEmpty()) {
                BasicText(text = subtitle, style = TextStyle(color = colors.muted, fontSize = HEADER_SUBTITLE_SP.sp))
            }
        }
    }
}

/** One round action of a list screen's bottom bar. */
class ListBarButton(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * The bottom bar of a list screen (round 8 `list_bar`): search inside the list,
 * a divider, then the screen's often-tapped actions. The empty search reads the
 * count, as the canon draws it, and wraps instead of clipping at large font
 * scales. Every action is a 48 dp target with its spoken label. [fieldState] is
 * what a screen reader hears about the filter, such as the number of matches.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListBottomBar(
    colors: ShellColors,
    placeholder: String,
    query: String,
    onQueryChange: (String) -> Unit,
    buttons: List<ListBarButton> = emptyList(),
    modifier: Modifier = Modifier,
    fieldState: String? = null,
) {
    val focus = LocalFocusManager.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .floatingSurface(colors, RoundedCornerShape(BAR_CORNER_DP.dp))
                .background(colors.surface, RoundedCornerShape(BAR_CORNER_DP.dp))
                .padding(BAR_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GAP_DP.dp),
    ) {
        // The list filters while typing, so the search key only closes the keyboard to show the rows.
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            textStyle = TextStyle(color = colors.ink, fontSize = ListChromeMetrics.LABEL_FONT_SP.sp),
            cursorBrush = SolidColor(colors.ink),
            modifier =
                Modifier
                    .weight(ListChromeMetrics.WEIGHT_ONE)
                    .heightIn(min = ListChromeMetrics.TAP_TARGET_DP.dp)
                    .semantics {
                        contentDescription = placeholder
                        fieldState?.let { stateDescription = it }
                    },
            decorationBox = { field ->
                Row(
                    modifier = Modifier.padding(start = SEARCH_INSET_DP.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GAP_DP.dp),
                ) {
                    ShellIcon(icon = ShellIcons.Search, tint = colors.ink, modifier = Modifier.size(ListChromeMetrics.ICON_DP.dp))
                    Box(modifier = Modifier.weight(ListChromeMetrics.WEIGHT_ONE), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) {
                            BasicText(
                                text = placeholder,
                                style = TextStyle(color = colors.muted, fontSize = ListChromeMetrics.LABEL_FONT_SP.sp),
                            )
                        }
                        field()
                    }
                }
            },
        )
        if (buttons.isNotEmpty()) {
            Box(modifier = Modifier.width(1.dp).heightIn(min = DIVIDER_DP.dp).background(colors.line))
        }
        buttons.forEach { button ->
            ListIconButton(
                colors = colors,
                icon = button.icon,
                label = button.label,
                enabled = button.enabled,
                onClick = button.onClick,
            )
        }
    }
}

/** A 48 dp round icon control with its spoken label; the glyph is decoration. */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListIconButton(
    colors: ShellColors,
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    filled: Boolean = true,
    tint: Color? = null,
) {
    Box(
        modifier =
            Modifier
                .size(ListChromeMetrics.TAP_TARGET_DP.dp)
                .background(if (filled) colors.soft else Color.Transparent, CircleShape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(
            icon = icon,
            tint = if (enabled) tint ?: colors.ink else colors.muted.copy(alpha = ListChromeMetrics.DISABLED_ALPHA),
            modifier = Modifier.size(ListChromeMetrics.ICON_DP.dp),
        )
    }
}

/** A full list screen's background: white on light, the dark map tone on dark (round 9 `k-saved`). */
fun listScreenBackground(colors: ShellColors): Color = if (colors.dark) colors.map else colors.surface

/**
 * A full-screen page's surface. The pane title makes a screen reader announce
 * [title] and skip the map controls the page covers.
 */
fun Modifier.listScreen(
    colors: ShellColors,
    title: String,
): Modifier = background(listScreenBackground(colors)).semantics { paneTitle = title }

/** Chrome metrics shared by the list bottom bar and the Saved rows. */
object ListChromeMetrics {
    const val TAP_TARGET_DP = 48
    const val ICON_DP = 22
    const val LABEL_FONT_SP = 16
    const val WEIGHT_ONE = 1f
    const val DISABLED_ALPHA = 0.5f
}

private const val HEADER_TITLE_SP = 21
private const val HEADER_SUBTITLE_SP = 13
private const val HEADER_PADDING_DP = 6
private const val HEADER_END_DP = 16
private const val GAP_DP = 8
private const val SEARCH_INSET_DP = 8
private const val BAR_PADDING_DP = 5
private const val BAR_CORNER_DP = 29
private const val DIVIDER_DP = 28
