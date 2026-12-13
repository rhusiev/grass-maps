package nl.r1a.grassmaps.plugin.ui.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The scroll indicator's geometry. The drawing is checked on the AVD. */
class ScrollIndicatorTest {
    @Test
    fun rowsThatFitDrawNoIndicator() {
        assertNull(scrollThumb(viewportPx = VIEWPORT, maxScrollPx = 0f, scrollPx = 0f, minLengthPx = MIN))
    }

    @Test
    fun theThumbShowsTheVisibleShareAndStartsAtTheTop() {
        val thumb = requireNotNull(scrollThumb(VIEWPORT, maxScrollPx = 100f, scrollPx = 0f, minLengthPx = MIN))

        assertEquals(0f, thumb.top, DELTA)
        assertEquals(VIEWPORT * VIEWPORT / (VIEWPORT + 100f), thumb.length, DELTA)
        assertTrue("the thumb must leave track below it to show more rows", thumb.top + thumb.length < VIEWPORT)
    }

    @Test
    fun theThumbReachesTheTrackEndWhenScrolledToTheEnd() {
        val thumb = requireNotNull(scrollThumb(VIEWPORT, maxScrollPx = 100f, scrollPx = 100f, minLengthPx = MIN))

        assertEquals(VIEWPORT, thumb.top + thumb.length, DELTA)
    }

    @Test
    fun aLongListKeepsTheThumbAtItsMinimumLength() {
        val thumb = requireNotNull(scrollThumb(VIEWPORT, maxScrollPx = 100_000f, scrollPx = 0f, minLengthPx = MIN))

        assertEquals(MIN, thumb.length, DELTA)
    }

    private companion object {
        const val VIEWPORT = 400f
        const val MIN = 24f
        const val DELTA = 0.01f
    }
}
