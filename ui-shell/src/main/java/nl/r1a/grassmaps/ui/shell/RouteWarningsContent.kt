package nl.r1a.grassmaps.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.api.unit.UnitText
import nl.r1a.grassmaps.plugin.ui.api.LocalShellColors
import nl.r1a.grassmaps.plugin.ui.api.ShellIcon
import nl.r1a.grassmaps.plugin.ui.api.ShellIcons
import nl.r1a.grassmaps.plugin.ui.api.alertOutline
import java.util.Locale

private const val ENTRY_TITLE_FONT_SP = 14
private const val ENTRY_DETAIL_FONT_SP = 12
private const val SHEET_TITLE_FONT_SP = 16
private const val ROW_KIND_FONT_SP = 15
private const val ROW_DETAIL_FONT_SP = 12
private const val ROW_DISTANCE_FONT_SP = 15
private const val ENTRY_CORNER_DP = 14
private const val ENTRY_PADDING_HORIZONTAL_DP = 10
private const val ENTRY_PADDING_VERTICAL_DP = 7
private const val ENTRY_ICON_SIZE_DP = 32
private const val ROW_ICON_SIZE_DP = 38
private const val GAP_DP = 10
private const val SECTION_GAP_DP = 12
private const val TIGHT_GAP_DP = 2
private const val CHEVRON_DP = 20
private const val SUMMARY_SEPARATOR = ", "
private const val DISTANCE_RANGE_SEPARATOR = " – "

private const val COUNT_KEY = "route_warnings_count"
private const val SHEET_TITLE_KEY = "route_warnings_title"
private const val SCOPE_KEY = "route_warnings_scope"
private const val BACK_KEY = "route_warnings_back"
private const val KIND_FORD_KEY = "route_warnings_kind_ford"
private const val KIND_STEPS_KEY = "route_warnings_kind_steps"
private const val KIND_BARRIER_KEY = "route_warnings_kind_barrier"
private const val KIND_RAILWAY_CROSSING_KEY = "route_warnings_kind_railway_crossing"
private const val KIND_TRAM_LEVEL_CROSSING_KEY = "route_warnings_kind_tram_level_crossing"
private const val KIND_PRIVATE_WAY_KEY = "route_warnings_kind_private_way"
private const val DETAIL_PRIVATE_KEY = "route_warnings_detail_private"
private const val DETAIL_PUSH_BIKE_KEY = "route_warnings_detail_push_bike"

/**
 * The warning kinds the route panel lists (T-0409).
 *
 * The scanner publishes its own `RouteWarningKind` in the route-warnings
 * plugin, which `ui-shell` does not depend on. `app` maps one to one onto this
 * vocabulary, so the panel names the six kinds without reaching into a
 * plugin.
 */
enum class RouteWarningGlyph {
    Ford,
    Steps,
    Barrier,
    RailwayCrossing,
    TramLevelCrossing,
    PrivateWay,
}

/**
 * One warning as the panel lists it: which kind, and how far along the route
 * the rider meets it. The rows arrive in the scanner's distance order and the
 * panel keeps that order.
 */
data class RouteWarningRow(
    val glyph: RouteWarningGlyph,
    val distanceAlongRouteMeters: Double,
) {
    init {
        require(distanceAlongRouteMeters.isFinite() && distanceAlongRouteMeters >= 0.0) {
            "the distance along the route must be finite and not negative"
        }
    }
}

/** The collapsed row's resolved text. */
internal data class RouteWarningsEntryContent(
    val title: String,
    val summary: String,
)

/** The list's resolved text and rows. */
internal data class RouteWarningsSheetContent(
    val title: String,
    val scope: String,
    val rows: List<RouteWarningRowContent>,
    val back: String,
)

/** One warning row: the kind, its detail and the distance in the locale's units. */
internal data class RouteWarningRowContent(
    val glyph: RouteWarningGlyph,
    val kind: String,
    val detail: String?,
    val distance: String,
)

/**
 * The amber "N warnings on this route" row from the round-6 design (T-0409).
 * It sits above the route preferences entry and opens the list. A route with
 * no warnings has no row at all.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RouteWarningsEntry(
    content: RouteWarningsEntryContent,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(ROUTE_WARNING_BACKGROUND, RoundedCornerShape(ENTRY_CORNER_DP.dp))
                .alertOutline(LocalShellColors.current, RoundedCornerShape(ENTRY_CORNER_DP.dp))
                .clickable(onClick = onClick)
                .padding(
                    horizontal = ENTRY_PADDING_HORIZONTAL_DP.dp,
                    vertical = ENTRY_PADDING_VERTICAL_DP.dp,
                ),
        horizontalArrangement = Arrangement.spacedBy(GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WarningIconCircle(ShellIcons.Warning, ENTRY_ICON_SIZE_DP)
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = content.title,
                style =
                    TextStyle(
                        color = ROUTE_WARNING_TITLE_COLOR,
                        fontSize = ENTRY_TITLE_FONT_SP.sp,
                        fontWeight = FontWeight.Bold,
                    ),
            )
            BasicText(
                text = content.summary,
                style = TextStyle(color = ROUTE_WARNING_SUMMARY_COLOR, fontSize = ENTRY_DETAIL_FONT_SP.sp),
            )
        }
        ShellIcon(ShellIcons.ChevronRight, ROUTE_WARNING_TITLE_COLOR, Modifier.size(CHEVRON_DP.dp))
    }
}

/**
 * The "On this route" list in the scanner's order, one row per warning or per
 * stretch of the same kind, each with its pictogram, kind, detail and distance. Back closes the list; the
 * panel's own Start stays above it, so the list adds no second Start.
 */
@Suppress("ktlint:standard:function-naming")
@Composable
internal fun RouteWarningsContent(
    content: RouteWarningsSheetContent,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = TIGHT_GAP_DP.dp),
        verticalArrangement = Arrangement.spacedBy(SECTION_GAP_DP.dp),
    ) {
        Column {
            BasicText(
                text = content.title,
                style =
                    TextStyle(
                        color = ROUTE_VALUE_COLOR,
                        fontSize = SHEET_TITLE_FONT_SP.sp,
                        fontWeight = FontWeight.Bold,
                    ),
            )
            BasicText(
                text = content.scope,
                style = TextStyle(color = ROUTE_STATUS_COLOR, fontSize = ENTRY_DETAIL_FONT_SP.sp),
            )
        }
        for (row in content.rows) {
            WarningListRow(row)
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ActionChip(content.back, onBack)
        }
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun WarningListRow(row: RouteWarningRowContent) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GAP_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WarningIconCircle(routeWarningIcon(row.glyph), ROW_ICON_SIZE_DP)
        Column(modifier = Modifier.weight(1f)) {
            BasicText(
                text = row.kind,
                style =
                    TextStyle(
                        color = ROUTE_VALUE_COLOR,
                        fontSize = ROW_KIND_FONT_SP.sp,
                        fontWeight = FontWeight.Bold,
                    ),
            )
            row.detail?.let { detail ->
                BasicText(
                    text = detail,
                    style = TextStyle(color = ROUTE_STATUS_COLOR, fontSize = ROW_DETAIL_FONT_SP.sp),
                )
            }
        }
        BasicText(
            text = row.distance,
            style = TextStyle(color = ROUTE_VALUE_COLOR, fontSize = ROW_DISTANCE_FONT_SP.sp),
        )
    }
}

@Suppress("ktlint:standard:function-naming")
@Composable
private fun WarningIconCircle(
    icon: ImageVector,
    sizeDp: Int,
) {
    Box(
        modifier =
            Modifier
                .size(sizeDp.dp)
                .background(ROUTE_WARNING_ICON_BACKGROUND, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        // The kind is written beside the pictogram, so the icon has no name of its own.
        ShellIcon(icon = icon, tint = ROUTE_WARNING_ICON_COLOR, modifier = Modifier.size(WARNING_ICON_DP.dp))
    }
}

/**
 * The collapsed row for [warnings], or null when there is nothing to warn
 * about. The count is never zero here, so a caller needs one check.
 */
internal fun routeWarningsEntryContent(
    warnings: List<RouteWarningRow>,
    strings: Strings,
): RouteWarningsEntryContent? {
    if (warnings.isEmpty()) {
        return null
    }
    val count = warnings.size
    val title = strings.resolveQuantity(COUNT_KEY, count, listOf(count.toString()))
    return RouteWarningsEntryContent(title = title, summary = routeWarningSummary(warnings, strings))
}

/**
 * The distinct kinds in distance order, as the design's subtitle reads them:
 * "Ford, private way, steps". Only the first kind keeps its capital.
 */
internal fun routeWarningSummary(
    warnings: List<RouteWarningRow>,
    strings: Strings,
): String =
    warnings
        .map { row -> row.glyph }
        .distinct()
        .mapIndexed { index, glyph ->
            val kind = routeWarningKindText(glyph, strings)
            if (index == 0) kind else kind.replaceFirstChar { it.lowercase() }
        }.joinToString(SUMMARY_SEPARATOR)

/** The list for one route, with the profile the warnings were scanned for. */
internal fun routeWarningsSheetContent(
    profile: RouteProfile,
    durationSeconds: Double,
    distanceMeters: Double,
    warnings: List<RouteWarningRow>,
    strings: Strings,
    locale: Locale = Locale.getDefault(),
    units: UnitSystem = UnitSystem.Metric,
): RouteWarningsSheetContent =
    RouteWarningsSheetContent(
        title = strings.resolve(SHEET_TITLE_KEY),
        scope =
            strings.resolve(
                SCOPE_KEY,
                listOf(
                    // The profile opens the line, so it takes the sentence's capital.
                    profileLabel(profile, strings).replaceFirstChar { it.titlecase() },
                    routePlanAlternativeText(durationSeconds, strings),
                    UnitText.distance(distanceMeters, units, strings, locale),
                ),
            ),
        rows =
            warningStretches(warnings).map { stretch ->
                val glyph = stretch.first().glyph
                val kind = routeWarningKindText(glyph, strings)
                val ends =
                    listOf(stretch.first(), stretch.last())
                        .map { row -> UnitText.distance(row.distanceAlongRouteMeters, units, strings, locale) }
                        .distinct()
                RouteWarningRowContent(
                    glyph = glyph,
                    kind = if (stretch.size == 1) kind else "$kind ×${stretch.size}",
                    detail = routeWarningDetail(glyph, profile, strings),
                    distance = ends.joinToString(DISTANCE_RANGE_SEPARATOR),
                )
            },
        back = strings.resolve(BACK_KEY),
    )

/**
 * Warnings of one kind that follow each other with nothing else between them, as
 * one entry: a walk along a tram street meets a crossing at every corner, and a
 * row for each would bury the steps and the ford.
 */
private fun warningStretches(warnings: List<RouteWarningRow>): List<List<RouteWarningRow>> =
    warnings.fold(emptyList()) { stretches, row ->
        val last = stretches.lastOrNull()
        if (last?.first()?.glyph == row.glyph) stretches.dropLast(1) + listOf(last + row) else stretches + listOf(listOf(row))
    }

internal fun routeWarningKindText(
    glyph: RouteWarningGlyph,
    strings: Strings,
): String =
    when (glyph) {
        RouteWarningGlyph.Ford -> strings.resolve(KIND_FORD_KEY)
        RouteWarningGlyph.Steps -> strings.resolve(KIND_STEPS_KEY)
        RouteWarningGlyph.Barrier -> strings.resolve(KIND_BARRIER_KEY)
        RouteWarningGlyph.RailwayCrossing -> strings.resolve(KIND_RAILWAY_CROSSING_KEY)
        RouteWarningGlyph.TramLevelCrossing -> strings.resolve(KIND_TRAM_LEVEL_CROSSING_KEY)
        RouteWarningGlyph.PrivateWay -> strings.resolve(KIND_PRIVATE_WAY_KEY)
    }

/**
 * The second line of a warning row. The design gives the private way the OSM
 * tag it came from and the steps the bike advice; a walker on steps gets no
 * line, because "push the bike" is not their problem.
 */
internal fun routeWarningDetail(
    glyph: RouteWarningGlyph,
    profile: RouteProfile,
    strings: Strings,
): String? =
    when {
        glyph == RouteWarningGlyph.PrivateWay -> strings.resolve(DETAIL_PRIVATE_KEY)
        glyph == RouteWarningGlyph.Steps && profile == RouteProfile.Bike -> strings.resolve(DETAIL_PUSH_BIKE_KEY)
        else -> null
    }

internal fun routeWarningIcon(glyph: RouteWarningGlyph): ImageVector =
    when (glyph) {
        RouteWarningGlyph.Ford -> ShellIcons.Drop
        RouteWarningGlyph.Steps -> ShellIcons.Steps
        RouteWarningGlyph.Barrier -> ShellIcons.Barrier
        RouteWarningGlyph.RailwayCrossing, RouteWarningGlyph.TramLevelCrossing -> ShellIcons.Crossing
        RouteWarningGlyph.PrivateWay -> ShellIcons.Lock
    }

private const val WARNING_ICON_DP = 18
