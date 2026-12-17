package com.github.korurg.feature.search.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.domain.SortOption
import com.github.korurg.feature.recommendation.domain.RecommendationProfile
import com.github.korurg.feature.recommendation.domain.ReleaseEvaluation
import com.github.korurg.shared.video.VideoQuality
import com.github.korurg.ui.MessageKey

/**
 * Search screen state, hoisted above the screen switcher.
 *
 * It lives as long as the main window, so switching to Settings and back returns
 * to the same query, filters, results, open detail view and scroll position.
 * `rememberSaveable` cannot help: the screen leaves composition on switch, and it
 * would not restore the loaded result list anyway.
 *
 * [lastRunKey] is what makes the return safe: the screen's `LaunchedEffect`
 * restarts every time it re-enters composition, and the key lets it skip work
 * that was already done instead of wiping the results.
 */
class SearchState {
    /** Text field content. */
    var query by mutableStateOf("")

    /** Query the current [response] belongs to. */
    var appliedQuery by mutableStateOf("")

    /** Category. */
    var category by mutableStateOf<String?>(null)

    /** Quality. */
    var quality by mutableStateOf<VideoQuality?>(null)

    /** Voice. */
    var voice by mutableStateOf<String?>(null)

    /** Season. */
    var season by mutableStateOf<Int?>(null)

    /** Sort. */
    var sort by mutableStateOf(SortOption.RECOMMENDED)

    /** Descending. */
    var descending by mutableStateOf(SortOption.RECOMMENDED.defaultDescending)

    /** Response. */
    var response by mutableStateOf(SearchResponse())

    /** Evaluations. */
    var evaluations by mutableStateOf<Map<String, ReleaseEvaluation>>(emptyMap())

    /** Best key. */
    var bestKey by mutableStateOf<String?>(null)

    /** Last profile. */
    var lastProfile by mutableStateOf<RecommendationProfile?>(null)

    /** Whether searched. */
    var searched by mutableStateOf(false)

    /** Whether loading. */
    var loading by mutableStateOf(false)

    /** Error. */
    var error by mutableStateOf<MessageKey?>(null)

    /** Notice. */
    var notice by mutableStateOf<MessageKey?>(null)

    /** Scroll position of the result list, kept across screen switches. */
    val listState = LazyListState()

    /** Incremented by the refresh button: the next run must bypass the cache. */
    var refreshGeneration by mutableIntStateOf(0)

    /** Bumped after a studio rating changes, so the cached page is ranked again. */
    var rankingRevision by mutableIntStateOf(0)

    /** Identifies the last executed search; `null` means nothing ran yet. */
    var lastRunKey by mutableStateOf<RunKey?>(null)

    /** Whether any filter differs from its default. */
    val hasFilters: Boolean
        get() = category != null ||
            quality != null ||
            voice != null ||
            season != null ||
            sort != SortOption.RECOMMENDED ||
            descending != SortOption.RECOMMENDED.defaultDescending

    /** Clears every filter but keeps the query and the loaded results. */
    fun resetFilters() {
        category = null
        quality = null
        voice = null
        season = null
        sort = SortOption.RECOMMENDED
        descending = SortOption.RECOMMENDED.defaultDescending
    }

    /** Key of a search run: any change here means the results are stale. */
    fun runKey(query: String): RunKey = RunKey(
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
}
