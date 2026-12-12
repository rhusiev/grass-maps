package nl.r1a.grassmaps.app

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import nl.r1a.grassmaps.app.devcheck.DeviceCheckSession
import nl.r1a.grassmaps.app.devcheck.DeviceCheckUi
import nl.r1a.grassmaps.plugins.dev.tools.DevToolsContract
import nl.r1a.grassmaps.plugins.dev.tools.DevToolsPanelState

private val PANEL_BACKGROUND = Color(0xCC000000)
private val PANEL_FOREGROUND = Color.White
private const val PANEL_CORNER_DP = 8
private const val PANEL_HORIZONTAL_DP = 12
private const val PANEL_VERTICAL_DP = 6
private const val PANEL_GAP_DP = 6
private const val PANEL_FONT_SP = 13
private const val ACTION_VERTICAL_DP = 2
private const val BYTES_PER_MEGABYTE = 1024L * 1024L
private const val PANEL_SEPARATOR = " \u00B7 "

// The map credit's top edge is 54 dp above the window edge. This gap, on top of
// the map's 16 dp padding, keeps the panel above the credit line and the scale
// bar, and the compact rows keep the panel's top edge below the map goldens'
// comparison window.
private const val BOTTOM_CONTROL_CLEARANCE_DP = 42

/**
 * The development-tools panel. It binds the plugin's state stream and invokes
 * its start and stop commands; the app shows it only while AI control is on.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun DevToolsPanel(
    container: AppContainer,
    modifier: Modifier = Modifier,
) {
    val state by
        container.streamAccess
            .subscribe<DevToolsPanelState>(DevToolsContract.stateStream)
            .collectAsState(initial = DevToolsPanelState())
    val scope = rememberCoroutineScope()
    val application = LocalContext.current.applicationContext as Application
    val check = remember(container) { DeviceCheckSession.of(application, container) }
    val checkUi by check.ui.collectAsState()
    val capturing by check.capturing.collectAsState()
    if (capturing) {
        return
    }

    Column(
        modifier =
            modifier
                .padding(bottom = BOTTOM_CONTROL_CLEARANCE_DP.dp)
                .clip(RoundedCornerShape(PANEL_CORNER_DP.dp))
                .background(PANEL_BACKGROUND)
                .padding(horizontal = PANEL_HORIZONTAL_DP.dp, vertical = PANEL_VERTICAL_DP.dp),
        verticalArrangement = Arrangement.spacedBy(PANEL_GAP_DP.dp),
    ) {
        val usedMemoryMb = state.usedMemoryBytes / BYTES_PER_MEGABYTE
        PanelText(
            listOf(
                stringResource(R.string.dev_tools_title),
                stringResource(R.string.dev_tools_fps, state.framesPerSecond),
                stringResource(R.string.dev_tools_memory, usedMemoryMb),
            ).joinToString(PANEL_SEPARATOR),
        )
        PanelRow {
            PanelText(
                stringResource(
                    if (state.replayActive) {
                        R.string.dev_tools_replay_active
                    } else {
                        R.string.dev_tools_replay_inactive
                    },
                ),
            )
            PanelText(stringResource(R.string.dev_check_build, BuildConfig.BUILD_COMMIT, BuildConfig.BUILD_COMMIT_TIME))
        }
        PanelRow {
            PanelAction(stringResource(R.string.dev_tools_start_replay)) {
                scope.launch { container.commandBus.invoke(DevToolsContract.startReplayCommand) }
            }
            PanelAction(stringResource(R.string.dev_tools_stop_replay)) {
                scope.launch { container.commandBus.invoke(DevToolsContract.stopReplayCommand) }
            }
            DeviceCheckAction(checkUi, check::start)
        }
        DeviceCheckState(checkUi)
    }
}

/** A row that wraps, because the panel is only as wide as the space beside the thumb arc. */
@OptIn(ExperimentalLayoutApi::class)
@Suppress("ktlint:standard:function-naming")
@Composable
private fun PanelRow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PANEL_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(PANEL_GAP_DP.dp),
    ) { content() }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun PanelText(text: String) {
    BasicText(
        text = text,
        style = TextStyle(color = PANEL_FOREGROUND, fontSize = PANEL_FONT_SP.sp),
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun PanelAction(
    label: String,
    onClick: () -> Unit,
) {
    BasicText(
        text = label,
        style = TextStyle(color = PANEL_FOREGROUND, fontSize = PANEL_FONT_SP.sp),
        modifier =
            Modifier
                .clip(RoundedCornerShape(PANEL_CORNER_DP.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = PANEL_GAP_DP.dp, vertical = ACTION_VERTICAL_DP.dp),
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun DeviceCheckAction(
    ui: DeviceCheckUi,
    onStart: () -> Unit,
) {
    if (ui.running) {
        PanelText(stringResource(R.string.dev_check_running, ui.stepNumber, ui.stepCount, ui.stepId))
    } else {
        PanelAction(stringResource(R.string.dev_check_button), onStart)
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun DeviceCheckState(ui: DeviceCheckUi) {
    ui.finished?.let { report ->
        val summary = stringResource(R.string.dev_check_summary, report.passedCount, report.failedCount, report.skippedCount)
        PanelText(stringResource(if (report.isPass) R.string.dev_check_pass else R.string.dev_check_fail, summary))
    }
    ui.error?.let { PanelText(stringResource(R.string.dev_check_error, it)) }
}
