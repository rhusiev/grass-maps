package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.navigation.NavigationInstruction
import nl.r1a.grassmaps.navigation.NavigationPhase
import nl.r1a.grassmaps.navigation.NavigationState
import nl.r1a.grassmaps.plugin.api.model.GeoPoint
import nl.r1a.grassmaps.plugin.api.model.UnitSystem
import nl.r1a.grassmaps.plugin.api.provider.Route
import nl.r1a.grassmaps.plugin.api.service.Strings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

class NavigationNotificationTest {
    @Test
    fun theTurnIsTheTitleAndItsDistanceIsTheText() {
        val content = content(NavigationState(phase = NavigationPhase.Following, nextInstruction = TURN, activeRoute = ROUTE))

        assertEquals("Turn left", content.title)
        assertEquals("250 m", content.text)
        assertEquals(false, content.paused)
    }

    @Test
    fun aLongDistanceReadsInKilometres() {
        val content =
            content(
                NavigationState(
                    phase = NavigationPhase.Rerouting,
                    nextInstruction = TURN.copy(distanceToInstructionMeters = 1_234.0),
                    activeRoute = ROUTE,
                ),
            )

        assertEquals("1.2 km", content.text)
    }

    @Test
    fun withoutATurnTheRouteRemainingDistanceIsShown() {
        val content =
            content(
                NavigationState(
                    phase = NavigationPhase.Following,
                    remainingDistanceMeters = 80.0,
                    activeRoute = ROUTE,
                ),
            )

        assertEquals("Following the route", content.title)
        assertEquals("80 m", content.text)
    }

    @Test
    fun imperialShowsFeetAndMiles() {
        val short =
            content(
                NavigationState(phase = NavigationPhase.Following, nextInstruction = TURN, activeRoute = ROUTE),
                UnitSystem.Imperial,
            )
        val long =
            content(
                NavigationState(
                    phase = NavigationPhase.Following,
                    nextInstruction = TURN.copy(distanceToInstructionMeters = 2_400.0),
                    activeRoute = ROUTE,
                ),
                UnitSystem.Imperial,
            )

        assertEquals("820 ft", short.text)
        assertEquals("1.5 mi", long.text)
    }

    @Test
    fun pausedKeepsTheTurnAndSaysPaused() {
        val content = content(NavigationState(phase = NavigationPhase.Paused, nextInstruction = TURN, activeRoute = ROUTE))

        assertEquals("Turn left", content.title)
        assertEquals("Navigation paused", content.text)
        assertEquals(true, content.paused)
    }

    @Test
    fun arrivalAndIdleHaveTheirOwnText() {
        val arrived = content(NavigationState(phase = NavigationPhase.Arrived, activeRoute = ROUTE))
        val idle = content(NavigationState())
        val stopped = content(NavigationState(phase = NavigationPhase.Stopped))

        assertEquals("You have arrived", arrived.title)
        assertNull(arrived.text)
        assertEquals("Starting navigation", idle.title)
        assertEquals("Navigation stopped", stopped.title)
    }

    @Test
    fun theNotificationOffersStopAloneAfterArrival() {
        assertEquals(
            listOf(NavigationNotificationAction.Stop),
            navigationNotificationActions(NavigationPhase.Arrived),
        )
        assertEquals(
            listOf(NavigationNotificationAction.Resume, NavigationNotificationAction.Stop),
            navigationNotificationActions(NavigationPhase.Paused),
        )
        assertEquals(
            listOf(NavigationNotificationAction.Pause, NavigationNotificationAction.Stop),
            navigationNotificationActions(NavigationPhase.Following),
        )
    }

    /** Round 9: the buttons stayed in the phone's language under a Ukrainian notification. */
    @Test
    fun theButtonsFollowTheInAppLanguage() {
        val strings = MutableStrings(catalog("values"))
        val titles = { NavigationNotificationAction.entries.map { strings.resolve(navigationActionTitleKey(it)) } }
        assertEquals(listOf("Pause", "Resume", "Stop"), titles())

        val ukrainian = catalog("values-uk")
        strings.use(ukrainian)

        assertEquals(listOf("Призупинити", "Продовжити", "Зупинити"), titles())
        assertSame("the service is not told about the change", ukrainian, strings.active.value)
    }

    /** A service cannot run on the JVM, so its string source is pinned: `getString` follows the phone's language. */
    @Test
    fun theServiceReadsNothingItDrawsFromThePhonesLanguage() {
        val service = File("src/main/java/nl/r1a/grassmaps/app/NavigationService.kt").readText()
        val drawn = service.substringBefore("private fun createChannel()")

        assertFalse(drawn.contains("getString("))
        assertTrue(drawn.contains("mutableStrings.active.collect { showState("))
    }

    private fun catalog(folder: String): Strings =
        object : Strings {
            private val xml = File("src/main/res/$folder/strings.xml").readText()

            override fun resolve(
                key: String,
                arguments: List<String>,
            ): String = Regex("""name="$key">([^<]*)<""").find(xml)?.groupValues?.get(1) ?: key

            override fun contains(key: String): Boolean = "name=\"$key\"" in xml
        }

    private fun content(
        state: NavigationState,
        units: UnitSystem = UnitSystem.Metric,
    ): NavigationNotificationContent = navigationNotificationContent(state, TestStrings, units, Locale.ROOT)

    private object TestStrings : Strings {
        override fun resolve(
            key: String,
            arguments: List<String>,
        ): String =
            when (key) {
                NavigationNotificationStrings.STARTING -> "Starting navigation"
                NavigationNotificationStrings.FOLLOWING -> "Following the route"
                NavigationNotificationStrings.ARRIVED -> "You have arrived"
                NavigationNotificationStrings.PAUSED -> "Navigation paused"
                NavigationNotificationStrings.STOPPED -> "Navigation stopped"
                "unit_distance_metres" -> "${arguments.first()} m"
                "unit_distance_kilometres" -> "${arguments.first()} km"
                "unit_distance_feet" -> "${arguments.first()} ft"
                "unit_distance_miles" -> "${arguments.first()} mi"
                else -> key
            }

        override fun contains(key: String): Boolean = true
    }

    private companion object {
        val ROUTE =
            Route(
                geometry = listOf(GeoPoint(49.8400, 24.0300), GeoPoint(49.8420, 24.0300)),
                distanceMeters = 222.0,
                durationSeconds = 200.0,
            )
        val TURN = NavigationInstruction(text = "Turn left", distanceToInstructionMeters = 250.0)
    }
}
