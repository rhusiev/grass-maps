package nl.r1a.grassmaps.core.services

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import nl.r1a.grassmaps.plugin.api.contract.SwitchId
import nl.r1a.grassmaps.plugin.api.error.Outcome
import java.io.File
import java.io.IOException

/**
 * Keeps the switches that are on across app starts, as
 * `{"version":1,"enabled":["switch.id"]}`. The request counters last for the
 * process only.
 *
 * [load] reads the file; a change loads it first, so it cannot drop the
 * other stored switches. A missing, unreadable or newer file reads as
 * every switch off, so a damaged file never grants network access. The next
 * change replaces it.
 */
class FileSwitchStateStore(
    private val fileProvider: () -> File,
) : SwitchStateStore {
    private val memory = InMemorySwitchStateStore()

    /** The switches that are on, or null before [load]. */
    @Volatile
    private var stored: Set<SwitchId>? = null

    @Synchronized
    override fun load() {
        loaded()
    }

    override fun isEnabled(switch: SwitchId): Boolean = stored?.contains(switch) == true

    @Synchronized
    override fun setEnabled(
        switch: SwitchId,
        enabled: Boolean,
    ): Outcome<Unit> {
        val next = if (enabled) loaded() + switch else loaded() - switch
        stored = next
        return AtomicFiles.write(fileProvider(), ERROR_ID) { stream -> stream.write(encode(next).toByteArray()) }
    }

    override fun requests(switch: SwitchId): Long = memory.requests(switch)

    override fun recordRequest(switch: SwitchId) = memory.recordRequest(switch)

    private fun loaded(): Set<SwitchId> = stored ?: readEnabled().also { stored = it }

    private fun readEnabled(): Set<SwitchId> =
        try {
            val file = fileProvider()
            if (file.isFile) decode(file.readText()) else emptySet()
        } catch (exception: IOException) {
            emptySet()
        } catch (exception: SecurityException) {
            emptySet()
        } catch (exception: SerializationException) {
            emptySet()
        }

    private fun decode(text: String): Set<SwitchId> {
        val root = Json.parseToJsonElement(text) as? JsonObject
        val version = (root?.get(VERSION_KEY) as? JsonPrimitive)?.intOrNull
        val enabled = root?.get(ENABLED_KEY) as? JsonArray
        if (version != SCHEMA_VERSION || enabled == null) {
            return emptySet()
        }
        return enabled.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.map(::SwitchId).toSet()
    }

    private fun encode(enabled: Set<SwitchId>): String =
        buildJsonObject {
            put(VERSION_KEY, SCHEMA_VERSION)
            put(ENABLED_KEY, JsonArray(enabled.map { it.value }.sorted().map(::JsonPrimitive)))
        }.toString()

    private companion object {
        const val SCHEMA_VERSION = 1
        const val VERSION_KEY = "version"
        const val ENABLED_KEY = "enabled"
        const val ERROR_ID = "core.services.privacy_switches"
    }
}
