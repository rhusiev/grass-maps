package nl.r1a.grassmaps.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The glossary keeps one Ukrainian term per concept. The missing-part labels
 * are visible siblings of the terms fixed in T-0613; this pins the map label
 * to `мапа` so `карта` does not drift back (T-0634).
 */
class UkrainianGlossaryStringsTest {
    @Test
    fun theMissingMapPartUsesTheGlossaryTerm() {
        val value = string(UKRAINIAN, "route_planner_missing_part_map")

        assertTrue("map part label: $value", "Мапа" in value)
        assertFalse("map part label: $value", "Карта" in value)
    }

    /** Every module's strings, so a new one cannot bring the second word back. `картка` (card) is another word. */
    @Test
    fun noModuleCallsAMapKarta() {
        val files =
            File("..")
                .canonicalFile
                .walkTopDown()
                .onEnter { directory -> directory.name != "build" && !directory.name.startsWith(".") }
                .filter { file -> file.name == "strings.xml" && file.parentFile?.name == "values-uk" }
                .toList()
        val drifted =
            files.flatMap { file ->
                file.readLines().filter { line -> KARTA.containsMatchIn(line) }.map { line -> "${file.path}: ${line.trim()}" }
            }

        assertTrue("no Ukrainian strings found", files.any { it.path.contains("ui-shell") })
        assertEquals(emptyList<String>(), drifted)
    }

    private fun string(
        path: String,
        key: String,
    ): String =
        Regex("""<string name="${Regex.escape(key)}">([^<]*)</string>""")
            .find(File(path).readText())
            ?.groupValues
            ?.get(1)
            .orEmpty()

    private companion object {
        const val UKRAINIAN = "src/main/res/values-uk/strings.xml"

        /** Every case form of `карта`, singular and plural. */
        val KARTA = Regex("(?<!\\p{L})карт(а|и|і|у|ою|ам|ами|ах)?(?!\\p{L})", RegexOption.IGNORE_CASE)
    }
}
