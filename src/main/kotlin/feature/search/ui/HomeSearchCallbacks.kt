package com.github.korurg.feature.search.ui

import com.github.korurg.feature.search.domain.SearchSortOption
import com.github.korurg.feature.search.domain.SearchSuggestion
import com.github.korurg.shared.audio.AudioOption
import com.github.korurg.shared.release.SearchResult
import com.github.korurg.shared.video.VideoQuality

/** User actions of the home search block, passed from the host to stateless content. */
data class HomeSearchCallbacks(
    /** Query text changed. */
    val onQueryChanged: (String) -> Unit,
    /** Clear button pressed. */
    val onQueryCleared: () -> Unit,
    /** Refresh button pressed. */
    val onRefresh: () -> Unit,
    /** Reset-filters button pressed. */
    val onResetFilters: () -> Unit,
    /** Category filter selected. */
    val onCategorySelected: (String?) -> Unit,
    /** Voice filter selected. */
    val onVoiceSelected: (String?) -> Unit,
    /** Quality filter selected. */
    val onQualitySelected: (VideoQuality?) -> Unit,
    /** Season filter selected. */
    val onSeasonSelected: (Int?) -> Unit,
    /** Sort option selected. */
    val onSortSelected: (SearchSortOption) -> Unit,
    /** Suggestion opened. */
    val onOpenSuggestion: (SearchSuggestion) -> Unit,
    /** Result opened. */
    val onOpenResult: (SearchResult) -> Unit,
    /** Watch pressed. */
    val onWatch: (SearchResult) -> Unit,
    /** Notice dismissed. */
    val onNoticeDismissed: () -> Unit,
    /** Dubbing option picked; the flag asks to remember it for the season. */
    val onAudioOptionPicked: (AudioOption, Boolean) -> Unit,
    /** Dubbing picker dismissed. */
    val onAudioPickerDismissed: () -> Unit,
    /** Dubbing studio rating changed. */
    val onAudioOptionRated: (AudioOption, Int) -> Unit,
)
