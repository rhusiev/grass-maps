package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Round 10 P2: at font scale 2.0 a Saved tile broke "Virmenka" into "Virmenk"
 * and "a". A label shrinks to its tile instead of breaking inside a word.
 */
class TileTextFittingTest {
    @Test
    fun aWordThatFitsKeepsTheBaseSize() {
        assertEquals(TILE_NAME_SP, fittedFontSp(availablePx = 317, measuredWidthPx = 180, baseSp = TILE_NAME_SP))
        assertEquals("no width measured", TILE_NAME_SP, fittedFontSp(availablePx = 317, measuredWidthPx = 0, baseSp = TILE_NAME_SP))
    }

    @Test
    fun aWordWiderThanItsTileShrinksToFit() {
        assertEquals(
            "the word keeps its whole width",
            TILE_NAME_SP / 2f,
            fittedFontSp(availablePx = 200, measuredWidthPx = 400, baseSp = TILE_NAME_SP),
            0.001f,
        )
    }

    @Test
    fun theFitCheckUsesTheLongestWordNotTheWholeLabel() {
        assertEquals("Virmenka", longestWord("Virmenka"))
        assertEquals("around", longestWord("Mock walk around Lviv"))
    }

    private companion object {
        const val TILE_NAME_SP = 14.5f
    }
}
