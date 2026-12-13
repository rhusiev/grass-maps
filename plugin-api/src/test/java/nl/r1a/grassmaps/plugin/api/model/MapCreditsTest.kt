package nl.r1a.grassmaps.plugin.api.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** The Copernicus WorldDEM-30 licence fixes these texts word for word: Articles 6(b) and 6(c). */
class MapCreditsTest {
    @Test
    fun theCopernicusNoticeIsTheLicenceText() {
        assertEquals(
            "produced using Copernicus WorldDEM-30 \u00A9 DLR e.V. 2010-2014 and \u00A9 Airbus Defence and Space GmbH " +
                "2014-2018 provided under COPERNICUS by the European Union and ESA; all rights reserved",
            MapCredits.COPERNICUS_DEM,
        )
    }

    @Test
    fun theLiabilitySentenceIsTheLicenceText() {
        assertEquals(
            "The organisations in charge of the Copernicus programme by law or by delegation do not incur any " +
                "liability for any use of the Copernicus WorldDEM-30",
            MapCredits.COPERNICUS_LIABILITY,
        )
    }
}
