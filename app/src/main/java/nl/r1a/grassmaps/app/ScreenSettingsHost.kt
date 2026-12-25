package nl.r1a.grassmaps.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.ui.api.ListScreenHeader
import nl.r1a.grassmaps.plugin.ui.api.ListSwitchTrack
import nl.r1a.grassmaps.plugin.ui.api.ShellColors
import nl.r1a.grassmaps.plugin.ui.api.chipOutline
import nl.r1a.grassmaps.plugin.ui.api.inkOn
import nl.r1a.grassmaps.plugin.ui.api.listScreenBackground
import nl.r1a.grassmaps.plugin.ui.api.shellColors

private const val ROW_TITLE_SP = 15
private const val DETAIL_SP = 13
private const val CHIP_SP = 14

private const val HORIZONTAL_DP = 16
private const val ROW_VERTICAL_DP = 10
private const val TARGET_MIN_DP = 48
private const val CHIP_PADDING_DP = 12
private const val CHIP_CORNER_DP = 18

/**
 * The Appearance page (T-0111), also the home of the in-app language. Each row
 * is a plain press target with no separator line.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun ScreenSettingsHost(
    content: ScreenSettingsContent,
    dark: Boolean,
    onBack: () -> Unit,
    onChoice: (String, Int) -> Unit,
    onSwitch: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = shellColors(dark)
    Box(modifier = modifier.fillMaxSize().background(listScreenBackground(colors))) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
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
            ) {
                content.rows.forEach { row ->
                    when (row.kind) {
                        ScreenRowKind.CHOICE -> ChoiceRow(row, colors, onChoice)
                        ScreenRowKind.SWITCH -> SwitchRow(row, colors, onSwitch)
                    }
                }
                Spacer(Modifier.height(ROW_VERTICAL_DP.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Suppress("ktlint:standard:function-naming")
@Composable
private fun ChoiceRow(
    row: ScreenSettingsRow,
    colors: ShellColors,
    onChoice: (String, Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = ROW_VERTICAL_DP.dp)) {
        BasicText(text = row.title, style = TextStyle(color = colors.ink, fontSize = ROW_TITLE_SP.sp))
        BasicText(text = row.detail, style = TextStyle(color = colors.muted, fontSize = DETAIL_SP.sp))
        Spacer(Modifier.height(ROW_VERTICAL_DP.dp / 2))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            row.options.forEachIndexed { index, option ->
                val selected = index == row.selected
                Box(
                    modifier =
                        Modifier
                            .sizeIn(minWidth = TARGET_MIN_DP.dp, minHeight = TARGET_MIN_DP.dp)
                            .clip(RoundedCornerShape(CHIP_CORNER_DP.dp))
                            .background(if (selected) colors.selectedChip else colors.soft)
                            .chipOutline(
                                colors,
                                RoundedCornerShape(CHIP_CORNER_DP.dp),
                                selection = if (selected) colors.selectedChip else null,
                            ).clickable(role = Role.RadioButton, onClick = { onChoice(row.key, index) })
                            .padding(horizontal = CHIP_PADDING_DP.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicText(
                        text = option.label,
                        style =
                            TextStyle(
                                color = if (selected) inkOn(colors.selectedChip) else colors.ink,
                                fontSize = CHIP_SP.sp,
                                textAlign = TextAlign.Center,
                            ),
                    )
                }
            }
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun SwitchRow(
    row: ScreenSettingsRow,
    colors: ShellColors,
    onSwitch: (String, Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(value = row.checked, role = Role.Switch) { onSwitch(row.key, it) }
                .padding(vertical = ROW_VERTICAL_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            BasicText(text = row.title, style = TextStyle(color = colors.ink, fontSize = ROW_TITLE_SP.sp))
            BasicText(text = row.detail, style = TextStyle(color = colors.muted, fontSize = DETAIL_SP.sp))
        }
        Spacer(Modifier.width(HORIZONTAL_DP.dp))
        ListSwitchTrack(checked = row.checked)
    }
}
