package nl.r1a.grassmaps.plugins.layers.panel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The Layers button is a round icon control like the other map controls, not
 * a text label in the scale bar's glass (fresh-eyes design pass, 2026-12-04).
 */
class LayersButtonTest {
    private val button =
        File("src/main/java/nl/r1a/grassmaps/plugins/layers/panel/LayersPanel.kt")
            .readText()
            .substringAfter("fun LayersButton(")
            .substringBefore("\n}\n")

    @Test
    fun theButtonIsAFullTapTarget() {
        assertEquals(48, LAYERS_BUTTON_DP)
        assertTrue(button.contains(".size(LAYERS_BUTTON_DP.dp)"))
    }

    @Test
    fun theButtonIsARoundFilledIconFaceNamedForScreenReaders() {
        assertTrue(button.contains("ShellIcon(ShellIcons.Layers"))
        assertTrue(button.contains(".background(colors.surface)"))
        assertTrue(button.contains("CircleShape"))
        assertTrue(button.contains("contentDescription = label"))
        assertFalse("the scale bar's glass made it read as a label", button.contains("colors.glass"))
        assertFalse("a text face grows past its target at large font scales", button.contains("BasicText("))
    }
}
