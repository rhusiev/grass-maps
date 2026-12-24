package nl.r1a.grassmaps.app

import nl.r1a.grassmaps.plugin.api.model.ProfileId
import java.io.File
import java.io.IOException

/** Remembers the active profile across app starts, as its bare id in [file]. */
internal class ActiveProfileFile(
    private val file: File,
    private val log: (String) -> Unit,
) {
    /** The profile of the last run, or null when none was stored or it cannot be read. */
    @Synchronized
    fun read(): ProfileId? =
        try {
            if (file.isFile) {
                file
                    .readText()
                    .trim()
                    .takeIf { it.isNotEmpty() }
                    ?.let(::ProfileId)
            } else {
                null
            }
        } catch (exception: IOException) {
            log("active profile not read: $exception")
            null
        }

    /** Stores the profile [current] returns now, so late calls never bring back an older one. */
    @Synchronized
    fun write(current: () -> ProfileId) {
        try {
            file.parentFile?.mkdirs()
            val partial = File(file.parentFile, "${file.name}.part")
            partial.writeText(current().value)
            if (!partial.renameTo(file)) throw IOException("cannot replace ${file.name}")
        } catch (exception: IOException) {
            log("active profile not stored: $exception")
        }
    }
}
