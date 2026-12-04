package nl.r1a.grassmaps.app

/**
 * What the map says while it has nothing to show. A cold launch drew a blank
 * map with no signal (task pass, 2026-12-04), so a user could not tell a map
 * still loading from one with no data.
 *
 * Only two facts are known: whether any source can draw the map
 * ([MapSources.hasMapData]) and whether the engine has finished a frame with
 * every tile ready. The app has no bounds check for "no data at this place",
 * so that case is not claimed.
 */
internal enum class MapLoadNotice(
    /** The string resource the notice shows. */
    val text: Int,
) {
    Loading(R.string.map_loading),
    NoMapData(R.string.map_no_data),
}

/** The notice to show, or null once the map has drawn from a real source. */
internal fun mapLoadNotice(
    hasMapData: Boolean,
    drawn: Boolean,
): MapLoadNotice? =
    when {
        !hasMapData -> MapLoadNotice.NoMapData
        !drawn -> MapLoadNotice.Loading
        else -> null
    }
