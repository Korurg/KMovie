package com.github.korurg.feature.search.ui

import com.github.korurg.feature.search.domain.SearchFilterSelection
import com.github.korurg.feature.search.domain.SearchRankingProfile
import com.github.korurg.feature.search.domain.SearchReleaseEvaluation
import com.github.korurg.feature.search.domain.SearchResponse
import com.github.korurg.feature.search.domain.SearchRunKey
import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.feature.search.domain.SearchSource
import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.shared.i18n.MessageKey
import com.github.korurg.shared.video.VideoQuality

/**
 * Immutable snapshot of the search screen.
 *
 * State lives in an application-scoped holder, so switching to Settings and back
 * returns to the same query, filters, results and suggestions.
 */
data class SearchUiState(
    /** Text field content. */
    val query: String = "",
    /** Query the current [response] belongs to. */
    val appliedQuery: String = "",
    /** Category filter. */
    val category: String? = null,
    /** Quality filter. */
    val quality: VideoQuality? = null,
    /** Voice filter. */
    val voice: String? = null,
    /** Season filter. */
    val season: Int? = null,
    /** Sort order. */
    val sort: SearchSortOption = SearchSortOption.RECOMMENDED,
    /** Whether the sort is descending. */
    val descending: Boolean = SearchSortOption.RECOMMENDED.defaultDescending,
    /** Current response. */
    val response: SearchResponse = SearchResponse(),
    /** Release evaluations keyed by release key. */
    val evaluations: Map<String, SearchReleaseEvaluation> = emptyMap(),
    /** Best release key. */
    val bestKey: String? = null,
    /** Ranking profile of the last executed search. */
    val lastProfile: SearchRankingProfile? = null,
    /** Whether the current response was loaded. */
    val searched: Boolean = false,
    /** Whether a search is running. */
    val loading: Boolean = false,
    /** Search error. */
    val error: MessageKey? = null,
    /** User-visible notice of the latest action. */
    val notice: MessageKey? = null,
    /** Incremented by the refresh button: the next run must bypass the cache. */
    val refreshGeneration: Int = 0,
    /** Bumped after a studio rating changes, so the cached page is ranked again. */
    val rankingRevision: Int = 0,
    /** Identifies the last executed search; `null` means nothing ran yet. */
    val lastRunKey: SearchRunKey? = null,
    /** Whether the TMDB half is usable. */
    val tmdbAvailable: Boolean = false,
    /** Current search source. */
    val source: SearchSource = SearchSource.JACKETT,
    /** True once the user picked a source by hand; the default must not override it. */
    val sourceChosen: Boolean = false,
    /** Query the current [suggestions] belong to. */
    val tmdbAppliedQuery: String = "",
    /** TMDB suggestions. */
    val suggestions: List<SearchSuggestion> = emptyList(),
    /** Whether suggestions are loading. */
    val tmdbSearching: Boolean = false,
    /** Suggestion error. */
    val tmdbSearchError: MessageKey? = null,
    /** Suggestion under the cursor, shown by the preview panel. */
    val previewedSuggestion: SearchSuggestion? = null,
    /** Genres of the current UI language, keyed by TMDB genre id. */
    val genreNames: Map<Int, String> = emptyMap(),
    /** Keys of results that are being added to the library. */
    val adding: Set<String> = emptySet(),
    /** Pending dubbing picker, if any. */
    val audioPicker: SearchAudioPickerUiState? = null,
) {
    /** Whether any filter differs from its default. */
    val hasFilters: Boolean
        get() = category != null ||
            quality != null ||
            voice != null ||
            season != null ||
            sort != SearchSortOption.RECOMMENDED ||
            descending != SearchSortOption.RECOMMENDED.defaultDescending

    /** Clears every filter but keeps the query and the loaded results. */
    fun resetFilters(): SearchUiState = copy(
        category = null,
        quality = null,
        voice = null,
        season = null,
        sort = SearchSortOption.RECOMMENDED,
        descending = SearchSortOption.RECOMMENDED.defaultDescending,
    )

    /** Key of a search run: any change here means the results are stale. */
    fun runKey(query: String): SearchRunKey = SearchRunKey(
        query = query,
        category = category,
        voice = voice,
        quality = quality,
        season = season,
        sort = sort,
        descending = descending,
        generation = refreshGeneration,
        rankingRevision = rankingRevision,
    )

    /** Current filter values as one selection object. */
    fun filterSelection(): SearchFilterSelection = SearchFilterSelection(
        category = category,
        voice = voice,
        quality = quality,
        season = season,
        sort = sort,
        descending = descending,
    )
}
