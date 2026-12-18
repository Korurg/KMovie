package com.github.korurg.feature.search.ui

import com.github.korurg.feature.jackett.SearchService
import com.github.korurg.feature.jackett.domain.SearchFilters
import com.github.korurg.feature.jackett.domain.SearchResponse
import com.github.korurg.feature.jackett.exception.JackettAllUnavailableException
import com.github.korurg.feature.jackett.exception.JackettNotConfiguredException
import com.github.korurg.feature.recommendation.ReleaseRecommender
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.ui.SearchSource
import com.github.korurg.feature.title.ui.TmdbState
import com.github.korurg.feature.tmdb.TmdbService
import com.github.korurg.feature.tmdb.exception.TmdbUnreachableException
import com.github.korurg.shared.coroutines.runCatchingCancellable
import com.github.korurg.ui.MessageKey
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private val logger = KotlinLogging.logger {}

internal const val MIN_QUERY_LENGTH = 3

/**
 * The search screen's three pipelines, apart from its layout.
 *
 * Each one only sets state; the page owns the effects that call them. Keeping the
 * pipeline here is what lets the screen be a layout and the behaviour be testable
 * without composition, which is how the sticky-refresh bug went unnoticed in a page.
 */
class SearchController(
    private val state: SearchState,
    private val tmdbState: TmdbState,
    private val service: SearchService,
    private val tmdbService: TmdbService?,
    /** Whether the TMDB half is usable; a parameter so the pipeline is testable. */
    val tmdbAvailable: Boolean = tmdbService?.available == true,
    private val recommender: ReleaseRecommender? = null,
) {

    /**
     * Clears stale results for a changed query and waits for typing to settle.
     *
     * Runs only when the text really changed, not when the screen comes back from
     * Settings: `appliedQuery` keeps the results on a plain re-entry.
     */
    suspend fun debounceQuery(onReady: (String) -> Unit) {
        if (state.query.trim() == state.appliedQuery && state.searched) return
        state.response = SearchResponse()
        state.evaluations = emptyMap()
        state.bestKey = null
        state.lastProfile = null
        state.searched = false
        state.error = null
        state.resetFilters()
        state.loading = false
        val searchQuery = state.query.trim()
        if (searchQuery.length < MIN_QUERY_LENGTH) {
            onReady("")
            return
        }
        delay(600.milliseconds)
        onReady(searchQuery)
    }

    /** Runs one Jackett search for [debouncedQuery] unless it already ran. */
    suspend fun runSearch(debouncedQuery: String, monitorSize: MonitorSize? = null) {
        if (debouncedQuery.isEmpty()) return
        // TMDB mode does not query Jackett behind the user's back: the title's own
        // release search is started by its detail view.
        if (tmdbAvailable && tmdbState.source == SearchSource.TMDB) return
        val runKey = state.runKey(debouncedQuery)
        // The ranking profile is part of the identity of a run: a changed speed limit,
        // studio rating or monitor resolution must reorder the cached answer.
        val profile = recommender?.profile(monitorSize = monitorSize)
        // Coming back to the screen restarts every effect; re-running the same
        // search would reset the scroll and lose the detail view.
        if (runKey == state.lastRunKey && state.searched && profile == state.lastProfile) return
        state.lastRunKey = runKey
        state.lastProfile = profile
        state.appliedQuery = debouncedQuery
        state.loading = true
        state.error = null
        logger.debug { "jackett: search started for \"$debouncedQuery\"" }
        val outcome = runCatchingCancellable {
            service.search(
                query = debouncedQuery,
                filters = SearchFilters(state.category, state.voice, state.quality, state.season),
                sort = state.sort,
                descending = state.descending,
                generation = state.refreshGeneration,
            )
        }
        try {
            outcome.onSuccess { response ->
                logger.debug { "jackett: search returned ${response.items.size} results" }
                if (recommender != null && profile != null) {
                    val ranking = recommender.rank(response.items, state.sort, state.descending, profile)
                    state.response = response.copy(items = ranking.ordered)
                    state.evaluations = ranking.evaluations
                    state.bestKey = ranking.bestKey
                } else {
                    state.response = response
                }
                state.searched = true
            }.onFailure { error ->
                when (error) {
                    is JackettNotConfiguredException -> {
                        logger.warn(error) { "jackett: search is not configured" }
                        state.error = MessageKey.SEARCH_CONFIGURE_JACKETT
                    }

                    is JackettAllUnavailableException -> {
                        logger.warn(error) { "jackett: no connection is available for the search" }
                        state.error = MessageKey.SEARCH_JACKETT_UNAVAILABLE
                    }

                    else -> {
                        logger.error(error) { "jackett: search failed unexpectedly" }
                        state.error = MessageKey.SEARCH_FAILED
                    }
                }
            }
        } finally {
            state.loading = false
        }
    }

    /**
     * Loads TMDB suggestions for the query, debounced, only while TMDB is the source.
     *
     * The debounce is separate from the Jackett one, so toggling the source does not
     * make the two fight over one coroutine.
     */
    suspend fun loadSuggestions() {
        if (!tmdbAvailable || tmdbState.source != SearchSource.TMDB) return
        val query = state.query.trim()
        if (query.length < MIN_QUERY_LENGTH) {
            tmdbState.suggestions = emptyList()
            tmdbState.searching = false
            tmdbState.searchError = null
            tmdbState.appliedQuery = ""
            return
        }
        if (query == tmdbState.appliedQuery && tmdbState.suggestions.isNotEmpty()) return
        delay(500.milliseconds)
        tmdbState.searching = true
        tmdbState.searchError = null
        logger.debug { "tmdb: loading suggestions for \"$query\"" }
        val outcome = runCatchingCancellable { tmdbService?.search(query).orEmpty() }
        try {
            outcome.onSuccess { suggestions ->
                tmdbState.suggestions = suggestions
                tmdbState.appliedQuery = query
                logger.debug { "tmdb: suggestions returned ${suggestions.size} titles" }
            }.onFailure { error ->
                if (error is TmdbUnreachableException) {
                    logger.warn(error) { "tmdb: cannot load suggestions" }
                    tmdbState.searchError = MessageKey.TMDB_UNREACHABLE
                } else {
                    logger.error(error) { "tmdb: suggestion search failed unexpectedly" }
                    tmdbState.searchError = MessageKey.TMDB_SEARCH_FAILED
                }
            }
        } finally {
            tmdbState.searching = false
        }
    }
}
