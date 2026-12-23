package com.github.korurg.feature.search.ui

import com.github.korurg.feature.search.SearchScreenService
import com.github.korurg.feature.search.domain.SearchAudioEvent
import com.github.korurg.feature.search.domain.SearchFilterSelection
import com.github.korurg.feature.search.session.changeSearchFilters
import com.github.korurg.feature.search.session.changeSearchQuery
import com.github.korurg.feature.search.session.handleAudioEvent
import com.github.korurg.feature.search.session.refreshSearchSession
import com.github.korurg.feature.search.session.resetSearchFilters
import com.github.korurg.feature.search.session.startSearchSession
import com.github.korurg.feature.search.session.stopSearchSession
import com.github.korurg.feature.search.session.watchResult
import com.github.korurg.shared.audio.AudioChoiceSession
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.window.MonitorSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicLong

/**
 * State holder and single owner of the home search session.
 *
 * The query, filters, results, suggestions and audio picker all live in one private
 * state flow. Screen-scoped search and suggestion jobs share one child scope and are
 * cancelled together on leave; watch operations and persisted state survive navigation.
 */
class SearchStateHolder(internal val service: SearchScreenService, internal val scope: CoroutineScope) {
    internal val mutableState = MutableStateFlow(SearchUiState(tmdbAvailable = service.tmdbAvailable))

    /** Current state. */
    val state: StateFlow<SearchUiState> = mutableState.asStateFlow()

    internal var screenJob: Job? = null
    internal var screenScope: CoroutineScope? = null
    internal var queryJob: Job? = null
    internal var searchJob: Job? = null
    internal var suggestionJob: Job? = null
    internal var debouncedQuery: String = ""
    internal var currentMonitorSize: MonitorSize? = null
    internal val searchGeneration = AtomicLong(0)
    internal val suggestionGeneration = AtomicLong(0)
    internal var currentAudioResult: SearchResult? = null
    internal val audioChoice = AudioChoiceSession { request ->
        mutableState.update { state ->
            state.copy(audioPicker = request?.let { choice -> SearchAudioPickerUiState(choice.options) })
        }
    }

    /** Starts the screen-scoped pipelines; repeated calls while active are ignored. */
    fun onScreenEntered(monitorSize: MonitorSize? = null) {
        startSearchSession(monitorSize)
    }

    /** Cancels screen-scoped pipelines; the state survives navigation. */
    fun onScreenExited() {
        stopSearchSession()
    }

    /** Updates the query and restarts the debounced search and suggestion pipelines. */
    fun onQueryChanged(query: String) {
        changeSearchQuery(query)
    }

    /** Applies all filter changes and reruns the current search. */
    fun onFiltersChanged(selection: SearchFilterSelection) {
        changeSearchFilters(selection)
    }

    /** Increments the refresh generation and runs the search again. */
    fun onRefresh() {
        refreshSearchSession()
    }

    /** Clears every filter and reruns the current search. */
    fun onResetFilters() {
        resetSearchFilters()
    }

    /** Dismisses the current notice. */
    fun onNoticeDismissed() {
        mutableState.update { it.copy(notice = null) }
    }

    /** Watches [result], asking for a dubbing choice through the picker when needed. */
    fun onWatch(result: SearchResult) {
        watchResult(result)
    }

    /** Handles a dubbing picker action. */
    fun onAudioEvent(event: SearchAudioEvent) {
        handleAudioEvent(event)
    }
}
