package com.github.korurg.feature.search.ui

import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.domain.SearchAudioEvent
import com.github.korurg.feature.search.domain.SearchFilterSelection
import com.github.korurg.feature.search.domain.SearchRelease
import com.github.korurg.feature.search.domain.SearchSource
import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.feature.search.session.SearchPipeline
import com.github.korurg.feature.search.session.SearchSuggestionsPipeline
import com.github.korurg.feature.search.session.SearchWatchController
import com.github.korurg.shared.window.MonitorSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * State holder of the search screen.
 *
 * Owns the query, filters, results, TMDB suggestions and the pending audio picker;
 * the screen-scoped pipelines are cancelled on exit while the state and app-scoped
 * watch operations survive navigation.
 */
class SearchStateHolder(service: SearchScreenService, scope: CoroutineScope) {
    private val _state = MutableStateFlow(SearchUiState(tmdbAvailable = service.tmdbAvailable))

    /** Current state. */
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    internal val searchPipeline = SearchPipeline(_state, service, scope)
    private val suggestionsPipeline = SearchSuggestionsPipeline(_state, service, scope)
    private val watchController = SearchWatchController(_state, service, searchPipeline, scope)

    /** Starts the screen-scoped pipelines; repeated calls while active are ignored. */
    fun onScreenEntered(monitorSize: MonitorSize? = null) {
        searchPipeline.start(monitorSize)
        suggestionsPipeline.start()
    }

    /** Cancels screen-scoped pipelines; the state survives navigation. */
    fun onScreenExited() {
        searchPipeline.stop()
        suggestionsPipeline.stop()
    }

    /** Updates the query and restarts the debounced search and suggestion pipelines. */
    fun onQueryChanged(query: String) {
        if (_state.value.query == query) return
        searchPipeline.onQueryChanged(query)
        suggestionsPipeline.onQueryChanged()
    }

    /** Applies all filter changes and reruns the current search. */
    fun onFiltersChanged(selection: SearchFilterSelection) {
        searchPipeline.onFiltersChanged(selection)
    }

    /** Selects the search source explicitly. */
    fun onSourceSelected(source: SearchSource) {
        searchPipeline.onSourceSelected(source)
        suggestionsPipeline.onSourceSelected()
    }

    /** Increments the refresh generation and runs the search again. */
    fun onRefresh() {
        searchPipeline.onRefresh()
    }

    /** Clears every filter and reruns the current search. */
    fun onResetFilters() {
        searchPipeline.onResetFilters()
    }

    /** Shows [suggestion] in the preview panel. */
    fun onSuggestionHovered(suggestion: SearchSuggestion) {
        _state.update { it.copy(previewedSuggestion = suggestion) }
    }

    /** Dismisses the current notice. */
    fun onNoticeDismissed() {
        _state.update { it.copy(notice = null) }
    }

    /** Watches [result], asking for a dubbing choice through the picker when needed. */
    fun onWatch(result: SearchRelease) {
        watchController.onWatch(result)
    }

    /** Handles a dubbing picker action. */
    fun onAudioEvent(event: SearchAudioEvent) {
        watchController.onAudioEvent(event)
    }
}
