package nl.r1a.grassmaps.app

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import nl.r1a.grassmaps.plugin.api.service.Strings

/**
 * A stable [Strings] reference whose locale can change without recreating the
 * process, the activity or the map surface. The settings screen swaps in a
 * locale-specific [nl.r1a.grassmaps.core.services.AndroidStrings] when the
 * in-app language changes (T-0111).
 */
internal class MutableStrings(
    initial: Strings,
) : Strings {
    private val current = MutableStateFlow(initial)

    /** The strings of the active language. A drawing outside the composition redraws on a new value. */
    val active: StateFlow<Strings> = current.asStateFlow()

    fun use(strings: Strings) {
        current.value = strings
    }

    override fun resolve(
        key: String,
        arguments: List<String>,
    ): String = current.value.resolve(key, arguments)

    override fun resolveQuantity(
        key: String,
        quantity: Int,
        arguments: List<String>,
    ): String = current.value.resolveQuantity(key, quantity, arguments)

    override fun contains(key: String): Boolean = current.value.contains(key)
}
