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
    /** Callback invoked on season selected. */
    val onSeasonSelected: (Int) -> Unit,
    /** Callback invoked on play episode. */
    val onPlayEpisode: (EpisodeRow) -> Unit,
    /** Callback invoked on filter change. */
    val onFilterChange: (ReleaseFilters) -> Unit,
    /** Callback invoked on watch. */
    val onWatch: (SearchResult) -> Unit,
    /** Continues the file the card was opened from, when it was opened from one. */
    val onResumeFile: () -> Unit,
    /** Callback invoked on back. */
    val onBack: () -> Unit,
    /** Callback invoked on refresh. */
    val onRefresh: () -> Unit,
    /** Callback invoked on notice dismiss. */
    val onNoticeDismiss: () -> Unit,
)
