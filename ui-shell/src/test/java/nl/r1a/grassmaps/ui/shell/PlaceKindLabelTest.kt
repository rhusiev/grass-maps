package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceKindLabelTest {
    private val english = TestStringCatalog.read("src/main/res/values/strings.xml").resolver()
    private val ukrainian = TestStringCatalog.read("src/main/res/values-uk/strings.xml").resolver()

    @Test
    fun aCommonKindReadsInTheActiveLanguage() {
        assertEquals("Школа", placeKindLabel("amenity=school", ukrainian))
        assertEquals("Місце поклоніння", placeKindLabel("amenity=place_of_worship", ukrainian))
        assertEquals("Аптека", placeKindLabel("amenity=pharmacy", ukrainian))
        assertEquals("Село", placeKindLabel("place=village", ukrainian))
        assertEquals("School", placeKindLabel("amenity=school", english))
    }

    @Test
    fun theKeyTellsApartAValueWithTwoMeanings() {
        assertEquals("Street", placeKindLabel("highway=residential", english))
        assertEquals("Residential area", placeKindLabel("landuse=residential", english))
        assertEquals("Residential building", placeKindLabel("building=residential", english))
    }

    @Test
    fun aKindWithoutItsOwnNameReadsAsItsKey() {
        assertEquals("Магазин", placeKindLabel("shop=e-cigarette", ukrainian))
        assertEquals("Будівля", placeKindLabel("building=yes", ukrainian))
        assertEquals("Store", placeKindLabel("shop=Ялинки %1\$s", english))
    }

    @Test
    fun aKindWithAnUnknownKeyKeepsItsValueWithoutTheUnderscore() {
        assertEquals("No such kind", placeKindLabel("future_key=no_such_kind", ukrainian))
        assertEquals("", placeKindLabel("", ukrainian))
    }

    @Test
    fun onlyTheFirstOfSeveralValuesIsNamed() {
        assertEquals("Cafe", placeKindLabel("amenity=cafe;bar", english))
    }

    /** The extractor's keys, `POI_KEYS` in `tools/pipeline/osm-extract/src/main.rs`, plus named streets. */
    @Test
    fun everyKeyTheIndexEmitsHasAFallbackInBothLanguages() {
        val source = java.io.File("../tools/pipeline/osm-extract/src/main.rs").readText()
        val list = source.substringAfter("const POI_KEYS").substringAfter("= [").substringBefore("];")
        val keys = Regex("\"(\\w+)\"").findAll(list).map { it.groupValues[1] }.toList() + "highway"

        assertTrue("no extractor keys found", "shop" in keys)
        for (strings in listOf(english, ukrainian)) {
            assertEquals(emptyList<String>(), keys.filterNot { strings.contains("place_key_$it") })
        }
    }
}
