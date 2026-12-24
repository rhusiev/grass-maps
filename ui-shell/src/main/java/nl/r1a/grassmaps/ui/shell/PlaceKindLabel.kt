package nl.r1a.grassmaps.ui.shell

import nl.r1a.grassmaps.plugin.api.service.Strings

private const val KIND_PREFIX = "place_kind_"
private const val KEY_PREFIX = "place_key_"

/** Values that say only that the key applies. */
private val BARE_VALUES = setOf("yes", "user_defined")

/** OSM values are open text, so only the shape of a resource name is looked up. */
private val RESOURCE_NAME = Regex("[a-z0-9_]+")

/**
 * The readable name of a card's OSM kind, such as "amenity=pharmacy".
 *
 * The names live in the string resources, found by convention, most exact
 * first: `place_kind_<key>_<value>` for a value that means different things
 * under different keys, `place_kind_<value>`, then `place_key_<key>`, so a
 * rare `shop=e-cigarette` still reads as a store in the active language. A kind
 * with an unknown key keeps its value, with the underscores removed.
 */
internal fun placeKindLabel(
    kind: String,
    strings: Strings,
): String {
    val key = kind.substringBefore('=', missingDelimiterValue = "").trim()
    // A second value after a semicolon is a second use of the same place.
    val value = kind.substringAfter('=').substringBefore(';').trim()
    val named = value.takeUnless { it in BARE_VALUES }?.replace('-', '_')
    val candidates =
        listOfNotNull(
            named?.let { "$KIND_PREFIX${key}_$it" },
            ALERT_PLACE_KINDS.firstOrNull { it.indexKind.substringAfter('=') == value }?.labelKey,
            named?.let { "$KIND_PREFIX$it" },
            "$KEY_PREFIX$key",
        )
    return candidates
        .firstOrNull { RESOURCE_NAME.matches(it) && strings.contains(it) }
        ?.let { strings.resolve(it) }
        ?: value.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

/**
 * What to call a place. Most taps and toilets have no name in OpenStreetMap, so
 * the category stands in for it; null only when the place has neither.
 */
fun placeTitle(
    name: String?,
    kind: String?,
    strings: Strings,
): String? =
    name?.trim()?.takeIf { it.isNotEmpty() }
        ?: kind?.trim()?.takeIf { it.isNotEmpty() }?.let { placeKindLabel(it, strings) }
