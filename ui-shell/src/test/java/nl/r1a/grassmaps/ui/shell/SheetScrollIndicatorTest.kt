package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Q56 P1-2: the chevron's sheet opens on a whole Saved tile row, and the only
 * Settings entry lies below it with nothing that hints the sheet scrolls. The
 * sheet now draws a scroll indicator while its rows can scroll. `ScrollIndicatorTest`
 * in `plugin-ui-api` covers the geometry; the drawing is a Composable a JVM test
 * cannot render, so pin its wiring from source. Rendered layout is checked on the AVD.
 */
class SheetScrollIndicatorTest {
    @Test
    fun theChevronSheetDrawsTheIndicatorOnItsScrollingRows() {
        val sheet = File(SHEET_FILE).readText()
        val chrome = File(CHROME_FILE).readText()
        val rows = chrome.substringAfter("header()").substringBefore("footer()")

        assertTrue("the chevron's sheet does not ask for the indicator", sheet.contains("scrollIndicator = true"))
        assertTrue("the indicator is not off by default", chrome.contains("scrollIndicator: Boolean = false"))
        assertTrue("the scrolling rows draw no indicator", rows.contains("sheetScrollIndicator("))
        assertTrue(
            "the indicator is drawn inside the scrolled content, so it scrolls away",
            rows.indexOf("sheetScrollIndicator(") < rows.indexOf(".verticalScroll("),
        )
    }

    @Test
    fun thePlaceCardAndThePlannerSheetAskForTheIndicator() {
        // Round 7 J1: at a large font the place card ended on "DMS" with its value below the fold and no cue.
        for (host in listOf(PLACE_CARD_FILE, PLANNER_FILE)) {
            val call = File(host).readText().substringAfter("    ShellBottomSheet(").substringBefore("header = {")

            assertTrue("$host does not ask for the indicator", call.contains("scrollIndicator = true"))
        }
    }

    private companion object {
        const val SHEET_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/WidgetsSavedSheet.kt"
        const val PLACE_CARD_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/PlaceCardHost.kt"
        const val PLANNER_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/RoutePlanPanel.kt"
        const val CHROME_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/ShellBottomSheet.kt"
    }
}
