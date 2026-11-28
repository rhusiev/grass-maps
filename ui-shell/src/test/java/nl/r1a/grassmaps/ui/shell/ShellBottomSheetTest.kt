package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The shared bottom sheet's chrome. [ShellBottomSheet] is a Composable a JVM
 * test cannot render, so pin its source; rendered layout is checked on the AVD.
 */
class ShellBottomSheetTest {
    private val sheet = File(SHEET_FILE).readText()

    @Test
    fun theSheetGetsTheSharedShadowUnderItsFill() {
        // design-language "Outlines and shadows": a bottom sheet has a shadow and no border.
        val shadow = sheet.indexOf(".sheetSurface(sheetShape)")
        val fill = sheet.indexOf(".background(colors.surface, sheetShape)")
        assertTrue("the sheet has no shared shadow", shadow >= 0)
        assertTrue("the shadow must come before the fill", fill > shadow)
    }

    @Test
    fun theDismissHandleOverlapsTheFirstRowInsteadOfStackingItsTarget() {
        // Round 10 P2: a 48 dp handle box stacked above a 48 dp heading row left a 57 dp band.
        assertTrue("the handle lays out at its full target", "layout(placeable.width, layoutHeight)" in sheet)
        assertTrue("the handle's target is under 48 dp", "minHeight = MapControlMetrics.TAP_TARGET_DP.dp)" in sheet)
        assertTrue("the rows would take the overlapping taps", ".zIndex(1f)" in sheet)
    }

    private companion object {
        const val SHEET_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/ShellBottomSheet.kt"
    }
}
