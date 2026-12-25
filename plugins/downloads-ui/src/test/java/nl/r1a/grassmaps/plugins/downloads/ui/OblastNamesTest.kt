package nl.r1a.grassmaps.plugins.downloads.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The names the app keeps for the maps on the phone are the server's own. */
class OblastNamesTest {
    @Test
    fun everyCatalogueRegionKeepsItsNameWithoutTheCatalogue() {
        val regions = CatalogTestData.real().entries()

        assertEquals(25, regions.size)
        for (region in regions) {
            val name = OblastNames.of(region.id)
            assertEquals(region.nameEn, name?.en)
            assertEquals(region.nameUk, name?.uk)
        }
        assertNull(OblastNames.of("pl-14"))
    }
}
