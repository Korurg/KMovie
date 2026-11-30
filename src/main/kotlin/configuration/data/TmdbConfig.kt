package com.github.korurg.configuration.data

import com.github.korurg.shared.language.Language
import kotlinx.serialization.Serializable

/**
 * The Movie Database integration.
 *
 * [apiKey] accepts either a v3 API key or a v4 read access token: TMDB sends the
 * former as the `api_key` query parameter and the latter as a bearer header, so the
 * client picks the right one by the token shape.
 *
 * Poster caching is local: files live under [posterCachePath], are revalidated after
 * [POSTER_MAX_AGE_DAYS] days and are evicted least-recently-used when the cache grows
 * past [posterCacheLimitBytes].
 */
@Serializable
data class TmdbConfig(
    /** Switched off keeps the key but hides every TMDB block and search mode. */
    val enabled: Boolean = true,
    val apiKey: String = "",
    /** Total poster cache budget in bytes. */
    val posterCacheLimitBytes: Long = DEFAULT_POSTER_CACHE_LIMIT_BYTES,
    val posterCachePath: String = DEFAULT_POSTER_CACHE_PATH,
) {
    /** The integration is usable: switched on and given a key. */
    val configured: Boolean
        get() = enabled && apiKey.isNotBlank()

    companion object {
        /** Posters are re-downloaded after this many days, as required by the app. */
        const val POSTER_MAX_AGE_DAYS = 60L

        const val DEFAULT_POSTER_CACHE_LIMIT_BYTES = 512L * 1024 * 1024
        const val MIN_POSTER_CACHE_LIMIT_BYTES = 32L * 1024 * 1024
        const val MAX_POSTER_CACHE_LIMIT_BYTES = 16L * 1024 * 1024 * 1024

        /** Relative to [AppPaths.root]; the root is configurable in one place. */
        const val DEFAULT_POSTER_CACHE_PATH = "tmdb/posters"

        /** Content languages the genres are pre-loaded for. */
        val GENRE_LANGUAGES = Language.ALL
    }
}
