package com.github.korurg.feature.search.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.github.korurg.feature.recommendation.domain.MonitorSize
import com.github.korurg.feature.title.ui.SearchSource

@Composable
internal fun SearchPageEffects(
    state: SearchState,
    services: SearchPageServices,
    controller: SearchController,
    monitorSize: MonitorSize?,
) {
    val tmdbAvailable = services.tmdbService.available
    val currentLanguage by services.language.languageFlow.collectAsState()
    // Seeded from the applied query: after returning from Settings the local
    // remember is fresh, and an empty value would make filter changes no-ops.
    var debouncedQuery by remember { mutableStateOf(state.appliedQuery) }

    // Genres come from the database, loaded on start or from the settings screen.
    LaunchedEffect(tmdbAvailable, currentLanguage) {
        if (tmdbAvailable) {
            services.tmdbState.genreNames = services.genreLoader.genreNames(currentLanguage)
            services.genreLoader.refreshInBackground()
        }
    }

    // TMDB becomes the default source as soon as it is usable; an explicit choice
    // made by the user is respected afterwards.
    LaunchedEffect(tmdbAvailable) {
        if (!services.tmdbState.sourceChosen) {
            services.tmdbState.source = if (tmdbAvailable) SearchSource.TMDB else SearchSource.JACKETT
        }
    }

    LaunchedEffect(state.query) {
        controller.debounceQuery { debouncedQuery = it }
    }

    LaunchedEffect(
        debouncedQuery,
        state.category,
        state.voice,
        state.quality,
        state.season,
        state.sort,
        state.descending,
        state.refreshGeneration,
        state.rankingRevision,
        services.tmdbState.source,
        monitorSize,
    ) {
        controller.runSearch(debouncedQuery, monitorSize)
    }

    LaunchedEffect(state.query, services.tmdbState.source, tmdbAvailable) {
        controller.loadSuggestions()
    }

    // A failed playback (VLC missing, stream not ready) is reported through the same
    // notice row the search already uses.
    val playbackNotice by services.playService.notices.collectAsState()
    LaunchedEffect(playbackNotice) {
        playbackNotice?.let {
            state.notice = it
            services.playService.consumeNotice()
        }
    }
}
