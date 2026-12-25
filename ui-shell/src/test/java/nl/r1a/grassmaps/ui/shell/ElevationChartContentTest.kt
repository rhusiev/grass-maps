package nl.r1a.grassmaps.ui.shell

import androidx.compose.ui.graphics.Color
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.service.Strings
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartAxis
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartPoint
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartRange
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartRangeStats
import nl.r1a.grassmaps.plugin.ui.api.ElevationChartState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

/** The elevation chart's labels, axis chips and its mapping from the profile (T-0404). */
class ElevationChartContentTest {
    @Test
    fun theChartKeepsTheEngineSamplesAndOnlyMovesThemAlongTheAxis() {
        val content = chart(ElevationChartState(points = TIMED_POINTS))

        assertEquals(3, content.line.size)
        assertEquals(300.0, content.minElevationMeters, 0.0)
        assertEquals(340.0, content.maxElevationMeters, 0.0)
        assertEquals(0f, content.line.first().x, 1e-6f)
        assertEquals(1f, content.line.last().x, 1e-6f)
    }

    @Test
    fun eachAxisMapsAKnownSampleToItsExpectedX() {
        val distance = ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.Distance)
        val duration = ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.Duration)
        val timeOfDay = ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.TimeOfDay)

        assertEquals(0.0, valueAt(elevationChartX(distance, 0)), 1e-6)
        assertEquals(0.5, valueAt(elevationChartX(distance, 1)), 1e-6)
        assertEquals(1.0, valueAt(elevationChartX(distance, 2)), 1e-6)
        assertEquals(0.0, valueAt(elevationChartX(duration, 0)), 1e-6)
        assertEquals(0.5, valueAt(elevationChartX(duration, 1)), 1e-6)
        assertEquals(1.0, valueAt(elevationChartX(duration, 2)), 1e-6)
        assertEquals(0.0, valueAt(elevationChartX(timeOfDay, 0)), 1e-6)
        assertEquals(0.5, valueAt(elevationChartX(timeOfDay, 1)), 1e-6)
        assertEquals(1.0, valueAt(elevationChartX(timeOfDay, 2)), 1e-6)
    }

    @Test
    fun theAxisChipsNameTheThreeAxesAndSelectOne() {
        val content = chart(ElevationChartState(points = TIMED_POINTS))

        assertEquals(listOf("Distance", "Duration", "Time of day"), content.axes.map { it.label })
        assertEquals(listOf(true, false, false), content.axes.map { it.selected })
    }

    @Test
    fun theDurationChipIsSelectedWhenThatAxisIsChosen() {
        val content = chart(ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.Duration))

        assertEquals(listOf(false, true, false), content.axes.map { it.selected })
        assertEquals(ElevationChartAxis.Duration, content.axis)
    }

    @Test
    fun anUntimedProfileOffersOnlyTheDistanceAxis() {
        val content = chart(ElevationChartState(points = UNTIMED_POINTS))

        assertEquals(listOf("Distance"), content.axes.map { it.label })
        assertEquals(ElevationChartAxis.Distance, content.axis)
    }

    @Test
    fun aChosenTimeAxisFallsBackToDistanceWhenTheProfileHasNoTiming() {
        val state = ElevationChartState(points = UNTIMED_POINTS, axis = ElevationChartAxis.TimeOfDay)

        assertEquals(ElevationChartAxis.Distance, state.effectiveAxis)
        assertEquals(ElevationChartAxis.Distance, chart(state).axis)
    }

    @Test
    fun aShortOrEmptyProfileDrawsNothing() {
        assertNull(
            elevationChartContent(
                ElevationChartState(points = listOf(TIMED_POINTS.first())),
                MapStrings(ENGLISH),
                LOCALE,
                ZONE,
            ),
        )
        assertNull(elevationChartContent(ElevationChartState(), MapStrings(ENGLISH), LOCALE, ZONE))
    }

    @Test
    fun theDistanceAxisLabelsAWholeKilometreSpanInMetres() {
        val content = chart(ElevationChartState(points = TIMED_POINTS))

        assertEquals(
            listOf("0 m", "200 m", "400 m", "600 m", "800 m", "1000 m"),
            content.xTicks.map { it.label },
        )
        assertEquals(0f, content.xTicks.first().fraction, 1e-6f)
        assertEquals(1f, content.xTicks.last().fraction, 1e-6f)
    }

    @Test
    fun aLongDistanceAxisLabelsWholeKilometres() {
        val points =
            listOf(
                ElevationChartPoint(distanceMeters = 0.0, elevationMeters = 280.0),
                ElevationChartPoint(distanceMeters = 2_300.0, elevationMeters = 300.0),
                ElevationChartPoint(distanceMeters = 4_600.0, elevationMeters = 340.0),
            )

        val content = chart(ElevationChartState(points = points))

        assertEquals(
            listOf("0 km", "1 km", "2 km", "3 km", "4 km", "4.6 km"),
            content.xTicks.map { it.label },
        )
    }

    @Test
    fun theDurationAxisLabelsItsOwnTimes() {
        val content = chart(ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.Duration))

        assertEquals(listOf("0 min", "15 min", "30 min"), content.xTicks.map { it.label })
    }

    @Test
    fun theTimeOfDayAxisLabelsClockTimes() {
        val content = chart(ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.TimeOfDay))

        val labels = content.xTicks.map { it.label }
        assertTrue(labels.isNotEmpty())
        assertTrue(labels.all { label -> CLOCK.matches(label) })
    }

    @Test
    fun theElevationLabelsCarryMetres() {
        val content = chart(ElevationChartState(points = TIMED_POINTS))

        assertEquals(listOf("340 m", "327 m", "313 m", "300 m"), content.yTicks.map { it.label })
    }

    @Test
    fun imperialUnitsLabelTheClimbInFeet() {
        val content = chart(ElevationChartState(points = TIMED_POINTS), units = UnitSystem.Imperial)

        assertEquals(listOf("1115 ft", "1072 ft", "1028 ft", "984 ft"), content.yTicks.map { it.label })
        assertEquals(
            "984 ft low ... 1115 ft high",
            chart(
                ElevationChartState(points = TIMED_POINTS),
                colour = ElevationChartColour.Altitude,
                units = UnitSystem.Imperial,
            ).legend.caption,
        )
    }

    @Test
    fun imperialUnitsLabelTheDistanceAxisInFeetAndMiles() {
        val short = chart(ElevationChartState(points = TIMED_POINTS), units = UnitSystem.Imperial)
        val long =
            chart(
                ElevationChartState(
                    points =
                        listOf(
                            ElevationChartPoint(distanceMeters = 0.0, elevationMeters = 280.0),
                            ElevationChartPoint(distanceMeters = 2_300.0, elevationMeters = 300.0),
                            ElevationChartPoint(distanceMeters = 4_600.0, elevationMeters = 340.0),
                        ),
                ),
                units = UnitSystem.Imperial,
            )

        assertEquals(
            listOf("0 ft", "1000 ft", "2000 ft", "3000 ft", "3281 ft"),
            short.xTicks.map { it.label },
        )
        assertEquals(listOf("0 mi", "1 mi", "2 mi", "2.9 mi"), long.xTicks.map { it.label })
    }

    @Test
    fun aSteadyClimbIsFilledWithTheClimbColour() {
        val content = chart(ElevationChartState(points = TIMED_POINTS))

        assertEquals(2, content.fills.size)
        assertTrue(content.fills.all { fill -> fill.bin > FLAT_BIN })
    }

    @Test
    fun theSlopeScaleIsSevenBinsFromSteepDownToSteepUp() {
        assertEquals(0, elevationSlopeBin(-20.0))
        assertEquals(1, elevationSlopeBin(-10.0))
        assertEquals(2, elevationSlopeBin(-4.0))
        assertEquals(3, elevationSlopeBin(0.0))
        assertEquals(4, elevationSlopeBin(5.0))
        assertEquals(5, elevationSlopeBin(10.0))
        assertEquals(6, elevationSlopeBin(20.0))
        assertEquals(7, ELEVATION_COLOUR_BINS)
    }

    @Test
    fun aSlopeExactlyOnAStopStaysInTheLowerBin() {
        assertEquals(0, elevationSlopeBin(-15.0))
        assertEquals(1, elevationSlopeBin(-8.0))
        assertEquals(2, elevationSlopeBin(-3.0))
        assertEquals(3, elevationSlopeBin(3.0))
        assertEquals(4, elevationSlopeBin(8.0))
        assertEquals(5, elevationSlopeBin(15.0))
        assertEquals(1, elevationSlopeBin(-14.999))
        assertEquals(6, elevationSlopeBin(15.001))
    }

    @Test
    fun theAltitudeScaleIsSevenBinsFromLowToHigh() {
        val edge = 1.0 / ELEVATION_COLOUR_BINS

        assertEquals(0, elevationAltitudeBin(0.0))
        assertEquals(1, elevationAltitudeBin(edge * 1.5))
        assertEquals(3, elevationAltitudeBin(0.5))
        assertEquals(5, elevationAltitudeBin(edge * 5.5))
        assertEquals(6, elevationAltitudeBin(1.0))
    }

    @Test
    fun anAltitudeExactlyOnAnEdgeStaysInTheLowerBin() {
        val edge = 1.0 / ELEVATION_COLOUR_BINS

        assertEquals(0, elevationAltitudeBin(edge))
        assertEquals(1, elevationAltitudeBin(edge * 2.0))
        assertEquals(5, elevationAltitudeBin(edge * 6.0))
        assertEquals(6, elevationAltitudeBin(edge * 6.0 + 1e-6))
    }

    @Test
    fun theAltitudeModeFillsTheSameStopsFromTheTracksOwnRange() {
        val content = chart(ElevationChartState(points = TIMED_POINTS), colour = ElevationChartColour.Altitude)

        assertEquals(listOf(1, 5), content.fills.map { fill -> fill.bin })
        assertEquals(ElevationChartColour.Altitude, content.colour)
        assertEquals(TIMED_POINTS.map { it.elevationMeters }.min(), content.minElevationMeters, 0.0)
        assertEquals(TIMED_POINTS.map { it.elevationMeters }.max(), content.maxElevationMeters, 0.0)
    }

    @Test
    fun aFlatProfileDrawsInOneColourInBothModes() {
        val state = ElevationChartState(points = FLAT_POINTS)

        val slope = chart(state)
        val altitude = chart(state, colour = ElevationChartColour.Altitude)

        assertEquals(listOf(FLAT_BIN, FLAT_BIN), slope.fills.map { fill -> fill.bin })
        assertEquals(listOf(FLAT_BIN, FLAT_BIN), altitude.fills.map { fill -> fill.bin })
        assertEquals(0.5f, altitude.line.first().y, 1e-6f)
        assertEquals("300 m low ... 300 m high", altitude.legend.caption)
    }

    @Test
    fun switchingModesKeepsTheSlicesContiguousAndTheTotalsEqual() {
        val state = ElevationChartState(points = TIMED_POINTS)
        val slope = chart(state)
        val altitude = chart(state, colour = ElevationChartColour.Altitude)

        assertEquals(slope.fills.size, altitude.fills.size)
        assertEquals(slope.fills.first().startFraction, altitude.fills.first().startFraction, 0f)
        assertEquals(slope.fills.last().endFraction, altitude.fills.last().endFraction, 0f)
        assertEquals(filledShare(slope), filledShare(altitude), 1e-6)
        assertContiguous(slope)
        assertContiguous(altitude)
    }

    @Test
    fun aProfileWithOnePointDrawsNothingInEitherMode() {
        val state = ElevationChartState(points = listOf(TIMED_POINTS.first()))

        assertNull(elevationChartContent(state, MapStrings(ENGLISH), LOCALE, ZONE))
        assertNull(
            elevationChartContent(state, MapStrings(ENGLISH), LOCALE, ZONE, ElevationChartColour.Altitude),
        )
    }

    @Test
    fun theLightAndDarkPalettesUseTheValidatedRound10Colours() {
        val light = elevationChartPalette(dark = false)
        val dark = elevationChartPalette(dark = true)

        assertEquals("#0D366B", light.slope.first().toHex())
        assertEquals("#8F1D1A", light.slope.last().toHex())
        assertEquals("#B7D3F6", dark.slope.first().toHex())
        assertEquals("#FFC4BC", dark.slope.last().toHex())
        assertNotEquals(light.surface, dark.surface)
        assertNotEquals(light.line, dark.line)
        assertEquals(ELEVATION_COLOUR_BINS, light.slope.size)
        assertEquals(ELEVATION_COLOUR_BINS, dark.slope.size)
    }

    @Test
    fun theLabelsResolveInUkrainian() {
        val content = chart(ElevationChartState(points = TIMED_POINTS), MapStrings(UKRAINIAN))

        assertEquals("Висота", content.title)
        assertEquals(listOf("Відстань", "Тривалість", "Час доби"), content.axes.map { it.label })
        assertFalse(content.xTicks.isEmpty())
    }

    @Test
    fun theColourChipsAndTheLegendResolveInBothLanguages() {
        val english = chart(ElevationChartState(points = TIMED_POINTS))
        val englishAltitude = chart(ElevationChartState(points = TIMED_POINTS), colour = ElevationChartColour.Altitude)
        val ukrainian =
            chart(
                ElevationChartState(points = TIMED_POINTS),
                MapStrings(UKRAINIAN),
                ElevationChartColour.Slope,
            )
        val ukrainianAltitude =
            chart(
                ElevationChartState(points = TIMED_POINTS),
                MapStrings(UKRAINIAN),
                ElevationChartColour.Altitude,
            )

        assertEquals(listOf("Slope", "Altitude"), english.colours.map { it.label })
        assertEquals(listOf(true, false), english.colours.map { it.selected })
        assertEquals(listOf(false, true), englishAltitude.colours.map { it.selected })
        assertEquals("Steep down to steep up", english.legend.caption)
        assertEquals("300 m low ... 340 m high", englishAltitude.legend.caption)
        assertEquals(listOf("Нахил", "Висота"), ukrainian.colours.map { it.label })
        assertEquals("Від крутого спуску до крутого підйому", ukrainian.legend.caption)
        assertEquals("300 м низько ... 340 м високо", ukrainianAltitude.legend.caption)
        assertEquals((0 until ELEVATION_COLOUR_BINS).toList(), english.legend.bins)
        assertEquals((0 until ELEVATION_COLOUR_BINS).toList(), englishAltitude.legend.bins)
    }

    @Test
    fun aDragFractionMapsBackToTheDistanceItCovers() {
        val distance = ElevationChartState(points = TIMED_POINTS)
        val duration = ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.Duration)
        val timeOfDay = ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.TimeOfDay)

        assertEquals(0.0, elevationDistanceAt(distance, 0f) ?: -1.0, 1e-6)
        assertEquals(500.0, elevationDistanceAt(distance, 0.5f) ?: -1.0, 1e-6)
        assertEquals(1_000.0, elevationDistanceAt(distance, 1f) ?: -1.0, 1e-6)
        assertEquals(500.0, elevationDistanceAt(duration, 0.5f) ?: -1.0, 1e-6)
        assertEquals(500.0, elevationDistanceAt(timeOfDay, 0.5f) ?: -1.0, 1e-6)
        assertEquals(250.0, elevationDistanceAt(distance, 0.25f) ?: -1.0, 1e-6)
    }

    @Test
    fun aDistanceMapsOntoItsPlaceOnEveryAxis() {
        val distance = ElevationChartState(points = TIMED_POINTS)
        val duration = ElevationChartState(points = TIMED_POINTS, axis = ElevationChartAxis.Duration)

        assertEquals(0.5, valueAt(elevationChartXAtDistance(distance, 500.0)), 1e-6)
        assertEquals(0.25, valueAt(elevationChartXAtDistance(distance, 250.0)), 1e-6)
        assertEquals(0.5, valueAt(elevationChartXAtDistance(duration, 500.0)), 1e-6)
        assertEquals(0.0, valueAt(elevationChartXAtDistance(distance, -100.0)), 1e-6)
        assertEquals(1.0, valueAt(elevationChartXAtDistance(distance, 9_000.0)), 1e-6)
    }

    @Test
    fun theSelectedRangeDrawsTheBandWhereItLies() {
        val state = ElevationChartState(points = TIMED_POINTS, selection = SELECTION)

        val band = chart(state).band

        assertEquals(0.25f, band?.startFraction ?: -1f, 1e-6f)
        assertEquals(0.75f, band?.endFraction ?: -1f, 1e-6f)
    }

    @Test
    fun theBandFollowsTheChosenAxis() {
        val state =
            ElevationChartState(
                points = TIMED_POINTS,
                axis = ElevationChartAxis.Duration,
                selection = SELECTION,
            )

        val band = chart(state).band

        assertEquals(0.25f, band?.startFraction ?: -1f, 1e-6f)
        assertEquals(0.75f, band?.endFraction ?: -1f, 1e-6f)
    }

    @Test
    fun anUnselectedChartHasNoBand() {
        assertNull(chart(ElevationChartState(points = TIMED_POINTS)).band)
    }

    @Test
    fun aClimbBadgeChoosesItsNumberByContrast() {
        assertEquals(Color(0xFFFFFFFF), elevationBadgeInk(Color(0xFFD9473E)))
        assertEquals(Color(0xFF202124), elevationBadgeInk(Color(0xFFEE8C80)))
        assertEquals(Color(0xFFFFFFFF), elevationBadgeInk(Color(0xFF8F1D1A)))
        assertEquals(Color(0xFF202124), elevationBadgeInk(Color(0xFFFFC4BC)))
    }

    private fun chart(
        state: ElevationChartState,
        strings: Strings = MapStrings(ENGLISH),
        colour: ElevationChartColour = ElevationChartColour.Slope,
        units: UnitSystem = UnitSystem.Metric,
    ): ElevationChartContent {
        val content = elevationChartContent(state, strings, LOCALE, ZONE, colour, units)
        assertNotNull(content)
        return content ?: error("no chart content")
    }

    private fun filledShare(content: ElevationChartContent): Double =
        content.fills.sumOf { fill -> (fill.endFraction - fill.startFraction).toDouble() }

    private fun assertContiguous(content: ElevationChartContent) {
        content.fills.zipWithNext().forEach { (before, after) ->
            assertEquals(before.endFraction, after.startFraction, 1e-6f)
            assertTrue(after.startFraction < after.endFraction)
        }
    }

    private fun valueAt(fraction: Float?): Double {
        assertNotNull(fraction)
        return (fraction ?: error("no fraction")).toDouble()
    }

    private fun Color.toHex(): String = "#%06X".format(value.toLong().shr(32).and(0xFFFFFF))

    private class MapStrings(
        private val values: Map<String, String>,
    ) : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String {
            val template = values[key] ?: key
            return if (arguments.isEmpty()) template else String.format(Locale.ROOT, template, *arguments.toTypedArray())
        }

        override fun contains(key: String): Boolean = key in values
    }

    private companion object {
        const val FLAT_BIN = 3
        const val START_MILLIS = 1_700_000_000_000L
        val LOCALE: Locale = Locale.ENGLISH
        val ZONE: ZoneId = ZoneId.of("UTC")
        val CLOCK = Regex("\\d{2}:\\d{2}")

        val TIMED_POINTS =
            listOf(
                ElevationChartPoint(
                    distanceMeters = 0.0,
                    elevationMeters = 300.0,
                    elapsedMillis = 0L,
                    timeOfDayMillis = START_MILLIS,
                ),
                ElevationChartPoint(
                    distanceMeters = 500.0,
                    elevationMeters = 320.0,
                    elapsedMillis = 900_000L,
                    timeOfDayMillis = START_MILLIS + 900_000L,
                ),
                ElevationChartPoint(
                    distanceMeters = 1_000.0,
                    elevationMeters = 340.0,
                    elapsedMillis = 1_800_000L,
                    timeOfDayMillis = START_MILLIS + 1_800_000L,
                ),
            )

        val UNTIMED_POINTS =
            listOf(
                ElevationChartPoint(distanceMeters = 0.0, elevationMeters = 300.0),
                ElevationChartPoint(distanceMeters = 1_000.0, elevationMeters = 320.0),
            )

        val FLAT_POINTS =
            listOf(
                ElevationChartPoint(distanceMeters = 0.0, elevationMeters = 300.0),
                ElevationChartPoint(distanceMeters = 500.0, elevationMeters = 300.0),
                ElevationChartPoint(distanceMeters = 1_000.0, elevationMeters = 300.0),
            )

        val SELECTION =
            ElevationChartRangeStats(
                range = ElevationChartRange(startMeters = 250.0, endMeters = 750.0),
                distanceMeters = 500.0,
                ascentMeters = 20.0,
                descentMeters = 0.0,
                averageGradePercent = 4.0,
                durationMillis = 900_000L,
            )

        val ENGLISH =
            mapOf(
                "elevation_chart_title" to "Elevation",
                "elevation_chart_axis_distance" to "Distance",
                "elevation_chart_axis_duration" to "Duration",
                "elevation_chart_axis_time_of_day" to "Time of day",
                "elevation_chart_colour_slope" to "Slope",
                "elevation_chart_colour_altitude" to "Altitude",
                "elevation_chart_legend_slope" to "Steep down to steep up",
                "elevation_chart_legend_altitude" to "%1\$s m low ... %2\$s m high",
                "elevation_chart_legend_altitude_feet" to "%1\$s ft low ... %2\$s ft high",
                "unit_distance_metres" to "%1\$s m",
                "unit_distance_kilometres" to "%1\$s km",
                "unit_distance_feet" to "%1\$s ft",
                "unit_distance_miles" to "%1\$s mi",
                "unit_elevation_metres" to "%1\$s m",
                "unit_elevation_feet" to "%1\$s ft",
                "elevation_chart_minutes" to "%1\$s min",
                "elevation_chart_hours" to "%1\$s h",
                "elevation_chart_hours_minutes" to "%1\$s h %2\$s min",
            )

        val UKRAINIAN =
            mapOf(
                "elevation_chart_title" to "Висота",
                "elevation_chart_axis_distance" to "Відстань",
                "elevation_chart_axis_duration" to "Тривалість",
                "elevation_chart_axis_time_of_day" to "Час доби",
                "elevation_chart_colour_slope" to "Нахил",
                "elevation_chart_colour_altitude" to "Висота",
                "elevation_chart_legend_slope" to "Від крутого спуску до крутого підйому",
                "elevation_chart_legend_altitude" to "%1\$s м низько ... %2\$s м високо",
                "unit_distance_metres" to "%1\$s м",
                "unit_distance_kilometres" to "%1\$s км",
                "unit_distance_feet" to "%1\$s фут",
                "unit_distance_miles" to "%1\$s миля",
                "unit_elevation_metres" to "%1\$s м",
                "unit_elevation_feet" to "%1\$s фут",
                "elevation_chart_minutes" to "%1\$s хв",
                "elevation_chart_hours" to "%1\$s год",
                "elevation_chart_hours_minutes" to "%1\$s год %2\$s хв",
            )
    }
}
