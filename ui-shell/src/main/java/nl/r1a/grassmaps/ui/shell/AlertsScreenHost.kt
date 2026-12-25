@file:Suppress("ktlint:standard:function-naming")

package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.AlertsPageChannel
import nl.r1a.grassmaps.plugin.ui.api.AlertsPageState
import nl.r1a.grassmaps.plugin.ui.api.AlertsPageSwitch
import nl.r1a.grassmaps.plugin.ui.api.ListChevron
import nl.r1a.grassmaps.plugin.ui.api.ListIconCircle
import nl.r1a.grassmaps.plugin.ui.api.ListScreenHeader
import nl.r1a.grassmaps.plugin.ui.api.ListSectionLabel
import nl.r1a.grassmaps.plugin.ui.api.ListSwitchTrack
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.chipOutline
import nl.r1a.grassmaps.plugin.ui.api.listScreenBackground
import nl.r1a.grassmaps.plugin.ui.api.sheetSurface
import nl.r1a.grassmaps.plugin.ui.api.shellColors

private const val ROW_TITLE_SP = 15
private const val ROW_DETAIL_SP = 13
private const val CHANNEL_LABEL_SP = 13f
private const val DONE_LABEL_SP = 17

private const val CONTENT_HORIZONTAL_DP = 16
private const val ROW_VERTICAL_DP = 8
private const val CHANNEL_HEIGHT_DP = 48
private const val CHANNEL_CORNER_DP = 24
private const val CHANNEL_ICON_DP = 16
private const val CHANNEL_TINT_ALPHA = 0.14f
private const val DONE_HEIGHT_DP = 50
private const val DONE_CORNER_DP = 25
private const val DONE_ICON_DP = 20

/**
 * The profile alerts page (T-0413): the three sections of switches, the
 * place-kind row that opens its picker, and the three output channels.
 *
 * The page draws what [content] resolves and reports every tap; it never reads
 * the alert host or a settings file, so the app owns persistence. The picker is
 * local to the page: closing it loses nothing, because each tap already reached
 * its callback.
 */
@Composable
fun AlertsScreenHost(
    state: AlertsPageState,
    strings: Strings,
    dark: Boolean,
    onBack: () -> Unit,
    onSwitch: (AlertsPageSwitch, Boolean) -> Unit,
    onChannel: (AlertsPageChannel, Boolean) -> Unit,
    onPlaceKind: (String, Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = shellColors(dark)
    val content = alertsPageContent(state, strings)
    val picker = alertsPlacePickerContent(state.chosenPlaceKinds, strings)
    var pickerOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize().background(listScreenBackground(colors))) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            ListScreenHeader(
                colors = colors,
                title = content.title,
                subtitle = content.profileSubtitle,
                backLabel = content.backDescription,
                onBack = onBack,
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = CONTENT_HORIZONTAL_DP.dp),
            ) {
                content.sections.forEach { section ->
                    ListSectionLabel(section.title)
                    section.rows.forEach { row ->
                        AlertRow(
                            row = row,
                            colors = colors,
                            onSwitch = onSwitch,
                            onPlaces = { pickerOpen = true },
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
            ReachSection(content = content, colors = colors, onChannel = onChannel)
            DoneButton(content.done, colors, onDone)
        }
        if (pickerOpen) {
            PlacePicker(
                content = picker,
                colors = colors,
                onSelect = onPlaceKind,
                onClose = { pickerOpen = false },
            )
        }
    }
}

@Composable
private fun AlertRow(
    row: AlertsRowContent,
    colors: ShellColors,
    onSwitch: (AlertsPageSwitch, Boolean) -> Unit,
    onPlaces: () -> Unit,
) {
    val switch = row.switch
    val interaction =
        if (switch == null) {
            Modifier.clickable(role = Role.Button) { onPlaces() }
        } else {
            Modifier.toggleable(value = row.on, role = Role.Switch) { on -> onSwitch(switch, on) }
        }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .semantics { contentDescription = row.description }
                .then(interaction)
                .padding(vertical = ROW_VERTICAL_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ListIconCircle(icon = row.switch?.icon() ?: ShellIcons.Drop, tint = rowTint(row, colors))
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = row.title,
                style = TextStyle(color = colors.ink, fontSize = ROW_TITLE_SP.sp, fontWeight = FontWeight.SemiBold),
            )
            row.detail?.let { detail ->
                BasicText(
                    text = detail,
                    style = TextStyle(color = colors.muted, fontSize = ROW_DETAIL_SP.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (switch != null) {
            ListSwitchTrack(checked = row.on)
        } else {
            ListChevron()
        }
    }
}

@Composable
private fun ReachSection(
    content: AlertsPageContent,
    colors: ShellColors,
    onChannel: (AlertsPageChannel, Boolean) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = CONTENT_HORIZONTAL_DP.dp)) {
        ListSectionLabel(content.reachTitle)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            content.channels.forEach { channel ->
                ChannelChip(
                    channel = channel,
                    colors = colors,
                    onClick = { onChannel(channel.channel, !channel.on) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun ChannelChip(
    channel: AlertsChannelContent,
    colors: ShellColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ink = if (channel.on) colors.accent else colors.muted
    val shape = RoundedCornerShape(CHANNEL_CORNER_DP.dp)
    Row(
        modifier =
            modifier
                .heightIn(min = CHANNEL_HEIGHT_DP.dp)
                .background(if (channel.on) colors.accent.copy(alpha = CHANNEL_TINT_ALPHA) else colors.soft, shape)
                .chipOutline(colors, shape, selection = if (channel.on) colors.accent else null)
                .semantics { contentDescription = channel.description }
                .toggleable(value = channel.on, role = Role.Switch, onValueChange = { onClick() })
                .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ShellIcon(icon = channel.channel.icon(), tint = ink, modifier = Modifier.size(CHANNEL_ICON_DP.dp))
        BasicText(
            text = " ${channel.label}",
            style = TextStyle(color = ink, fontSize = CHANNEL_LABEL_SP.sp, fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DoneButton(
    label: String,
    colors: ShellColors,
    onDone: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = CONTENT_HORIZONTAL_DP.dp, vertical = 10.dp)
                .height(DONE_HEIGHT_DP.dp)
                // Round 8's primary button, not the amber rating accent: the
                // handoff draws Done as `primary_button`, and the amber fill
                // reached only 2.87:1 against the page in light (T-0636).
                .background(colors.accent, RoundedCornerShape(DONE_CORNER_DP.dp))
                .clickable(role = Role.Button, onClick = onDone),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ShellIcon(icon = ShellIcons.Check, tint = colors.onAccent, modifier = Modifier.size(DONE_ICON_DP.dp))
        BasicText(
            text = "  $label",
            style =
                TextStyle(
                    color = colors.onAccent,
                    fontSize = DONE_LABEL_SP.sp,
                    fontWeight = FontWeight.Bold,
                ),
        )
    }
}

@Composable
private fun PlacePicker(
    content: AlertsPlacePickerContent,
    colors: ShellColors,
    onSelect: (String, Boolean) -> Unit,
    onClose: () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(colors.scrim)
                .pointerInput(Unit) { detectTapGestures { onClose() } },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .sheetSurface(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(colors.surface, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = CONTENT_HORIZONTAL_DP.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BasicText(
                    text = content.title,
                    style = TextStyle(color = colors.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f),
                )
                BasicText(
                    text = content.close,
                    style = TextStyle(color = colors.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    modifier =
                        Modifier
                            .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                            .clickable(role = Role.Button, onClick = onClose)
                            .padding(horizontal = 8.dp, vertical = 14.dp),
                )
            }
            content.kinds.forEach { kind ->
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = kind.description }
                            .toggleable(value = kind.selected, role = Role.Checkbox) { selected ->
                                onSelect(kind.indexKind, selected)
                            }.heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(modifier = Modifier.size(DONE_ICON_DP.dp)) {
                        if (kind.selected) {
                            ShellIcon(icon = ShellIcons.Check, tint = colors.accent, modifier = Modifier.size(DONE_ICON_DP.dp))
                        }
                    }
                    BasicText(
                        text = kind.label,
                        style =
                            TextStyle(
                                color = if (kind.selected) colors.ink else colors.muted,
                                fontSize = 15.sp,
                                fontWeight = if (kind.selected) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                    )
                }
            }
        }
    }
}

/** Amber and green repeat the colours of a saved place and a track on the map. */
private fun rowTint(
    row: AlertsRowContent,
    colors: ShellColors,
): Color =
    when (row.switch) {
        AlertsPageSwitch.Favourite -> colors.amberIcon
        AlertsPageSwitch.TrackWaypoint -> colors.profiles.hike
        null -> colors.accent
        else -> colors.muted
    }

private fun AlertsPageSwitch.icon(): ImageVector =
    when (this) {
        AlertsPageSwitch.OffRoute -> ShellIcons.Route
        AlertsPageSwitch.Signal -> ShellIcons.SignalOff
        AlertsPageSwitch.Reroute -> ShellIcons.Reroute
        AlertsPageSwitch.Arrival -> ShellIcons.Flag
        AlertsPageSwitch.RailwayCrossing -> ShellIcons.Crossing
        AlertsPageSwitch.Tunnel -> ShellIcons.Tunnel
        AlertsPageSwitch.Hazard -> ShellIcons.Warning
        AlertsPageSwitch.Favourite -> ShellIcons.Star
        AlertsPageSwitch.TrackWaypoint -> ShellIcons.Flag
    }

private fun AlertsPageChannel.icon(): ImageVector =
    when (this) {
        AlertsPageChannel.Banner -> ShellIcons.Info
        AlertsPageChannel.Sound -> ShellIcons.Bell
        AlertsPageChannel.Vibration -> ShellIcons.Vibrate
    }
