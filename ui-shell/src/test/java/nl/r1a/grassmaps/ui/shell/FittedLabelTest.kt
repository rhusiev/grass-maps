package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Task pass 2026-12-04: at a large font scale the map bar cut its search
 * label to "Search…". A fitted label keeps the word whole on one line and
 * shrinks only as far as its slot needs.
 */
class FittedLabelTest {
    @Test
    fun aWordThatFitsKeepsItsSize() {
        assertEquals(16f, fitFontSp(availablePx = 200, baseSp = 16f) { 150 })
    }

    @Test
    fun aWordThatOverrunsShrinksUntilItFits() {
        val fitted = fitFontSp(availablePx = 100, baseSp = 32f) { sp -> (sp * 6).toInt() }
        assertTrue("the word still overruns at $fitted sp", fitted * 6 <= 100)
    }

    @Test
    fun theLabelNeverWrapsOrCutsAndSetsNoHeight() {
        val label =
            File("src/main/java/nl/r1a/grassmaps/ui/shell/FittedLabel.kt")
                .readText()
                .substringAfter("fun FittedLabel(")
        assertTrue(label.contains("softWrap = false"))
        assertTrue(label.contains("maxLines = 1"))
        assertFalse(label.contains("TextOverflow"))
        assertFalse(label.contains(".height("))
    }
}
