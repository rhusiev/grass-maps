package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.contract.CommandId
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.dashedOutline
import nl.r1a.grassmaps.plugin.ui.api.floatingSurface

/**
 * The drawn icon of one control. [Text] means the control has no drawn
 * pictogram in the design, so its visible label is drawn as text; every other
 * value draws a vector and keeps the label as its spoken name.
 */
enum class ControlIcon {
    Text,
    Plus,
    Minus,
    Compass,
    Locate,
    Saved,
    Tracks,
    Route,
}

/** One configurable button: the command it runs, its icon and its spoken name. */
data class ControlButton(
    val id: CommandId,
    val label: String,
    val contentDescription: String,
    val icon: ControlIcon = ControlIcon.Text,
    /** On, like the follow button while the map follows: drawn inverted, as a selected chip is. */
    val active: Boolean = false,
)

/** The chrome text the shell needs but cannot resolve without app resources. */
data class ControlBarLabels(
    val edit: String,
    val editDone: String,
    val editDescription: String,
    val editDoneDescription: String,
    val add: String,
    val addDescription: String,
    val emptySlotDescription: String,
)

/**
 * The map control bar (T-0606). It only knows command IDs and labels: it
 * invokes through the supplied callbacks, so the app keeps the command bus and
 * the map host.
 *
 * Normal mode is the rail of round 9 `k-browse`: separate round faces, [layers]
 * on top, then the placed buttons in slot order, with the zoom slider pill in
 * place of the zoom pair at [zoomSlot]. A negative [zoomSlot] puts the pill
 * last. Edit mode hides the pill and [layers] and draws every slot in the same
 * order, a free slot as a dashed box, then Add and Done; [ArcEditor] is the
 * edited arc. The arc arrangement places the buttons on [thumbArcOffsets] and
 * leaves [layers] to the host.
 * Invoking is disabled while editing, so an edit cannot fire a command.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
fun MapControlBar(
    slots: List<ControlButton?>,
    labels: ControlBarLabels,
    isEditing: Boolean,
    arc: Boolean,
    onInvoke: (CommandId) -> Unit,
    onAdd: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
    zoomSlider: ZoomSliderContent?,
    onZoomChange: (Float) -> Unit,
    onZoomStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    zoomSlot: Int = -1,
    layers: @Composable () -> Unit = {},
) {
    val colors = LocalShellColors.current
    if (arc && isEditing) {
        ArcEditor(slots.filterNotNull(), labels, onAdd, onEditingChange, modifier)
        return
    }
    if (arc) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(BUTTON_GAP_DP.dp),
        ) {
            ArcRow(
                buttons = slots.filterNotNull(),
                enabled = true,
                onInvoke = onInvoke,
            )
            if (zoomSlider != null) {
                ZoomSliderPill(zoomSlider, onZoomChange, onZoomStep, floating = true)
            }
        }
        return
    }
    if (!isEditing) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RAIL_GAP_DP.dp),
        ) {
            val pill: @Composable () -> Unit = {
                zoomSlider?.let { ZoomSliderPill(it, onZoomChange, onZoomStep, floating = true) }
            }
            layers()
            slots.forEachIndexed { index, button ->
                if (index == zoomSlot) {
                    pill()
                }
                button?.let {
                    ActionBox(
                        label = it.label,
                        icon = it.icon,
                        description = it.contentDescription,
                        enabled = true,
                        onClick = { onInvoke(it.id) },
                        shape = CircleShape,
                        floating = true,
                        active = it.active,
                    )
                }
            }
            if (zoomSlot !in slots.indices) {
                pill()
            }
        }
        return
    }
    val shape = CircleShape
    Column(
        modifier =
            modifier
                .floatingSurface(colors, RoundedCornerShape(BAR_CORNER_DP.dp))
                .background(colors.glass, RoundedCornerShape(BAR_CORNER_DP.dp))
                .padding(BUTTON_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(BUTTON_GAP_DP.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        slots.forEachIndexed { index, button ->
            key(index) {
                if (button == null) {
                    EmptySlot(labels.emptySlotDescription, onAdd)
                } else {
                    ActionBox(
                        label = button.label,
                        icon = button.icon,
                        description = button.contentDescription,
                        enabled = false,
                        onClick = {},
                        shape = shape,
                    )
                }
            }
        }
        AddBox(labels, onAdd)
        EditBox(editing = true, labels, onEditingChange)
    }
}

/**
 * The arc while it is edited. Add stands above Done in the corner the arc leaves
 * free, so the two stay inside the end strip the map credit keeps clear: side by
 * side, Add covered the end of the credit.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
private fun ArcEditor(
    buttons: List<ControlButton>,
    labels: ControlBarLabels,
    onAdd: () -> Unit,
    onEditingChange: (Boolean) -> Unit,
    modifier: Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.BottomEnd) {
        Box(modifier = Modifier.padding(bottom = EDIT_BOX_PITCH_DP.dp + arcEditRise(buttons.size))) {
            ArcRow(buttons = buttons, enabled = false, onInvoke = {})
        }
        Column(verticalArrangement = Arrangement.spacedBy(BUTTON_GAP_DP.dp)) {
            AddBox(labels, onAdd, floating = true)
            EditBox(editing = true, labels, onEditingChange, floating = true)
        }
    }
}

/** How far an edited arc of [count] buttons rises, so no button lies under the Add box in its corner. */
internal fun arcEditRise(count: Int): Dp =
    thumbArcOffsets(count)
        .filter { button -> button.x > -WIDE_BUTTON_WIDTH_DP.dp }
        .maxOfOrNull { button -> EDIT_BOX_PITCH_DP.dp + button.y }
        ?.coerceAtLeast(0.dp)
        ?: 0.dp

@Suppress("ktlint:standard:function-naming")
@Composable
private fun ArcRow(
    buttons: List<ControlButton>,
    enabled: Boolean,
    onInvoke: (CommandId) -> Unit,
) {
    if (buttons.isEmpty()) {
        return
    }
    Layout(
        content = {
            buttons.forEach { button ->
                key(button.id.value) {
                    ActionBox(
                        label = button.label,
                        icon = button.icon,
                        description = button.contentDescription,
                        enabled = enabled,
                        onClick = { onInvoke(button.id) },
                        shape = CircleShape,
                        floating = true,
                        active = button.active,
                    )
                }
            }
        },
        modifier = Modifier,
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(Constraints()) }
        val offsets = thumbArcOffsets(placeables.size)
        val minX = placeables.indices.minOf { index -> offsets[index].x.value - placeables[index].width.toDp().value }
        val minY = placeables.indices.minOf { index -> offsets[index].y.value - placeables[index].height.toDp().value }
        val width = (-minX).dp.roundToPx()
        val height = (-minY).dp.roundToPx()
        layout(width, height) {
            placeables.forEachIndexed { index, placeable ->
                placeable.place(
                    x = width + offsets[index].x.roundToPx() - placeable.width,
                    y = height + offsets[index].y.roundToPx() - placeable.height,
                )
            }
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun EditBox(
    editing: Boolean,
    labels: ControlBarLabels,
    onEditingChange: (Boolean) -> Unit,
    floating: Boolean = false,
) {
    ActionBox(
        label = if (editing) labels.editDone else labels.edit,
        icon = ControlIcon.Text,
        description = if (editing) labels.editDoneDescription else labels.editDescription,
        enabled = true,
        onClick = { onEditingChange(!editing) },
        shape = RoundedCornerShape(BUTTON_CORNER_DP.dp),
        wide = true,
        floating = floating,
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun AddBox(
    labels: ControlBarLabels,
    onAdd: () -> Unit,
    floating: Boolean = false,
) {
    ActionBox(
        label = labels.add,
        icon = ControlIcon.Plus,
        description = labels.addDescription,
        enabled = true,
        onClick = onAdd,
        shape = RoundedCornerShape(BUTTON_CORNER_DP.dp),
        wide = true,
        floating = floating,
    )
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun EmptySlot(
    description: String,
    onAdd: () -> Unit,
) {
    val colors = LocalShellColors.current
    Box(
        modifier =
            Modifier
                .size(MapControlMetrics.TAP_TARGET_DP.dp)
                .dashedOutline(colors, (MapControlMetrics.FAB_DP / 2).dp)
                .clickable(role = Role.Button, onClick = onAdd)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(ShellIcons.Plus, colors.muted, Modifier.size(ICON_SIZE_DP.dp))
    }
}

/** The separate quick-access button. Editing opens the sheet instead of invoking. */
@Suppress("ktlint:standard:function-naming")
@Composable
fun MapQuickAccessButton(
    button: ControlButton?,
    isEditing: Boolean,
    emptyDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalShellColors.current
    if (button == null && !isEditing) {
        return
    }
    val shape = CircleShape
    val active = button?.active == true
    val base =
        modifier
            .size(QUICK_ACCESS_SIZE_DP.dp)
            .then(if (isEditing) Modifier else Modifier.floatingSurface(colors, shape))
            .background(
                when {
                    button == null -> colors.glass
                    active -> colors.ink
                    else -> colors.surface
                },
                shape,
            )
    Box(
        modifier =
            (
                if (isEditing) {
                    base.dashedOutline(colors, QUICK_ACCESS_SIZE_DP.dp / 2)
                } else {
                    base
                }
            ).clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = button?.contentDescription ?: emptyDescription },
        contentAlignment = Alignment.Center,
    ) {
        val icon = button?.icon ?: ControlIcon.Plus
        if (icon == ControlIcon.Text) {
            BasicText(
                text = button?.label.orEmpty(),
                style =
                    TextStyle(
                        color = colors.ink,
                        fontSize = QUICK_ACCESS_FONT_SP.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                modifier = Modifier.clearAndSetSemantics {},
            )
        } else {
            ShellIcon(
                icon.imageVector(),
                when {
                    button == null -> colors.muted
                    active -> colors.surface
                    else -> colors.ink
                },
                Modifier.size(ICON_SIZE_DP.dp),
            )
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun ActionBox(
    label: String,
    icon: ControlIcon,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    shape: RoundedCornerShape,
    wide: Boolean = false,
    floating: Boolean = false,
    active: Boolean = false,
) {
    val colors = LocalShellColors.current
    val drawnShape = if (wide) RoundedCornerShape(BUTTON_CORNER_DP.dp) else shape
    val target =
        if (wide) {
            Modifier.height(MapControlMetrics.TAP_TARGET_DP.dp).width(WIDE_BUTTON_WIDTH_DP.dp)
        } else {
            Modifier.size(MapControlMetrics.TAP_TARGET_DP.dp)
        }
    val drawn =
        if (wide) {
            Modifier.height(MapControlMetrics.FAB_DP.dp).width(WIDE_BUTTON_WIDTH_DP.dp)
        } else {
            Modifier.size(MapControlMetrics.FAB_DP.dp)
        }
    Box(
        modifier =
            target
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                drawn
                    .then(if (floating) Modifier.floatingSurface(colors, drawnShape) else Modifier)
                    .alpha(if (enabled) 1f else DISABLED_ALPHA)
                    .background(if (active) colors.ink else colors.surface, drawnShape),
            contentAlignment = Alignment.Center,
        ) {
            if (icon == ControlIcon.Text) {
                BasicText(
                    text = label,
                    style =
                        TextStyle(
                            color = colors.ink,
                            fontSize = BUTTON_FONT_SP.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    // The description names the control; the drawn glyph is
                    // decoration and would otherwise be read as its own character.
                    modifier = Modifier.clearAndSetSemantics {},
                )
            } else {
                ShellIcon(icon.imageVector(), if (active) colors.surface else colors.ink, Modifier.size(ICON_SIZE_DP.dp))
            }
        }
    }
}

private fun ControlIcon.imageVector(): ImageVector =
    when (this) {
        ControlIcon.Text -> error("a text control has no drawn icon")
        ControlIcon.Plus -> ShellIcons.Plus
        ControlIcon.Minus -> ShellIcons.Minus
        ControlIcon.Compass -> ShellIcons.Compass
        ControlIcon.Locate -> ShellIcons.Locate
        ControlIcon.Saved -> ShellIcons.Star
        ControlIcon.Tracks -> ShellIcons.Track
        ControlIcon.Route -> ShellIcons.Route
    }

private const val BUTTON_CORNER_DP = 8
private const val BAR_CORNER_DP = 12
private const val BUTTON_GAP_DP = 4
private const val RAIL_GAP_DP = 8
private const val BUTTON_FONT_SP = 18
private const val QUICK_ACCESS_SIZE_DP = MapControlMetrics.TAP_TARGET_DP
private const val QUICK_ACCESS_FONT_SP = 16
private const val DISABLED_ALPHA = 0.4f
internal const val WIDE_BUTTON_WIDTH_DP = 80

/** One edit box and the gap above it. */
internal const val EDIT_BOX_PITCH_DP = MapControlMetrics.TAP_TARGET_DP + BUTTON_GAP_DP
private const val ICON_SIZE_DP = 24
