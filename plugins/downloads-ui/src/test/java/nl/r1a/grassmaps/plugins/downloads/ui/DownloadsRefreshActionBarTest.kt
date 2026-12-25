package nl.r1a.grassmaps.plugins.downloads.ui

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import nl.r1a.grassmaps.plugin.api.contract.CommandId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** T-0612: "Update all" and the settings sit in the bottom bar beside the region search. The JVM tests read the source. */
class DownloadsRefreshActionBarTest {
    @Test
    fun updateAllAndTheSettingsStandInTheSharedBottomBar() {
        val source = File(SCREEN_FILE).readText()
        val bar = source.substringAfter("private fun DownloadsActionBar(").substringBefore("\n}")

        assertTrue("the screen draws its own bar", bar.contains("ListBottomBar("))
        assertTrue("the bar lost the region search", bar.contains("R.string.downloads_search_hint"))
        assertTrue("update all lost its action", bar.contains("onClick = onUpdateAll"))
        assertTrue("update all runs while downloads are off", bar.contains("enabled = state.downloadsEnabled"))
        assertTrue("the settings lost their action", bar.contains("onClick = onToggleSettings"))
        assertEquals("update all is drawn twice", 2, source.split("R.string.downloads_update_all").size)
    }

    @Test
    fun theUpdateAllPathStillRefreshesTheCatalogueFirst() =
        runBlocking {
            val access = FakeDownloadsAccess()
            val context = RecordingContext(FakeServices(access))
            DownloadsUiPlugin().activate(context)
            access.useCatalog(CatalogTestData.real())

            context.command(DownloadsUiContract.updateAll).invokeRaw(JsonObject(emptyMap()))

            assertEquals("refresh", access.calls.first())
        }

    private fun RecordingContext.command(id: CommandId) = commands.single { it.id == id }

    private companion object {
        const val SCREEN_FILE = "src/main/java/nl/r1a/grassmaps/plugins/downloads/ui/DownloadsScreenContent.kt"
    }
}
