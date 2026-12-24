package nl.r1a.grassmaps.plugins.route.layer

import nl.r1a.grassmaps.plugin.api.model.AttributeValue
import nl.r1a.grassmaps.plugin.api.model.RouteLinePattern
import nl.r1a.grassmaps.plugin.api.model.RouteLineRun
import nl.r1a.grassmaps.plugin.api.model.RouteLineStyle
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.provider.RouteAttributes
import nl.r1a.grassmaps.plugin.api.provider.RouteSegment

/**
 * The route line's colour and pattern decision (T-0408).
 *
 * The routing engine's annotate pass already cut the line into runs and put
 * `grade`, `surface` and `highway` on them, so nothing here re-reads the map or
 * runs a second analysis. Each run becomes one drawn run: its colour from the
 * chosen mode's round-10 scale, its pattern from its own way and surface. The
 * runs are [Route.runs], not [Route.segments]: the legs are the same on an
 * annotated and an unannotated route, so reading them would lose the
 * attributes.
 *
 * The drawn runs always partition the geometry: an uncovered part keeps the
 * route's existing colour with no pattern rather than guessing a class, because
 * a gap in a continuous route line reads as a broken route. A route whose runs
 * carry none of the three attributes returns an empty style, and the map keeps
 * its plain single-colour line.
 *
 * Tracks are not coloured here. A track has no surface and no smoothness
 * attribute at all (T-0406's recorded gap), and the track layer receives
 * geometry without heights, so neither surface nor slope can be decided for it
 * without inventing data.
 */
object RouteColouring {
    fun style(
        route: Route?,
        mode: RouteColourMode,
        dark: Boolean,
        base: String = RouteRound10Palette.UNCLASSIFIED,
    ): RouteLineStyle {
        if (route == null || route.geometry.size < MINIMUM_GEOMETRY_POINTS || route.runs.isEmpty()) {
            return RouteLineStyle(colour = base)
        }
        if (route.runs.none(::carriesClass)) {
            return RouteLineStyle(colour = base)
        }
        val last = route.geometry.lastIndex
        val runs = mutableListOf<RouteLineRun>()
        var covered = NO_COVER
        for (segment in route.runs.sortedBy { it.startIndex }) {
            val start = segment.startIndex.coerceIn(0, last)
            val end = segment.endIndex.coerceIn(0, last)
            if (end - start < MINIMUM_RUN_POINTS - 1) {
                continue
            }
            if (start > covered + 1) {
                runs += run(covered.coerceAtLeast(0), start, null, mode, dark, base)
            }
            runs += run(start, end, segment, mode, dark, base)
            covered = maxOf(covered, end)
        }
        if (covered < last) {
            runs += run(covered.coerceAtLeast(0), last, null, mode, dark, base)
        }
        return RouteLineStyle(runs = runs, stripeColour = RouteRound10Palette.stripeColour(dark), colour = base)
    }

    /**
     * The pattern a segment's own way and surface carry: steps are striped, an
     * unpaved surface is dashed, everything else is solid. A steps way is the
     * stronger mark, so it wins when the surface is also unpaved.
     */
    fun pattern(segment: RouteSegment?): RouteLinePattern {
        if (segment == null) {
            return RouteLinePattern.Solid
        }
        if (RouteRound10Palette.isSteps(text(segment, RouteAttributes.HIGHWAY))) {
            return RouteLinePattern.Striped
        }
        val surface = RouteRound10Palette.surfaceClass(text(segment, RouteAttributes.SURFACE))
        return if (surface != null && !surface.isPaved) RouteLinePattern.Dashed else RouteLinePattern.Solid
    }

    /** The run's colour for [mode], or [base] for a run the mode cannot classify. */
    fun colour(
        segment: RouteSegment?,
        mode: RouteColourMode,
        dark: Boolean,
        base: String = RouteRound10Palette.UNCLASSIFIED,
    ): String {
        if (segment == null) {
            return base
        }
        return when (mode) {
            RouteColourMode.Route -> {
                base
            }

            RouteColourMode.Slope -> {
                val grade = (segment.attributes[RouteAttributes.GRADE] as? AttributeValue.NumberValue)?.value
                if (grade == null) {
                    base
                } else {
                    RouteRound10Palette.slopeColours(dark)[RouteRound10Palette.slopeBin(grade)]
                }
            }

            RouteColourMode.Surface -> {
                val surface = RouteRound10Palette.surfaceClass(text(segment, RouteAttributes.SURFACE))
                if (surface == null) {
                    base
                } else {
                    RouteRound10Palette.surfaceColours(dark).getValue(surface)
                }
            }
        }
    }

    private fun run(
        start: Int,
        end: Int,
        segment: RouteSegment?,
        mode: RouteColourMode,
        dark: Boolean,
        base: String,
    ): RouteLineRun =
        RouteLineRun(
            startIndex = start,
            endIndex = end,
            colour = colour(segment, mode, dark, base),
            pattern = pattern(segment),
        )

    /**
     * Whether a segment carries any attribute the line can be read by. A route
     * with none keeps the map's plain line rather than becoming one unclassified
     * run.
     */
    private fun carriesClass(segment: RouteSegment): Boolean =
        listOf(RouteAttributes.GRADE, RouteAttributes.SURFACE, RouteAttributes.HIGHWAY)
            .any { key -> segment.attributes.containsKey(key) }

    private fun text(
        segment: RouteSegment,
        key: String,
    ): String? = (segment.attributes[key] as? AttributeValue.TextValue)?.value?.takeIf { it.isNotBlank() }

    private const val MINIMUM_GEOMETRY_POINTS = 2
    private const val MINIMUM_RUN_POINTS = 2

    /** No geometry point is covered yet. */
    private const val NO_COVER = -1
}
