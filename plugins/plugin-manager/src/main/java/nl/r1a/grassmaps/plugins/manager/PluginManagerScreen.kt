package nl.r1a.grassmaps.plugins.manager

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.contract.PluginId
import nl.r1a.grassmaps.plugin.api.model.PluginStatus
import nl.r1a.grassmaps.plugin.ui.api.ListBottomBar
import nl.r1a.grassmaps.plugin.ui.api.ListScreenHeader
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.listScreenBackground

/**
 * The plugin manager screen (T-0607): the switchable plugins in sections, each
 * with a switch, a search pill at the bottom and a sheet per plugin.
 *
 * It is a pure function of [statuses] (the `core.plugins.state` list) and
 * [onSetEnabled], which `app` routes to `core.plugins.set_enabled`. [resolve]
 * turns a manifest text key into text.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun PluginManagerScreen(
    statuses: List<PluginStatus>,
    resolve: (String) -> String,
    onSetEnabled: (PluginId, Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var openId by remember { mutableStateOf<PluginId?>(null) }
    val sections = pluginSections(statuses, resolve, query)
    val opened =
        openId?.let { id ->
            pluginSections(statuses, resolve).flatMap { it.rows }.firstOrNull { it.status.pluginId == id }
        }

    Box(modifier = modifier.fillMaxSize().background(listScreenBackground(LocalShellColors.current))) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding()
                    .navigationBarsPadding()
                    .widthIn(max = MAX_WIDTH_DP.dp),
        ) {
            ListScreenHeader(
                colors = LocalShellColors.current,
                title = stringResource(R.string.plugin_manager_title),
                subtitle = subtitle(pluginCounts(statuses)),
                backLabel = stringResource(R.string.plugin_manager_close),
                onBack = onClose,
            )
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = SCREEN_PADDING_DP.dp),
                verticalArrangement = Arrangement.spacedBy(GAP_DP.dp),
            ) {
                sections.forEach { section ->
                    SectionBlock(section, onOpen = { openId = it }, onSetEnabled = onSetEnabled)
                }
                if (sections.isEmpty()) {
                    BasicText(
                        text = stringResource(R.string.plugin_manager_no_match),
                        style = TextStyle(color = MUTED, fontSize = BODY_SP.sp),
                    )
                }
            }
            ListBottomBar(
                colors = LocalShellColors.current,
                placeholder = stringResource(R.string.plugin_manager_search),
                query = query,
                onQueryChange = { query = it },
                modifier = Modifier.padding(horizontal = BAR_MARGIN_DP.dp, vertical = BAR_GAP_DP.dp),
                fieldState = pluginFilterState(query, sections),
            )
        }
        opened?.let { row ->
            BackHandler { openId = null }
            PluginSheet(
                row = row,
                onSetEnabled = onSetEnabled,
                onDone = { openId = null },
            )
        }
    }
}

@Composable
private fun subtitle(counts: PluginCounts): String {
    val total = pluralStringResource(R.plurals.plugin_manager_count, counts.total, counts.total)
    return if (counts.off == 0) {
        total
    } else {
        stringResource(R.string.plugin_manager_subtitle_off, total, counts.off)
    }
}

/** What the filter field says it left, or null while the field holds no query. */
@Composable
private fun pluginFilterState(
    query: String,
    sections: List<PluginSection>,
): String? {
    val matches = pluginFilterMatches(query, sections) ?: return null
    return if (matches == 0) {
        stringResource(R.string.plugin_manager_no_match)
    } else {
        pluralStringResource(R.plurals.plugin_manager_count, matches, matches)
    }
}

private const val BAR_MARGIN_DP = 12
private const val BAR_GAP_DP = 8
