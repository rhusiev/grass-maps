package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.RoutePlanOption
import nl.r1a.grassmaps.plugin.api.model.RoutePlanState
import nl.r1a.grassmaps.plugin.api.model.RoutePlanStatus
import nl.r1a.grassmaps.plugin.api.provider.RouteProfile
import nl.r1a.grassmaps.plugin.api.service.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

/**
 * The mode chips and alternative cards of the planner panel (T-0612). A private
 * Composable cannot be rendered in this JVM module, so these tests pin the
 * derivation the panel draws: which modes have a computed time, the benefit a
 * card names beside the suggested route, and the one time source both the chip
 * and the summary read. A rendered assertion would be stronger.
 */
class RouteModeChipsTest {
    @Test
    fun everyModeCanBeChosenAndOnlyTheRoutedOneHasATime() {
        val chips = routeModeChips(READY.copy(profile = RouteProfile.Bike), strings())

        assertEquals(listOf(RouteProfile.Walk, RouteProfile.Bike, RouteProfile.Hike), chips.map { it.profile })
        assertEquals("no time is invented for walk or hike", listOf(null, "25 min", null), chips.map { it.time })
        assertEquals(listOf(false, true, false), chips.map { it.selected })
        assertEquals(listOf("Walk", "Bike · 25 min", "Hike"), chips.map { it.description })
    }

    @Test
    fun aPlanWithNoReturnedRouteStillOffersTheModesWithoutATime() {
        val chips = routeModeChips(READY.copy(options = emptyList()), strings())

        assertEquals(3, chips.size)
        assertTrue(chips.all { it.time == null })
    }

    @Test
    fun theChipAndTheSelectedCardUseTheSameTimeAsTheSummary() {
        val time = RoutePreviewTime(seconds = 1_200.0, model = "Tobler walk")

        assertEquals("20 min", routePlanPreview(READY, strings(), Locale.US, ZoneId.of("UTC"), time)?.time)
        assertEquals("20 min", routeModeChips(READY, strings(), time).single { it.selected }.time)
        assertEquals("20 min", routeAlternativeCards(READY, strings(), times = mapOf(0 to time)).single().time)
    }

    @Test
    fun aSelectionMovesTheMarkAndKeepsEveryLabel() {
        val state = READY.copy(options = listOf(READY.options.first(), option(DURATION_SECONDS - 120.0)))

        val first = routeAlternativeCards(state, strings())
        val second = routeAlternativeCards(state.copy(selectedIndex = 1), strings())

        assertEquals(listOf(true, false), first.map { it.selected })
        assertEquals(listOf(false, true), second.map { it.selected })
        assertEquals(listOf("Suggested", "2 min faster"), first.map { it.label })
        assertEquals(first.map { it.label }, second.map { it.label })
        assertEquals(listOf("25 min", "23 min"), second.map { it.time })
    }

    @Test
    fun theTerrainTimesDecideWhichRouteIsFaster() {
        val state = READY.copy(options = listOf(READY.options.first(), option(DURATION_SECONDS - 120.0)))
        val times =
            mapOf(
                0 to RoutePreviewTime(seconds = 1_500.0, model = "Tobler walk"),
                1 to RoutePreviewTime(seconds = 1_800.0, model = "Tobler walk"),
            )

        listOf(0, 1).forEach { selected ->
            val cards = routeAlternativeCards(state.copy(selectedIndex = selected), strings(), times)

            assertEquals(listOf("Suggested", "Another route"), cards.map { it.label })
            assertEquals(listOf("25 min", "30 min"), cards.map { it.time })
        }
    }

    @Test
    fun aFasterAlternativeNamesTheTimeItSaves() {
        val faster = option(DURATION_SECONDS - 60.0)
        val state = READY.copy(options = listOf(READY.options.first(), faster), selectedIndex = 0)

        val cards = routeAlternativeCards(state, strings())

        assertEquals("Suggested", cards[0].label)
        assertEquals("1 min faster", cards[1].label)
        assertEquals("24 min", cards[1].time)
    }

    @Test
    fun aSlowerAlternativeWithLessClimbNamesTheClimbItSaves() {
        val flatter = option(DURATION_SECONDS + 60.0)
        val state = READY.copy(options = listOf(READY.options.first(), flatter), selectedIndex = 0)
        val ascent = mapOf(0 to 62.0, 1 to 48.0)

        val cards = routeAlternativeCards(state, strings(), ascentMeters = ascent)

        assertEquals("14 m less climb", cards[1].label)
        assertEquals("26 min", cards[1].time)
        assertEquals("↑48 m", cards[1].detail)
    }

    @Test
    fun aCardShowsAscentOnlyWhenTheEngineSuppliesIt() {
        val state = READY.copy(options = listOf(READY.options.first(), option(DURATION_SECONDS - 60.0)))
        val ascent = mapOf(0 to 62.0, 1 to 66.0)

        val cards = routeAlternativeCards(state, strings(), ascentMeters = ascent)

        assertEquals("1 min faster", cards[1].label)
        assertEquals("↑62 m", cards[0].ascent)
        assertEquals("↑66 m", cards[1].ascent)
    }

    @Test
    fun aMissingClimbPutsTheDistanceOnEveryCardSoTheyStayComparable() {
        val state = READY.copy(options = listOf(READY.options.first(), option(DURATION_SECONDS)))

        val cards = routeAlternativeCards(state, strings(), ascentMeters = mapOf(0 to 0.0, 1 to 3.0))

        assertEquals(cards.map { it.distance }, cards.map { it.detail })
    }

    @Test
    fun noBenefitOrAscentIsInventedWhenTheEngineSuppliesNoData() {
        val slower = option(DURATION_SECONDS + 60.0)
        val state = READY.copy(options = listOf(READY.options.first(), slower), selectedIndex = 0)

        val cards = routeAlternativeCards(state, strings())

        assertEquals("Another route", cards[1].label)
        assertNull(cards[1].ascent)
        assertEquals("the length stands in for the missing climb", cards[1].distance, cards[1].detail)
    }

    @Test
    fun aBenefitSmallerThanOneMinuteIsNotRoundedUp() {
        val slightlyFaster = option(DURATION_SECONDS - 30.0)
        val state = READY.copy(options = listOf(READY.options.first(), slightlyFaster), selectedIndex = 0)

        val cards = routeAlternativeCards(state, strings())

        assertEquals("Another route", cards[1].label)
    }

    @Test
    fun noReturnedOptionsYieldsNoAlternativeCards() {
        assertTrue(routeAlternativeCards(READY.copy(options = emptyList()), strings()).isEmpty())
    }

    @Test
    fun theBenefitAndAscentCopyExistsInBothLocales() {
        val english = TestStringCatalog.read("../app/src/main/res/values/strings.xml").resolver()
        val ukrainian = TestStringCatalog.read("../app/src/main/res/values-uk/strings.xml").resolver()
        val flatter = option(DURATION_SECONDS + 60.0)
        val state = READY.copy(options = listOf(READY.options.first(), flatter), selectedIndex = 0)
        val ascent = mapOf(0 to 62.0, 1 to 48.0)

        val englishCards = routeAlternativeCards(state, english, ascentMeters = ascent)
        val ukrainianCards = routeAlternativeCards(state, ukrainian, ascentMeters = ascent)

        assertEquals("14 m less climb", englishCards[1].label)
        assertEquals("↑48\u00A0м", ukrainianCards[1].ascent)
        assertEquals("14 м менше підйому", ukrainianCards[1].label)
        assertEquals("Suggested", englishCards[0].label)
        assertEquals("Рекомендований", ukrainianCards[0].label)
    }

    private fun strings(): Strings =
        object : Strings {
            private val templates =
                mapOf(
                    "route_preview_minutes" to "%1\$s min",
                    "route_preview_hours" to "%1\$s h",
                    "route_preview_hours_minutes" to "%1\$s h %2\$s min",
                    "route_preview_start" to "Start",
                    "route_preview_save" to "Save",
                    "route_preferences_profile_walk" to "walk",
                    "route_preferences_profile_bike" to "bike",
                    "route_preferences_profile_hike" to "hike",
                    "route_preferences_profile_car" to "car",
                    "route_alternative_suggested" to "Suggested",
                    "route_alternative_other" to "Another route",
                    "route_alternative_faster" to "%1\$s min faster",
                    "route_alternative_less_climb" to "%1\$s m less climb",
                    "route_alternative_ascent" to "↑%1\$s",
                    "unit_elevation_metres" to "%1\$s m",
                )

            override fun resolve(
                key: String,
                arguments: List<String>,
            ): String {
                val template = templates[key] ?: return key
                return String.format(Locale.US, template, *arguments.toTypedArray())
            }

            override fun contains(key: String): Boolean = key in templates
        }

    private companion object {
        const val NOW_MILLIS = 1_700_000_000_000L
        const val DISTANCE_METERS = 7_052.0
        const val DURATION_SECONDS = 1_482.0

        fun option(seconds: Double) =
            RoutePlanOption(
                geometry = listOf(GeoPoint(49.8290, 23.9520), GeoPoint(49.8420, 24.0320)),
                distanceMeters = DISTANCE_METERS,
                durationSeconds = seconds,
                arrivalEpochMillis = NOW_MILLIS + seconds.toLong() * 1_000L,
            )

        val READY =
            RoutePlanState(
                status = RoutePlanStatus.Ready,
                options = listOf(option(DURATION_SECONDS)),
            )
    }
}
