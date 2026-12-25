package nl.r1a.grassmaps.plugins.manager

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.contract.PluginId
import nl.r1a.grassmaps.plugin.ui.api.ListChromeMetrics
import nl.r1a.grassmaps.plugin.ui.api.ListSectionLabel
import nl.r1a.grassmaps.plugin.ui.api.ListSwitchTrack

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun SectionBlock(
    section: PluginSection,
    onOpen: (PluginId) -> Unit,
    onSetEnabled: (PluginId, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SPACED_DP.dp)) {
        ListSectionLabel(stringResource(groupLabel(section.group)))
        Column {
            section.rows.forEach { row ->
                PluginRowView(row, onOpen = { onOpen(row.status.pluginId) }, onSetEnabled = onSetEnabled)
            }
        }
    }
}

private fun groupLabel(group: PluginGroup): Int =
    when (group) {
        PluginGroup.MAP -> R.string.plugin_manager_group_map
        PluginGroup.ROUTING -> R.string.plugin_manager_group_routing
        PluginGroup.PLACES -> R.string.plugin_manager_group_places
        PluginGroup.WIDGETS -> R.string.plugin_manager_group_widgets
    }

@Suppress("ktlint:standard:function-naming")
@Composable
private fun PluginRowView(
    row: PluginRow,
    onOpen: () -> Unit,
    onSetEnabled: (PluginId, Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen).padding(vertical = ROW_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GAP_DP.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = row.name,
                style = TextStyle(color = INK, fontSize = NAME_SP.sp, fontWeight = FontWeight.SemiBold),
            )
            BasicText(text = row.description, style = TextStyle(color = MUTED, fontSize = BODY_SP.sp))
            RowNote(row)
        }
        PluginSwitch(
            checked = row.status.enabled,
            label = row.name,
            onCheckedChange = { onSetEnabled(row.status.pluginId, it) },
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun RowNote(row: PluginRow) {
    if (row.health == PluginHealth.STOPPED) {
        BasicText(
            text = stringResource(R.string.plugin_manager_row_stopped, stoppedText(row.status.failures)),
            style = TextStyle(color = DANGER, fontSize = CAPTION_SP.sp),
        )
    } else if (row.usesNetwork) {
        BasicText(
            text = stringResource(R.string.plugin_manager_uses_network),
            style = TextStyle(color = MUTED, fontSize = CAPTION_SP.sp),
        )
    }
}

@Composable
internal fun stoppedText(failures: Int): String =
    if (failures > 0) {
        pluralStringResource(R.plurals.plugin_manager_stopped_after, failures, failures)
    } else {
        stringResource(R.string.plugin_manager_state_stopped)
    }

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun PluginSwitch(
    checked: Boolean,
    label: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .size(ListChromeMetrics.TAP_TARGET_DP.dp)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        ListSwitchTrack(checked = checked)
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
internal fun Scrim(onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(SCRIM)
                .pointerInput(Unit) { detectTapGestures { onClick() } },
    )
}
