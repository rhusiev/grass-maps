package nl.r1a.grassmaps.plugin.ui.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Layers map control draws the prototypes' `layers` glyph at the shared icon size. */
class LayersIconTest {
    @Test
    fun theLayersGlyphIsADrawnTwentyFourDpIcon() {
        val icon = ShellIcons.Layers

        assertEquals("layers", icon.name)
        assertTrue("the glyph has no vector path", icon.root.size > 0)
        assertEquals(24f, icon.viewportWidth)
        assertEquals(24f, icon.viewportHeight)
    }
}
