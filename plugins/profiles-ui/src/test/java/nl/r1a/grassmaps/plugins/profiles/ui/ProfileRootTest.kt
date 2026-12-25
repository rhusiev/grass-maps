package nl.r1a.grassmaps.plugins.profiles.ui

import nl.r1a.grassmaps.plugin.api.model.ProfileSummary
import org.junit.Assert.assertEquals
import org.junit.Test

/** A copied profile keeps the picture and colour of the profile it started from. */
class ProfileRootTest {
    private val bike = ProfileSummary(id = "bike", builtIn = true)
    private val gravel = ProfileSummary(id = "gravel", name = "Gravel", copiedFrom = "bike")

    @Test
    fun aCopyOfACopyResolvesToTheBuiltInProfile() {
        val winter = ProfileSummary(id = "winter", name = "Winter", copiedFrom = "gravel")

        assertEquals("bike", profileRoot(winter, listOf(bike, gravel, winter)))
    }

    @Test
    fun aMissingSourceEndsAtTheLastKnownProfile() {
        assertEquals("gravel", profileRoot(gravel, listOf(gravel)))
    }

    @Test
    fun aLoopOfSourcesEnds() {
        val a = ProfileSummary(id = "a", copiedFrom = "b")
        val b = ProfileSummary(id = "b", copiedFrom = "a")

        assertEquals("b", profileRoot(a, listOf(a, b)))
    }
}
