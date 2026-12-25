package nl.r1a.grassmaps.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.ui.api.ListBottomBar
import nl.r1a.grassmaps.plugin.ui.api.ListChevron
import nl.r1a.grassmaps.plugin.ui.api.ListRow
import nl.r1a.grassmaps.plugin.ui.api.ListScreenHeader
import nl.r1a.grassmaps.plugin.ui.api.ListSectionLabel
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.listScreen
import nl.r1a.grassmaps.plugin.ui.api.shellColors
import nl.r1a.grassmaps.plugins.profiles.ui.R as ProfileIcons

/**
 * The Settings index (canon round 4 `settings`): a full page with the shared
 * list header, a row per screen with its icon and one-line summary, and the
 * search in the bottom bar. The search filters the rows by title and summary
 * and says so when nothing matches. Every row hands off through [onOpen]; the
 * page keeps only the search query as its own state.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun SettingsIndexHost(
    content: SettingsIndexContent,
    dark: Boolean,
    onBack: () -> Unit,
    onOpen: (SettingsIndexTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = shellColors(dark)
    val focus = LocalFocusManager.current
    var query by remember { mutableStateOf("") }
    val visible = content.filtered(query)
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .listScreen(colors, content.title)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
    ) {
        ListScreenHeader(
            colors = colors,
            title = content.title,
            subtitle = content.subtitle,
            backLabel = content.back,
            onBack = onBack,
        )
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = HORIZONTAL_DP.dp),
            verticalArrangement = Arrangement.spacedBy(ROW_GAP_DP.dp),
        ) {
            if (visible.rows.isEmpty()) {
                BasicText(text = content.empty, style = TextStyle(color = colors.muted, fontSize = EMPTY_SP.sp))
            }
            SettingsIndexGroup.entries.forEach { group ->
                val rows = visible.rows.filter { it.group == group }
                if (rows.isNotEmpty()) {
                    ListSectionLabel(content.groupTitles.getValue(group))
                }
                rows.forEach { row ->
                    ListRow(
                        icon = indexIcon(row),
                        tint = indexTint(row, colors),
                        title = row.title,
                        detail = row.summary,
                        onClick = {
                            // This page stays under the opened one and would keep its keyboard up there.
                            focus.clearFocus()
                            onOpen(row.target)
                        },
                        end = { ListChevron() },
                    )
                }
            }
        }
        ListBottomBar(
            colors = colors,
            placeholder = content.search,
            query = query,
            onQueryChange = { query = it },
            modifier = Modifier.padding(horizontal = BAR_MARGIN_DP.dp, vertical = BAR_GAP_DP.dp),
        )
    }
}

@Composable
private fun indexIcon(row: SettingsIndexRow): ImageVector =
    when (row.target) {
        SettingsIndexTarget.PROFILES -> ImageVector.vectorResource(ProfileIcons.drawable.ic_profile_walk)
        SettingsIndexTarget.APPEARANCE -> if (row.key == SETTINGS_INDEX_LANGUAGE_KEY) ShellIcons.Language else ShellIcons.Palette
        SettingsIndexTarget.DOWNLOADS -> ShellIcons.Download
        SettingsIndexTarget.SAVED -> ShellIcons.Star
        SettingsIndexTarget.TRACKS -> ShellIcons.Track
        SettingsIndexTarget.ALERTS -> ShellIcons.Bell
        SettingsIndexTarget.PLUGINS -> ShellIcons.Plugins
        SettingsIndexTarget.BACKUP -> ShellIcons.File
    }

/** Colour repeats the meaning a thing has elsewhere: Walk blue, the Saved star, a track's green. */
private fun indexTint(
    row: SettingsIndexRow,
    colors: ShellColors,
): Color =
    when (row.target) {
        SettingsIndexTarget.PROFILES -> colors.profiles.walk
        SettingsIndexTarget.DOWNLOADS -> colors.accent
        SettingsIndexTarget.SAVED -> colors.amberIcon
        SettingsIndexTarget.TRACKS -> colors.profiles.hike
        SettingsIndexTarget.APPEARANCE, SettingsIndexTarget.ALERTS, SettingsIndexTarget.PLUGINS, SettingsIndexTarget.BACKUP -> colors.muted
    }

private const val HORIZONTAL_DP = 16
private const val ROW_GAP_DP = 4
private const val EMPTY_SP = 15
private const val BAR_MARGIN_DP = 12
private const val BAR_GAP_DP = 8
