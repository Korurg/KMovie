package com.github.korurg.shared.media

/**
 * Kind of a TMDB title.
 *
 * This is the app-wide type: TMDB reports `movie`/`tv`, Jackett reports Torznab
 * categories, and the database stores a media type per row. Everything converts to
 * and from this enum at the API boundary, and the raw string never travels further
 * than the mapping function.
 */
enum class MediaType(
    /** API value. */
    val apiValue: String,
) {
    /** Movie. */
    MOVIE("movie"),

    /** TV. */
    TV("tv"),
    ;

    companion object {
        fun of(value: String?): MediaType? = entries.firstOrNull { it.apiValue.equals(value, true) }
    }
}
