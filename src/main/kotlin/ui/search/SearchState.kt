package com.github.korurg.ui.search

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.korurg.jackett.domain.SearchResponse
import com.github.korurg.jackett.domain.SearchResult
import com.github.korurg.jackett.domain.SortOption
import com.github.korurg.shared.video.VideoQuality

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

    var category by mutableStateOf<String?>(null)
    var quality by mutableStateOf<VideoQuality?>(null)
    var voice by mutableStateOf<String?>(null)
    var season by mutableStateOf<Int?>(null)
    var sort by mutableStateOf(SortOption.PEERS)
    var descending by mutableStateOf(SortOption.PEERS.defaultDescending)

    var response by mutableStateOf(SearchResponse())
    var searched by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var notice by mutableStateOf<String?>(null)

    /** The result opened in the detail view; `null` shows the list. */
    var openedResult by mutableStateOf<SearchResult?>(null)

    /** Scroll position of the result list, kept across screen switches. */
    val listState = LazyListState()

    /** Incremented by the refresh button: the next run must bypass the cache. */
    var refreshGeneration by mutableIntStateOf(0)

    /** Identifies the last executed search; `null` means nothing ran yet. */
    var lastRunKey by mutableStateOf<String?>(null)

    val hasFilters: Boolean
        get() = category != null || quality != null || voice != null || season != null ||
            sort != SortOption.PEERS || descending != SortOption.PEERS.defaultDescending

    /** Clears every filter but keeps the query and the loaded results. */
    fun resetFilters() {
        category = null
        quality = null
        voice = null
        season = null
        sort = SortOption.PEERS
        descending = SortOption.PEERS.defaultDescending
    }

    /** Key of a search run: any change here means the results are stale. */
    fun runKey(query: String): String = listOf(
        query,
        category.orEmpty(),
        voice.orEmpty(),
        quality?.name.orEmpty(),
        season?.toString().orEmpty(),
        sort.name,
        descending.toString(),
        refreshGeneration.toString(),
    ).joinToString("|")
}
