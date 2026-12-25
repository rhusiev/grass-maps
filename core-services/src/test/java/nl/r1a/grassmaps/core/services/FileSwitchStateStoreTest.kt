package nl.r1a.grassmaps.core.services

import kotlinx.coroutines.runBlocking
import nl.r1a.grassmaps.plugin.api.error.Outcome
import nl.r1a.grassmaps.plugin.api.service.NetworkSwitches
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FileSwitchStateStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "settings/privacy-switches.json") }

    private fun nextStart() = PrivacySwitchSettings(store = FileSwitchStateStore { file })

    private fun PrivacySwitchSettings.on() = states().filter { it.enabled }.map { it.switch }

    @Test
    fun aSwitchKeepsItsStateAcrossStarts() =
        runBlocking {
            nextStart().run {
                setEnabled(NetworkSwitches.regionUpdates, true)
                setEnabled(NetworkSwitches.onlineSearch, true)
                setEnabled(NetworkSwitches.onlineSearch, false)
            }

            val settings = nextStart().also { it.load() }

            assertEquals(listOf(NetworkSwitches.regionUpdates), settings.on())
            assertEquals(settings.states(), settings.changes.value)
        }

    @Test
    fun everySwitchIsOffUntilTheFileWasRead() =
        runBlocking {
            nextStart().setEnabled(NetworkSwitches.regionUpdates, true)

            assertFalse(nextStart().state(NetworkSwitches.regionUpdates).enabled)
        }

    @Test
    fun aChangeBeforeTheLoadKeepsTheOtherStoredSwitches() =
        runBlocking {
            nextStart().setEnabled(NetworkSwitches.regionUpdates, true)
            nextStart().setEnabled(NetworkSwitches.onlineTiles, true)

            val settings = nextStart().also { it.load() }

            assertEquals(setOf(NetworkSwitches.regionUpdates, NetworkSwitches.onlineTiles), settings.on().toSet())
        }

    @Test
    fun aDamagedOrNewerFileGrantsNothing() =
        runBlocking {
            val id = NetworkSwitches.onlineSearch.value
            file.parentFile?.mkdirs()
            for (text in listOf("", "{", "[]", """{"enabled":["$id"]}""", """{"version":2,"enabled":["$id"]}""")) {
                file.writeText(text)
                assertTrue(text, nextStart().also { it.load() }.on().isEmpty())
            }
        }

    @Test
    fun aChoiceThatCannotBeStoredHoldsAndReportsTheFailure() =
        runBlocking {
            File(folder.root, "settings").writeText("")
            val settings = nextStart()

            assertTrue(settings.setEnabled(NetworkSwitches.onlineSearch, true) is Outcome.Failure)
            assertTrue(settings.state(NetworkSwitches.onlineSearch).enabled)
        }
}
