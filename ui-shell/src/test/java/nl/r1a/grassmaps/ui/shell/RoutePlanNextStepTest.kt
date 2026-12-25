package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Task pass 2026-12-04: a new user saw no next step in the planner sheet until
 * they tapped the map. While the plan waits for a point, the step is a visible
 * prompt with the end's glyph, and it stays read-only.
 */
class RoutePlanNextStepTest {
    private val source = File("src/main/java/nl/r1a/grassmaps/ui/shell/RoutePlanPanel.kt").readText()

    @Test
    fun bothPickingStatesShowThePromptWithTheirEndsGlyph() {
        val status = source.substringAfter("private fun PlanStatus(").substringBefore("\n}\n")
        assertTrue(status.contains("PickPointPrompt(ShellIcons.Pin, strings.resolve(PICK_START_KEY), strings, onSearch)"))
        assertTrue(status.contains("PickPointPrompt(ShellIcons.Flag, strings.resolve(PICK_DESTINATION_KEY), strings, onSearch)"))
    }

    @Test
    fun thePromptIsAnnouncedAndTakesNoPress() {
        val prompt = source.substringAfter("private fun NextStepPrompt(").substringBefore("\n}\n")
        assertTrue("a status change is announced once", prompt.contains("liveRegion = LiveRegionMode.Polite"))
        assertTrue("the step reads in ink, not the muted caption color", prompt.contains("color = ROUTE_VALUE_COLOR"))
        for (control in listOf(".clickable(", ".background(", "Outline(")) {
            assertFalse("read-only text must not look like a control: $control", prompt.contains(control))
        }
    }
}
