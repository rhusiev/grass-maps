package nl.r1a.grassmaps.plugins.downloads.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.CatalogPartKind
import nl.r1a.grassmaps.plugin.api.model.DownloadProblem
import nl.r1a.grassmaps.plugin.api.model.DownloadProblemKind
import nl.r1a.grassmaps.plugin.api.model.DownloadTransfer
import nl.r1a.grassmaps.plugin.api.model.DownloadTransferState
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.switchOutline

/** The small pieces the downloads screen and its two sheets share. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    quiet: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val colors = LocalShellColors.current
    val shape = RoundedCornerShape((ACTION_MIN_HEIGHT_DP / 2).dp)
    val background =
        when {
            !enabled || quiet -> colors.soft
            destructive -> colors.dangerSoft
            else -> colors.accent
        }
    val ink =
        when {
            !enabled -> colors.muted
            destructive -> colors.danger
            quiet -> colors.ink
            else -> colors.onAccent
        }
    Box(
        modifier =
            modifier
                .heightIn(min = ACTION_MIN_HEIGHT_DP.dp)
                .widthIn(min = ACTION_MIN_HEIGHT_DP.dp)
                .clip(shape)
                .background(background, shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(horizontal = ACTION_PADDING_DP.dp, vertical = GAP_DP.dp),
        contentAlignment = Alignment.Center,
    ) {
        BasicText(
            text = text,
            style = TextStyle(color = ink, fontSize = ACTION_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun BodyText(text: String) {
    BasicText(text = text, style = TextStyle(color = LocalShellColors.current.muted, fontSize = BODY_FONT_SP.sp))
}

/** A decorative icon on a circle in a tenth of its own colour. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun IconCircle(
    icon: ImageVector,
    tint: Color,
) {
    Box(
        modifier = Modifier.size(ICON_CIRCLE_DP.dp).background(tint.copy(alpha = CIRCLE_ALPHA), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon = icon, tint = tint, modifier = Modifier.size(ICON_DP.dp))
    }
}

/** A read-only label; [active] marks what is already on the phone. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun Pill(
    text: String,
    icon: ImageVector? = null,
    active: Boolean = false,
) {
    val colors = LocalShellColors.current
    val ink = if (active) colors.accent else colors.muted
    Row(
        modifier =
            Modifier
                .heightIn(min = PILL_HEIGHT_DP.dp)
                .background(if (active) ink.copy(alpha = CIRCLE_ALPHA) else colors.soft, RoundedCornerShape((PILL_HEIGHT_DP / 2).dp))
                .padding(horizontal = GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PILL_ICON_GAP_DP.dp),
    ) {
        icon?.let { ShellIcon(icon = it, tint = ink, modifier = Modifier.size(PILL_ICON_DP.dp)) }
        BasicText(text = text, style = TextStyle(color = ink, fontSize = PILL_FONT_SP.sp, fontWeight = FontWeight.SemiBold))
    }
}

/**
 * The switch that lets the app reach the map server. It stands on the screen
 * while it is off, because nothing else works then, and in the settings sheet
 * once it is on.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun DownloadsSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LocalShellColors.current
    SettingsSwitch(
        icon = ShellIcons.Download,
        tint = colors.accent,
        label = stringResource(R.string.downloads_switch_label),
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier =
            if (checked) {
                Modifier
            } else {
                Modifier
                    .clip(RoundedCornerShape(CARD_CORNER_DP.dp))
                    .background(colors.soft)
                    .padding(horizontal = CARD_PADDING_DP.dp)
            },
    ) {
        BodyText(stringResource(if (checked) R.string.downloads_switch_on else R.string.downloads_switch_off_detail))
        BodyText(stringResource(R.string.downloads_server_sees))
    }
}

/** The whole row is the target. The track reflects the stored setting. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun SettingsSwitch(
    icon: ImageVector,
    tint: Color,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    details: @Composable () -> Unit = {},
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .then(modifier)
                .heightIn(min = ACTION_MIN_HEIGHT_DP.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .padding(vertical = GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CARD_PADDING_DP.dp),
    ) {
        IconCircle(icon, tint)
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = label,
                style =
                    TextStyle(
                        color = LocalShellColors.current.ink,
                        fontSize = ROW_TITLE_FONT_SP.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
            )
            details()
        }
        SwitchTrack(checked = checked)
    }
}

/** The round 9 switch track: accent when on, outlined soft when off. */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun SwitchTrack(checked: Boolean) {
    val colors = LocalShellColors.current
    val shape = RoundedCornerShape((SWITCH_TRACK_HEIGHT_DP / 2).dp)
    Box(
        modifier =
            Modifier
                .size(SWITCH_TRACK_WIDTH_DP.dp, SWITCH_TRACK_HEIGHT_DP.dp)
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

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun TransferLine(transfer: DownloadTransfer) {
    when (transfer.state) {
        DownloadTransferState.WAITING -> {
            BodyText(stringResource(R.string.downloads_waiting))
        }

        DownloadTransferState.WAITING_FOR_WIFI -> {
            BodyText(stringResource(R.string.downloads_waiting_for_wifi))
        }

        DownloadTransferState.VERIFYING -> {
            BodyText(stringResource(R.string.downloads_verifying))
        }

        DownloadTransferState.DOWNLOADING -> {
            val percent = DownloadsFormat.progressPercent(transfer.bytesDone, transfer.bytesTotal)
            if (percent == null) {
                BodyText(stringResource(R.string.downloads_downloading_unknown))
            } else {
                BodyText(stringResource(R.string.downloads_downloading, percent))
                TransferBar(percent)
            }
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun TransferBar(percent: Int) {
    val blue = LocalShellColors.current.profiles.walk
    val share = percent.coerceIn(0, 100) / 100f
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(PROGRESS_BAR_DP.dp)
                .clip(RoundedCornerShape(PROGRESS_BAR_DP.dp))
                .background(blue.copy(alpha = PROGRESS_TRACK_ALPHA))
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(share, 0f..1f) },
    ) {
        Box(modifier = Modifier.fillMaxWidth(share).height(PROGRESS_BAR_DP.dp).background(blue))
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun ProblemLine(problem: DownloadProblem) {
    BasicText(
        text = problemText(problem),
        style = TextStyle(color = LocalShellColors.current.danger, fontSize = BODY_FONT_SP.sp, fontWeight = FontWeight.Medium),
    )
}

@Composable
private fun problemText(problem: DownloadProblem): String {
    val key = DownloadsProblemText.key(problem.kind)
    return if (problem.kind == DownloadProblemKind.SERVER) {
        stringResource(key, problem.status.toString())
    } else {
        stringResource(key)
    }
}

@Composable
internal fun partLabel(kind: CatalogPartKind): String =
    when (kind) {
        CatalogPartKind.MAP -> stringResource(R.string.downloads_part_map)
        CatalogPartKind.CONTOURS -> stringResource(R.string.downloads_part_contours)
        CatalogPartKind.SEARCH -> stringResource(R.string.downloads_part_search)
        CatalogPartKind.ELEVATION -> stringResource(R.string.downloads_part_elevation)
        CatalogPartKind.ROUTING -> stringResource(R.string.downloads_part_routing)
        CatalogPartKind.ELEVATION_30M -> stringResource(R.string.downloads_part_elevation_30m)
        CatalogPartKind.OTHER -> stringResource(R.string.downloads_part_other)
    }

@Composable
internal fun sizeText(bytes: Long): String = DownloadsFormat.size(bytes, LocalConfiguration.current.locales[0])

@Composable
internal fun sizeAndDate(
    bytes: Long,
    isoDate: String?,
): String {
    val date = DownloadsFormat.dataDate(isoDate, LocalConfiguration.current.locales[0])
    return if (date == null) sizeText(bytes) else stringResource(R.string.downloads_size_and_date, sizeText(bytes), date)
}

internal const val ACTION_MIN_HEIGHT_DP = 48
internal const val CARD_PADDING_DP = 12
private const val ACTION_PADDING_DP = 16
private const val ACTION_FONT_SP = 15
private const val ICON_CIRCLE_DP = 38
private const val ICON_DP = 19
private const val CIRCLE_ALPHA = 0.1f
private const val PILL_HEIGHT_DP = 24
private const val PILL_ICON_DP = 12
private const val PILL_ICON_GAP_DP = 4
private const val PILL_FONT_SP = 12
private const val PROGRESS_BAR_DP = 5
private const val PROGRESS_TRACK_ALPHA = 0.15f
private const val SWITCH_TRACK_WIDTH_DP = 46
private const val SWITCH_TRACK_HEIGHT_DP = 28
private const val SWITCH_KNOB_DP = 20
private const val SWITCH_INSET_DP = 4
