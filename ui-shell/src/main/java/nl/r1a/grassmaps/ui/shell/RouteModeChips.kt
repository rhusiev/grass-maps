package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.chipOutline
import nl.r1a.grassmaps.plugin.ui.api.choiceOutline

/**
 * One travel mode the sheet can switch to. [time] is null for a mode the engine
 * has not routed: no time is invented for it, and its chip shows only the glyph.
 */
data class RouteModeChip(
    val profile: RouteProfile,
    val label: String,
    val time: String?,
    val selected: Boolean,
) {
    /** What a screen reader says: the mode, and its time when there is one. */
    val description: String get() = listOfNotNull(label, time).joinToString(VALUE_SEPARATOR)
}

/**
 * The modes the planner routes, with the plan's own mode selected. Only that one
 * has a time, read through [canonicalDurationSeconds] as the summary reads it,
 * so one route never shows two durations in the same view.
 */
fun routeModeChips(
    state: RoutePlanState,
    strings: Strings,
    time: RoutePreviewTime? = null,
): List<RouteModeChip> =
    ROUTE_MODES.map { profile ->
        val selected = profile == state.profile
        RouteModeChip(
            profile = profile,
            label = profileLabel(profile, strings).replaceFirstChar { it.titlecase() },
            time =
                state.selected?.takeIf { selected }?.let { option ->
                    routePlanAlternativeText(canonicalDurationSeconds(option, time), strings)
                },
            selected = selected,
        )
    }

/**
 * One returned route as a card, in the engine's own order. [label] is the bold
 * line: the engine's first route is the suggested one, and another route names
 * the time or climb it saves over it. A selection changes no label, so the cards
 * stay recognizable. [ascent] is null when the engine supplied no ascent; the
 * card then shows [distance] instead of an invented figure.
 * [index] is kept so a card reuses the planner's selection command.
 */
data class RouteAlternativeCard(
    val index: Int,
    val selected: Boolean,
    val label: String,
    val time: String,
    val distance: String,
    val ascent: String?,
) {
    /** What stands beside the duration: the climb when it is known, else the length. */
    val detail: String get() = ascent ?: distance
}

/**
 * The engine's options as benefit cards. A benefit is relative to the suggested
 * route and only named when the data shows it: whole minutes saved, else metres
 * of climb saved. A route that saves neither is called another route.
 *
 * [times] and [ascentMeters] are keyed by option index. Pass the terrain time of
 * every route or of none: one route's terrain time against another's flat time
 * would name a saving that is not there. A missing index or a non-positive
 * value means the engine gave no ascent for that route; a climb benefit is then
 * not invented, and every card shows its distance, so the cards stay comparable.
 */
fun routeAlternativeCards(
    state: RoutePlanState,
    strings: Strings,
    times: Map<Int, RoutePreviewTime> = emptyMap(),
    ascentMeters: Map<Int, Double> = emptyMap(),
    units: UnitSystem = UnitSystem.Metric,
): List<RouteAlternativeCard> {
    fun seconds(index: Int): Double = canonicalDurationSeconds(state.options[index], times[index])

    fun climb(index: Int): Double? = ascentMeters[index]?.takeIf { it.isFinite() && it > 0.0 }
    val climbsKnown = state.options.indices.all { climb(it) != null }

    // Two cards that read the same offer no choice, so the length tells them apart.
    val climbsDiffer =
        state.options.indices
            .distinctBy { climbText(climb(it) ?: 0.0, units, strings) to routePlanAlternativeText(seconds(it), strings) }
            .size == state.options.size
    return state.options.mapIndexed { index, option ->
        RouteAlternativeCard(
            index = index,
            selected = index == state.selectedIndex,
            label =
                if (index == 0) {
                    strings.resolve(SUGGESTED_KEY)
                } else {
                    benefitLabel(seconds(0), climb(0), seconds(index), climb(index), strings) ?: strings.resolve(OTHER_KEY)
                },
            time = routePlanAlternativeText(seconds(index), strings),
            distance = UnitText.distance(option.distanceMeters, units, strings),
            ascent =
                climb(index)
                    .takeIf { climbsKnown && climbsDiffer }
                    ?.let { climbText(it, units, strings) },
        )
    }
}

/** "↑90 m", or null for a route that does not climb. */
internal fun climbText(
    meters: Double,
    units: UnitSystem,
    strings: Strings,
): String? =
    meters
        .takeIf { it.isFinite() && it > 0.0 }
        ?.let { strings.resolve(ASCENT_KEY, listOf(UnitText.elevation(it, units, strings))) }

/**
 * The truthful saving one alternative has over the suggested route, or null. Whole
 * minutes are floored, so a 59-second saving never reads as "1 min faster".
 * Climb is only named when both routes have an ascent and the alternative saves
 * at least [MIN_SAVED_CLIMB_METERS].
 */
private fun benefitLabel(
    suggestedSeconds: Double,
    suggestedAscent: Double?,
    optionSeconds: Double,
    optionAscent: Double?,
    strings: Strings,
): String? {
    val savedMinutes = Math.floor((suggestedSeconds - optionSeconds) / SECONDS_PER_MINUTE).toLong()
    if (savedMinutes >= 1L) {
        return strings.resolve(FASTER_KEY, listOf(savedMinutes.toString()))
    }
    if (suggestedAscent != null && optionAscent != null) {
        val savedClimb = suggestedAscent - optionAscent
        if (savedClimb >= MIN_SAVED_CLIMB_METERS) {
            return strings.resolve(
                LESS_CLIMB_KEY,
                listOf(
                    kotlin.math
                        .round(savedClimb)
                        .toLong()
                        .toString(),
                ),
            )
        }
    }
    return null
}

/**
 * The travel modes at the top of the sheet. A tap on another mode plans the same
 * stops that way; the chosen chip carries its route's time.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RouteModeChipsRow(
    chips: List<RouteModeChip>,
    icon: @Composable (RouteProfile) -> Painter,
    onSelect: (RouteProfile) -> Unit,
    modifier: Modifier = Modifier,
) {
    // At a large font the selected chip's time takes the width the last chip needs.
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { chip ->
            val shape = CircleShape
            val color = routeProfileColor(chip.profile)
            Row(
                modifier =
                    Modifier
                        .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                        .widthIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                        .then(
                            if (chip.selected) {
                                Modifier
                                    .background(routeProfileTint(chip.profile), shape)
                                    .chipOutline(LocalShellColors.current, shape, selection = color)
                            } else {
                                Modifier
                            },
                        ).selectable(
                            selected = chip.selected,
                            role = Role.RadioButton,
                            onClick = { if (!chip.selected) onSelect(chip.profile) },
                        ).semantics { contentDescription = chip.description }
                        .padding(horizontal = CHIP_PADDING_HORIZONTAL_DP.dp),
                horizontalArrangement = Arrangement.spacedBy(CHIP_ICON_GAP_DP.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painter = icon(chip.profile),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(if (chip.selected) color else ROUTE_STATUS_COLOR),
                    modifier = Modifier.size(CHIP_ICON_DP.dp),
                )
                if (chip.selected) {
                    BasicText(
                        text = chip.time ?: chip.label,
                        style = TextStyle(color = ROUTE_VALUE_COLOR, fontSize = MODE_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        }
    }
}

/** The alternative cards side by side. A tap selects through the planner's existing command. */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RouteAlternativeCards(
    cards: List<RouteAlternativeCard>,
    profile: RouteProfile,
    onSelectAlternative: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = routeProfileColor(profile)
    Row(
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(CHIP_GAP_DP.dp),
    ) {
        cards.forEach { card ->
            val shape = RoundedCornerShape(CARD_CORNER_DP.dp)
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = MapControlMetrics.TAP_TARGET_DP.dp)
                        .background(if (card.selected) routeProfileTint(profile) else ROUTE_PANEL_BACKGROUND, shape)
                        .choiceOutline(LocalShellColors.current, shape, selection = color.takeIf { card.selected })
                        .selectable(
                            selected = card.selected,
                            role = Role.RadioButton,
                            onClick = { onSelectAlternative(card.index) },
                        ).padding(horizontal = CARD_PADDING_DP.dp, vertical = CARD_PADDING_DP.dp),
                verticalArrangement = Arrangement.spacedBy(CARD_LABEL_GAP_DP.dp),
            ) {
                BasicText(
                    text = card.label,
                    style = TextStyle(color = ROUTE_STATUS_COLOR, fontSize = LABEL_FONT_SP.sp, fontWeight = FontWeight.SemiBold),
                )
                val value = ROUTE_VALUE_COLOR
                val quiet = ROUTE_STATUS_COLOR
                BasicText(
                    text =
                        buildAnnotatedString {
                            withStyle(
                                SpanStyle(color = value, fontSize = MODE_FONT_SP.sp, fontWeight = FontWeight.Bold),
                            ) { append(card.time) }
                            withStyle(SpanStyle(color = quiet, fontSize = STATUS_FONT_SP.sp)) { append(VALUE_SEPARATOR + card.detail) }
                        },
                )
            }
        }
    }
}

/** The modes the planner offers, in the order of the map's profile bar. */
private val ROUTE_MODES = listOf(RouteProfile.Walk, RouteProfile.Bike, RouteProfile.Hike)

private const val VALUE_SEPARATOR = " · "
private const val SECONDS_PER_MINUTE = 60.0

// Chosen, not measured: a smaller difference drowns in the error of the height data.
private const val MIN_SAVED_CLIMB_METERS = 10.0
private const val SUGGESTED_KEY = "route_alternative_suggested"
private const val OTHER_KEY = "route_alternative_other"
private const val FASTER_KEY = "route_alternative_faster"
private const val LESS_CLIMB_KEY = "route_alternative_less_climb"
private const val ASCENT_KEY = "route_alternative_ascent"
private const val CHIP_ICON_DP = 22
private const val CHIP_ICON_GAP_DP = 6
private const val CARD_CORNER_DP = 12
private const val CARD_PADDING_DP = 10
private const val CHIP_GAP_DP = 8
private const val CARD_LABEL_GAP_DP = 2
private const val CHIP_PADDING_HORIZONTAL_DP = 12
private const val MODE_FONT_SP = 15
private const val LABEL_FONT_SP = 12
private const val STATUS_FONT_SP = 13
