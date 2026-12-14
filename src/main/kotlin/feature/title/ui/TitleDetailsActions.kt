package com.github.korurg.feature.title.ui

import com.github.korurg.feature.episodes.domain.EpisodeRow
import com.github.korurg.feature.jackett.domain.SearchResult

/**
 * What the title card can do.
 *
 * As one object instead of eleven lambdas in the signature, so a parameter order
 * mistake stops being possible and the screen stays testable in isolation.
 */
data class TitleDetailsActions(
    val onSeasonSelected: (Int) -> Unit,
    val onPlayEpisode: (EpisodeRow) -> Unit,
    val onFilterChange: (ReleaseFilters) -> Unit,
    val onWatch: (SearchResult) -> Unit,
    /** Continues the file the card was opened from, when it was opened from one. */
    val onResumeFile: () -> Unit,
    val onBack: () -> Unit,
    val onRefresh: () -> Unit,
    val onNoticeDismiss: () -> Unit,
)
