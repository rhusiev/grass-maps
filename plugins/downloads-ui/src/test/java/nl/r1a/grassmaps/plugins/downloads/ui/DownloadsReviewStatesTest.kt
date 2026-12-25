package nl.r1a.grassmaps.plugins.downloads.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Local copy and Compose wiring checks. The module's JVM suite does not render Compose. */
class DownloadsReviewStatesTest {
    private val sheets = File("src/main/java/nl/r1a/grassmaps/plugins/downloads/ui/DownloadsSheets.kt").readText()
    private val parts = File("src/main/java/nl/r1a/grassmaps/plugins/downloads/ui/DownloadsParts.kt").readText()
    private val screen = File("src/main/java/nl/r1a/grassmaps/plugins/downloads/ui/DownloadsScreenContent.kt").readText()

    @Test
    fun theTitleMatchesTheMapDownloadsEntryInBothLocales() {
        assertEquals("Map downloads", label("values", "downloads_title"))
        assertEquals("Завантаження мап", label("values-uk", "downloads_title"))
    }

    @Test
    fun theOffStateUsesTheSwitchWithoutADuplicateNoticeOrAction() {
        assertTrue(screen.contains("onCheckedChange = onSetDownloadsEnabled"))
        assertFalse("The Off card duplicates the switch", screen.contains("DownloadsOffAlertCard("))
        assertFalse("The switch already turns downloads on", screen.contains("R.string.downloads_switch_turn_on"))
    }

    @Test
    fun aCatalogNetworkFailureDoesNotClaimADownloadStoppedOrOfferRetry() {
        assertTrue(screen.contains("CatalogStatus(state)"))
        val status = screen.substringAfter("private fun CatalogStatus(").substringBefore("\n}")
        assertTrue(status.contains("DownloadsProblemText.catalogKey(state)"))
        assertFalse("A catalog error must not use transfer failure copy", status.contains("ProblemLine("))
        assertFalse(status.contains("ActionButton("))
        assertEquals("No connection", label("values", "downloads_no_connection"))
        assertEquals("Немає з’єднання", label("values-uk", "downloads_no_connection"))
    }

    @Test
    fun anUnloadedCatalogIsNotAnEmptySearchResult() {
        val search = screen.substringAfter("private fun SearchResults(").substringBefore("\n}")
        val empty = search.substringAfter("else if (state.catalogLoaded) {").substringBefore("} else {")
        assertTrue(empty.contains("R.string.downloads_search_empty"))
        assertEquals(2, search.split("R.string.downloads_search_empty").size)
        assertEquals("No connection. Connect to load regions", label("values", "downloads_catalog_offline"))
        assertEquals(
            "Немає з’єднання. Підключіться, щоб завантажити список областей",
            label("values-uk", "downloads_catalog_offline"),
        )
    }

    @Test
    fun settingsShowCheckedSwitches() {
        val settings = sheets.substringAfter("private fun UpdateSwitches(").substringBefore("\n}")
        assertTrue(settings.contains("checked = wifiOnly"))
        assertTrue(settings.contains("checked = state.autoUpdate"))
        assertTrue(settings.contains("onCheckedChange = { onSetMobileData(!it) }"))
        assertTrue(settings.contains("onCheckedChange = onSetAutoUpdate"))
    }

    @Test
    fun theButtonsAndSwitchRowsHaveAnExplicitMinimumTouchSize() {
        assertTrue(parts.contains("const val ACTION_MIN_HEIGHT_DP = 48"))
        val switch = parts.substringAfter("internal fun SettingsSwitch(").substringBefore("\n}")
        assertTrue(switch.contains("heightIn(min = ACTION_MIN_HEIGHT_DP.dp)"))
        assertTrue(switch.contains(".toggleable(value = checked, role = Role.Switch"))
        val button = parts.substringAfter("internal fun ActionButton(").substringBefore("\n}")
        assertTrue(button.contains("heightIn(min = ACTION_MIN_HEIGHT_DP.dp)"))
    }

    private fun label(
        locale: String,
        key: String,
    ): String? =
        File("src/main/res/$locale/strings.xml")
            .readLines()
            .firstOrNull { it.contains("""name="$key"""") }
            ?.substringAfter('>')
            ?.substringBefore("</string>")
}
