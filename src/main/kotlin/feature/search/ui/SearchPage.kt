package com.github.korurg.feature.search.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.github.korurg.feature.search.domain.SearchAudioEvent
import com.github.korurg.feature.search.domain.SearchOpenTarget
import com.github.korurg.feature.search.domain.toOpenTarget
import org.koin.compose.koinInject

/**
 * Search screen entry point.
 *
 * All state lives in [SearchStateHolder], which survives navigation; this host
 * only wires the holder's callbacks and navigation back to the shell.
 */
@Composable
fun SearchPage(onOpenTitle: (SearchOpenTarget) -> Unit) {
    val stateHolder: SearchStateHolder = koinInject()
    val state by stateHolder.state.collectAsState()
    LaunchedEffect(Unit) { stateHolder.onScreenEntered() }
    DisposableEffect(Unit) {
        onDispose { stateHolder.onScreenExited() }
    }
    val callbacks = SearchPageCallbacks(
        onQueryChanged = stateHolder::onQueryChanged,
        onQueryCleared = { stateHolder.onQueryChanged("") },
        onRefresh = stateHolder::onRefresh,
        onResetFilters = stateHolder::onResetFilters,
        onCategorySelected = { category ->
            stateHolder.onFiltersChanged(state.filterSelection().copy(category = category))
        },
        onVoiceSelected = { voice ->
            stateHolder.onFiltersChanged(state.filterSelection().copy(voice = voice))
        },
        onQualitySelected = { quality ->
            stateHolder.onFiltersChanged(state.filterSelection().copy(quality = quality))
        },
        onSeasonSelected = { season ->
            stateHolder.onFiltersChanged(state.filterSelection().copy(season = season))
        },
        onSortSelected = { option ->
            val current = state.filterSelection()
            val next = if (current.sort == option) {
                current.copy(descending = !current.descending)
            } else {
                current.copy(sort = option, descending = option.defaultDescending)
            }
            stateHolder.onFiltersChanged(next)
        },
        onSourceSelected = stateHolder::onSourceSelected,
        onSuggestionHovered = stateHolder::onSuggestionHovered,
        onOpenSuggestion = { suggestion -> onOpenTitle(suggestion.toOpenTarget()) },
        onOpenResult = { result -> onOpenTitle(result.toOpenTarget()) },
        onWatch = stateHolder::onWatch,
        onNoticeDismissed = stateHolder::onNoticeDismissed,
        onAudioOptionPicked = { option -> stateHolder.onAudioEvent(SearchAudioEvent.Picked(option)) },
        onAudioPickerDismissed = { stateHolder.onAudioEvent(SearchAudioEvent.Dismissed) },
        onAudioOptionRated = { option, rating ->
            stateHolder.onAudioEvent(SearchAudioEvent.Rated(option, rating))
        },
    )
    SearchPageContent(state = state, callbacks = callbacks)
}
