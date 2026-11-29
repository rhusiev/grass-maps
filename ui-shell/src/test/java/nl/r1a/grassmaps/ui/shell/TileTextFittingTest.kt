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
            TILE_NAME_SP * 0.94f / 2f,
            fittedFontSp(availablePx = 200, measuredWidthPx = 400, baseSp = TILE_NAME_SP),
            0.001f,
        )
    }

    @Test
    fun aWordIsRemeasuredAsItShrinks() {
        // API 29 glyph metrics are not proportional: one ratio left "Virmenka"
        // 270 px wide in a 260 px tile, so it still broke mid-word.
        val measured: (Float) -> Int = { sp -> if (sp >= 11.5f) 295 - (14.5f - sp).toInt() * 16 else (sp * 20f).toInt() }
        val size = fitFontSp(260, 14.5f, measured)
        assertTrue("the word still breaks", measured(size) <= 260)
        assertTrue("one ratio is not enough at 2.0", size < 12f)
        assertEquals("a word that fits keeps its size", 14.5f, fitFontSp(260, 14.5f) { 200 }, 0.001f)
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
