package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    @Test
    fun theFittingTextDoesNotBreakIntrinsicMeasurement() {
        // API 29 crashed when a SubcomposeLayout sat under the tile row's
        // IntrinsicSize.Min: Compose cannot ask BoxWithConstraints for intrinsics.
        val source = File(SHEET_PARTS_FILE).readText()
        val body = source.substringAfter("private fun FittedTileText(").substringBefore("\n}\n")
        assertFalse("BoxWithConstraints crashes the intrinsic row", "BoxWithConstraints" in body)
        assertTrue("the tile reports its width after layout", "onSizeChanged" in body)
    }

    private companion object {
        const val SHEET_PARTS_FILE = "src/main/java/nl/r1a/grassmaps/ui/shell/WidgetsSavedSheetParts.kt"
        const val TILE_NAME_SP = 14.5f
    }
}
