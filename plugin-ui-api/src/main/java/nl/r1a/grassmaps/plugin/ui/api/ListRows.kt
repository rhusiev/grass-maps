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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * A list row: an icon in a tinted circle, the name over one quiet line, what
 * [body] adds below them, and the control at the [end].
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    detail: String,
    onClick: (() -> Unit)? = null,
    titleColor: Color = LocalShellColors.current.ink,
    body: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
) {
    val colors = LocalShellColors.current
    val row =
        Modifier
            .fillMaxWidth()
            .heightIn(min = ListChromeMetrics.TAP_TARGET_DP.dp)
            .clip(RoundedCornerShape(ROW_CORNER_DP.dp))
    Row(
        modifier =
            (if (onClick == null) row else row.clickable(role = Role.Button, onClick = onClick))
                .padding(vertical = ROW_PADDING_DP.dp),
        horizontalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ListIconCircle(icon, tint)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(TEXT_GAP_DP.dp)) {
            BasicText(
                text = title,
                style = TextStyle(color = titleColor, fontSize = ROW_TITLE_SP.sp, fontWeight = FontWeight.SemiBold),
            )
            if (detail.isNotEmpty()) {
                BasicText(text = detail, style = TextStyle(color = colors.muted, fontSize = ROW_DETAIL_SP.sp))
            }
            body()
        }
        end()
    }
}

/** A decorative icon on a circle in a tenth of its own colour. */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListIconCircle(
    icon: ImageVector,
    tint: Color,
) {
    Box(
        modifier = Modifier.size(CIRCLE_DP.dp).background(tint.copy(alpha = CIRCLE_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon = icon, tint = tint, modifier = Modifier.size(CIRCLE_ICON_DP.dp))
    }
}

/** The mark at the end of a row that opens another screen or sheet. */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListChevron() {
    ShellIcon(
        icon = ShellIcons.ChevronRight,
        tint = LocalShellColors.current.faint,
        modifier = Modifier.size(CHEVRON_DP.dp),
    )
}

/** The round 9 switch track: accent when on, outlined soft when off. The row or the caller's modifier is the target. */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListSwitchTrack(checked: Boolean) {
    val colors = LocalShellColors.current
    val shape = RoundedCornerShape((SWITCH_HEIGHT_DP / 2).dp)
    Box(
        modifier =
            Modifier
                .size(SWITCH_WIDTH_DP.dp, SWITCH_HEIGHT_DP.dp)
                .clip(shape)
                .background(if (checked) colors.accent else colors.soft, shape)
                .switchOutline(colors, checked, shape)
                .clearAndSetSemantics {},
    ) {
        Box(
            modifier =
                Modifier
                    .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(SWITCH_INSET_DP.dp)
                    .size(SWITCH_KNOB_DP.dp)
                    .clip(CircleShape)
                    .background(if (checked) colors.onAccent else colors.offSwitchKnob),
        )
    }
}

/** The small heading over a group of rows. */
@Suppress("ktlint:standard:function-naming")
@Composable
fun ListSectionLabel(text: String) {
    BasicText(
        text = text.uppercase(),
        style =
            TextStyle(
                color = LocalShellColors.current.muted,
                fontSize = LABEL_SP.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = LABEL_SPACING_SP.sp,
            ),
        modifier = Modifier.padding(top = ROW_PADDING_DP.dp).semantics { heading() },
    )
}

private const val ROW_CORNER_DP = 12
private const val ROW_PADDING_DP = 8
private const val ROW_GAP_DP = 12
private const val TEXT_GAP_DP = 2
private const val ROW_TITLE_SP = 15
private const val ROW_DETAIL_SP = 13
private const val CIRCLE_DP = 38
private const val CIRCLE_ICON_DP = 19
private const val CIRCLE_ALPHA = 0.1f
private const val CHEVRON_DP = 20
private const val LABEL_SP = 12
private const val LABEL_SPACING_SP = 0.5f
private const val SWITCH_WIDTH_DP = 46
private const val SWITCH_HEIGHT_DP = 28
private const val SWITCH_KNOB_DP = 20
private const val SWITCH_INSET_DP = 4
