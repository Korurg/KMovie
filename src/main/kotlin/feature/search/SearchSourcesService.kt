package com.github.korurg.feature.search

import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.search.domain.SearchFailureClassifier
import com.github.korurg.feature.tmdb.TmdbGenreService
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.shared.language.Language

/** Integration services the search screen talks to. */
class SearchSourcesService(
    /** Jackett search service. */
    val searchService: SearchService,
    /** TMDB metadata service. */
    val tmdbService: TmdbService? = null,
    /** TMDB genre catalog. */
    val tmdbGenreService: TmdbGenreService? = null,
    /** Integration failure classifier. */
    val failureClassifier: SearchFailureClassifier,
    /** Current UI language. */
    val languageProvider: () -> Language = { Language.EN },
    /** Test hook overriding availability. */
    val availabilityOverride: Boolean? = null,
) {
    /** Whether the TMDB half of the screen is usable. */
    val tmdbAvailable: Boolean
        get() = availabilityOverride ?: (tmdbService?.available == true)
}
