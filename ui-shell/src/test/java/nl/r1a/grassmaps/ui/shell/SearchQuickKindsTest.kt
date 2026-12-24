package nl.r1a.grassmaps.ui.shell

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * A quick search types the category's own name, so that name must be a term of
 * the search core's synonym table: only then does the query list the category
 * instead of places that carry the word.
 */
class SearchQuickKindsTest {
    /** The core folds a query before it looks a term up, which drops apostrophes. */
    @Test
    fun everyQuickKindsNameIsACategoryTermInBothLanguages() {
        val terms =
            File("../rust/grass-core/data/synonyms.tsv")
                .readLines()
                .map { it.split('\t') }
                .filter { it.size == 4 && it[0] == "kind" }
                .map { it[2].lowercase() }
                .toSet()
        val missing =
            listOf("values", "values-uk").flatMap { folder ->
                val strings = TestStringCatalog.read("src/main/res/$folder/strings.xml").resolver()
                SEARCH_QUICK_KINDS.map { placeKindLabel(it, strings) }.filter { it.lowercase().replace("'", "") !in terms }
            }

        assertEquals("a quick search finds nothing by category", emptyList<String>(), missing)
    }
}
