package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * At font scale 2.0 the trip sheet covered the turn card's street name and the
 * next-stop chip cut its name to "S…" (round-1 F12, F13). The composables are
 * private, so the structure is source-checked; the AVD shows the rendered result.
 */
class NavigationLargeFontLayoutTest {
    private val source = File(HOST_FILE).readText()

    @Test
    fun anOpenSheetStaysUnderTheMeasuredTurnCard() {
        val host = body("fun NavigationScreenHost(")
        val region = host.substringAfter("SheetRegion(turnCardHeightPx)", missingDelimiterValue = "")

        assertTrue("the turn card is not measured", host.contains("onSizeChanged { turnCardHeightPx = it.height }"))
        assertTrue("the trip sheet can cover the turn card", region.contains("TripSheet("))
        assertTrue("the settings sheet can cover the turn card", region.contains("SettingsSheet("))
    }

    @Test
    fun theTripRowsScrollAndTheActionsStayPinned() {
        val sheet = body("private fun TripSheet(")
        val rows = sheet.substringAfter(".weight(1f, fill = false)", missingDelimiterValue = "").substringBefore("EndPill(")

        assertTrue("the rows do not scroll", rows.contains(".verticalScroll(scrollState)"))
        assertTrue("nothing shows that rows lie below", rows.contains(".sheetScrollIndicator("))
        assertTrue("the actions are not below the scrolling rows", sheet.indexOf("TripSheetRows(") < sheet.indexOf("EndPill("))
    }

    @Test
    fun theSettingsRowsScrollAndTheActionsStayPinned() {
        val sheet = body("private fun SettingsSheet(")
        val rows = sheet.substringAfter(".weight(1f, fill = false)", missingDelimiterValue = "").substringBefore("\n        }\n")

        assertTrue("the rows do not scroll", rows.contains(".verticalScroll(scrollState)"))
        assertTrue("nothing shows that rows lie below", rows.contains(".sheetScrollIndicator("))
        assertTrue("the alert chips do not scroll", rows.contains("AlertChips("))
        assertFalse("Back scrolls away with the rows", rows.contains("RoundButton("))
    }

    @Test
    fun theStopNameMovesToItsOwnLineInsteadOfBeingCut() {
        val stop = body("private fun StopText(")

        assertTrue("the name cannot leave the distance's line", stop.contains("FlowRow("))
        assertFalse("the name is cut to one line", stop.contains("maxLines = 1"))
    }

    private fun body(signature: String): String = source.substringAfter(signature).substringBefore("\n}\n")

    private companion object {
        const val HOST_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/NavigationScreenHost.kt"
    }
}
